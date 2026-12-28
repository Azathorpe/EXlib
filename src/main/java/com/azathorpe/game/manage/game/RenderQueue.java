package com.azathorpe.game.manage.game;

import com.azathorpe.game.gameobj.components.Camera;
import com.azathorpe.game.gameobj.components.base.Material;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.opengl.Geometry;
import com.azathorpe.game.opengl.VAO;
import com.azathorpe.game.opengl.VBO;
import com.azathorpe.game.opengl.VertexAttribPointer;
import com.azathorpe.game.opengl.VertexFormat;
import com.azathorpe.game.opengl.shader.Program;
import com.azathorpe.game.opengl.shader.Texture;
import com.azathorpe.game.system.CameraSystem;
import com.azathorpe.utils.struct.color.Farbe;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;

import java.nio.FloatBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.lwjgl.opengl.GL11C.*;
import static org.lwjgl.opengl.GL13C.GL_TEXTURE0;
import static org.lwjgl.opengl.GL13C.glActiveTexture;
import static org.lwjgl.opengl.GL15C.GL_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15C.GL_DYNAMIC_DRAW;
import static org.lwjgl.opengl.GL15C.GL_STATIC_DRAW;
import static org.lwjgl.opengl.GL20C.*;

/**
 * 场景渲染队列
 * <p>
 * 收集待渲染物体，按 Program → Texture → 合批键排序减少状态切换，并提供三条绘制路径：
 * 普通索引绘制、GPU 实例化绘制、动态合批绘制。
 */
class RenderQueue {
    private static final VertexAttribPointer[] INSTANCE_ATTRIBS = VertexFormat.instanceModelColorAttribs();
    private static final float[] PLACEHOLDER_DATA = {0f};

    private static final Comparator<RenderItem> SORT_ORDER = Comparator
            .comparingInt((RenderItem item) -> item.program.getProgramId())
            .thenComparingInt(item -> textureId(item.texture))
            .thenComparing(item -> item.batchKey);

    private static final Comparator<RenderItem> ITEM_ORDER = (a, b) ->
            compareRenderOrder(a.transparent, a.depthSquared,
                    a.program.getProgramId(), textureId(a.texture), a.batchKey,
                    b.transparent, b.depthSquared,
                    b.program.getProgramId(), textureId(b.texture), b.batchKey);

    /**
     * 比较两个渲染项的绘制顺序：非透明在前，透明按距离由远到近，其次按 Program/Texture/合批键
     */
    static int compareRenderOrder(boolean transparentA, float depthA,
                                  int programA, int textureA, String batchKeyA,
                                  boolean transparentB, float depthB,
                                  int programB, int textureB, String batchKeyB) {
        if (transparentA != transparentB)
            return transparentA ? 1 : -1;
        if (transparentA) {
            int distanceOrder = Float.compare(depthB, depthA);
            if (distanceOrder != 0)
                return distanceOrder;
        }
        int cmp = Integer.compare(programA, programB);
        if (cmp != 0)
            return cmp;
        cmp = Integer.compare(textureA, textureB);
        if (cmp != 0)
            return cmp;
        if (batchKeyA == null)
            return batchKeyB == null ? 0 : -1;
        if (batchKeyB == null)
            return 1;
        return batchKeyA.compareTo(batchKeyB);
    }

    /**
     * 构建动态合批的顶点布局键（纯函数，便于单元测试）
     */
    static String buildLayoutKey(int primitive, int[] attribIndices, int[] attribSizes, boolean indexed) {
        StringBuilder sb = new StringBuilder();
        sb.append(primitive);
        for (int i = 0; i < attribIndices.length; i++)
            sb.append('|').append(attribIndices[i]).append(',').append(attribSizes[i]);
        if (indexed)
            sb.append("|idx");
        return sb.toString();
    }

    private final List<RenderItem> items = new ArrayList<>();
    private final Deque<RenderItem> pool = new ArrayDeque<>();
    private final Vector4f tempCorner = new Vector4f();
    private final Vector3f tempPosition = new Vector3f();
    private final Vector3f tempCameraPosition = new Vector3f();
    private final Matrix3f tempNormalMatrix = new Matrix3f();
    private final Vector3f tempNormal = new Vector3f();
    private final Map<String, DynamicBatchBuffers> dynamicBatches = new HashMap<>();

