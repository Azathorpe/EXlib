package com.azathorpe.game.system.audio;

import com.azathorpe.game.system.CameraSystem;
import com.azathorpe.utils.io.Resources;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALCCapabilities;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import static org.lwjgl.openal.AL10.*;
import static org.lwjgl.openal.ALC10.alcCloseDevice;
import static org.lwjgl.openal.ALC10.alcCreateContext;
import static org.lwjgl.openal.ALC10.alcDestroyContext;
import static org.lwjgl.openal.ALC10.alcMakeContextCurrent;
import static org.lwjgl.openal.ALC10.alcOpenDevice;
import static org.lwjgl.system.MemoryUtil.NULL;

/**
 * 音频系统
 * <p>
 * 全局系统，由 Game 持有并负责生命周期；基于 OpenAL 提供音效与背景音乐播放。
 * 音频设备不可用时自动降级为无操作，不影响游戏主流程。
 */
public class AudioSystem {
    private static final int DEFAULT_MAX_VOICES = 32;
    private static final int STREAM_BUFFER_COUNT = 6;

    private final Map<String, AudioClip> clipCache = new HashMap<>();
    private final Map<AudioClip, Integer> bufferCache = new IdentityHashMap<>();
    private final List<Voice> voices = new ArrayList<>();
    private final List<Integer> sfxSources = new ArrayList<>();
    private final List<Integer> freeSfxSources = new ArrayList<>();
    // 按场景归属的音效句柄，切换场景时可统一停止
    private final Map<Object, List<AudioHandle>> sceneHandles = new IdentityHashMap<>();
    // 监听器姿态缓存
    private final Vector3f listenerPosition = new Vector3f();
    private final Vector3f listenerForward = new Vector3f();
    private final Vector3f listenerUp = new Vector3f();
    private final FloatBuffer listenerOrientation = BufferUtils.createFloatBuffer(6);
    private Path settingsPath;

    private long device = NULL;
    private long context = NULL;
    private boolean initialized = false;
    private boolean available = false;

    private final int maxVoices = DEFAULT_MAX_VOICES;
    private float masterVolume = 1f;
    private float sfxVolume = 1f;
    private float musicVolume = 1f;
    private boolean muted = false;

    private Voice musicVoice;

    /**
     * 初始化 OpenAL 设备与上下文；设备不可用时进入降级模式
     */
    public synchronized void init() {
        if (initialized)
            return;
        initialized = true;

        try {
            device = alcOpenDevice((ByteBuffer) null);
            if (device == NULL) {
                System.err.println("[AudioSystem] No audio device available, audio disabled.");
                return;
            }
            ALCCapabilities alcCaps = ALC.createCapabilities(device);
            context = alcCreateContext(device, (IntBuffer) null);
            if (context == NULL || !alcMakeContextCurrent(context)) {
                System.err.println("[AudioSystem] Failed to create OpenAL context, audio disabled.");
                destroyNative();
                return;
            }
            AL.createCapabilities(alcCaps);
            available = true;
        } catch (Exception | LinkageError e) {
            System.err.println("[AudioSystem] Failed to initialize OpenAL, audio disabled: " + e.getMessage());
            destroyNative();
        }
        loadSettings();
        refreshGains();
    }

    /**
     * 每帧更新：处理淡入淡出、回收播放完毕的 voice
     */
    public void update() {
        pruneSceneHandles();
        if (!available)
            return;

        long now = System.nanoTime();
        Iterator<Voice> it = voices.iterator();
        while (it.hasNext()) {
            Voice v = it.next();
            if (!v.active) {
                it.remove();
                continue;
            }

            if (v.stream != null && !updateStreamingVoice(v, now)) {
                releaseVoice(v);
                it.remove();
                continue;
            }

            if (v.removeAfterFade) {
                boolean finished = v.fadeDurationSeconds <= 0f
                        || now - v.fadeStartNanos >= (long) (v.fadeDurationSeconds * 1_000_000_000.0);
                if (finished) {
                    releaseVoice(v);
                    it.remove();
                    continue;
                }
            } else if (!v.looping && !v.paused) {
                int state = alGetSourcei(v.source, AL_SOURCE_STATE);
                if (v.stream != null) {
                    if (state == AL_STOPPED && v.queuedStreamBuffers == 0
                            && v.stream.isDecoderFinished()) {
                        releaseVoice(v);
                        it.remove();
                        continue;
                    }
                } else if (state == AL_STOPPED) {
                    releaseVoice(v);
                    it.remove();
                    continue;
                }
            }

            applyGain(v, now, false);
        }
    }

