package com.azathorpe.game.manage.game;

import com.azathorpe.game.opengl.Geometry;
import com.azathorpe.game.opengl.shader.Program;
import com.azathorpe.game.opengl.shader.Texture;
import com.azathorpe.utils.struct.color.Farbe;
import org.joml.Matrix4f;

/**
 * 单个待渲染物体的快照，可复用（由 {@link RenderQueue} 池化）
 */
class RenderItem {
    final Matrix4f model = new Matrix4f();
    final Matrix4f mvp = new Matrix4f();

    Geometry geometry;
    Program program;
    Texture texture;
    Farbe color;
    boolean transparent;
    float opacity = 1f;
    // 透明物体按与摄像机距离平方从远到近排序
    float depthSquared;

    // 动态合批相关（每帧排序前计算）
    boolean batchable;
    String layoutKey;
    String batchKey;
}
