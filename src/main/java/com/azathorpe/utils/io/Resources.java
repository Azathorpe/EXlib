package com.azathorpe.utils.io;

import org.lwjgl.BufferUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

/**
 * 统一资源入口
 * <p>
 * 约定：资源放在 src/main/resources 下，代码里使用相对 classpath 根的路径（如 "img/brick.png"）。
 * 加载顺序：先按本地文件路径（绝对/相对路径）读取，找不到再从 classpath 读取。
 */
public final class Resources {
    private Resources() {
    }

    /**
     * 归一化为 classpath 相对路径：
     * 去掉开头的 "/"，并兼容旧写法 ".../src/main/resources/xxx" 或 "resources/xxx"
     */
    public static String normalize(String path) {
        String p = path.replace('\\', '/');
        if (p.startsWith("/")) p = p.substring(1);

        int idx = p.indexOf("src/main/resources/");
        if (idx >= 0) {
            p = p.substring(idx + "src/main/resources/".length());
        } else if (p.startsWith("resources/")) {
            p = p.substring("resources/".length());
        }
        return p;
    }

    /**
     * 打开资源流
     */
    public static InputStream openStream(String path) {
        // 1. 本地文件（兼容开发期直接传文件路径）
        try {
            Path file = Path.of(path);
            if (Files.isRegularFile(file)) return Files.newInputStream(file);
        } catch (InvalidPathException | IOException ignored) {
        }

        // 2. classpath
        String normalized = normalize(path);
        InputStream in = Resources.class.getClassLoader().getResourceAsStream(normalized);
        if (in != null) return in;

        throw new RuntimeException("Resource not found: " + path);
    }

    /**
     * 读取资源全部字节
     */
    public static byte[] readBytes(String path) {
        try (InputStream in = openStream(path)) {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new RuntimeException("Failed to read resource: " + path, e);
        }
    }

    /**
     * 读取文本资源（UTF-8），用于着色器等
     */
    public static String readText(String path) {
        return new String(readBytes(path), StandardCharsets.UTF_8);
    }

    /**
     * 读取为直接 ByteBuffer，供 STB / FreeType 等本地库内存加载使用
     */
    public static ByteBuffer toDirectBuffer(String path) {
        byte[] bytes = readBytes(path);
        ByteBuffer buffer = BufferUtils.createByteBuffer(bytes.length);
        buffer.put(bytes).flip();
        return buffer;
    }
}