    private Matrix4f viewProjection;
    private CameraSystem cameraSystem;
    private Camera camera;
    private float[] instanceData = new float[VertexFormat.INSTANCE_FLOATS * 64];

    // 单次 flush 内的 GL 状态缓存
    private int boundProgram = -1;
    private int boundTexture = -1;
    private int currentUseTexture = -1;
    private int lastColorR = Integer.MIN_VALUE;
    private int lastColorG = Integer.MIN_VALUE;
    private int lastColorB = Integer.MIN_VALUE;
    private float lastOpacity = Float.NaN;

    /**
     * 开始一帧收集
     *
     * @param viewProjection 整个场景共用的 view-projection 矩阵
     */
    void begin(Matrix4f viewProjection) {
        begin(viewProjection, null, null);
    }

    /**
     * 开始一帧收集，并传入当前渲染使用的摄像机用于 3D 剔除与透明排序
     */
    void begin(Matrix4f viewProjection, CameraSystem cameraSystem, Camera camera) {
        for (RenderItem item : items)
            pool.push(item);
        items.clear();
        this.viewProjection = viewProjection;
        this.cameraSystem = cameraSystem;
        this.camera = camera;
        if (cameraSystem != null && camera != null)
            cameraSystem.getCameraPosition(camera, tempCameraPosition);
        else
            tempCameraPosition.set(0f, 0f, 0f);
    }

    /**
     * 提交一个物体，若在视锥外则直接丢弃
     */
    void submit(Transform transform, Geometry geometry, Material material) {
        RenderItem item = pool.isEmpty() ? new RenderItem() : pool.pop();
        transform.getModel(item.model);

        if (geometry.hasBounds3D()) {
            if (isCulled3D(item.model, geometry)) {
                pool.push(item);
                return;
            }
        } else if (geometry.hasBounds2D() && isCulled(item.model, geometry)) {
            pool.push(item);
            return;
        }

        item.geometry = geometry;
        item.program = material.getProgram();
        item.texture = material.getTexture();
        item.color = material.getDefaultFarbe();
        item.transparent = material.isTransparent();
        item.opacity = material.getOpacity();
        item.model.getTranslation(tempPosition);
        item.depthSquared = tempPosition.distanceSquared(tempCameraPosition);
        items.add(item);
    }

    /**
     * 排序并绘制所有已提交物体
     */
    void flush() {
        if (items.isEmpty())
            return;

        prepareBatchKeys();
        items.sort(ITEM_ORDER);

        boundProgram = -1;
        boundTexture = -1;
        currentUseTexture = -1;
        lastColorR = Integer.MIN_VALUE;
        lastColorG = Integer.MIN_VALUE;
        lastColorB = Integer.MIN_VALUE;
        lastOpacity = Float.NaN;

        int size = items.size();
        int opaqueEnd = 0;
        while (opaqueEnd < size && !items.get(opaqueEnd).transparent)
            opaqueEnd++;

        // 非透明物体：关闭混合、允许写深度
        glDisable(GL_BLEND);
        glDepthMask(true);
        drawStateBlocks(0, opaqueEnd);

        // 透明物体：开启混合、关闭深度写入，按距离由远到近逐个绘制
        if (opaqueEnd < size) {
            glEnable(GL_BLEND);
            glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
            glDepthMask(false);
            for (int i = opaqueEnd; i < size; i++)
                drawItem(items.get(i));
            glDisable(GL_BLEND);
            glDepthMask(true);
        }
    }

    /**
     * 按 Program + Texture 状态块绘制指定范围的非透明物体
     */
    private void drawStateBlocks(int start, int end) {
        int i = start;
        while (i < end) {
            RenderItem first = items.get(i);
            int programId = first.program.getProgramId();
            int textureId = textureId(first.texture);

            int blockEnd = i + 1;
            while (blockEnd < end) {
                RenderItem next = items.get(blockEnd);
                if (next.program.getProgramId() != programId
                        || textureId(next.texture) != textureId)
                    break;
                blockEnd++;
            }

            Program instancedProgram = first.program.getInstancedVariant();
            if (instancedProgram != null) {
                drawInstancedBlock(i, blockEnd, instancedProgram, first.texture);
            } else {
                drawMixedBlock(i, blockEnd);
            }
            i = blockEnd;
        }
    }

