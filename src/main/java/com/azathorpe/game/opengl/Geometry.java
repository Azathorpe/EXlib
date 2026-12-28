package com.azathorpe.game.opengl;

import java.util.ArrayList;
import java.util.List;

import static org.lwjgl.opengl.GL11C.GL_TRIANGLES;
import static org.lwjgl.opengl.GL11C.glDrawArrays;
import static org.lwjgl.opengl.GL11C.glDrawElements;
import static org.lwjgl.opengl.GL15C.GL_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15C.GL_DYNAMIC_DRAW;
import static org.lwjgl.opengl.GL20C.glEnableVertexAttribArray;
import static org.lwjgl.opengl.GL33C.glDrawArraysInstanced;
import static org.lwjgl.opengl.GL33C.glDrawElementsInstanced;

/**
 * 几何数据（VAO + 多个 VBO + 可选 EBO）
 * <p>
 * 可被多个 {@code Mesh} 组件共享。共享的 {@code Geometry} 不应随单个物体销毁，
 * 需要由创建者统一调用 {@link #dispose()} 释放。
 */
public class Geometry {
    private final VAO vao;
    private final List<VBO> vbos = new ArrayList<>();
    private final EBO ebo;
    private int vertexCount;

    private int primitive = GL_TRIANGLES;
    private boolean disposed = false;
    private String resourceKey;

    // 实例数据缓冲（惰性创建并绑定到 VAO，随 Geometry 一起释放）
    private VBO instanceVBO;

    // 可选的局部空间 2D/3D 包围盒，用于视锥剔除
    private boolean hasBounds2D = false;
    private float boundsMinX, boundsMinY, boundsMaxX, boundsMaxY;
    private boolean hasBounds3D = false;
    private float boundsMinZ, boundsMaxZ;

    public Geometry(int vertexCount, VBO... vbos) {
        this(new VAO(), vertexCount, null, vbos);
    }

    public Geometry(int vertexCount, EBO ebo, VBO... vbos) {
        this(new VAO(), vertexCount, ebo, vbos);
    }

    public Geometry(VAO vao, int vertexCount, VBO... vbos) {
        this(vao, vertexCount, null, vbos);
    }

    public Geometry(VAO vao, int vertexCount, EBO ebo, VBO... vbos) {
        this.vao = vao;
        this.vertexCount = vertexCount;
        this.ebo = ebo;
        this.vbos.addAll(List.of(vbos));
        setup();
    }

    /**
     * 绑定 VAO 并配置顶点属性与索引缓冲
     */
    private void setup() {
        vao.bindVAO();

        for (VBO vbo : vbos) {
            for (VertexAttribPointer vap : vbo.getVap())
                glEnableVertexAttribArray(vap.getIndex());

            vbo.bindVBO();
            for (VertexAttribPointer vap : vbo.getVap())
                vap.apply();
            vbo.unbindVBO();
        }

        // EBO 必须在 VAO 绑定期间绑定并上传，之后只解绑 VAO
        if (ebo != null)
            ebo.upload();

        vao.unbindVAO();
    }

    /**
     * 绘制当前几何体（有索引缓冲时走索引绘制）
     */
    public void draw() {
        vao.bindVAO();
        if (ebo != null)
            glDrawElements(primitive, ebo.getIndexCount(), ebo.getIndexType(), 0L);
        else
            glDrawArrays(primitive, 0, vertexCount);
        vao.unbindVAO();
    }

    /**
     * 实例化绘制
     *
     * @param instanceCount 实例数量
     */
    public void drawInstanced(int instanceCount) {
        vao.bindVAO();
        if (ebo != null)
            glDrawElementsInstanced(primitive, ebo.getIndexCount(), ebo.getIndexType(), 0L, instanceCount);
        else
            glDrawArraysInstanced(primitive, 0, vertexCount, instanceCount);
        vao.unbindVAO();
    }

    /**
     * 获取或创建实例数据缓冲，并在当前 VAO 上配置实例属性（divisor 由顶点属性决定）
     * <p>
     * 创建后实例属性布局固定，后续调用会忽略新的属性描述。
     *
     * @param instanceAttribs 实例属性描述
     * @return 实例数据缓冲
     */
    public VBO ensureInstanceBuffer(VertexAttribPointer... instanceAttribs) {
        if (instanceVBO == null) {
            instanceVBO = new VBO(GL_ARRAY_BUFFER, GL_DYNAMIC_DRAW);
            vao.bindVAO();
            instanceVBO.bindVBO();
            for (VertexAttribPointer vap : instanceAttribs) {
                glEnableVertexAttribArray(vap.getIndex());
                vap.apply();
            }
            instanceVBO.unbindVBO();
            vao.unbindVAO();
        }
        return instanceVBO;
    }

    public VBO getInstanceVBO() {
        return instanceVBO;
    }

    /**
     * 设置局部空间 2D 包围盒，用于渲染前视锥剔除
     */
    public void setBounds2D(float minX, float minY, float maxX, float maxY) {
        this.boundsMinX = minX;
        this.boundsMinY = minY;
        this.boundsMaxX = maxX;
        this.boundsMaxY = maxY;
        this.hasBounds2D = true;
    }

    /**
     * 设置局部空间 3D AABB，用于 3D 视锥剔除
     */
    public void setBounds3D(float minX, float minY, float minZ,
                            float maxX, float maxY, float maxZ) {
        this.boundsMinX = minX;
        this.boundsMinY = minY;
        this.boundsMinZ = minZ;
        this.boundsMaxX = maxX;
        this.boundsMaxY = maxY;
        this.boundsMaxZ = maxZ;
        this.hasBounds3D = true;
    }

