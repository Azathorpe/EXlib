package com.azathorpe.game.opengl;

import static org.lwjgl.opengl.GL11C.GL_FLOAT;

/**
 * 统一顶点格式约定
 * <p>
 * 普通顶点属性：location 0 为位置 vec3，location 1 为 UV vec2（或旧着色器的顶点色 vec3），
 * location 2 为法线 vec3。<br>
 * 实例化属性：location 2-5 为模型矩阵的 4 个列向量，location 6 为实例颜色 vec3。
 */
public final class VertexFormat {
    public static final int POSITION = 0;
    public static final int TEXCOORD = 1;
    public static final int NORMAL = 2;
    public static final int TANGENT = 3;

    public static final int INSTANCE_MODEL = 2;
    public static final int INSTANCE_COLOR = 6;
    public static final int INSTANCE_FLOATS = 19;   // mat4 + vec3
    public static final int INSTANCE_STRIDE = INSTANCE_FLOATS * Float.BYTES;

    private VertexFormat() {
    }

    public static VertexAttribPointer position3() {
        return new VertexAttribPointer(POSITION, 3, GL_FLOAT, false, 0, 0);
    }

    public static VertexAttribPointer texCoord2() {
        return new VertexAttribPointer(TEXCOORD, 2, GL_FLOAT, false, 0, 0);
    }

    public static VertexAttribPointer normal3() {
        return new VertexAttribPointer(NORMAL, 3, GL_FLOAT, false, 0, 0);
    }

    public static VertexAttribPointer tangent3() {
        return new VertexAttribPointer(TANGENT, 3, GL_FLOAT, false, 0, 0);
    }

    /**
     * 旧无纹理着色器约定：location 1 为顶点色 vec3
     */
    public static VertexAttribPointer color3() {
        return new VertexAttribPointer(TEXCOORD, 3, GL_FLOAT, false, 0, 0);
    }

    /**
     * 实例化绘制的实例属性描述（模型矩阵 4 列 + 颜色）
     */
    public static VertexAttribPointer[] instanceModelColorAttribs() {
        return new VertexAttribPointer[]{
                new VertexAttribPointer(INSTANCE_MODEL, 4, GL_FLOAT, false, INSTANCE_STRIDE, 0, 1),
                new VertexAttribPointer(INSTANCE_MODEL + 1, 4, GL_FLOAT, false, INSTANCE_STRIDE, 16, 1),
                new VertexAttribPointer(INSTANCE_MODEL + 2, 4, GL_FLOAT, false, INSTANCE_STRIDE, 32, 1),
                new VertexAttribPointer(INSTANCE_MODEL + 3, 4, GL_FLOAT, false, INSTANCE_STRIDE, 48, 1),
                new VertexAttribPointer(INSTANCE_COLOR, 3, GL_FLOAT, false, INSTANCE_STRIDE, 64, 1)
        };
    }
}
