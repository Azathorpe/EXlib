package com.azathorpe.game.system.audio;

/**
 * 解码后的音频片段
 * <p>
 * 持有交错排列的 16 位 PCM 数据，可被多个音源共享；实例由 AudioSystem 按路径缓存。
 */
public class AudioClip {
    private final String path;
    private final short[] samples;
    private final int sampleRate;
    private final int channels;

    public AudioClip(String path, short[] samples, int sampleRate, int channels) {
        if (samples == null || samples.length == 0)
            throw new RuntimeException("Audio clip has no PCM data: " + path);
        if (sampleRate <= 0)
            throw new RuntimeException("Invalid audio sample rate " + sampleRate + ": " + path);
        if (channels != 1 && channels != 2)
            throw new RuntimeException("Unsupported audio channel count " + channels + ": " + path);
        this.path = path;
        this.samples = samples;
        this.sampleRate = sampleRate;
        this.channels = channels;
    }

    public String getPath() {
        return path;
    }

    public short[] getSamples() {
        return samples;
    }

    public int getSampleRate() {
        return sampleRate;
    }

    public int getChannels() {
        return channels;
    }

    /**
     * 时长（秒）
     */
    public float getDurationSeconds() {
        return samples.length / (float) (channels * sampleRate);
    }
}