    /**
     * 释放动态合批缓冲（由 Scene 销毁时调用）
     */
    void dispose() {
        for (DynamicBatchBuffers batch : dynamicBatches.values())
            batch.dispose();
        dynamicBatches.clear();
        for (RenderItem item : items)
            pool.push(item);
        items.clear();
    }

    /**
     * 计算每个物体的合批键：有实例化变体的按几何体分组；其余满足条件的按顶点布局分组
     */
    private void prepareBatchKeys() {
        for (RenderItem item : items) {
            if (item.transparent) {
                item.batchable = false;
                item.batchKey = "g:" + item.geometry.getVaoId();
                continue;
            }
            if (item.program.getInstancedVariant() != null) {
                item.batchable = false;
                item.batchKey = "g:" + item.geometry.getVaoId();
                continue;
            }
            if (!canDynamicBatch(item)) {
                item.batchable = false;
                item.batchKey = "g:" + item.geometry.getVaoId();
                continue;
            }
            item.batchable = true;
            item.layoutKey = computeLayoutKey(item.geometry);
            String key = item.layoutKey;
            // 使用 baseColor 纯色材质时，颜色不同的物体不能合并
            if (item.texture == null && item.program.getUniformLocation("baseColor") >= 0) {
                Farbe c = item.color;
                key += "|c:" + c.r + "," + c.g + "," + c.b;
            }
            item.batchKey = key;
        }
    }

    /**
     * 动态合批条件：无 MODEL uniform、静态 VBO、每个 VBO 只含一个紧密排列的 float 属性且保留 CPU 数据
     */
    private boolean canDynamicBatch(RenderItem item) {
        Program program = item.program;
        if (program.getUniformLocation("MODEL") >= 0)
            return false;

        Geometry geometry = item.geometry;
        if (geometry.getVbos().isEmpty())
            return false;

        boolean hasPosition = false;
        for (VBO vbo : geometry.getVbos()) {
            // 动态缓冲（非 GL_STATIC_DRAW）跳过动态合批，避免每帧重复 CPU 合并与数据同步问题
            if (vbo.getUsage() != GL_STATIC_DRAW)
                return false;
            float[] data = vbo.getCpuData();
            if (data == null)
                return false;
            List<VertexAttribPointer> vaps = vbo.getVap();
            if (vaps.size() != 1)
                return false;
            VertexAttribPointer vap = vaps.get(0);
            if (vap.getType() != GL_FLOAT || vap.getStride() != 0
                    || vap.getOffset() != 0 || vap.getDivisor() != 0)
                return false;
            if (vbo.getCpuFloatCount() % vap.getSize() != 0)
                return false;
            if (vap.getIndex() == VertexFormat.POSITION && vap.getSize() >= 3)
                hasPosition = true;
        }
        return hasPosition;
    }

    private String computeLayoutKey(Geometry geometry) {
        int count = geometry.getVbos().size();
        int[] indices = new int[count];
        int[] sizes = new int[count];
        for (int i = 0; i < count; i++) {
            VertexAttribPointer vap = geometry.getVbos().get(i).getVap().get(0);
            indices[i] = vap.getIndex();
            sizes[i] = vap.getSize();
        }
        return buildLayoutKey(geometry.getPrimitive(), indices, sizes, geometry.getEbo() != null);
    }

    /**
     * 绘制同一 Program+Texture 的实例化程序分组（按几何体再分组）
     */
    private void drawInstancedBlock(int start, int end, Program instancedProgram, Texture texture) {
        int k = start;
        while (k < end) {
            Geometry geometry = items.get(k).geometry;
            int groupEnd = k + 1;
            while (groupEnd < end && items.get(groupEnd).geometry.getVaoId() == geometry.getVaoId())
                groupEnd++;
            int count = groupEnd - k;
            if (count > 1)
                drawInstancedGroup(k, count, geometry, instancedProgram, texture);
            else
                drawItem(items.get(k));
            k = groupEnd;
        }
    }

