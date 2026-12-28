package com.azathorpe.game.opengl;

import static org.lwjgl.opengl.GL11C.GL_FLOAT;
import static org.lwjgl.opengl.GL15C.GL_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15C.GL_STATIC_DRAW;

/**
 * 常用共享几何体工厂
 * <p>
 * 工厂返回的 {@link Geometry} 由引擎缓存并复用，调用方不要释放。
 */
public final class MeshFactory {
    private static Geometry quad;

    private MeshFactory() {
    }

    /**
     * 单位四边形：以原点为中心，范围 [-0.5, 0.5]，带 UV，4 顶点 + 6 索引
     * <p>
     * 顶点属性：location 0 为 vec3 位置，location 1 为 vec2 UV。
     */
    public static synchronized Geometry quad() {
        if (quad == null) {
            float[] positions = {
                    -0.5f, -0.5f, 0f,
                    0.5f, -0.5f, 0f,
                    0.5f, 0.5f, 0f,
                    -0.5f, 0.5f, 0f
            };
            float[] uvs = {
                    0f, 0f,
                    1f, 0f,
                    1f, 1f,
                    0f, 1f
            };
            int[] indices = {
                    0, 1, 2,
                    0, 2, 3
            };

            quad = new Geometry(4,
                    new EBO(indices),
                    new VBO(GL_ARRAY_BUFFER, positions, GL_STATIC_DRAW,
                            new VertexAttribPointer(0, 3, GL_FLOAT, false, 0, 0)),
                    new VBO(GL_ARRAY_BUFFER, uvs, GL_STATIC_DRAW,
                            new VertexAttribPointer(1, 2, GL_FLOAT, false, 0, 0)));
            quad.setBounds2D(-0.5f, -0.5f, 0.5f, 0.5f);
        }
        return quad;
    }

    /**
     * 释放共享几何体（通常在程序退出时调用）
     */
    public static synchronized void disposeShared() {
        if (quad != null) {
            quad.dispose();
            quad = null;
        }
    }
}
