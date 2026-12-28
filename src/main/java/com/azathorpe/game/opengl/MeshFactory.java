package com.azathorpe.game.opengl;

import static org.lwjgl.opengl.GL11C.GL_FLOAT;
import static org.lwjgl.opengl.GL15C.GL_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15C.GL_STATIC_DRAW;

/**
 * 常用共享几何体工厂
 * <p>
 * 工厂返回的 {@link Geometry} 由 {@link GeometryCache} 缓存并统一释放，调用方不要释放。
 */
public final class MeshFactory {
    private static final String QUAD_KEY = "mesh:quad";
    private static final String CIRCLE_KEY = "mesh:circle:32";
    private static final String CUBE_KEY = "mesh:cube";

    private MeshFactory() {
    }

    /**
     * 单位四边形：以原点为中心，范围 [-0.5, 0.5]，带 UV，4 顶点 + 6 索引
     * <p>
     * 顶点属性：location 0 为 vec3 位置，location 1 为 vec2 UV。
     */
    public static Geometry quad() {
        return GeometryCache.getOrCreate(QUAD_KEY, () -> {
            float[] positions = {
                    -0.5f, -0.5f, 0f,
                    0.5f, -0.5f, 0f,
                    0.5f, 0.5f, 0f,
                    -0.5f, 0.5f, 0f
            };
            float[] uvs = {
                    0f, 0f,
                    1f, 0f,
                    1f, 1f,
                    0f, 1f
            };
            int[] indices = {
                    0, 1, 2,
                    0, 2, 3
            };

            Geometry quad = new Geometry(4,
                    new EBO(indices),
                    new VBO(GL_ARRAY_BUFFER, positions, GL_STATIC_DRAW,
                            VertexFormat.position3()),
                    new VBO(GL_ARRAY_BUFFER, uvs, GL_STATIC_DRAW,
                            VertexFormat.texCoord2()));
            quad.setBounds2D(-0.5f, -0.5f, 0.5f, 0.5f);
            return quad;
        });
    }

    /**
     * 单位圆：以原点为中心，半径 0.5，带 UV，用于 2D 圆形物体
     */
    public static Geometry circle() {
        return GeometryCache.getOrCreate(CIRCLE_KEY, () -> {
            int segments = 32;
            float[] positions = new float[(segments + 1) * 3];
            float[] uvs = new float[(segments + 1) * 2];
            // 圆心顶点
            positions[0] = 0f;
            positions[1] = 0f;
            positions[2] = 0f;
            uvs[0] = 0.5f;
            uvs[1] = 0.5f;
            for (int i = 0; i < segments; i++) {
                float angle = (float) (Math.PI * 2.0 * i / segments);
                float x = (float) Math.cos(angle) * 0.5f;
                float y = (float) Math.sin(angle) * 0.5f;
                int vi = i + 1;
                positions[vi * 3] = x;
                positions[vi * 3 + 1] = y;
                positions[vi * 3 + 2] = 0f;
                uvs[vi * 2] = x + 0.5f;
                uvs[vi * 2 + 1] = y + 0.5f;
            }
            int[] indices = new int[segments * 3];
            for (int i = 0; i < segments; i++) {
                int next = (i + 1) % segments + 1;
                indices[i * 3] = 0;
                indices[i * 3 + 1] = i + 1;
                indices[i * 3 + 2] = next;
            }
            Geometry circle = new Geometry(segments + 1,
                    new EBO(indices),
                    new VBO(GL_ARRAY_BUFFER, positions, GL_STATIC_DRAW, VertexFormat.position3()),
                    new VBO(GL_ARRAY_BUFFER, uvs, GL_STATIC_DRAW, VertexFormat.texCoord2()));
            circle.setBounds2D(-0.5f, -0.5f, 0.5f, 0.5f);
            circle.setBounds3D(-0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f);
            return circle;
        });
    }

    /**
     * 单位立方体：以原点为中心，范围 [-0.5, 0.5]，带 UV 与法线
     */
    public static Geometry cube() {
        return GeometryCache.getOrCreate(CUBE_KEY, () -> {
            float[] positions = new float[24 * 3];
            float[] uvs = new float[24 * 2];
            float[] normals = new float[24 * 3];
            int[] indices = new int[36];

            // 每个面独立 4 个顶点，保证法线与 UV 正确
            float[][] faceNormals = {
                    {0f, 0f, 1f}, {0f, 0f, -1f},
                    {1f, 0f, 0f}, {-1f, 0f, 0f},
                    {0f, 1f, 0f}, {0f, -1f, 0f}
            };
            float[][][] faceCorners = {
                    {{-0.5f, -0.5f, 0.5f}, {0.5f, -0.5f, 0.5f}, {0.5f, 0.5f, 0.5f}, {-0.5f, 0.5f, 0.5f}},
                    {{0.5f, -0.5f, -0.5f}, {-0.5f, -0.5f, -0.5f}, {-0.5f, 0.5f, -0.5f}, {0.5f, 0.5f, -0.5f}},
                    {{0.5f, -0.5f, 0.5f}, {0.5f, -0.5f, -0.5f}, {0.5f, 0.5f, -0.5f}, {0.5f, 0.5f, 0.5f}},
                    {{-0.5f, -0.5f, -0.5f}, {-0.5f, -0.5f, 0.5f}, {-0.5f, 0.5f, 0.5f}, {-0.5f, 0.5f, -0.5f}},
                    {{-0.5f, 0.5f, 0.5f}, {0.5f, 0.5f, 0.5f}, {0.5f, 0.5f, -0.5f}, {-0.5f, 0.5f, -0.5f}},
                    {{-0.5f, -0.5f, -0.5f}, {0.5f, -0.5f, -0.5f}, {0.5f, -0.5f, 0.5f}, {-0.5f, -0.5f, 0.5f}}
            };
            float[] faceU = {0f, 1f, 1f, 0f};
            float[] faceV = {0f, 0f, 1f, 1f};

            int v = 0;
            int idx = 0;
            for (int f = 0; f < 6; f++) {
                int base = v;
                for (int c = 0; c < 4; c++) {
                    positions[v * 3] = faceCorners[f][c][0];
                    positions[v * 3 + 1] = faceCorners[f][c][1];
                    positions[v * 3 + 2] = faceCorners[f][c][2];
                    uvs[v * 2] = faceU[c];
                    uvs[v * 2 + 1] = faceV[c];
                    normals[v * 3] = faceNormals[f][0];
                    normals[v * 3 + 1] = faceNormals[f][1];
                    normals[v * 3 + 2] = faceNormals[f][2];
                    v++;
                }
                indices[idx++] = base;
                indices[idx++] = base + 1;
                indices[idx++] = base + 2;
                indices[idx++] = base;
                indices[idx++] = base + 2;
                indices[idx++] = base + 3;
            }

            Geometry cube = new Geometry(24,
                    new EBO(indices),
                    new VBO(GL_ARRAY_BUFFER, positions, GL_STATIC_DRAW, VertexFormat.position3()),
                    new VBO(GL_ARRAY_BUFFER, uvs, GL_STATIC_DRAW, VertexFormat.texCoord2()),
                    new VBO(GL_ARRAY_BUFFER, normals, GL_STATIC_DRAW, VertexFormat.normal3()));
            cube.setBounds3D(-0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f);
            return cube;
        });
    }

    /**
     * 释放全部共享几何体（通常在程序退出时调用）
     */
    public static void disposeShared() {
        GeometryCache.disposeAll();
    }
}