    /**
     * 关闭音频系统，释放所有 OpenAL 资源与缓存
     */
    public void shutdown() {
        if (!initialized)
            return;

        if (available) {
            for (Voice v : new ArrayList<>(voices))
                releaseVoice(v);
            voices.clear();
            for (int source : sfxSources)
                alDeleteSources(source);
            sfxSources.clear();
            freeSfxSources.clear();
            for (int buffer : bufferCache.values())
                alDeleteBuffers(buffer);
        }

        bufferCache.clear();
        clipCache.clear();
        musicVoice = null;
        destroyNative();
        available = false;
        initialized = false;
    }

    private void destroyNative() {
        if (context != NULL) {
            alcMakeContextCurrent(NULL);
            alcDestroyContext(context);
            context = NULL;
        }
        if (device != NULL) {
            alcCloseDevice(device);
            device = NULL;
        }
    }

    /**
     * 加载并缓存音频片段
     */
    public AudioClip loadClip(String path) {
        String key = Resources.normalize(path);
        AudioClip clip = clipCache.get(key);
        if (clip == null) {
            clip = AudioDecoder.decode(path);
            clipCache.put(key, clip);
        }
        return clip;
    }

    /**
     * 播放一次性音效（默认音量 1、音高 1）
     */
    public AudioHandle playSound(String path) {
        return playSound(path, 1f, 1f);
    }

    /**
     * 播放一次性音效
     */
    public AudioHandle playSound(String path, float volume, float pitch) {
        return playInternal(path, volume, pitch, false, false,
                0f, 0f, 0f, 1f, 1f, 10f);
    }

    /**
     * 播放属于指定场景的一次性音效，场景销毁时自动停止
     */
    public AudioHandle playSceneSound(Object sceneOwner, String path, float volume, float pitch) {
        AudioHandle handle = playSound(path, volume, pitch);
        registerSceneHandle(sceneOwner, handle);
        return handle;
    }

    /**
     * 播放循环音效（返回句柄用于停止）
     */
    public AudioHandle playLoop(String path, float volume) {
        return playInternal(path, volume, 1f, true, false,
                0f, 0f, 0f, 1f, 1f, 10f);
    }

    /**
     * 播放属于指定场景的循环音效
     */
    public AudioHandle playSceneLoop(Object sceneOwner, String path, float volume, float pitch) {
        AudioHandle handle = playInternal(path, volume, pitch, true, false,
                0f, 0f, 0f, 1f, 1f, 10f);
        registerSceneHandle(sceneOwner, handle);
        return handle;
    }

    /**
     * 播放 3D 定位音效，音量会随监听器与音源的距离衰减
     */
    public AudioHandle playSpatial(String path, float volume, float pitch, boolean looping,
                                   float x, float y, float z,
                                   float referenceDistance, float rolloffFactor, float maxDistance) {
        return playInternal(path, volume, pitch, looping, true,
                x, y, z, referenceDistance, rolloffFactor, maxDistance);
    }

