package com.azathorpe.game.system.audio;

import org.lwjgl.BufferUtils;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.stb.STBVorbisInfo;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;

/**
 * OGG Vorbis 解码器（基于 LWJGL STB Vorbis）
 */
final class OggDecoder {
    private OggDecoder() {
    }

    static AudioClip decode(String path, byte[] data) {
        ByteBuffer encoded = BufferUtils.createByteBuffer(data.length);
        encoded.put(data).flip();

        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer error = stack.mallocInt(1);
            long decoder = STBVorbis.stb_vorbis_open_memory(encoded, error, null);
            if (decoder == MemoryUtil.NULL)
                throw new RuntimeException("Failed to open OGG: " + path + " (error=" + error.get(0) + ")");

            try {
                STBVorbisInfo info = STBVorbisInfo.malloc(stack);
                STBVorbis.stb_vorbis_get_info(decoder, info);
                int channels = info.channels();
                int sampleRate = info.sample_rate();
                int totalFrames = STBVorbis.stb_vorbis_stream_length_in_samples(decoder);
                if (totalFrames <= 0)
                    throw new RuntimeException("Invalid OGG stream length: " + path);

                ShortBuffer buffer = BufferUtils.createShortBuffer(totalFrames * channels);
                int frames = STBVorbis.stb_vorbis_get_samples_short_interleaved(decoder, channels, buffer);
                short[] samples = new short[frames * channels];
                buffer.get(0, samples, 0, samples.length);
                return new AudioClip(path, samples, sampleRate, channels);
            } finally {
                STBVorbis.stb_vorbis_close(decoder);
            }
        }
    }
}
