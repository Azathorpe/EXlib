package com.azathorpe.game.system.audio;

import com.azathorpe.utils.io.Resources;
import org.lwjgl.BufferUtils;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.stb.STBVorbisInfo;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;

/**
 * OGG Vorbis 流式解码器：保留压缩数据，按块解出 PCM
 */
final class OggStreamDecoder implements StreamingAudioDecoder {
    private final String path;
    private final ByteBuffer encoded;
    private final long decoder;
    private final int channels;
    private final int sampleRate;
    private ShortBuffer decodeBuffer;
    private boolean closed;

    OggStreamDecoder(String path) {
        this.path = path;
        byte[] data = Resources.readBytes(path);
        this.encoded = BufferUtils.createByteBuffer(data.length);
        this.encoded.put(data).flip();

        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer error = stack.mallocInt(1);
            long handle = STBVorbis.stb_vorbis_open_memory(encoded, error, null);
            if (handle == MemoryUtil.NULL) {
                MemoryUtil.memFree(encoded);
                throw new RuntimeException("Failed to open OGG stream: " + path + " (error=" + error.get(0) + ")");
            }
            this.decoder = handle;
            STBVorbisInfo info = STBVorbisInfo.malloc(stack);
            STBVorbis.stb_vorbis_get_info(decoder, info);
            this.channels = info.channels();
            this.sampleRate = info.sample_rate();
        }
    }

    @Override
    public PcmChunk decodeChunk(int maxFrames) {
        if (closed)
            return null;
        int neededShorts = maxFrames * channels;
        if (decodeBuffer == null || decodeBuffer.capacity() < neededShorts)
            decodeBuffer = BufferUtils.createShortBuffer(neededShorts);
        decodeBuffer.clear();
        decodeBuffer.limit(neededShorts);

        int frames = STBVorbis.stb_vorbis_get_samples_short_interleaved(decoder, channels, decodeBuffer);
        if (frames <= 0)
            return null;

        short[] samples = new short[frames * channels];
        decodeBuffer.get(0, samples, 0, samples.length);
        return new PcmChunk(samples, sampleRate, channels);
    }

    @Override
    public void close() {
        if (closed)
            return;
        closed = true;
        STBVorbis.stb_vorbis_close(decoder);
        MemoryUtil.memFree(encoded);
    }
}