    private AudioHandle playInternal(String path, float volume, float pitch, boolean looping,
                                     boolean spatial, float x, float y, float z,
                                     float referenceDistance, float rolloffFactor, float maxDistance) {
        if (!available)
            return null;

        AudioClip clip = loadClip(path);
        int source = acquireSfxSource();
        if (source == -1)
            return null;

        int buffer;
        try {
            buffer = getOrCreateBuffer(clip);
        } catch (RuntimeException e) {
            freeSfxSources.add(source);
            throw e;
        }

        alSourcei(source, AL_BUFFER, buffer);
        alSourcei(source, AL_LOOPING, looping ? AL_TRUE : AL_FALSE);
        alSourcei(source, AL_SOURCE_RELATIVE, spatial ? AL_FALSE : AL_TRUE);
        alSource3f(source, AL_POSITION, x, y, z);
        if (spatial) {
            float ref = Math.max(0.01f, referenceDistance);
            alSourcef(source, AL_REFERENCE_DISTANCE, ref);
            alSourcef(source, AL_ROLLOFF_FACTOR, Math.max(0f, rolloffFactor));
            alSourcef(source, AL_MAX_DISTANCE, Math.max(ref, maxDistance));
        }
        alSourcef(source, AL_PITCH, Math.max(0.01f, pitch));

        Voice voice = new Voice(source, false, clampVolume(volume), looping);
        voice.pitch = Math.max(0.01f, pitch);
        voice.spatial = spatial;
        voice.positionX = x;
        voice.positionY = y;
        voice.positionZ = z;
        voices.add(voice);
        long now = System.nanoTime();
        applyGain(voice, now, true);
        alSourcePlay(source);
        return new AudioHandle(this, voice);
    }

    private void registerSceneHandle(Object sceneOwner, AudioHandle handle) {
        if (sceneOwner == null || handle == null)
            return;
        sceneHandles.computeIfAbsent(sceneOwner, k -> new ArrayList<>()).add(handle);
    }

    private void pruneSceneHandles() {
        if (sceneHandles.isEmpty())
            return;
        Iterator<Map.Entry<Object, List<AudioHandle>>> it = sceneHandles.entrySet().iterator();
        while (it.hasNext()) {
            List<AudioHandle> handles = it.next().getValue();
            handles.removeIf(handle -> !handle.isValid());
            if (handles.isEmpty())
                it.remove();
        }
    }

    /**
     * 停止指定场景发起的全部音效
     */
    public void stopSceneAudio(Object sceneOwner) {
        if (sceneOwner == null)
            return;
        List<AudioHandle> handles = sceneHandles.remove(sceneOwner);
        if (handles == null)
            return;
        for (AudioHandle handle : handles)
            handle.stop();
    }

    /**
     * 播放背景音乐；已有背景音乐会淡出或立即停止
     *
     * @param loop           是否循环
     * @param fadeInSeconds  淡入时长（0 表示立即满音量）
     */
    public AudioHandle playMusic(String path, boolean loop, float fadeInSeconds) {
        if (!available)
            return null;

        float fade = Math.max(0f, fadeInSeconds);
        // 先创建流并同步校验资源，失败时保留当前背景音乐
        MusicStream stream = new MusicStream(path, loop);

        if (musicVoice != null) {
            Voice old = musicVoice;
            musicVoice = null;
            if (fade > 0f) {
                fadeOutVoice(old, fade, true);
            } else {
                releaseVoice(old);
                voices.remove(old);
            }
        }

        int source = alGenSources();
        if (source == 0) {
            stream.close();
            throw new RuntimeException("Failed to create OpenAL source for music: " + path);
        }

        int[] buffers = new int[STREAM_BUFFER_COUNT];
        int generated = 0;
        try {
            for (int i = 0; i < STREAM_BUFFER_COUNT; i++) {
                int buffer = alGenBuffers();
                if (buffer == 0)
                    throw new RuntimeException("Failed to create OpenAL stream buffer: " + path);
                buffers[i] = buffer;
                generated++;
            }

            alSourcei(source, AL_LOOPING, AL_FALSE);
            alSourcei(source, AL_SOURCE_RELATIVE, AL_TRUE);
            alSource3f(source, AL_POSITION, 0f, 0f, 0f);
            alSourcef(source, AL_PITCH, 1f);

            Voice voice = new Voice(source, true, 1f, loop);
            voice.stream = stream;
            voice.streamBuffers = buffers;
            for (int buffer : buffers)
                voice.freeStreamBuffers.add(buffer);

            long now = System.nanoTime();
            if (fade > 0f)
                voice.startFade(0f, 1f, now, fade, false);
            voices.add(voice);
            applyGain(voice, now, true);
            updateStreamingVoice(voice, now);
            musicVoice = voice;
            return new AudioHandle(this, voice);
        } catch (RuntimeException e) {
            for (int i = 0; i < generated; i++)
                alDeleteBuffers(buffers[i]);
            alDeleteSources(source);
            stream.close();
            throw e;
        }
    }

