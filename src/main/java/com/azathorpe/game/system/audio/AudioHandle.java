package com.azathorpe.game.system.audio;

/**
 * 一次音频播放实例的句柄
 * <p>
 * 用于控制单个音效/循环音/背景音乐；音频系统关闭或 voice 被回收后失效。
 */
public final class AudioHandle {
    private final AudioSystem system;
    final AudioSystem.Voice voice;

    AudioHandle(AudioSystem system, AudioSystem.Voice voice) {
        this.system = system;
        this.voice = voice;
    }

    public void stop() {
        system.stopVoice(voice);
    }

    public void pause() {
        system.pauseVoice(voice);
    }

    public void resume() {
        system.resumeVoice(voice);
    }

    public boolean isPlaying() {
        return system.isVoicePlaying(voice);
    }

    public boolean isValid() {
        return voice != null && voice.active;
    }

    public void setVolume(float volume) {
        system.setVoiceVolume(voice, volume);
    }

    public void setPitch(float pitch) {
        system.setVoicePitch(voice, pitch);
    }

    public void setLooping(boolean looping) {
        system.setVoiceLooping(voice, looping);
    }

    /**
     * 更新 3D 定位音源的世界坐标
     */
    public void setPosition(float x, float y, float z) {
        system.setVoicePosition(voice, x, y, z);
    }
}
