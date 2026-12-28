package com.azathorpe.game.manage.game;

import com.azathorpe.game.gameobj.components.base.Material;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.opengl.Geometry;
import com.azathorpe.game.opengl.VBO;
import com.azathorpe.game.opengl.VertexAttribPointer;
import com.azathorpe.game.opengl.shader.Program;
import com.azathorpe.game.opengl.shader.Texture;
import com.azathorpe.utils.struct.color.Farbe;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;

import java.nio.FloatBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;

import static org.lwjgl.opengl.GL11C.*;
import static org.lwjgl.opengl.GL13C.GL_TEXTURE0;
import static org.lwjgl.opengl.GL13C.glActiveTexture;
import static org.lwjgl.opengl.GL20C.*;

/**
 * 场景渲染队列
 * <p>
 * 收集待渲染物体，按 Program → Texture → Geometry 排序减少状态切换；
 * 对相同 Program/Texture/Geometry 且 Program 提供实例化变体的多个物体走 GPU 实例化绘制。
 */
class RenderQueue {
    // 每个实例的数据布局：mat4 model（16 float）+ vec3 color（3 float）
    private static final int INSTANCE_FLOATS = 19;
    private static final int INSTANCE_STRIDE = INSTANCE_FLOATS * Float.BYTES;
    private static final VertexAttribPointer[] INSTANCE_ATTRIBS = {
            new VertexAttribPointer(2, 4, GL_FLOAT, false, INSTANCE_STRIDE, 0, 1),
            new VertexAttribPointer(3, 4, GL_FLOAT, false, INSTANCE_STRIDE, 16, 1),
            new VertexAttribPointer(4, 4, GL_FLOAT, false, INSTANCE_STRIDE, 32, 1),
            new VertexAttribPointer(5, 4, GL_FLOAT, false, INSTANCE_STRIDE, 48, 1),
            new VertexAttribPointer(6, 3, GL_FLOAT, false, INSTANCE_STRIDE, 64, 1)
    };

    private static final Comparator<RenderItem> SORT_ORDER = Comparator
            .comparingInt((RenderItem item) -> item.program.getProgramId())
            .thenComparingInt(item -> item.texture == null ? 0 : item.texture.getTextureId())
            .thenComparingInt(item -> item.geometry.getVaoId());

    private final List<RenderItem> items = new ArrayList<>();
    private final Deque<RenderItem> pool = new ArrayDeque<>();
    private final Vector4f tempCorner = new Vector4f();

    private Matrix4f viewProjection;
    private float[] instanceData = new float[INSTANCE_FLOATS * 64];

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
            int vaoId = first.geometry.getVaoId();

            int end = i + 1;
            while (end < size) {
                RenderItem next = items.get(end);
                if (next.program.getProgramId() != programId
                        || textureId(next.texture) != textureId
                        || next.geometry.getVaoId() != vaoId)
                    break;
                end++;
            }

            int count = end - i;
            Program instancedProgram = first.program.getInstancedVariant();
            if (count > 1 && instancedProgram != null) {
                drawInstancedGroup(i, count, first.geometry, instancedProgram, first.texture);
            } else {
                for (int k = i; k < end; k++)
                    drawItem(items.get(k));
            }
            i = end;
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

        int floatsNeeded = count * INSTANCE_FLOATS;
        if (instanceData.length < floatsNeeded)
            instanceData = new float[floatsNeeded * 2];
        for (int k = 0; k < count; k++) {
            RenderItem item = items.get(start + k);
            int offset = k * INSTANCE_FLOATS;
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
}
