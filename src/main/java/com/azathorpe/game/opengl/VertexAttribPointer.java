package com.azathorpe.game.opengl;

import static org.lwjgl.opengl.GL11C.GL_FLOAT;
import static org.lwjgl.opengl.GL20C.glVertexAttribPointer;
import static org.lwjgl.opengl.GL33C.glVertexAttribDivisor;

public class VertexAttribPointer {
    int index = 0;
    int size = 3;
    int type = GL_FLOAT;
    boolean normalized = false;
    int stride = 0;
    int offset = 0;
    int divisor = 0;

    public VertexAttribPointer() {
    }

    public VertexAttribPointer(int index, int size, int type, boolean normalized, int stride, int offset) {
        this.index = index;
        this.size = size;
        this.type = type;
        this.normalized = normalized;
        this.stride = stride;
        this.offset = offset;
    }

    public VertexAttribPointer(int index, int size, int type, boolean normalized, int stride, int offset, int divisor) {
        this(index, size, type, normalized, stride, offset);
        this.divisor = divisor;
    }

    /**
     * 绑定 VBO 并设置顶点属性
     */
    public void set(VBO vbo) {
        vbo.bindVBO();
        apply();
        vbo.unbindVBO();
    }

    /**
     * 在当前已绑定的 VAO 与 VBO 上设置顶点属性
     */
    public void apply() {
        glVertexAttribPointer(index, size, type, normalized, stride, offset);
        if (divisor != 0)
            glVertexAttribDivisor(index, divisor);
    }

    public int getIndex() {
        return index;
    }

    public void setIndex(int index) {
        this.index = index;
    }

    public int getSize() {
        return size;
    }

    public void setSize(int size) {
        this.size = size;
    }

    public int getType() {
        return type;
    }

    public void setType(int type) {
        this.type = type;
    }

    public boolean isNormalized() {
        return normalized;
    }

    public void setNormalized(boolean normalized) {
        this.normalized = normalized;
    }

    public int getStride() {
        return stride;
    }

    public void setStride(int stride) {
        this.stride = stride;
    }

    public int getOffset() {
        return offset;
    }

    public void setOffset(int offset) {
        this.offset = offset;
    }

    public int getDivisor() {
        return divisor;
    }

    public void setDivisor(int divisor) {
        this.divisor = divisor;
    }
}
