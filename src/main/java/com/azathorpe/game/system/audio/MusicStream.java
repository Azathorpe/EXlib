package com.azathorpe.game.system.audio;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * 背景音乐流：后台线程逐块解码，主线程在 update() 中消费 PCM 块并提交给 OpenAL
 */
final class MusicStream {
    static final int CHUNK_FRAMES = 4096;
    private static final int QUEUE_CAPACITY = 6;

    private final String path;
    private final boolean loop;
    private final BlockingQueue<PcmChunk> queue = new ArrayBlockingQueue<>(QUEUE_CAPACITY);
    private final Thread thread;

    private StreamingAudioDecoder initialDecoder;
    private volatile boolean closed;
    private volatile boolean decoderFinished;
    private volatile Throwable error;

    MusicStream(String path, boolean loop) {
        this.path = path;
        this.loop = loop;
        // 同步打开资源，缺失文件/不支持的格式会直接在 playMusic 暴露
        this.initialDecoder = AudioDecoder.openStream(path);
        this.thread = new Thread(this::decodeLoop, "AudioMusicStream");
        this.thread.setDaemon(true);
        this.thread.start();
    }

    private void decodeLoop() {
        StreamingAudioDecoder decoder = initialDecoder;
        initialDecoder = null;
        try {
            while (!closed) {
                PcmChunk chunk = decoder.decodeChunk(CHUNK_FRAMES);
                if (chunk == null) {
                    if (!loop) {
                        decoderFinished = true;
                        break;
                    }
                    decoder.close();
                    if (closed)
                        break;
                    decoder = AudioDecoder.openStream(path);
                    continue;
                }
                while (!closed) {
                    if (queue.offer(chunk, 50, TimeUnit.MILLISECONDS))
                        break;
                }
            }
        } catch (InterruptedException ignored) {
        } catch (Throwable t) {
            if (!closed) {
                error = t;
                System.err.println("[AudioSystem] Music stream failed: " + path + ": " + t.getMessage());
            }
        } finally {
            if (decoder != null) {
                try {
                    decoder.close();
                } catch (Exception ignored) {
                }
            }
            decoderFinished = true;
        }
    }

    PcmChunk poll() {
        return queue.poll();
    }

    boolean isDecoderFinished() {
        return decoderFinished;
    }

    Throwable takeError() {
        Throwable e = error;
        error = null;
        return e;
    }

    void close() {
        if (closed)
            return;
        closed = true;
        thread.interrupt();
        queue.clear();
        try {
            thread.join(100);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }
}