    /**
     * 停止背景音乐，可带淡出时长
     */
    public void stopMusic(float fadeOutSeconds) {
        Voice old = musicVoice;
        if (old == null)
            return;
        musicVoice = null;
        if (fadeOutSeconds <= 0f) {
            releaseVoice(old);
            voices.remove(old);
        } else {
            fadeOutVoice(old, fadeOutSeconds, true);
        }
    }

    public void pauseMusic() {
        if (available && musicVoice != null)
            pauseVoice(musicVoice);
    }

    public void resumeMusic() {
        if (available && musicVoice != null)
            resumeVoice(musicVoice);
    }

    /**
     * 停止所有普通音效（不影响背景音乐）
     */
    public void stopAllSfx() {
        if (!available)
            return;
        Iterator<Voice> it = voices.iterator();
        while (it.hasNext()) {
            Voice v = it.next();
            if (!v.music) {
                releaseVoice(v);
                it.remove();
            }
        }
    }

    /**
     * 停止所有声音（包括背景音乐）
     */
    public void stopAll() {
        if (!available)
            return;
        for (Voice v : new ArrayList<>(voices))
            releaseVoice(v);
        voices.clear();
        musicVoice = null;
    }

    public void pauseAll() {
        if (!available)
            return;
        for (Voice v : voices) {
            if (!v.active)
                continue;
            int state = alGetSourcei(v.source, AL_SOURCE_STATE);
            if (state == AL_PLAYING) {
                alSourcePause(v.source);
                v.paused = true;
            } else if (state == AL_PAUSED) {
                v.paused = true;
            }
        }
    }

    public void resumeAll() {
        if (!available)
            return;
        for (Voice v : voices) {
            if (v.active && v.paused) {
                alSourcePlay(v.source);
                v.paused = false;
            }
        }
    }

    public void setMasterVolume(float volume) {
        masterVolume = clampVolume(volume);
        refreshGains();
        saveSettings();
    }

    public void setSfxVolume(float volume) {
        sfxVolume = clampVolume(volume);
        refreshGains();
        saveSettings();
    }

    public void setMusicVolume(float volume) {
        musicVolume = clampVolume(volume);
        refreshGains();
        saveSettings();
    }

    public void setMuted(boolean muted) {
        this.muted = muted;
        refreshGains();
        saveSettings();
    }

    /**
     * 使用当前活动摄像机同步 OpenAL 监听器位置与朝向
     */
    public void updateListener(CameraSystem cameraSystem) {
        if (!available || cameraSystem == null || cameraSystem.getActiveCamera() == null)
            return;
        cameraSystem.getActiveCameraPosition(listenerPosition);
        cameraSystem.getActiveCameraForward(listenerForward);
        cameraSystem.getActiveCameraUp(listenerUp);
        alListener3f(AL_POSITION, listenerPosition.x, listenerPosition.y, listenerPosition.z);
        listenerOrientation.clear();
        listenerOrientation.put(listenerForward.x).put(listenerForward.y).put(listenerForward.z);
        listenerOrientation.put(listenerUp.x).put(listenerUp.y).put(listenerUp.z);
        listenerOrientation.flip();
        alListenerfv(AL_ORIENTATION, listenerOrientation);
    }

    /**
     * 重新读取持久化音量设置
     */
    public void reloadSettings() {
        loadSettings();
        refreshGains();
    }

