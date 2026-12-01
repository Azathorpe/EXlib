package com.azathorpe.utils.io;

import com.azathorpe.utils.struct.color.Pal;
import org.lwjgl.BufferUtils;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.file.Path;

import static org.lwjgl.opengl.GL11C.*;
import static org.lwjgl.opengl.GL12C.GL_CLAMP_TO_EDGE;
import static org.lwjgl.opengl.GL30C.glGenerateMipmap;
import static org.lwjgl.stb.STBImage.*;

/**
 * 纹理加载器
 */
public class TextureLoader {
    public static int loadTexture(String path) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer w = stack.mallocInt(1), h = stack.mallocInt(1), ch = stack.mallocInt(1);
            stbi_set_flip_vertically_on_load(true);   // 翻转 y，让图片原点在左下
            ByteBuffer data = stbi_load(path, w, h, ch, 4);   // 强制 RGBA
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

    public static int defaultTexture() {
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

        return tex;
    }

    /**
     * 获取图片的宽高
     * @param path 图片路径
     * @return width : int[0]. height : int[1]
     */
    public static int[] getImageSizeSTB(String path) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer w = stack.mallocInt(1), h = stack.mallocInt(1), ch = stack.mallocInt(1);
            if (!stbi_info(path, w, h, ch))
                throw new RuntimeException("Failed to read image info: " + path + "\n" + stbi_failure_reason());
            return new int[]{w.get(0), h.get(0)};
        }
    }
}
