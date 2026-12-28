package com.azathorpe.game.system.audio;

import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * MP3 解码器（基于 JLayer 纯 Java 解码）
 */
final class Mp3Decoder {
    private Mp3Decoder() {
    }

    static AudioClip decode(String path, byte[] data) {
        int sampleRate = -1;
        int channels = -1;
        List<short[]> chunks = new ArrayList<>();
        int totalSamples = 0;

        Bitstream bitstream = new Bitstream(new ByteArrayInputStream(data));
        try {
            Decoder decoder = new Decoder();
            Header header;
            while ((header = bitstream.readFrame()) != null) {
                try {
                    SampleBuffer output = (SampleBuffer) decoder.decodeFrame(header, bitstream);
                    int channelCount = output.getChannelCount();
                    int frequency = output.getSampleFrequency();
                    if (sampleRate < 0) {
                        sampleRate = frequency;
                        channels = channelCount;
                    }
                    int length = output.getBufferLength();
                    if (length > 0) {
                        short[] frame = new short[length];
                        System.arraycopy(output.getBuffer(), 0, frame, 0, length);
                        chunks.add(frame);
                        totalSamples += length;
                    }
                } finally {
                    bitstream.closeFrame();
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to decode MP3: " + path, e);
        } finally {
            try {
                bitstream.close();
            } catch (Exception ignored) {
            }
        }

        if (sampleRate <= 0 || channels <= 0 || totalSamples == 0)
            throw new RuntimeException("MP3 decoded no audio data: " + path);

        short[] samples = new short[totalSamples];
        int offset = 0;
        for (short[] chunk : chunks) {
            System.arraycopy(chunk, 0, samples, offset, chunk.length);
            offset += chunk.length;
        }
        return new AudioClip(path, samples, sampleRate, channels);
    }
}