    /**
     * 绘制同一 Program+Texture 的非实例化分组（可动态合批的按布局分组）
     */
    private void drawMixedBlock(int start, int end) {
        int k = start;
        while (k < end) {
            RenderItem item = items.get(k);
            if (!item.batchable) {
                drawItem(item);
                k++;
                continue;
            }
            int groupEnd = k + 1;
            while (groupEnd < end
                    && items.get(groupEnd).batchable
                    && items.get(groupEnd).batchKey.equals(item.batchKey))
                groupEnd++;
            int count = groupEnd - k;
            if (count > 1)
                drawDynamicBatchGroup(k, count);
            else
                drawItem(item);
            k = groupEnd;
        }
    }

    /**
     * 判断局部 2D 包围盒是否完全位于裁剪空间外
     */
    /**
     * 判断局部 3D AABB 是否完全位于视锥外；优先使用 CameraSystem 缓存视锥平面
     */
    private boolean isCulled3D(Matrix4f model, Geometry geometry) {
        float minX = geometry.getBoundsMinX();
        float minY = geometry.getBoundsMinY();
        float minZ = geometry.getBoundsMinZ();
        float maxX = geometry.getBoundsMaxX();
        float maxY = geometry.getBoundsMaxY();
        float maxZ = geometry.getBoundsMaxZ();

        if (cameraSystem != null && camera != null) {
            float worldMinX = Float.POSITIVE_INFINITY, worldMinY = Float.POSITIVE_INFINITY,
                    worldMinZ = Float.POSITIVE_INFINITY;
            float worldMaxX = Float.NEGATIVE_INFINITY, worldMaxY = Float.NEGATIVE_INFINITY,
                    worldMaxZ = Float.NEGATIVE_INFINITY;
            for (int i = 0; i < 8; i++) {
                float x = (i & 1) == 0 ? minX : maxX;
                float y = (i & 2) == 0 ? minY : maxY;
                float z = (i & 4) == 0 ? minZ : maxZ;
                tempCorner.set(x, y, z, 1f);
                model.transform(tempCorner);
                if (tempCorner.x < worldMinX) worldMinX = tempCorner.x;
                if (tempCorner.y < worldMinY) worldMinY = tempCorner.y;
                if (tempCorner.z < worldMinZ) worldMinZ = tempCorner.z;
                if (tempCorner.x > worldMaxX) worldMaxX = tempCorner.x;
                if (tempCorner.y > worldMaxY) worldMaxY = tempCorner.y;
                if (tempCorner.z > worldMaxZ) worldMaxZ = tempCorner.z;
            }
            return !cameraSystem.isBoxVisible(camera,
                    worldMinX, worldMinY, worldMinZ, worldMaxX, worldMaxY, worldMaxZ);
        }

        boolean outsideLeft = true, outsideRight = true;
        boolean outsideBottom = true, outsideTop = true;
        boolean outsideNear = true, outsideFar = true;
        for (int i = 0; i < 8; i++) {
            float x = (i & 1) == 0 ? minX : maxX;
            float y = (i & 2) == 0 ? minY : maxY;
            float z = (i & 4) == 0 ? minZ : maxZ;
            tempCorner.set(x, y, z, 1f);
            model.transform(tempCorner);
            viewProjection.transform(tempCorner);
            float w = tempCorner.w;
            if (w <= 0.00001f)
                return false;
            if (tempCorner.x >= -w) outsideLeft = false;
            if (tempCorner.x <= w) outsideRight = false;
            if (tempCorner.y >= -w) outsideBottom = false;
            if (tempCorner.y <= w) outsideTop = false;
            if (tempCorner.z >= -w) outsideNear = false;
            if (tempCorner.z <= w) outsideFar = false;
        }
        return outsideLeft || outsideRight || outsideBottom
                || outsideTop || outsideNear || outsideFar;
    }

