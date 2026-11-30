package com.azathorpe.game.opengl.shader;

import com.azathorpe.utils.io.TextureLoader;

import java.nio.file.Path;

import static org.lwjgl.opengl.GL11C.*;

public class Texture {
    private final int textureId;

    public Texture(String path) {
        textureId = TextureLoader.loadTexture(path);
    }

    public Texture(Path path) {
        this(path.toString());
    }

    public Texture() {
        textureId = TextureLoader.defaultTexture();
    }

    public int getTextureId() {
        return textureId;
    }
}
