package com.azathorpe.game.system.audio;

import org.junit.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import static org.junit.Assert.*;

/**
 * 音频解码器正式测试
 */
public class AudioDecoderTest {
    private static byte[] createWav(short[] pcm, int sampleRate, int channels) {
        int bits = 16;
        int dataSize = pcm.length * 2;
        ByteBuffer buffer = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN);
        buffer.put("RIFF".getBytes());
        buffer.putInt(36 + dataSize);
        buffer.put("WAVE".getBytes());
        buffer.put("fmt ".getBytes());
        buffer.putInt(16);
        buffer.putShort((short) 1);   // PCM
        buffer.putShort((short) channels);
        buffer.putInt(sampleRate);
        buffer.putInt(sampleRate * channels * bits / 8);
        buffer.putShort((short) (channels * bits / 8));
        buffer.putShort((short) bits);
        buffer.put("data".getBytes());
        buffer.putInt(dataSize);
        for (short sample : pcm)
            buffer.putShort(sample);
        return buffer.array();
    }

    @Test
    public void wavDecoderParsesPcmHeaderAndSamples() {
        short[] pcm = {0, 1000, -1000, 32767};
        byte[] data = createWav(pcm, 8000, 1);
        AudioClip clip = WavDecoder.decode("synthetic.wav", data);

        assertEquals("synthetic.wav", clip.getPath());
        assertEquals(8000, clip.getSampleRate());
        assertEquals(1, clip.getChannels());
        assertEquals(pcm.length, clip.getSamples().length);
        assertArrayEquals(pcm, clip.getSamples());
        assertEquals(pcm.length / 8000f, clip.getDurationSeconds(), 1e-6f);
    }

    @Test
    public void wavDecoderRejectsInvalidHeader() {
        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> WavDecoder.decode("bad.wav", new byte[]{1, 2, 3}));
        assertNotNull(ex.getMessage());
    }

    @Test
    public void mp3ResourceDecodesThroughDispatcher() {
        AudioClip clip = AudioDecoder.decode("sounds/huh.mp3");
        assertNotNull(clip);
        assertTrue(clip.getSampleRate() > 0);
        assertTrue(clip.getChannels() == 1 || clip.getChannels() == 2);
        assertTrue(clip.getSamples().length > 0);
        assertTrue(clip.getDurationSeconds() > 0f);
    }
}