    private boolean isCulled(Matrix4f model, Geometry geometry) {
        float minX = geometry.getBoundsMinX();
        float minY = geometry.getBoundsMinY();
        float maxX = geometry.getBoundsMaxX();
        float maxY = geometry.getBoundsMaxY();

        boolean outsideLeft = true;
        boolean outsideRight = true;
        boolean outsideBottom = true;
        boolean outsideTop = true;

        for (int i = 0; i < 4; i++) {
            float x = (i == 0 || i == 3) ? minX : maxX;
            float y = i < 2 ? minY : maxY;
            tempCorner.set(x, y, 0f, 1f);
            model.transform(tempCorner);
            viewProjection.transform(tempCorner);

            float w = tempCorner.w;
            if (w <= 0.00001f)
                return false;   // 跨近平面时保守不剔除

            if (tempCorner.x >= -w) outsideLeft = false;
            if (tempCorner.x <= w) outsideRight = false;
            if (tempCorner.y >= -w) outsideBottom = false;
            if (tempCorner.y <= w) outsideTop = false;
        }
        return outsideLeft || outsideRight || outsideBottom || outsideTop;
    }

    private void drawItem(RenderItem item) {
        Program program = item.program;
        bindProgram(program);
        applyMaterial(program, item.texture, item.color, item.opacity);

        item.mvp.set(viewProjection).mul(item.model);
        uploadMatrix(program.getUniformLocation("MVP"), item.mvp);
        uploadMatrix(program.getUniformLocation("MODEL"), item.model);
        int normalLoc = program.getUniformLocation("NORMAL_MATRIX");
        if (normalLoc >= 0) {
            tempNormalMatrix.set(item.model).invert().transpose();
            uploadMatrix3(normalLoc, tempNormalMatrix);
        }

        item.geometry.draw();
    }

    private void drawInstancedGroup(int start, int count, Geometry geometry,
                                    Program instancedProgram, Texture texture) {
        RenderItem first = items.get(start);
        if (bindProgram(instancedProgram))
            uploadMatrix(instancedProgram.getUniformLocation("MVP"), viewProjection);
        applyMaterial(instancedProgram, texture, first.color, first.opacity);

        int floatsNeeded = count * VertexFormat.INSTANCE_FLOATS;
        if (instanceData.length < floatsNeeded)
            instanceData = new float[floatsNeeded * 2];
        for (int k = 0; k < count; k++) {
            RenderItem item = items.get(start + k);
            int offset = k * VertexFormat.INSTANCE_FLOATS;
            item.model.get(instanceData, offset);
            Farbe color = item.color;
            instanceData[offset + 16] = color.r;
            instanceData[offset + 17] = color.g;
            instanceData[offset + 18] = color.b;
        }

        VBO instanceVBO = geometry.ensureInstanceBuffer(INSTANCE_ATTRIBS);
        instanceVBO.updateData(instanceData, floatsNeeded);
        geometry.drawInstanced(count);
    }

