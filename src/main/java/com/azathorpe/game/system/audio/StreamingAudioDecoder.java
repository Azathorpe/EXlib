package com.azathorpe.game.system.audio;

/**
 * 流式音频解码器：按块产出 PCM，避免一次性把整首音乐解码到内存
 */
interface StreamingAudioDecoder extends AutoCloseable {
    /**
     * 解码最多 maxFrames 帧（每帧包含 channels 个采样）
     *
     * @return PCM 块；流结束时返回 null
     */
    PcmChunk decodeChunk(int maxFrames);

    @Override
    void close();
}
