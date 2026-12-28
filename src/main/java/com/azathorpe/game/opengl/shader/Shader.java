package com.azathorpe.game.opengl.shader;

import com.azathorpe.utils.io.Resources;

import java.nio.file.Path;

import static org.lwjgl.opengl.GL20C.*;

/**
 * 着色器
 */
public abstract class Shader {
    private final int shaderId;
    private String shaderSource;
    private final int shaderType;
    private final String resourcePath;

    /**
     * @param resourcePath 着色器资源路径（classpath 相对路径，如 "shaders/vertex.GLSL"）
     */
    protected Shader(int shaderType, String resourcePath) {
        this.shaderType = shaderType;
        this.resourcePath = resourcePath;
        shaderId = glCreateShader(this.shaderType);
        loadShaderFromResource(resourcePath);
    }

    public String getResourcePath() {
        return resourcePath;
    }

    protected Shader(int shaderType, Path resourcePath) {
        this(shaderType, resourcePath.toString());
    }

    /**
     * 从资源加载着色器代码
     *
     * @param resourcePath 资源路径
     */
    protected void loadShaderFromResource(String resourcePath) {
        shaderSource = Resources.readText(resourcePath);
    }

    /**
     * 编译着色器
     * (如果出错了 可以检查一下是不是把路径当着色器传了)
     */
    protected void compileShader() {
        glShaderSource(shaderId, shaderSource);
        glCompileShader(shaderId);

        checkShader();
    }

    /**
     * 检查着色器是否有编译异常
     */
    private void checkShader() {
        if (glGetShaderi(shaderId, GL_COMPILE_STATUS) == GL_FALSE) {
            String log = glGetShaderInfoLog(shaderId);
            glDeleteShader(shaderId);   // 清理失败对象
            throw new RuntimeException("Shader compile failed:\n" + log);
        }
        // 成功时如有警告，可选打印
        String log = glGetShaderInfoLog(shaderId);
        if (!log.isEmpty()) {
            System.out.println("Shader compile log:\n" + log);
        }
    }

    /**
     * 移除着色器
     */
    protected void deleteShader() {
        glDeleteShader(shaderId);
    }

    public int getShaderType() {
        return shaderType;
    }

    public int getShaderId() {
        return shaderId;
    }

    public String getShaderSource() {
        return shaderSource;
    }
}