    /**
     * 根据位置 VBO 的 CPU 数据自动计算局部空间 3D AABB
     *
     * @return 是否成功找到位置属性并计算包围盒
     */
    public boolean computeBounds3D() {
        for (VBO vbo : vbos) {
            float[] data = vbo.getCpuData();
            if (data == null)
                continue;
            for (VertexAttribPointer vap : vbo.getVap()) {
                if (vap.getIndex() != VertexFormat.POSITION || vap.getSize() < 3
                        || vap.getStride() != 0 || vap.getOffset() != 0)
                    continue;
                int components = vap.getSize();
                int limit = Math.min(vbo.getCpuFloatCount(), data.length);
                if (limit < components)
                    return false;
                float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY,
                        minZ = Float.POSITIVE_INFINITY;
                float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY,
                        maxZ = Float.NEGATIVE_INFINITY;
                for (int i = 0; i + 2 < limit; i += components) {
                    float x = data[i], y = data[i + 1], z = data[i + 2];
                    if (x < minX) minX = x;
                    if (y < minY) minY = y;
                    if (z < minZ) minZ = z;
                    if (x > maxX) maxX = x;
                    if (y > maxY) maxY = y;
                    if (z > maxZ) maxZ = z;
                }
                if (minX > maxX)
                    return false;
                setBounds3D(minX, minY, minZ, maxX, maxY, maxZ);
                return true;
            }
        }
        return false;
    }

    /**
     * 更新位置顶点数据并重建顶点数与 3D 包围盒（用于动态几何体）
     * <p>
     * 要求 Geometry 中存在位置属性 VBO，且该 VBO 使用动态用途（GL_DYNAMIC_DRAW）。
     * 更新后会自动跳过动态合批，直接按物体绘制。
     *
     * @param positions  新位置数据（紧密排列的 vec3）
     * @param floatCount 有效 float 数量
     */
    public void updateVertices(float[] positions, int floatCount) {
        for (int i = 0; i < vbos.size(); i++) {
            VBO vbo = vbos.get(i);
            int components = positionComponents(vbo);
            if (components <= 0)
                continue;
            if (floatCount < 0 || floatCount % components != 0)
                throw new IllegalArgumentException("floatCount must be a multiple of position components");
            vbo.updateData(positions, floatCount);
            this.vertexCount = floatCount / components;
            computeBounds3D();
            return;
        }
        throw new IllegalStateException("Geometry has no position attribute VBO");
    }

    /**
     * 按流索引更新指定 VBO 的顶点数据；若该 VBO 含位置属性，同时更新顶点数与 3D 包围盒
     */
    public void updateVertexData(int streamIndex, float[] data, int floatCount) {
        if (streamIndex < 0 || streamIndex >= vbos.size())
            throw new IllegalArgumentException("Invalid vertex stream index: " + streamIndex);
        VBO vbo = vbos.get(streamIndex);
        int components = positionComponents(vbo);
        if (components > 0 && (floatCount < 0 || floatCount % components != 0))
            throw new IllegalArgumentException("floatCount must be a multiple of position components");
        vbo.updateData(data, floatCount);
        if (components > 0) {
            this.vertexCount = floatCount / components;
            computeBounds3D();
        }
    }

    /**
     * 更新索引缓冲（用于动态几何体）
     */
    public void updateIndices(int[] indices) {
        if (ebo == null)
            throw new IllegalStateException("Geometry has no EBO");
        vao.bindVAO();
        ebo.updateIndices(indices);
        ebo.upload();
        vao.unbindVAO();
    }

    private static int positionComponents(VBO vbo) {
        for (VertexAttribPointer vap : vbo.getVap()) {
            if (vap.getIndex() == VertexFormat.POSITION && vap.getSize() >= 3)
                return vap.getSize();
        }
        return -1;
    }

    public boolean hasBounds3D() {
        return hasBounds3D;
    }

    public float getBoundsMinZ() {
        return boundsMinZ;
    }

    public float getBoundsMaxZ() {
        return boundsMaxZ;
    }

    public boolean hasBounds2D() {
        return hasBounds2D;
    }

    public float getBoundsMinX() {
        return boundsMinX;
    }

    public float getBoundsMinY() {
        return boundsMinY;
    }

    public float getBoundsMaxX() {
        return boundsMaxX;
    }

    public float getBoundsMaxY() {
        return boundsMaxY;
    }

    /**
     * 释放几何体持有的 GPU 资源（重复调用安全）
     */
    public void dispose() {
        if (disposed)
            return;
        for (VBO vbo : vbos)
            vbo.deleteVBO();
        if (instanceVBO != null)
            instanceVBO.deleteVBO();
        if (ebo != null)
            ebo.deleteEBO();
        vao.deleteVAO();
        disposed = true;
    }

    public String getResourceKey() {
        return resourceKey;
    }

    public void setResourceKey(String resourceKey) {
        this.resourceKey = resourceKey;
    }

    public int getVaoId() {
        return vao.getId();
    }

    public VAO getVao() {
        return vao;
    }

    public List<VBO> getVbos() {
        return vbos;
    }

    public EBO getEbo() {
        return ebo;
    }

    public int getVertexCount() {
        return vertexCount;
    }

    public int getIndexCount() {
        return ebo == null ? 0 : ebo.getIndexCount();
    }

    public int getPrimitive() {
        return primitive;
    }

    public void setPrimitive(int primitive) {
        this.primitive = primitive;
    }
}
