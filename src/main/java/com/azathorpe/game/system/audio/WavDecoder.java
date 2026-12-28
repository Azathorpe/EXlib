package com.azathorpe.game.system.audio;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * WAV（RIFF PCM）解码器
 * <p>
 * 支持 8-bit / 16-bit PCM，单声道或立体声。
 */
final class WavDecoder {
    private WavDecoder() {
    }

    static AudioClip decode(String path, byte[] data) {
        if (data.length < 12)
            throw new RuntimeException("Invalid WAV file (too short): " + path);

        ByteBuffer buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        if (!matches(buf, 0, "RIFF") || !matches(buf, 8, "WAVE"))
            throw new RuntimeException("Invalid WAV header: " + path);

        int audioFormat = -1;
        int channels = -1;
        int sampleRate = -1;
        int bitsPerSample = -1;
        int dataOffset = -1;
        int dataLength = -1;

        int offset = 12;
        while (offset + 8 <= data.length) {
            String chunkId = new String(data, offset, 4, java.nio.charset.StandardCharsets.US_ASCII);
            int chunkSize = buf.getInt(offset + 4);
            int chunkData = offset + 8;
            if (chunkSize < 0 || chunkData + chunkSize > data.length) {
                // 有些文件的 data chunk 长度可能不精确，截到文件末尾
                if ("data".equals(chunkId)) {
                    chunkSize = data.length - chunkData;
                } else {
                    break;
                }
            }

            if ("fmt ".equals(chunkId)) {
                if (chunkSize < 16)
                    throw new RuntimeException("Invalid WAV fmt chunk: " + path);
                audioFormat = buf.getShort(chunkData) & 0xFFFF;
                channels = buf.getShort(chunkData + 2) & 0xFFFF;
                sampleRate = buf.getInt(chunkData + 4);
                bitsPerSample = buf.getShort(chunkData + 14) & 0xFFFF;
            } else if ("data".equals(chunkId)) {
                dataOffset = chunkData;
                dataLength = chunkSize;
            }

            // chunk 按偶数字节对齐
            offset = chunkData + chunkSize + (chunkSize & 1);
        }

        if (audioFormat != 1)
            throw new RuntimeException("Unsupported WAV encoding " + audioFormat + " (only PCM supported): " + path);
        if (dataOffset < 0 || dataLength <= 0)
            throw new RuntimeException("WAV missing data chunk: " + path);
        if (bitsPerSample != 8 && bitsPerSample != 16)
            throw new RuntimeException("Unsupported WAV bit depth " + bitsPerSample + ": " + path);

        int bytesPerSample = bitsPerSample / 8;
        int sampleCount = dataLength / bytesPerSample;
        short[] samples = new short[sampleCount];

        if (bitsPerSample == 16) {
            for (int i = 0; i < sampleCount; i++)
                samples[i] = buf.getShort(dataOffset + i * 2);
        } else {
            for (int i = 0; i < sampleCount; i++) {
                int unsigned = data[dataOffset + i] & 0xFF;
                samples[i] = (short) ((unsigned - 128) << 8);
            }
        }

        return new AudioClip(path, samples, sampleRate, channels);
    }

    private static boolean matches(ByteBuffer buf, int offset, String tag) {
        for (int i = 0; i < 4; i++) {
            if (buf.get(offset + i) != (byte) tag.charAt(i))
                return false;
        }
        return true;
    }
}
