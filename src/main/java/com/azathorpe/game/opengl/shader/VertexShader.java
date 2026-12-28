package com.azathorpe.game.opengl.shader;

import java.nio.file.Path;

import static org.lwjgl.opengl.GL20C.GL_VERTEX_SHADER;

/**
 * 顶点着色器
 */
public class VertexShader extends Shader {

    /**
     * @param resourcePath 着色器资源路径（classpath 相对路径，如 "shaders/vertex.GLSL"）
     */
    public VertexShader(String resourcePath) {
        super(GL_VERTEX_SHADER, resourcePath);
    }

    public VertexShader(Path resourcePath) {
        super(GL_VERTEX_SHADER, resourcePath);
    }
}
