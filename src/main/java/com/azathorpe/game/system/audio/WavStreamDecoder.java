package com.azathorpe.game.system.audio;

import com.azathorpe.utils.io.Resources;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * WAV（RIFF PCM）流式解码器
 */
final class WavStreamDecoder implements StreamingAudioDecoder {
    private final String path;
    private final InputStream in;
    private final int channels;
    private final int sampleRate;
    private final int bitsPerSample;
    private final int bytesPerSample;
    private long dataRemaining;
    private boolean closed;

    WavStreamDecoder(String path) {
        this.path = path;
        InputStream stream = null;
        try {
            stream = new BufferedInputStream(Resources.openStream(path));
            byte[] header = readFully(stream, 12);
            if (!"RIFF".equals(ascii(header, 0)) || !"WAVE".equals(ascii(header, 8)))
                throw new RuntimeException("Invalid WAV header: " + path);

            int audioFormat = -1;
            int ch = -1;
            int rate = -1;
            int bits = -1;
            long dataBytes = -1;

            while (true) {
                byte[] chunkHeader = readFullyOrNull(stream, 8);
                if (chunkHeader == null)
                    break;
                String id = ascii(chunkHeader, 0);
                long chunkSize = Integer.toUnsignedLong(littleInt(chunkHeader, 4));

                if ("fmt ".equals(id)) {
                    if (chunkSize < 16 || chunkSize > 65536)
                        throw new RuntimeException("Invalid WAV fmt chunk: " + path);
                    byte[] fmt = readFully(stream, (int) chunkSize);
                    audioFormat = (fmt[0] & 0xFF) | ((fmt[1] & 0xFF) << 8);
                    ch = (fmt[2] & 0xFF) | ((fmt[3] & 0xFF) << 8);
                    rate = littleInt(fmt, 4);
                    bits = (fmt[14] & 0xFF) | ((fmt[15] & 0xFF) << 8);
                    if ((chunkSize & 1) != 0)
                        skipFully(stream, 1);
                } else if ("data".equals(id)) {
                    dataBytes = chunkSize;
                    break;
                } else {
                    skipFully(stream, chunkSize + (chunkSize & 1));
                }
            }

            if (audioFormat != 1)
                throw new RuntimeException("Unsupported WAV encoding " + audioFormat + " (only PCM supported): " + path);
            if (dataBytes <= 0)
                throw new RuntimeException("WAV missing data chunk: " + path);
            if (ch != 1 && ch != 2)
                throw new RuntimeException("Unsupported WAV channel count " + ch + ": " + path);
            if (bits != 8 && bits != 16)
                throw new RuntimeException("Unsupported WAV bit depth " + bits + ": " + path);

            this.in = stream;
            this.channels = ch;
            this.sampleRate = rate;
            this.bitsPerSample = bits;
            this.bytesPerSample = bits / 8;
            this.dataRemaining = dataBytes;
        } catch (IOException e) {
            closeQuietly(stream);
            throw new RuntimeException("Failed to open WAV stream: " + path, e);
        } catch (RuntimeException e) {
            closeQuietly(stream);
            throw e;
        }
    }

    @Override
    public PcmChunk decodeChunk(int maxFrames) {
        if (closed || dataRemaining <= 0)
            return null;

        int frameBytes = channels * bytesPerSample;
        long maxBytes = (long) maxFrames * frameBytes;
        int toRead = (int) Math.min(dataRemaining, maxBytes);
        toRead -= toRead % frameBytes;
        if (toRead <= 0)
            return null;

        byte[] bytes = new byte[toRead];
        int read = 0;
        try {
            while (read < toRead) {
                int n = in.read(bytes, read, toRead - read);
                if (n < 0)
                    break;
                read += n;
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to read WAV stream: " + path, e);
        }
        if (read <= 0)
            return null;

        dataRemaining -= read;
        int samples = read / bytesPerSample;
        short[] out = new short[samples];
        if (bitsPerSample == 16) {
            for (int i = 0; i < samples; i++) {
                int lo = bytes[i * 2] & 0xFF;
                int hi = bytes[i * 2 + 1];
                out[i] = (short) ((hi << 8) | lo);
            }
        } else {
            for (int i = 0; i < samples; i++) {
                int unsigned = bytes[i] & 0xFF;
                out[i] = (short) ((unsigned - 128) << 8);
            }
        }
        return new PcmChunk(out, sampleRate, channels);
    }

    @Override
    public void close() {
        if (closed)
            return;
        closed = true;
        closeQuietly(in);
    }

    private static void closeQuietly(InputStream stream) {
        if (stream == null)
            return;
        try {
            stream.close();
        } catch (IOException ignored) {
        }
    }

    private static byte[] readFullyOrNull(InputStream in, int length) throws IOException {
        byte[] data = new byte[length];
        int offset = 0;
        while (offset < length) {
            int n = in.read(data, offset, length - offset);
            if (n < 0)
                return offset == 0 ? null : new byte[0];
            offset += n;
        }
        return data;
    }

    private static byte[] readFully(InputStream in, int length) throws IOException {
        byte[] data = readFullyOrNull(in, length);
        if (data == null || data.length != length)
            throw new IOException("Unexpected end of WAV stream");
        return data;
    }

    private static void skipFully(InputStream in, long length) throws IOException {
        long remaining = length;
        while (remaining > 0) {
            long skipped = in.skip(remaining);
            if (skipped <= 0) {
                if (in.read() < 0)
                    throw new IOException("Unexpected end of WAV stream");
                skipped = 1;
            }
            remaining -= skipped;
        }
    }

    private static int littleInt(byte[] data, int offset) {
        return (data[offset] & 0xFF)
                | ((data[offset + 1] & 0xFF) << 8)
                | ((data[offset + 2] & 0xFF) << 16)
                | ((data[offset + 3] & 0xFF) << 24);
    }

    private static String ascii(byte[] data, int offset) {
        return new String(data, offset, 4, StandardCharsets.US_ASCII);
    }
}
