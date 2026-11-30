package com.azathorpe.game.opengl;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;

import static org.lwjgl.opengl.GL15C.*;

/**
 * VBO 实例化时 自动创建VBOID
 */
public class VBO {
    private final int id;
    private final int target;

    /**
     * 设置如何读取参数
     */
    List<VertexAttribPointer> vap = new ArrayList<>();

    /**
     * @param target <br>
     *               {@link org.lwjgl.opengl.GL15C#GL_ARRAY_BUFFER}
     *               存放顶点属性数据（位置、颜色、UV 等）。<br>
     *               {@link org.lwjgl.opengl.GL15C#GL_ELEMENT_ARRAY_BUFFER}
     *               存放索引数据（EBO）。<br>
     * @param vertex 数组
     * @param usage  <br>
     *               {@link org.lwjgl.opengl.GL15C#GL_STATIC_DRAW}
     *               静态数据，只上传一次。<br>
     *               {@link org.lwjgl.opengl.GL15C#GL_DYNAMIC_DRAW}
     *               动态数据，需要频繁更新。<br>
     */
    public VBO(int target, float[] vertex, int usage, VertexAttribPointer... vap) {
        id = glGenBuffers();
        this.target = target;
        this.vap = List.of(vap);
        bindVBO();
        glBufferData(target, vertex, usage);
    }

    /**
     * @param target <br>
     *               {@link org.lwjgl.opengl.GL15C#GL_ARRAY_BUFFER}
     *               存放顶点属性数据（位置、颜色、UV 等）。<br>
     *               {@link org.lwjgl.opengl.GL15C#GL_ELEMENT_ARRAY_BUFFER}
     *               存放索引数据（EBO）。<br>
     * @param vertex 数组
     * @param usage  <br>
     *               {@link org.lwjgl.opengl.GL15C#GL_STATIC_DRAW}
     *               静态数据，只上传一次。<br>
     *               {@link org.lwjgl.opengl.GL15C#GL_DYNAMIC_DRAW}
     *               动态数据，需要频繁更新。<br>
     */
    public VBO(int target, FloatBuffer vertex, int usage, VertexAttribPointer... vap) {
        id = glGenBuffers();
        this.target = target;
        this.vap = List.of(vap);
        bindVBO();
        // 在上传数据前绑定VBO
        glBufferData(target, vertex, usage);
        // 之后解绑
        unbindVBO();
    }


    public void setVAP() {
        for(VertexAttribPointer vp : vap)
            vp.set(this);
    }

    /**
     * 绑定 VBO
     */
    public void bindVBO() {
        glBindBuffer(target, id);
    }

    /**
     * 解绑 VBO
     */
    public void unbindVBO() {
        glBindBuffer(target, 0);
    }

    /**
     * 删除VBO
     */
    public void deleteVBO() {
        glDeleteBuffers(id);
    }

    public int getId() {
        return id;
    }

    public List<VertexAttribPointer> getVap() {
        return vap;
    }
}