    /**
     * 动态合批绘制：把多个物体的顶点按模型矩阵烘焙到 CPU 动态 VBO，一次 glDrawArrays 完成
     */
    private void drawDynamicBatchGroup(int start, int count) {
        RenderItem first = items.get(start);
        Geometry firstGeometry = first.geometry;
        DynamicBatchBuffers batch = dynamicBatches.get(first.layoutKey);
        if (batch == null) {
            batch = createDynamicBatch(firstGeometry);
            dynamicBatches.put(first.layoutKey, batch);
        }

        Program program = first.program;
        bindProgram(program);
        applyMaterial(program, first.texture, first.color, first.opacity);
        uploadMatrix(program.getUniformLocation("MVP"), viewProjection);

        int totalVertices = 0;
        int totalIndices = 0;
        for (int k = 0; k < count; k++) {
            Geometry geometry = items.get(start + k).geometry;
            totalVertices += geometry.getVertexCount();
            totalIndices += geometry.getIndexCount();
        }
        if (totalVertices == 0)
            return;

        for (int stream = 0; stream < batch.vaps.size(); stream++) {
            VertexAttribPointer vap = batch.vaps.get(stream);
            int components = vap.getSize();
            boolean isPosition = vap.getIndex() == VertexFormat.POSITION;
            boolean isDirection = vap.getIndex() == VertexFormat.NORMAL
                    || vap.getIndex() == VertexFormat.TANGENT;
            float[] out = batch.getStreamData(stream, totalVertices * components);
            int offset = 0;

            for (int k = 0; k < count; k++) {
                RenderItem item = items.get(start + k);
                Geometry geometry = item.geometry;
                float[] src = geometry.getVbos().get(stream).getCpuData();
                int vertexCount = geometry.getVertexCount();
                if (isPosition) {
                    for (int v = 0; v < vertexCount; v++) {
                        int srcOffset = v * components;
                        tempPosition.set(src[srcOffset], src[srcOffset + 1],
                                components > 2 ? src[srcOffset + 2] : 0f);
                        item.model.transformPosition(tempPosition);
                        out[offset] = tempPosition.x;
                        out[offset + 1] = tempPosition.y;
                        if (components > 2)
                            out[offset + 2] = tempPosition.z;
                        offset += components;
                    }
                } else if (isDirection) {
                    // 法线/切线使用模型矩阵的逆转置变换
                    tempNormalMatrix.set(item.model).invert().transpose();
                    for (int v = 0; v < vertexCount; v++) {
                        int srcOffset = v * components;
                        tempNormal.set(src[srcOffset], src[srcOffset + 1],
                                components > 2 ? src[srcOffset + 2] : 0f);
                        tempNormalMatrix.transform(tempNormal);
                        if (tempNormal.lengthSquared() > 1e-12f)
                            tempNormal.normalize();
                        out[offset] = tempNormal.x;
                        out[offset + 1] = tempNormal.y;
                        if (components > 2)
                            out[offset + 2] = tempNormal.z;
                        offset += components;
                    }
                } else {
                    int floats = vertexCount * components;
                    System.arraycopy(src, 0, out, offset, floats);
                    offset += floats;
                }
            }
            batch.vbos.get(stream).updateData(out, totalVertices * components);
        }

        batch.vao.bindVAO();
        if (batch.indexed) {
            int[] indices = batch.getIndexData(totalIndices);
            int indexOffset = 0;
            int vertexOffset = 0;
            for (int k = 0; k < count; k++) {
                Geometry geometry = items.get(start + k).geometry;
                indexOffset += geometry.getEbo().appendIndicesTo(indices, indexOffset, vertexOffset);
                vertexOffset += geometry.getVertexCount();
            }
            org.lwjgl.opengl.GL15C.glBindBuffer(org.lwjgl.opengl.GL15C.GL_ELEMENT_ARRAY_BUFFER, batch.eboId);
            org.lwjgl.opengl.GL15C.glBufferData(org.lwjgl.opengl.GL15C.GL_ELEMENT_ARRAY_BUFFER,
                    indices, GL_DYNAMIC_DRAW);
            glDrawElements(firstGeometry.getPrimitive(), totalIndices, GL_UNSIGNED_INT, 0L);
        } else {
            glDrawArrays(firstGeometry.getPrimitive(), 0, totalVertices);
        }
        batch.vao.unbindVAO();
    }

    private DynamicBatchBuffers createDynamicBatch(Geometry geometry) {
        DynamicBatchBuffers batch = new DynamicBatchBuffers();
        batch.vao.bindVAO();
        for (VBO source : geometry.getVbos()) {
            VertexAttribPointer vap = source.getVap().get(0);
            VBO dynamicVBO = new VBO(GL_ARRAY_BUFFER, GL_DYNAMIC_DRAW);
            dynamicVBO.updateData(PLACEHOLDER_DATA, 1);
            dynamicVBO.bindVBO();
            glEnableVertexAttribArray(vap.getIndex());
            vap.apply();
            dynamicVBO.unbindVBO();
            batch.vbos.add(dynamicVBO);
            batch.vaps.add(vap);
        }
        if (geometry.getEbo() != null) {
            batch.indexed = true;
            batch.eboId = org.lwjgl.opengl.GL15C.glGenBuffers();
            org.lwjgl.opengl.GL15C.glBindBuffer(org.lwjgl.opengl.GL15C.GL_ELEMENT_ARRAY_BUFFER, batch.eboId);
            org.lwjgl.opengl.GL15C.glBufferData(org.lwjgl.opengl.GL15C.GL_ELEMENT_ARRAY_BUFFER,
                    new int[]{0, 0, 0}, GL_DYNAMIC_DRAW);
        }
        batch.vao.unbindVAO();
        return batch;
    }

