package com.azathorpe.game.manage.game;

import com.azathorpe.game.gameobj.components.base.Material;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.opengl.Geometry;
import com.azathorpe.game.opengl.VAO;
import com.azathorpe.game.opengl.VBO;
import com.azathorpe.game.opengl.VertexAttribPointer;
import com.azathorpe.game.opengl.VertexFormat;
import com.azathorpe.game.opengl.shader.Program;
import com.azathorpe.game.opengl.shader.Texture;
import com.azathorpe.utils.struct.color.Farbe;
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

    private final List<RenderItem> items = new ArrayList<>();
    private final Deque<RenderItem> pool = new ArrayDeque<>();
    private final Vector4f tempCorner = new Vector4f();
    private final Vector3f tempPosition = new Vector3f();
    private final Map<String, DynamicBatchBuffers> dynamicBatches = new HashMap<>();

    private Matrix4f viewProjection;
    private float[] instanceData = new float[VertexFormat.INSTANCE_FLOATS * 64];

    // 单次 flush 内的 GL 状态缓存
    private int boundProgram = -1;
    private int boundTexture = -1;
    private int currentUseTexture = -1;
    private int lastColorR = Integer.MIN_VALUE;
    private int lastColorG = Integer.MIN_VALUE;
    private int lastColorB = Integer.MIN_VALUE;

    /**
     * 开始一帧收集
     *
     * @param viewProjection 整个场景共用的 view-projection 矩阵
     */
    void begin(Matrix4f viewProjection) {
        for (RenderItem item : items)
            pool.push(item);
        items.clear();
        this.viewProjection = viewProjection;
    }

    /**
     * 提交一个物体，若在视锥外则直接丢弃
     */
    void submit(Transform transform, Geometry geometry, Material material) {
        RenderItem item = pool.isEmpty() ? new RenderItem() : pool.pop();
        transform.getModel(item.model);

        if (geometry.hasBounds2D() && isCulled(item.model, geometry)) {
            pool.push(item);
            return;
        }

        item.geometry = geometry;
        item.program = material.getProgram();
        item.texture = material.getTexture();
        item.color = material.getDefaultFarbe();
        items.add(item);
    }

    /**
     * 排序并绘制所有已提交物体
     */
    void flush() {
        if (items.isEmpty())
            return;

        prepareBatchKeys();
        items.sort(SORT_ORDER);

        boundProgram = -1;
        boundTexture = -1;
        currentUseTexture = -1;
        lastColorR = Integer.MIN_VALUE;
        lastColorG = Integer.MIN_VALUE;
        lastColorB = Integer.MIN_VALUE;

        int i = 0;
        int size = items.size();
        while (i < size) {
            RenderItem first = items.get(i);
            int programId = first.program.getProgramId();
            int textureId = textureId(first.texture);

            int blockEnd = i + 1;
            while (blockEnd < size) {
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
     * 动态合批条件：无 MODEL uniform、无 EBO、每个 VBO 只含一个紧密排列的 float 属性且保留 CPU 数据
     */
    private boolean canDynamicBatch(RenderItem item) {
        Program program = item.program;
        if (program.getUniformLocation("MODEL") >= 0)
            return false;

        Geometry geometry = item.geometry;
        if (geometry.getEbo() != null || geometry.getVbos().isEmpty())
            return false;

        boolean hasPosition = false;
        for (VBO vbo : geometry.getVbos()) {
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
            if (data.length % vap.getSize() != 0)
                return false;
            if (vap.getIndex() == VertexFormat.POSITION && vap.getSize() >= 3)
                hasPosition = true;
        }
        return hasPosition;
    }

    private String computeLayoutKey(Geometry geometry) {
        StringBuilder sb = new StringBuilder();
        sb.append(geometry.getPrimitive());
        for (VBO vbo : geometry.getVbos()) {
            VertexAttribPointer vap = vbo.getVap().get(0);
            sb.append('|').append(vap.getIndex()).append(',').append(vap.getSize());
        }
        return sb.toString();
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
        applyMaterial(program, item.texture, item.color);

        item.mvp.set(viewProjection).mul(item.model);
        uploadMatrix(program.getUniformLocation("MVP"), item.mvp);
        uploadMatrix(program.getUniformLocation("MODEL"), item.model);

        item.geometry.draw();
    }

    private void drawInstancedGroup(int start, int count, Geometry geometry,
                                    Program instancedProgram, Texture texture) {
        if (bindProgram(instancedProgram))
            uploadMatrix(instancedProgram.getUniformLocation("MVP"), viewProjection);
        applyMaterial(instancedProgram, texture, items.get(start).color);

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
        applyMaterial(program, first.texture, first.color);
        uploadMatrix(program.getUniformLocation("MVP"), viewProjection);

        int totalVertices = 0;
        for (int k = 0; k < count; k++)
            totalVertices += items.get(start + k).geometry.getVertexCount();
        if (totalVertices == 0)
            return;

        for (int stream = 0; stream < batch.vaps.size(); stream++) {
            VertexAttribPointer vap = batch.vaps.get(stream);
            int components = vap.getSize();
            boolean isPosition = vap.getIndex() == VertexFormat.POSITION;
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
                } else {
                    int floats = vertexCount * components;
                    System.arraycopy(src, 0, out, offset, floats);
                    offset += floats;
                }
            }
            batch.vbos.get(stream).updateData(out, totalVertices * components);
        }

        batch.vao.bindVAO();
        glDrawArrays(firstGeometry.getPrimitive(), 0, totalVertices);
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
    private void applyMaterial(Program program, Texture texture, Farbe color) {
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
                    glUniform3f(loc, color.r, color.g, color.b);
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
        private float[][] streamData;

        float[] getStreamData(int stream, int needed) {
            if (streamData == null)
                streamData = new float[vaps.size()][];
            if (streamData[stream] == null || streamData[stream].length < needed)
                streamData[stream] = new float[needed];
            return streamData[stream];
        }

        void dispose() {
            for (VBO vbo : vbos)
                vbo.deleteVBO();
            vao.deleteVAO();
        }
    }
}
