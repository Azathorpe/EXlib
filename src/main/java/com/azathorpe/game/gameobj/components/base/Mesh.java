package com.azathorpe.game.gameobj.components.base;

import com.azathorpe.game.gameobj.Component;
import com.azathorpe.game.opengl.Geometry;
import com.azathorpe.game.opengl.VAO;
import com.azathorpe.game.opengl.VBO;
import com.azathorpe.game.opengl.VertexAttribPointer;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * 定义物体的实体
 * <p>
 * 底层持有共享的 {@link Geometry}；通过 {@link #Mesh(Geometry)} 包装的几何体默认不归本组件所有，
 * 避免多个物体共享时重复释放 GPU 资源。
 */
public class Mesh extends Component {
    private final Geometry geometry;
    private final boolean ownsGeometry;
    private boolean disposed = false;

    /**
     * look at:
     * {@link VBO#VBO}
     */
    public Mesh(int target, float[] vertex, int usage, VertexAttribPointer vap, int vertexCount) {
        this(new Geometry(new VAO(), vertexCount,
                new VBO(target, vertex, usage, vap)), true);
    }

    /**
     * look at:
     * {@link VBO#VBO}
     */
    public Mesh(int target, FloatBuffer vertex, int usage, VertexAttribPointer vap, int vertexCount) {
        this(new Geometry(new VAO(), vertexCount,
                new VBO(target, vertex, usage, vap)), true);
    }

    public Mesh(int vertexCount, VBO... vbos) {
        this(new Geometry(new VAO(), vertexCount, vbos), true);
    }

    public Mesh(VAO vao, int vertexCount, VBO... vbos) {
        this(new Geometry(vao, vertexCount, vbos), true);
    }

    /**
     * 使用共享几何体（不拥有所有权，dispose 不会销毁几何体）
     */
    public Mesh(Geometry geometry) {
        this(geometry, false);
    }

    /**
     * @param geometry      几何体
     * @param ownsGeometry  是否由本组件负责销毁几何体
     */
    public Mesh(Geometry geometry, boolean ownsGeometry) {
        this.geometry = geometry;
        this.ownsGeometry = ownsGeometry;
    }

    /**
     * 释放本组件拥有的 GPU 资源；共享几何体不会在这里被释放
     */
    public void dispose() {
        if (disposed)
            return;
        if (ownsGeometry)
            geometry.dispose();
        disposed = true;
    }

    public Geometry getGeometry() {
        return geometry;
    }

    public boolean isOwnsGeometry() {
        return ownsGeometry;
    }

    public int getVaoId() {
        return geometry.getVaoId();
    }

    public List<Integer> getVboIds() {
        List<Integer> ids = new ArrayList<>();
        for (VBO vbo : geometry.getVbos())
            ids.add(vbo.getId());
        return ids;
    }

    public VAO getVao() {
        return geometry.getVao();
    }

    public List<VBO> getVbos() {
        return geometry.getVbos();
    }

    public int getVertexCount() {
        return geometry.getVertexCount();
    }
}
