package com.azathorpe.game.system.audio;

import com.azathorpe.utils.io.Resources;

import java.util.Locale;

/**
 * 音频解码入口：根据扩展名分派 WAV / OGG / MP3 解码器
 */
public final class AudioDecoder {
    private AudioDecoder() {
    }

    /**
     * 读取并解码音频资源
     *
     * @param path 资源路径（相对 classpath 或本地文件）
     */
    public static AudioClip decode(String path) {
        String normalized = Resources.normalize(path);
        byte[] data = Resources.readBytes(path);
        String lower = normalized.toLowerCase(Locale.ROOT);

        if (lower.endsWith(".wav"))
            return WavDecoder.decode(normalized, data);
        if (lower.endsWith(".ogg"))
            return OggDecoder.decode(normalized, data);
        if (lower.endsWith(".mp3"))
            return Mp3Decoder.decode(normalized, data);

        throw new RuntimeException("Unsupported audio format: " + path);
    }
}
