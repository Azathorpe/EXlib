package com.azathorpe.game.opengl.shader;

import java.nio.file.Path;

import static org.lwjgl.opengl.GL20C.*;

/**
 * 片段着色器
 */
public class FragmentShader extends Shader {
    /**
     * @param resourcePath 着色器资源路径（classpath 相对路径，如 "shaders/frag.GLSL"）
     */
    public FragmentShader(String resourcePath) {
        super(GL_FRAGMENT_SHADER, resourcePath);
    }

    public FragmentShader(Path resourcePath) {
        super(GL_FRAGMENT_SHADER, resourcePath);
    }
}
