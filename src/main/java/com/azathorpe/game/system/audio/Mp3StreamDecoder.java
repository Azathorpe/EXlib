package com.azathorpe.game.system.audio;

import com.azathorpe.utils.io.Resources;
import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;

import java.io.BufferedInputStream;
import java.io.InputStream;

/**
 * MP3 流式解码器（基于 JLayer 逐帧解码）
 */
final class Mp3StreamDecoder implements StreamingAudioDecoder {
    private final String path;
    private final Bitstream bitstream;
    private final Decoder decoder = new Decoder();

    private int sampleRate = -1;
    private int channels = -1;
    private short[] leftover = new short[0];
    private int leftoverOffset = 0;
    private int leftoverLength = 0;

    Mp3StreamDecoder(String path) {
        this.path = path;
        try {
            InputStream in = new BufferedInputStream(Resources.openStream(path));
            this.bitstream = new Bitstream(in);
        } catch (Exception e) {
            throw new RuntimeException("Failed to open MP3 stream: " + path, e);
        }
    }

    @Override
    public PcmChunk decodeChunk(int maxFrames) {
        ShortAccumulator acc = new ShortAccumulator();

        if (leftoverLength > leftoverOffset) {
            int count = leftoverLength - leftoverOffset;
            acc.append(leftover, leftoverOffset, count);
            leftoverOffset = leftoverLength = 0;
        }

        int targetSamples = channels > 0 ? maxFrames * channels : -1;
        if (channels > 0) {
            // 先继续读取直到补齐目标长度或流结束
            readUntil(acc, targetSamples);
        } else {
            // 第一帧用于确定声道数/采样率
            readOneFrame(acc);
            if (acc.size > 0) {
                targetSamples = maxFrames * channels;
                readUntil(acc, targetSamples);
            }
        }

        if (acc.size == 0)
            return null;

        int take = targetSamples > 0 ? Math.min(acc.size, targetSamples) : acc.size;
        short[] out = acc.copyPrefix(take);
        if (take < acc.size) {
            leftover = acc.copyRange(take, acc.size);
            leftoverOffset = 0;
            leftoverLength = leftover.length;
        } else {
            leftover = new short[0];
            leftoverOffset = leftoverLength = 0;
        }
        return new PcmChunk(out, sampleRate, channels);
    }

    private void readUntil(ShortAccumulator acc, int targetSamples) {
        while (acc.size < targetSamples) {
            if (!readOneFrame(acc))
                return;
        }
    }

    private boolean readOneFrame(ShortAccumulator acc) {
        Header header;
        try {
            header = bitstream.readFrame();
        } catch (Exception e) {
            throw new RuntimeException("Failed to read MP3 stream: " + path, e);
        }
        if (header == null)
            return false;

        try {
            SampleBuffer output = (SampleBuffer) decoder.decodeFrame(header, bitstream);
            int channelCount = output.getChannelCount();
            int frequency = output.getSampleFrequency();
            if (sampleRate < 0) {
                sampleRate = frequency;
                channels = channelCount;
            }
            int length = output.getBufferLength();
            if (length > 0)
                acc.append(output.getBuffer(), 0, length);
            return true;
        } catch (Exception e) {
            throw new RuntimeException("Failed to decode MP3 stream: " + path, e);
        } finally {
            try {
                bitstream.closeFrame();
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    public void close() {
        try {
            bitstream.close();
        } catch (Exception ignored) {
        }
    }

    private static final class ShortAccumulator {
        short[] data = new short[8192];
        int size = 0;

        void append(short[] src, int offset, int length) {
            ensureCapacity(size + length);
            System.arraycopy(src, offset, data, size, length);
            size += length;
        }

        short[] copyPrefix(int length) {
            short[] out = new short[length];
            System.arraycopy(data, 0, out, 0, length);
            return out;
        }

        short[] copyRange(int from, int to) {
            short[] out = new short[to - from];
            System.arraycopy(data, from, out, 0, out.length);
            return out;
        }

        private void ensureCapacity(int capacity) {
            if (capacity <= data.length)
                return;
            int newLength = data.length;
            while (newLength < capacity)
                newLength <<= 1;
            short[] next = new short[newLength];
            System.arraycopy(data, 0, next, 0, size);
            data = next;
        }
    }
}