    private Path resolveSettingsPath() {
        if (settingsPath != null)
            return settingsPath;
        String home = System.getProperty("user.home");
        if (home != null && !home.isBlank()) {
            Path preferred = Paths.get(home, ".azathorpe-lwjgl", "audio.properties");
            if (isUsableDirectory(preferred.getParent())) {
                settingsPath = preferred;
                return settingsPath;
            }
        }
        settingsPath = Paths.get(System.getProperty("java.io.tmpdir", "/tmp"),
                "azathorpe-lwjgl-audio.properties");
        return settingsPath;
    }

    private static boolean isUsableDirectory(Path dir) {
        if (dir == null)
            return false;
        try {
            if (Files.exists(dir))
                return Files.isDirectory(dir) && Files.isWritable(dir);
            Files.createDirectories(dir);
            return Files.isWritable(dir);
        } catch (IOException | SecurityException e) {
            return false;
        }
    }

    private void loadSettings() {
        Path path = resolveSettingsPath();
        if (!Files.isRegularFile(path))
            return;
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            props.load(in);
        } catch (IOException e) {
            System.err.println("[Audio] Failed to load settings: " + e.getMessage());
            return;
        }
        masterVolume = parseVolume(props.getProperty("master"), masterVolume);
        sfxVolume = parseVolume(props.getProperty("sfx"), sfxVolume);
        musicVolume = parseVolume(props.getProperty("music"), musicVolume);
        muted = Boolean.parseBoolean(props.getProperty("muted", Boolean.toString(muted)));
    }

    private void saveSettings() {
        Path path = resolveSettingsPath();
        Properties props = new Properties();
        props.setProperty("master", Float.toString(masterVolume));
        props.setProperty("sfx", Float.toString(sfxVolume));
        props.setProperty("music", Float.toString(musicVolume));
        props.setProperty("muted", Boolean.toString(muted));
        try {
            if (path.getParent() != null)
                Files.createDirectories(path.getParent());
            try (OutputStream out = Files.newOutputStream(path)) {
                props.store(out, "Azathorpe LWJGL audio settings");
            }
        } catch (IOException e) {
            System.err.println("[Audio] Failed to save settings: " + e.getMessage());
        }
    }

    private static float parseVolume(String value, float fallback) {
        if (value == null)
            return fallback;
        try {
            return clampVolume(Float.parseFloat(value.trim()));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public boolean isAvailable() {
        return available;
    }

    public boolean isMuted() {
        return muted;
    }

    public float getMasterVolume() {
        return masterVolume;
    }

    public float getSfxVolume() {
        return sfxVolume;
    }

    public float getMusicVolume() {
        return musicVolume;
    }

    // ------------------------------------------------------------
    // 句柄操作
    // ------------------------------------------------------------

    void stopVoice(Voice v) {
        if (v == null || !v.active)
            return;
        releaseVoice(v);
        voices.remove(v);
    }

    void pauseVoice(Voice v) {
        if (v == null || !v.active || !available)
            return;
        if (alGetSourcei(v.source, AL_SOURCE_STATE) == AL_PLAYING) {
            alSourcePause(v.source);
            v.paused = true;
        }
    }

    void resumeVoice(Voice v) {
        if (v == null || !v.active || !available)
            return;
        if (v.paused) {
            alSourcePlay(v.source);
            v.paused = false;
        }
    }

    boolean isVoicePlaying(Voice v) {
        if (v == null || !v.active || v.paused || !available)
            return false;
        return alGetSourcei(v.source, AL_SOURCE_STATE) == AL_PLAYING;
    }

    void setVoiceVolume(Voice v, float volume) {
        if (v == null || !v.active)
            return;
        v.volume = clampVolume(volume);
        if (available)
            applyGain(v, System.nanoTime(), true);
    }

    void setVoicePitch(Voice v, float pitch) {
        if (v == null || !v.active || !available)
            return;
        v.pitch = Math.max(0.01f, pitch);
        alSourcef(v.source, AL_PITCH, v.pitch);
    }

    void setVoiceLooping(Voice v, boolean looping) {
        if (v == null || !v.active || !available)
            return;
        v.looping = looping;
        alSourcei(v.source, AL_LOOPING, looping ? AL_TRUE : AL_FALSE);
    }

    void setVoicePosition(Voice v, float x, float y, float z) {
        if (v == null || !v.active)
            return;
        v.positionX = x;
        v.positionY = y;
        v.positionZ = z;
        if (available && v.spatial)
            alSource3f(v.source, AL_POSITION, x, y, z);
    }

    // ------------------------------------------------------------
    // 内部实现
    // ------------------------------------------------------------

    private int acquireSfxSource() {
        if (!freeSfxSources.isEmpty())
            return freeSfxSources.remove(freeSfxSources.size() - 1);

        if (sfxSources.size() < maxVoices) {
            int source = alGenSources();
            if (source == 0)
                throw new RuntimeException("Failed to create OpenAL source.");
            sfxSources.add(source);
            return source;
        }

        // 池满：抢占最早创建的非音乐 voice
        Voice victim = null;
        for (Voice v : voices) {
            if (v.music || !v.active)
                continue;
            if (victim == null || v.createdNanos < victim.createdNanos)
                victim = v;
        }
        if (victim == null)
            return -1;

        int source = victim.source;
        victim.active = false;
        voices.remove(victim);
        alSourceStop(source);
        alSourcei(source, AL_BUFFER, 0);
        return source;
    }

    private int getOrCreateBuffer(AudioClip clip) {
        Integer existing = bufferCache.get(clip);
        if (existing != null)
            return existing;

        int buffer = alGenBuffers();
        if (buffer == 0)
            throw new RuntimeException("Failed to create OpenAL buffer: " + clip.getPath());

        int format = clip.getChannels() == 1 ? AL_FORMAT_MONO16 : AL_FORMAT_STEREO16;
        alBufferData(buffer, format, clip.getSamples(), clip.getSampleRate());
        int error = alGetError();
        if (error != AL_NO_ERROR) {
            alDeleteBuffers(buffer);
            throw new RuntimeException("Failed to upload OpenAL buffer for " + clip.getPath()
                    + " (error=" + error + ")");
        }
        bufferCache.put(clip, buffer);
        return buffer;
    }

    private void releaseVoice(Voice v) {
        if (v == null || !v.active)
            return;
        v.active = false;
        if (available)
            alSourceStop(v.source);

        if (v.stream != null) {
            v.stream.close();
            if (available) {
                alSourcei(v.source, AL_BUFFER, 0);
                if (v.streamBuffers != null) {
                    for (int buffer : v.streamBuffers)
                        alDeleteBuffers(buffer);
                }
            }
            v.stream = null;
        }

        if (available) {
            if (v.music) {
                alDeleteSources(v.source);
            } else {
                alSourcei(v.source, AL_BUFFER, 0);
                freeSfxSources.add(v.source);
            }
        }
        if (musicVoice == v)
            musicVoice = null;
    }

    /**
     * 维护流式背景音乐的 OpenAL buffer 队列
     *
     * @return 解码流是否正常
     */
    private boolean updateStreamingVoice(Voice v, long now) {
        Throwable error = v.stream.takeError();
        if (error != null) {
            System.err.println("[AudioSystem] Music stream error: " + error.getMessage());
            return false;
        }
        if (!available)
            return true;

        int processed = alGetSourcei(v.source, AL_BUFFERS_PROCESSED);
        while (processed-- > 0) {
            int buffer = alSourceUnqueueBuffers(v.source);
            v.queuedStreamBuffers--;
            PcmChunk chunk = v.stream.poll();
            if (chunk != null) {
                uploadStreamChunk(v, buffer, chunk);
                alSourceQueueBuffers(v.source, buffer);
                v.queuedStreamBuffers++;
            } else {
                v.freeStreamBuffers.add(buffer);
            }
        }

        while (!v.freeStreamBuffers.isEmpty()) {
            PcmChunk chunk = v.stream.poll();
            if (chunk == null)
                break;
            int buffer = v.freeStreamBuffers.remove(v.freeStreamBuffers.size() - 1);
            uploadStreamChunk(v, buffer, chunk);
            alSourceQueueBuffers(v.source, buffer);
            v.queuedStreamBuffers++;
        }

        if (!v.paused) {
            int state = alGetSourcei(v.source, AL_SOURCE_STATE);
            if (!v.playbackStarted && v.queuedStreamBuffers > 0) {
                alSourcePlay(v.source);
                v.playbackStarted = true;
            } else if (v.playbackStarted && state == AL_STOPPED && v.queuedStreamBuffers > 0) {
                // 解码暂时落后导致队列耗尽，补充数据后恢复播放
                alSourcePlay(v.source);
            }
        }
        return true;
    }

    private void uploadStreamChunk(Voice v, int buffer, PcmChunk chunk) {
        int format = chunk.channels == 1 ? AL_FORMAT_MONO16 : AL_FORMAT_STEREO16;
        alBufferData(buffer, format, chunk.samples, chunk.sampleRate);
        if (v.streamChannels < 0) {
            v.streamChannels = chunk.channels;
            v.streamSampleRate = chunk.sampleRate;
        }
    }

    private void fadeOutVoice(Voice v, float seconds, boolean removeOnDone) {
        long now = System.nanoTime();
        float current = v.fadeScale(now);
        v.startFade(current, 0f, now, seconds, removeOnDone);
        applyGain(v, now, true);
    }

    private void applyGain(Voice v, long now, boolean force) {
        float bus = v.music ? musicVolume : sfxVolume;
        float gain = muted ? 0f : v.volume * bus * masterVolume * v.fadeScale(now);
        if (gain < 0f)
            gain = 0f;
        if (force || Math.abs(gain - v.appliedGain) > 1e-4f) {
            v.appliedGain = gain;
            alSourcef(v.source, AL_GAIN, gain);
        }
    }

    private void refreshGains() {
        if (!available)
            return;
        long now = System.nanoTime();
        for (Voice v : voices) {
            if (v.active)
                applyGain(v, now, true);
        }
    }

    private static float clampVolume(float volume) {
        if (volume < 0f) return 0f;
        if (volume > 1f) return 1f;
        return volume;
    }

    /**
     * 一次播放实例的内部状态
     */
    static final class Voice {
        final int source;
        final boolean music;
        final long createdNanos;

        float volume;
        float pitch = 1f;
        boolean looping;
        boolean paused;
        boolean active = true;

        float fadeFrom = 1f;
        float fadeTo = 1f;
        long fadeStartNanos;
        float fadeDurationSeconds;
        boolean removeAfterFade;

        float appliedGain = -1f;

        // 3D 定位音源状态
        boolean spatial;
        float positionX, positionY, positionZ;

        // 背景音乐流式播放状态
        MusicStream stream;
        int[] streamBuffers;
        final List<Integer> freeStreamBuffers = new ArrayList<>();
        int queuedStreamBuffers;
        int streamSampleRate = -1;
        int streamChannels = -1;
        boolean playbackStarted;

        Voice(int source, boolean music, float volume, boolean looping) {
            this.source = source;
            this.music = music;
            this.volume = volume;
            this.looping = looping;
            this.createdNanos = System.nanoTime();
        }

        void startFade(float from, float to, long now, float seconds, boolean removeAfter) {
            this.fadeFrom = from;
            this.fadeTo = to;
            this.fadeStartNanos = now;
            this.fadeDurationSeconds = Math.max(0f, seconds);
            this.removeAfterFade = removeAfter;
        }

        float fadeScale(long now) {
            if (fadeDurationSeconds <= 0f)
                return fadeTo;
            float t = (now - fadeStartNanos) / (fadeDurationSeconds * 1_000_000_000f);
            if (t <= 0f) return fadeFrom;
            if (t >= 1f) return fadeTo;
            return fadeFrom + (fadeTo - fadeFrom) * t;
        }
    }
}
