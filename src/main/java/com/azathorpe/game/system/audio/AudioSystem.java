package com.azathorpe.game.system.audio;

import com.azathorpe.utils.io.Resources;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALCCapabilities;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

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
    }

    /**
     * 每帧更新：处理淡入淡出、回收播放完毕的 voice
     */
    public void update() {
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
        return playInternal(path, volume, pitch, false);
    }

    /**
     * 播放循环音效（返回句柄用于停止）
     */
    public AudioHandle playLoop(String path, float volume) {
        return playInternal(path, volume, 1f, true);
    }

    private AudioHandle playInternal(String path, float volume, float pitch, boolean looping) {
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
        alSourcei(source, AL_SOURCE_RELATIVE, AL_TRUE);
        alSource3f(source, AL_POSITION, 0f, 0f, 0f);
        alSourcef(source, AL_PITCH, Math.max(0.01f, pitch));

        Voice voice = new Voice(source, false, clampVolume(volume), looping);
        voice.pitch = Math.max(0.01f, pitch);
        voices.add(voice);
        long now = System.nanoTime();
        applyGain(voice, now, true);
        alSourcePlay(source);
        return new AudioHandle(this, voice);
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
    }

    public void setSfxVolume(float volume) {
        sfxVolume = clampVolume(volume);
        refreshGains();
    }

    public void setMusicVolume(float volume) {
        musicVolume = clampVolume(volume);
        refreshGains();
    }

    public void setMuted(boolean muted) {
        this.muted = muted;
        refreshGains();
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
