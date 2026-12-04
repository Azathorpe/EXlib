package com.azathorpe.game.system.ui;

import com.azathorpe.game.manage.Prefab;
import com.azathorpe.game.opengl.shader.Texture;
import com.azathorpe.utils.struct.color.Farbe;
import com.azathorpe.utils.struct.color.FarbeN;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL13.*;
import static org.lwjgl.opengl.GL15.*;
import static org.lwjgl.opengl.GL20.*;
import static org.lwjgl.opengl.GL20C.glAttachShader;
import static org.lwjgl.opengl.GL20C.glCompileShader;
import static org.lwjgl.opengl.GL20C.glShaderSource;
import static org.lwjgl.opengl.GL30.*;

/**
 * UI 合批渲染器：按纹理分组，同纹理一次 draw。
 * 顶点格式：x, y, u, v, r, g, b, a（8 float）
 */
public class UIRenderer {
    private static final int FLOATS_PER_VERTEX = 8;

    private final Matrix4f projection = new Matrix4f();
    private int vao, vbo, program;
    private int uProjectionLoc, uTextureLoc;
    private int maxVertices = 4096;
    private float[] vertexBuffer = new float[maxVertices * FLOATS_PER_VERTEX];
    private int vertexCount = 0;
    private int whiteTex;   // 1x1 白色纹理


    // 按纹理分组：纹理ID → 顶点列表
    private final Map<Integer, List<Float>> batches = new HashMap<>();

    public void init(int width, int height) {
        resize(width, height);
        whiteTex = createWhiteTexture();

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

        try {
            // 顶点着色器
            int vertex = glCreateShader(GL_VERTEX_SHADER);
            glAttachShader(program, vertex);
            // FIXME: 这里不能用绝对路径的
            glShaderSource(vertex, Files.readString(Path.of("/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/resources/VertexShader/ui.vertex.GLSL")));
            glCompileShader(vertex);
            if (glGetShaderi(vertex, GL_COMPILE_STATUS) == GL_FALSE)
                throw new RuntimeException("UI vertex shader failed:\n" + glGetShaderInfoLog(vertex));

            int frag = glCreateShader(GL_FRAGMENT_SHADER);
            glAttachShader(program, frag);
            // FIXME: 这里不能用绝对路径的
            glShaderSource(frag, Files.readString(Path.of("/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/resources/FragmentShader/ui.frag.GLSL")));
            glCompileShader(frag);
            if (glGetShaderi(frag, GL_COMPILE_STATUS) == GL_FALSE)
                throw new RuntimeException("UI vertex shader failed:\n" + glGetShaderInfoLog(vertex));

            glLinkProgram(program);
            if (glGetProgrami(program, GL_LINK_STATUS) == GL_FALSE)
                throw new RuntimeException("UI program link failed:\n" + glGetProgramInfoLog(program));
            glDeleteShader(vertex);
            glDeleteShader(frag);

            uProjectionLoc = glGetUniformLocation(program, "uProjection");
            uTextureLoc = glGetUniformLocation(program, "uTexture");
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public void resize(int width, int height) {
        projection.identity().ortho(0, width, height, 0, -1, 1);   // y 翻转
    }

    public void begin() {
        batches.clear();
        glDisable(GL_DEPTH_TEST);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);

        glUseProgram(program);
        try (var stack = org.lwjgl.system.MemoryStack.stackPush()) {
            var buf = stack.mallocFloat(16);
            projection.get(buf);
            glUniformMatrix4fv(uProjectionLoc, false, buf);
        }
        glUniform1i(uTextureLoc, 0);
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

    // 把 drawQuad 内部拆出按 texId 加顶点
    private void drawQuadByTexId(int texId, float x, float y, float w, float h,
                                 float u0, float v0, float u1, float v1, FarbeN color) {
        List<Float> verts = batches.computeIfAbsent(texId, k -> new ArrayList<>());
        addVertex(verts, x, y, u0, v1, color);
        addVertex(verts, x + w, y, u1, v1, color);
        addVertex(verts, x, y + h, u0, v0, color);
        addVertex(verts, x + w, y, u1, v1, color);
        addVertex(verts, x + w, y + h, u1, v0, color);
        addVertex(verts, x, y + h, u0, v0, color);
    }

    public void drawQuadById(int texId, float x, float y, float w, float h,
                             float u0, float v0, float u1, float v1, FarbeN color) {
        List<Float> verts = batches.computeIfAbsent(texId, k -> new ArrayList<>());
        addVertex(verts, x,     y,     u0, v1, color);
        addVertex(verts, x + w, y,     u1, v1, color);
        addVertex(verts, x,     y + h, u0, v0, color);
        addVertex(verts, x + w, y,     u1, v1, color);
        addVertex(verts, x + w, y + h, u1, v0, color);
        addVertex(verts, x,     y + h, u0, v0, color);
    }

    // 原 drawQuad 改成委托
    public void drawQuad(Texture tex, float x, float y, float w, float h,
                         float u0, float v0, float u1, float v1, FarbeN color) {
        if (tex == null) return;
        drawQuadByTexId(tex.getTextureId(), x, y, w, h, u0, v0, u1, v1, color);
    }

    private void addVertex(@NotNull List<Float> list, float x, float y, float u, float v, @NotNull FarbeN c) {
        list.add(x);
        list.add(y);
        list.add(u);
        list.add(v);
        list.add(c.r);
        list.add(c.g);
        list.add(c.b);
        list.add(c.a);
    }

    public void end() {
        // 按纹理批次 draw
        for (var entry : batches.entrySet()) {
            int texId = entry.getKey();
            List<Float> verts = entry.getValue();
            if (verts.isEmpty()) continue;

            float[] arr = new float[verts.size()];
            for (int i = 0; i < arr.length; i++) arr[i] = verts.get(i);

            glActiveTexture(GL_TEXTURE0);
            glBindTexture(GL_TEXTURE_2D, texId);

            glBindVertexArray(vao);
            glBindBuffer(GL_ARRAY_BUFFER, vbo);
            glBufferSubData(GL_ARRAY_BUFFER, 0, arr);
            glDrawArrays(GL_TRIANGLES, 0, arr.length / FLOATS_PER_VERTEX);
            glBindVertexArray(0);
        }
        batches.clear();

        glDisable(GL_BLEND);
        glEnable(GL_DEPTH_TEST);
    }

    public Matrix4f getProjection() {
        return projection;
    }
}