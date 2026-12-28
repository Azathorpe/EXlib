package com.azathorpe.game.system.ui;

import com.azathorpe.game.opengl.shader.Texture;
import com.azathorpe.utils.io.Resources;
import com.azathorpe.utils.struct.color.FarbeN;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;

import java.nio.FloatBuffer;

import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL13.*;
import static org.lwjgl.opengl.GL15.*;
import static org.lwjgl.opengl.GL20.*;
import static org.lwjgl.opengl.GL30.*;

/**
 * UI 合批渲染器：按提交顺序收集 quad，相邻同纹理合并为一批；
 * 纹理切换或缓冲区满时立即 flush，保证绘制层级顺序与提交顺序一致。
 * 顶点格式：x, y, u, v, r, g, b, a（8 float）
 */
public class UIRenderer {
    private static final int FLOATS_PER_VERTEX = 8;

    private final Matrix4f projection = new Matrix4f();
    private int vao, vbo, program;
    private int uProjectionLoc, uTextureLoc;
    private final int maxVertices = 4096;
    private final float[] vertexData = new float[maxVertices * FLOATS_PER_VERTEX];
    private FloatBuffer uploadBuffer;
    private int batchTex = -1;
    private int batchVertexCount = 0;
    private int whiteTex;   // 1x1 白色纹理
    private int viewportWidth, viewportHeight;
    // 裁剪矩形栈（屏幕像素坐标，OpenGL 左下角原点）
    private final int[][] clipStack = new int[16][4];
    private int clipDepth = 0;

    public void init(int width, int height) {
        resize(width, height);
        whiteTex = createWhiteTexture();
        uploadBuffer = BufferUtils.createFloatBuffer(maxVertices * FLOATS_PER_VERTEX);

        // VAO/VBO
        vao = glGenVertexArrays();
        vbo = glGenBuffers();
        glBindVertexArray(vao);
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        glBufferData(GL_ARRAY_BUFFER, (long) maxVertices * FLOATS_PER_VERTEX * Float.BYTES, GL_DYNAMIC_DRAW);

        int stride = FLOATS_PER_VERTEX * Float.BYTES;
        glVertexAttribPointer(0, 2, GL_FLOAT, false, stride, 0);                 // 位置
        glEnableVertexAttribArray(0);
        glVertexAttribPointer(1, 2, GL_FLOAT, false, stride, 2 * Float.BYTES);   // UV
        glEnableVertexAttribArray(1);
        glVertexAttribPointer(2, 4, GL_FLOAT, false, stride, 4 * Float.BYTES);   // 颜色
        glEnableVertexAttribArray(2);

        glBindVertexArray(0);
        glBindBuffer(GL_ARRAY_BUFFER, 0);

        program = glCreateProgram();

        // 顶点着色器
        int vertex = glCreateShader(GL_VERTEX_SHADER);
        glAttachShader(program, vertex);
        glShaderSource(vertex, Resources.readText("VertexShader/ui.vertex.GLSL"));
        glCompileShader(vertex);
        if (glGetShaderi(vertex, GL_COMPILE_STATUS) == GL_FALSE)
            throw new RuntimeException("UI vertex shader failed:\n" + glGetShaderInfoLog(vertex));

        int frag = glCreateShader(GL_FRAGMENT_SHADER);
        glAttachShader(program, frag);
        glShaderSource(frag, Resources.readText("FragmentShader/ui.frag.GLSL"));
        glCompileShader(frag);
        if (glGetShaderi(frag, GL_COMPILE_STATUS) == GL_FALSE)
            throw new RuntimeException("UI fragment shader failed:\n" + glGetShaderInfoLog(frag));

        glLinkProgram(program);
        if (glGetProgrami(program, GL_LINK_STATUS) == GL_FALSE)
            throw new RuntimeException("UI program link failed:\n" + glGetProgramInfoLog(program));
        glDeleteShader(vertex);
        glDeleteShader(frag);

        uProjectionLoc = glGetUniformLocation(program, "uProjection");
        uTextureLoc = glGetUniformLocation(program, "uTexture");
    }

    public void resize(int width, int height) {
        viewportWidth = width;
        viewportHeight = height;
        projection.identity().ortho(0, width, height, 0, -1, 1);   // y 翻转
    }

    public void begin() {
        batchTex = -1;
        batchVertexCount = 0;
        clipDepth = 0;

        glDisable(GL_DEPTH_TEST);
        glDisable(GL_SCISSOR_TEST);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);

        glUseProgram(program);
        try (var stack = org.lwjgl.system.MemoryStack.stackPush()) {
            var buf = stack.mallocFloat(16);
            projection.get(buf);
            glUniformMatrix4fv(uProjectionLoc, false, buf);
        }
        glUniform1i(uTextureLoc, 0);

