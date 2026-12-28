package com.azathorpe.game.opengl.shader;

import com.azathorpe.game.opengl.ResourceManager;

import java.util.HashMap;
import java.util.Map;

/**
 * Program 缓存：相同顶点/片段着色器路径只编译链接一次
 */
public final class ProgramCache {
    private static final Map<String, Program> CACHE = new HashMap<>();

    private ProgramCache() {
    }

    /**
     * 获取或创建共享 Program
     *
     * @param vertexShaderPath   顶点着色器资源路径
     * @param fragmentShaderPath 片段着色器资源路径
     * @return 缓存的 Program 实例
     */
    public static synchronized Program getOrCreate(String vertexShaderPath, String fragmentShaderPath) {
        String key = vertexShaderPath + "|" + fragmentShaderPath;
        String resourceKey = "program:" + key;
        Program program = CACHE.computeIfAbsent(key, k -> {
            Program p = new Program(
                    new VertexShader(vertexShaderPath),
                    new FragmentShader(fragmentShaderPath));
            p.setResourceKey(resourceKey);
            return p;
        });
        ResourceManager.register(resourceKey,
                () -> {
                    Program removed = CACHE.remove(key);
                    if (removed != null)
                        removed.deleteProgram();
                },
                () -> {
                    Program cached = CACHE.get(key);
                    if (cached != null)
                        cached.reload();
                });
        return program;
    }

    /**
     * 手动重载全部已缓存着色器（热重载）
     */
    public static int reloadAll() {
        return ResourceManager.reload("program:");
    }

    /**
     * 为指定着色器组合注册实例化变体
     * <p>
     * 实例化变体需使用与主着色器相同的顶点属性布局（location 0 位置、location 1 UV），
     * 并额外声明实例属性（location 2-5 模型矩阵列向量、location 6 颜色）。
     *
     * @param vertexShaderPath          主顶点着色器路径
     * @param fragmentShaderPath        主片段着色器路径
     * @param instancedVertexShaderPath 实例化顶点着色器路径
     * @param instancedFragmentShaderPath 实例化片段着色器路径
     */
    public static synchronized void registerInstancedVariant(String vertexShaderPath, String fragmentShaderPath,
                                                             String instancedVertexShaderPath,
                                                             String instancedFragmentShaderPath) {
        Program base = getOrCreate(vertexShaderPath, fragmentShaderPath);
        if (base.getInstancedVariant() == null)
            base.setInstancedVariant(getOrCreate(instancedVertexShaderPath, instancedFragmentShaderPath));
    }

    /**
     * 释放全部缓存的 Program（通常在程序退出时调用）
     */
    public static synchronized void clear() {
        for (Program program : CACHE.values())
            program.deleteProgram();
        CACHE.clear();
        ResourceManager.forgetPrefix("program:");
    }
}
