package com.azathorpe.game.opengl;

import org.lwjgl.BufferUtils;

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
    private final int usage;
    // 构造时保留的 CPU 端顶点数据（用于动态合批）；动态缓冲或 FloatBuffer 构造时为 null
    private final float[] cpuData;
    // 动态上传时复用的直接缓冲，避免重复分配
    private FloatBuffer stagingBuffer;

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
        this.usage = usage;
        this.cpuData = vertex;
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
        this.usage = usage;
        this.cpuData = null;
        this.vap = List.of(vap);
        bindVBO();
        // 在上传数据前绑定VBO
        glBufferData(target, vertex, usage);
        // 之后解绑
        unbindVBO();
    }

    /**
     * 创建尚未分配存储的动态缓冲，用于后续通过 {@link #updateData(float[], int)} 上传数据
     *
     * @param target 缓冲目标，例如 {@link GL15C#GL_ARRAY_BUFFER}
     * @param usage  使用模式，例如 {@link GL15C#GL_DYNAMIC_DRAW}
     */
    public VBO(int target, int usage) {
        this.id = glGenBuffers();
        this.target = target;
        this.usage = usage;
        this.cpuData = null;
    }

    /**
     * 用新数据覆盖整个缓冲内容（沿用创建时的 usage）
     *
     * @param data       数据数组
     * @param floatCount 需要上传的 float 数量（可小于数组长度）
     */
    public void updateData(float[] data, int floatCount) {
        if (stagingBuffer == null || stagingBuffer.capacity() < floatCount)
            stagingBuffer = BufferUtils.createFloatBuffer(floatCount);
        stagingBuffer.clear();
        stagingBuffer.put(data, 0, floatCount);
        stagingBuffer.flip();

        bindVBO();
        glBufferData(target, stagingBuffer, usage);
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

    /**
     * 构造时传入的 CPU 端顶点数据；动态缓冲或 FloatBuffer 构造时为 null
     */
    public float[] getCpuData() {
        return cpuData;
    }
}
