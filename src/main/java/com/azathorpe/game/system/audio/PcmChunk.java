package com.azathorpe.game.system.audio;

/**
 * 流式解码产生的一块交错 16 位 PCM 数据
 */
final class PcmChunk {
    final short[] samples;
    final int sampleRate;
    final int channels;

    PcmChunk(short[] samples, int sampleRate, int channels) {
        this.samples = samples;
        this.sampleRate = sampleRate;
        this.channels = channels;
    }
}