        glBindVertexArray(vao);
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
    }

    private int createWhiteTexture() {
        int tex = glGenTextures();
        glBindTexture(GL_TEXTURE_2D, tex);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
        java.nio.ByteBuffer white = org.lwjgl.BufferUtils.createByteBuffer(4);
        white.put((byte) 255).put((byte) 255).put((byte) 255).put((byte) 255).flip();
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, 1, 1, 0, GL_RGBA, GL_UNSIGNED_BYTE, white);
        glBindTexture(GL_TEXTURE_2D, 0);
        return tex;
    }

    /**
     * 纯色矩形：用白色纹理 + tint
     */
    public void drawColorQuad(float x, float y, float w, float h, FarbeN color) {
        drawQuadByTexId(whiteTex, x, y, w, h, 0, 0, 1, 1, color);
    }

    /**
     * 开启一个逻辑坐标裁剪区域（与当前裁剪区域自动求交）
     */
    public void pushClip(float x, float y, float w, float h) {
        flush();
        int left = Math.round(x);
        int top = Math.round(y);
        int right = Math.round(x + w);
        int bottom = Math.round(y + h);
        left = Math.max(0, Math.min(viewportWidth, left));
        right = Math.max(0, Math.min(viewportWidth, right));
        top = Math.max(0, Math.min(viewportHeight, top));
        bottom = Math.max(0, Math.min(viewportHeight, bottom));
        int sx = left;
        int sy = viewportHeight - bottom;
        int sw = Math.max(0, right - left);
        int sh = Math.max(0, bottom - top);
        if (clipDepth > 0) {
            int[] parent = clipStack[clipDepth - 1];
            int px0 = parent[0], py0 = parent[1];
            int px1 = px0 + parent[2], py1 = py0 + parent[3];
            int nx0 = Math.max(px0, sx);
            int ny0 = Math.max(py0, sy);
            int nx1 = Math.min(px1, sx + sw);
            int ny1 = Math.min(py1, sy + sh);
            sx = nx0;
            sy = ny0;
            sw = Math.max(0, nx1 - nx0);
            sh = Math.max(0, ny1 - ny0);
        }
        if (clipDepth >= clipStack.length)
            return;
        clipStack[clipDepth][0] = sx;
        clipStack[clipDepth][1] = sy;
        clipStack[clipDepth][2] = sw;
        clipStack[clipDepth][3] = sh;
        clipDepth++;
        glEnable(GL_SCISSOR_TEST);
        glScissor(sx, sy, sw, sh);
    }

    /**
     * 结束最近一次裁剪区域
     */
    public void popClip() {
        if (clipDepth <= 0)
            return;
        flush();
        clipDepth--;
        if (clipDepth == 0) {
            glDisable(GL_SCISSOR_TEST);
        } else {
            int[] rect = clipStack[clipDepth - 1];
            glScissor(rect[0], rect[1], rect[2], rect[3]);
        }
    }

    private void drawQuadByTexId(int texId, float x, float y, float w, float h,
                                 float u0, float v0, float u1, float v1, FarbeN color) {
        if (texId != batchTex) {
            flush();
            batchTex = texId;
        }
        if (batchVertexCount + 6 > maxVertices) {
            flush();   // 保持 batchTex 不变，后续顶点进入新批次
        }

        int off = batchVertexCount * FLOATS_PER_VERTEX;
        putVertex(off, x, y, u0, v1, color); off += FLOATS_PER_VERTEX;
        putVertex(off, x + w, y, u1, v1, color); off += FLOATS_PER_VERTEX;
        putVertex(off, x, y + h, u0, v0, color); off += FLOATS_PER_VERTEX;
        putVertex(off, x + w, y, u1, v1, color); off += FLOATS_PER_VERTEX;
        putVertex(off, x + w, y + h, u1, v0, color); off += FLOATS_PER_VERTEX;
        putVertex(off, x, y + h, u0, v0, color);
        batchVertexCount += 6;
    }

    public void drawQuadById(int texId, float x, float y, float w, float h,
                             float u0, float v0, float u1, float v1, FarbeN color) {
        drawQuadByTexId(texId, x, y, w, h, u0, v0, u1, v1, color);
    }

    public void drawQuad(Texture tex, float x, float y, float w, float h,
                         float u0, float v0, float u1, float v1, FarbeN color) {
        if (tex == null) return;
        drawQuadByTexId(tex.getTextureId(), x, y, w, h, u0, v0, u1, v1, color);
    }

    private void putVertex(int offset, float x, float y, float u, float v, @NotNull FarbeN c) {
        vertexData[offset] = x;
        vertexData[offset + 1] = y;
        vertexData[offset + 2] = u;
        vertexData[offset + 3] = v;
        vertexData[offset + 4] = c.r;
        vertexData[offset + 5] = c.g;
        vertexData[offset + 6] = c.b;
        vertexData[offset + 7] = c.a;
    }

    private void flush() {
        if (batchVertexCount == 0) return;

        int floats = batchVertexCount * FLOATS_PER_VERTEX;
        uploadBuffer.clear();
        uploadBuffer.put(vertexData, 0, floats).flip();

        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, batchTex);
        glBufferSubData(GL_ARRAY_BUFFER, 0, uploadBuffer);
        glDrawArrays(GL_TRIANGLES, 0, batchVertexCount);

        batchVertexCount = 0;
    }

    public void end() {
        flush();
        batchTex = -1;
        clipDepth = 0;
        glDisable(GL_SCISSOR_TEST);

        glBindVertexArray(0);
        glBindBuffer(GL_ARRAY_BUFFER, 0);
        glBindTexture(GL_TEXTURE_2D, 0);

        glDisable(GL_BLEND);
        glEnable(GL_DEPTH_TEST);
    }

    public void dispose() {
        if (vao != 0) {
            glDeleteVertexArrays(vao);
            vao = 0;
        }
        if (vbo != 0) {
            glDeleteBuffers(vbo);
            vbo = 0;
        }
        if (program != 0) {
            glDeleteProgram(program);
            program = 0;
        }
        if (whiteTex != 0) {
            glDeleteTextures(whiteTex);
            whiteTex = 0;
        }
    }

    public Matrix4f getProjection() {
        return projection;
    }
}