    /**
     * 绑定 Program，仅在切换时调用 glUseProgram 并上传程序级静态 uniform
     *
     * @return 是否发生了程序切换
     */
    private boolean bindProgram(Program program) {
        int programId = program.getProgramId();
        if (programId == boundProgram)
            return false;

        glUseProgram(programId);
        boundProgram = programId;
        currentUseTexture = -1;
        lastColorR = Integer.MIN_VALUE;
        lastColorG = Integer.MIN_VALUE;
        lastColorB = Integer.MIN_VALUE;
        lastOpacity = Float.NaN;

        int lightDirLoc = program.getUniformLocation("uLightDir");
        if (lightDirLoc >= 0)
            glUniform3f(lightDirLoc, -0.5f, -1.0f, -0.3f);
        int ambientLoc = program.getUniformLocation("uAmbient");
        if (ambientLoc >= 0)
            glUniform1f(ambientLoc, 0.8f);
        int textureLoc = program.getUniformLocation("uTexture");
        if (textureLoc >= 0)
            glUniform1i(textureLoc, 0);
        return true;
    }

    /**
     * 应用材质状态（纹理/颜色），相同状态不重复设置
     */
    private void applyMaterial(Program program, Texture texture, Farbe color, float opacity) {
        int opacityLoc = program.getUniformLocation("opacity");
        if (opacityLoc >= 0 && (Float.isNaN(lastOpacity) || Math.abs(opacity - lastOpacity) > 1e-4f)) {
            glUniform1f(opacityLoc, opacity);
            lastOpacity = opacity;
        }
        if (texture != null) {
            int textureId = texture.getTextureId();
            if (textureId != boundTexture) {
                glActiveTexture(GL_TEXTURE0);
                glBindTexture(GL_TEXTURE_2D, textureId);
                boundTexture = textureId;
            }
            if (currentUseTexture != 1) {
                int loc = program.getUniformLocation("useTexture");
                if (loc >= 0)
                    glUniform1i(loc, 1);
                currentUseTexture = 1;
            }
        } else {
            if (currentUseTexture != 0) {
                int loc = program.getUniformLocation("useTexture");
                if (loc >= 0)
                    glUniform1i(loc, 0);
                currentUseTexture = 0;
            }
            if (color.r != lastColorR || color.g != lastColorG || color.b != lastColorB) {
                int loc = program.getUniformLocation("baseColor");
                if (loc >= 0)
                    glUniform3f(loc, color.r / 255f, color.g / 255f, color.b / 255f);
                lastColorR = color.r;
                lastColorG = color.g;
                lastColorB = color.b;
            }
        }
    }

    private void uploadMatrix(int location, Matrix4f matrix) {
        if (location < 0)
            return;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer buffer = stack.mallocFloat(16);
            matrix.get(buffer);
            glUniformMatrix4fv(location, false, buffer);
        }
    }

    private void uploadMatrix3(int location, Matrix3f matrix) {
        if (location < 0)
            return;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer buffer = stack.mallocFloat(9);
            matrix.get(buffer);
            glUniformMatrix3fv(location, false, buffer);
        }
    }

    private static int textureId(Texture texture) {
        return texture == null ? 0 : texture.getTextureId();
    }

    /**
     * 同一顶点布局复用的动态合批 GPU 缓冲
     */
    private static final class DynamicBatchBuffers {
        final VAO vao = new VAO();
        final List<VBO> vbos = new ArrayList<>();
        final List<VertexAttribPointer> vaps = new ArrayList<>();
        boolean indexed;
        int eboId;
        private float[][] streamData;
        private int[] indexData;

        float[] getStreamData(int stream, int needed) {
            if (streamData == null)
                streamData = new float[vaps.size()][];
            if (streamData[stream] == null || streamData[stream].length < needed)
                streamData[stream] = new float[needed];
            return streamData[stream];
        }

        int[] getIndexData(int needed) {
            if (indexData == null || indexData.length < needed)
                indexData = new int[needed];
            return indexData;
        }

        void dispose() {
            for (VBO vbo : vbos)
                vbo.deleteVBO();
            if (eboId != 0)
                org.lwjgl.opengl.GL15C.glDeleteBuffers(eboId);
            vao.deleteVAO();
        }
    }
}
