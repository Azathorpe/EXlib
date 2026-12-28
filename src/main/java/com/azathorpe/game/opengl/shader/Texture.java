package com.azathorpe.game.opengl.shader;

import com.azathorpe.utils.io.Resources;
import com.azathorpe.utils.io.TextureLoader;

import java.nio.file.Path;

/**
 * 纹理引用。带路径的纹理会随 TextureLoader 缓存/热重载动态获取纹理 ID。
 */
public class Texture {
    private final int textureId;
    private final String resourcePath;
    private final String resourceKey;

    public Texture(String path) {
        this.resourcePath = path;
        this.resourceKey = "texture:" + Resources.normalize(path);
        this.textureId = TextureLoader.loadTexture(path);
    }

    public Texture(Path path) {
        this(path.toString());
    }

    public Texture() {
        this.resourcePath = null;
        this.resourceKey = null;
        this.textureId = TextureLoader.defaultTexture();
    }

    public int getTextureId() {
        if (resourcePath != null)
            return TextureLoader.loadTexture(resourcePath);
        return textureId;
    }

    public String getResourceKey() {
        return resourceKey;
    }

    public String getResourcePath() {
        return resourcePath;
    }
}
