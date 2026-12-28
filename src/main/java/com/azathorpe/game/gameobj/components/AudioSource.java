package com.azathorpe.game.gameobj.components;

import com.azathorpe.game.gameobj.Component;
import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.system.audio.AudioHandle;
import com.azathorpe.game.system.audio.AudioSystem;
import org.joml.Vector3f;

/**
 * 音频源组件
 * <p>
 * 挂载在物体上即可按物体世界坐标播放音效；支持一次性音效、循环音效与 3D 定位音效，
 * 由 Scene 每帧驱动 playOnStart 与空间位置同步，场景销毁时自动停止。
 */
public class AudioSource extends Component {
    public String clipPath;
    public float volume = 1f;
    public float pitch = 1f;
    public boolean looping = false;
    public boolean spatial = false;
    public boolean playOnStart = true;

    // 3D 定位参数
    public float referenceDistance = 1f;
    public float rolloffFactor = 1f;
    public float maxDistance = 20f;

    private AudioHandle handle;
    private boolean started;
    private final Vector3f worldPosition = new Vector3f();

    public AudioSource() {
    }

    public AudioSource(String clipPath) {
        this.clipPath = clipPath;
    }

    public AudioSource setClipPath(String clipPath) {
        this.clipPath = clipPath;
        return this;
    }

    public AudioSource setVolume(float volume) {
        this.volume = volume;
        if (handle != null && handle.isValid())
            handle.setVolume(volume);
        return this;
    }

    public AudioSource setPitch(float pitch) {
        this.pitch = pitch;
        if (handle != null && handle.isValid())
            handle.setPitch(pitch);
        return this;
    }

    public AudioSource setLooping(boolean looping) {
        this.looping = looping;
        if (handle != null && handle.isValid())
            handle.setLooping(looping);
        return this;
    }

    public AudioSource setSpatial(boolean spatial) {
        this.spatial = spatial;
        return this;
    }

    public AudioSource setPlayOnStart(boolean playOnStart) {
        this.playOnStart = playOnStart;
        return this;
    }

    public AudioSource setSpatialParams(float referenceDistance, float rolloffFactor, float maxDistance) {
        this.referenceDistance = referenceDistance;
        this.rolloffFactor = rolloffFactor;
        this.maxDistance = maxDistance;
        return this;
    }

    /**
     * 立即播放当前音频源
     */
    public void play(AudioSystem audioSystem) {
        if (audioSystem == null || clipPath == null || clipPath.isBlank())
            return;
        stop();
        started = true;
        if (spatial) {
            loadWorldPosition();
            handle = audioSystem.playSpatial(clipPath, volume, pitch, looping,
                    worldPosition.x, worldPosition.y, worldPosition.z,
                    referenceDistance, rolloffFactor, maxDistance);
        } else if (looping) {
            handle = audioSystem.playLoop(clipPath, volume);
            if (handle != null && handle.isValid())
                handle.setPitch(pitch);
        } else {
            handle = audioSystem.playSound(clipPath, volume, pitch);
        }
    }

    /**
     * 停止当前播放实例
     */
    public void stop() {
        if (handle != null) {
            if (handle.isValid())
                handle.stop();
            handle = null;
        }
    }

    public boolean isPlaying() {
        return handle != null && handle.isValid() && handle.isPlaying();
    }

    public boolean isStarted() {
        return started;
    }

    /**
     * 每帧由 Scene 调用：处理 playOnStart 与空间位置同步
     */
    public void update(AudioSystem audioSystem) {
        if (started && handle != null && !handle.isValid())
            handle = null;
        if (!started && playOnStart)
            play(audioSystem);
        if (spatial && handle != null && handle.isValid()) {
            loadWorldPosition();
            handle.setPosition(worldPosition.x, worldPosition.y, worldPosition.z);
        }
    }

    private void loadWorldPosition() {
        GameObject owner = getOwner();
        Transform transform = owner != null ? owner.getComponentOrNull(Transform.class) : null;
        if (transform != null)
            transform.getWorldPosition(worldPosition);
        else
            worldPosition.set(0f, 0f, 0f);
    }
}
