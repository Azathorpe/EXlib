package com.azathorpe.game.opengl;

import static org.lwjgl.opengl.GL11C.GL_UNSIGNED_INT;
import static org.lwjgl.opengl.GL11C.GL_UNSIGNED_SHORT;
import static org.lwjgl.opengl.GL15C.*;

/**
 * 索引缓冲对象（EBO）
 * <p>
 * 上传数据必须在目标 VAO 已绑定时调用 {@link #upload()}，否则在 Core Profile 下
 * 绑定 {@link GL15C#GL_ELEMENT_ARRAY_BUFFER} 会产生无效操作；
 * 因此不要在 VAO 绑定期间解绑 EBO，否则 VAO 会丢失索引缓冲引用。
 */
public class EBO {
    private final int id;
    private int indexCount;
    private int indexType;
    private final int usage;
    private int[] intData;
    private short[] shortData;

    public EBO(int[] indices) {
        this(indices, GL_STATIC_DRAW);
    }

    public EBO(int[] indices, int usage) {
        this.id = glGenBuffers();
        this.intData = indices;
        this.shortData = null;
        this.indexCount = indices.length;
        this.indexType = GL_UNSIGNED_INT;
        this.usage = usage;
    }

    public EBO(short[] indices) {
        this(indices, GL_STATIC_DRAW);
    }

    public EBO(short[] indices, int usage) {
        this.id = glGenBuffers();
        this.intData = null;
        this.shortData = indices;
        this.indexCount = indices.length;
        this.indexType = GL_UNSIGNED_SHORT;
        this.usage = usage;
    }

    /**
     * 替换索引数据（需要随后在所属 VAO 绑定期间调用 {@link #upload()} 上传）
     */
    public void updateIndices(int[] indices) {
        if (indices == null)
            throw new IllegalArgumentException("Indices cannot be null");
        this.intData = indices;
        this.shortData = null;
        this.indexCount = indices.length;
        this.indexType = GL_UNSIGNED_INT;
    }

    /**
     * 在已绑定的 VAO 上绑定并上传索引数据
     */
    public void upload() {
        bind();
        if (intData != null)
            glBufferData(GL_ELEMENT_ARRAY_BUFFER, intData, usage);
        else
            glBufferData(GL_ELEMENT_ARRAY_BUFFER, shortData, usage);
    }

    /**
     * 绑定 EBO（需要先绑定所属 VAO）
     */
    public void bind() {
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, id);
    }

    public void deleteEBO() {
        glDeleteBuffers(id);
    }

    public int getId() {
        return id;
    }

    public int getIndexCount() {
        return indexCount;
    }

    public int getIndexType() {
        return indexType;
    }

    /**
     * 将索引数据追加到目标数组，并加上顶点偏移（用于索引动态合批）
     *
     * @param dest         目标数组
     * @param destOffset   写入起始位置
     * @param vertexOffset 合并批次中的顶点基址
     * @return 写入的索引数量
     */
    public int appendIndicesTo(int[] dest, int destOffset, int vertexOffset) {
        if (intData != null) {
            for (int i = 0; i < intData.length; i++)
                dest[destOffset + i] = intData[i] + vertexOffset;
        } else {
            for (int i = 0; i < shortData.length; i++)
                dest[destOffset + i] = (shortData[i] & 0xFFFF) + vertexOffset;
        }
        return indexCount;
    }
}
