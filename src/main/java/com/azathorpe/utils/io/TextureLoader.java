package com.azathorpe.utils.io;

import com.azathorpe.game.opengl.ResourceManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.lwjgl.opengl.GL11C.*;
import static org.lwjgl.opengl.GL12C.GL_CLAMP_TO_EDGE;
import static org.lwjgl.opengl.GL30C.glGenerateMipmap;
import static org.lwjgl.stb.STBImage.*;

/**
 * 纹理加载器
 * 同一路径只加载一次（缓存纹理 ID）
 */
public class TextureLoader {
    private static final Map<String, Integer> textureCache = new HashMap<>();
    private static int defaultTextureId = 0;

    public static synchronized int loadTexture(String path) {
        String key = Resources.normalize(path);
        Integer cached = textureCache.get(key);
        if (cached != null) return cached;

        int tex = loadTextureInternal(path);
        textureCache.put(key, tex);
        String resourceKey = "texture:" + key;
        ResourceManager.register(resourceKey,
                () -> {
                    Integer removed = textureCache.remove(key);
                    if (removed != null)
                        glDeleteTextures(removed);
                },
                () -> reloadTexture(key, path));
        return tex;
    }

    private static int loadTextureInternal(String path) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer w = stack.mallocInt(1), h = stack.mallocInt(1), ch = stack.mallocInt(1);
            stbi_set_flip_vertically_on_load(true);   // 翻转 y，让图片原点在左下

            // 从内存加载，避免依赖本地文件路径（可读取 jar / classpath 资源）
            ByteBuffer raw = Resources.toDirectBuffer(path);
            ByteBuffer data = stbi_load_from_memory(raw, w, h, ch, 4);   // 强制 RGBA
            if (data == null)
                throw new RuntimeException("Failed to load texture: " + path + "\n" + stbi_failure_reason());

            int tex = glGenTextures();
            glBindTexture(GL_TEXTURE_2D, tex);

            // 过滤：放大/缩小
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
            // 包裹：超出 [0,1] 时 clamp（避免边缘采样问题）
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);

            glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, w.get(0), h.get(0), 0,
                    GL_RGBA, GL_UNSIGNED_BYTE, data);
            glGenerateMipmap(GL_TEXTURE_2D);   // 生成 mipmap

            stbi_image_free(data);
            glBindTexture(GL_TEXTURE_2D, 0);
            return tex;
        }
    }

    private static synchronized void reloadTexture(String normalizedKey, String path) {
        Integer old = textureCache.remove(normalizedKey);
        if (old != null)
            glDeleteTextures(old);
        textureCache.put(normalizedKey, loadTextureInternal(path));
    }

    /**
     * 手动重载全部已缓存纹理（热重载）
     */
    public static int reloadAll() {
        return ResourceManager.reload("texture:");
    }

    public static int defaultTexture() {
        if (defaultTextureId != 0) return defaultTextureId;

        int size = 64;
        ByteBuffer data = BufferUtils.createByteBuffer(size * size * 4);
        for (int y = 0; y < size; y++)
            for (int x = 0; x < size; x++) {
                boolean white = ((x / 8) + (y / 8)) % 2 == 0;
                if (white) {
                    data.put((byte) 0).put((byte) 0).put((byte) 0).put((byte) 255);
                } else {
                    data.put((byte) 255).put((byte) 0).put((byte) 255).put((byte) 255);
                }
            }
        data.flip();

        int tex = glGenTextures();
        glBindTexture(GL_TEXTURE_2D, tex);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, size, size, 0, GL_RGBA, GL_UNSIGNED_BYTE, data);

        defaultTextureId = tex;
        return tex;
    }

    /**
     * 释放全部缓存纹理与默认纹理（程序退出时调用）
     */
    public static void disposeAll() {
        Set<Integer> deleted = new HashSet<>();
        for (Integer id : textureCache.values()) {
            if (id != null && deleted.add(id))
                glDeleteTextures(id);
        }
        textureCache.clear();
        ResourceManager.forgetPrefix("texture:");
        if (defaultTextureId != 0) {
            glDeleteTextures(defaultTextureId);
            defaultTextureId = 0;
        }
    }

    /**
     * 获取图片的宽高
     * @param path 图片资源路径
     * @return width : int[0]. height : int[1]
     */
    public static int[] getImageSizeSTB(String path) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer w = stack.mallocInt(1), h = stack.mallocInt(1), ch = stack.mallocInt(1);
            ByteBuffer raw = Resources.toDirectBuffer(path);
            if (!stbi_info_from_memory(raw, w, h, ch))
                throw new RuntimeException("Failed to read image info: " + path + "\n" + stbi_failure_reason());
            return new int[]{w.get(0), h.get(0)};
        }
    }
}
