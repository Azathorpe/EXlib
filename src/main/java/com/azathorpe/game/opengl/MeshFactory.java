package com.azathorpe.game.opengl;

import static org.lwjgl.opengl.GL11C.GL_FLOAT;
import static org.lwjgl.opengl.GL11C.GL_LINES;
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
        return GeometryCache.getOrCreate(CUBE_KEY, () -> buildBoxGeometry(1f, 1f, 1f));
    }

    /**
     * 参数化长方体：以原点为中心，带 UV 与法线
     */
    public static Geometry box(float width, float height, float depth) {
        if (width <= 0f || height <= 0f || depth <= 0f)
            throw new IllegalArgumentException("Box dimensions must be positive");
        String key = "mesh:box:" + width + ":" + height + ":" + depth;
        return GeometryCache.getOrCreate(key, () -> buildBoxGeometry(width, height, depth));
    }

    /**
     * 单位 XZ 平面（水平地面）：位于 y=0，范围 [-0.5, 0.5]，带 UV 与 +Y 法线
     */
    public static Geometry planeXZ() {
        return planeXZ(1f, 1f);
    }

    /**
     * 参数化 XZ 平面（水平地面）：以原点为中心，位于 y=0，带 UV 与 +Y 法线
     */
    public static Geometry planeXZ(float width, float depth) {
        if (width <= 0f || depth <= 0f)
            throw new IllegalArgumentException("Plane dimensions must be positive");
        String key = "mesh:planexz:" + width + ":" + depth;
        return GeometryCache.getOrCreate(key, () -> {
            float hx = width * 0.5f;
            float hz = depth * 0.5f;
            float[] positions = {
                    -hx, 0f, -hz,
                    -hx, 0f, hz,
                    hx, 0f, hz,
                    hx, 0f, -hz
            };
            float[] uvs = {
                    0f, 0f,
                    0f, 1f,
                    1f, 1f,
                    1f, 0f
            };
            float[] normals = {
                    0f, 1f, 0f,
                    0f, 1f, 0f,
                    0f, 1f, 0f,
                    0f, 1f, 0f
            };
            int[] indices = {
                    0, 1, 2,
                    0, 2, 3
            };
            Geometry plane = new Geometry(4,
                    new EBO(indices),
                    new VBO(GL_ARRAY_BUFFER, positions, GL_STATIC_DRAW, VertexFormat.position3()),
                    new VBO(GL_ARRAY_BUFFER, uvs, GL_STATIC_DRAW, VertexFormat.texCoord2()),
                    new VBO(GL_ARRAY_BUFFER, normals, GL_STATIC_DRAW, VertexFormat.normal3()));
            plane.setBounds3D(-hx, 0f, -hz, hx, 0f, hz);
            return plane;
        });
    }

    /**
     * 水平网格线（XZ 平面，GL_LINES），divisions 同时作为 X/Z 方向分段数
     */
    public static Geometry grid(float width, float depth, int divisions) {
        return grid(width, depth, divisions, divisions);
    }

    /**
     * 水平网格线（XZ 平面，GL_LINES），带位置属性（location 0）
     */
    public static Geometry grid(float width, float depth, int xDivisions, int zDivisions) {
        if (width <= 0f || depth <= 0f)
            throw new IllegalArgumentException("Grid dimensions must be positive");
        if (xDivisions < 1 || zDivisions < 1)
            throw new IllegalArgumentException("Grid divisions must be >= 1");
        String key = "mesh:grid:" + width + ":" + depth + ":" + xDivisions + ":" + zDivisions;
        return GeometryCache.getOrCreate(key, () -> {
            int vertexCount = (zDivisions + 1) * 2 + (xDivisions + 1) * 2;
            float[] positions = new float[vertexCount * 3];
            int p = 0;
            float hx = width * 0.5f;
            float hz = depth * 0.5f;
            // 沿 X 方向的线
            for (int i = 0; i <= zDivisions; i++) {
                float z = -hz + depth * i / zDivisions;
                positions[p++] = -hx;
                positions[p++] = 0f;
                positions[p++] = z;
                positions[p++] = hx;
                positions[p++] = 0f;
                positions[p++] = z;
            }
            // 沿 Z 方向的线
            for (int i = 0; i <= xDivisions; i++) {
                float x = -hx + width * i / xDivisions;
                positions[p++] = x;
                positions[p++] = 0f;
                positions[p++] = -hz;
                positions[p++] = x;
                positions[p++] = 0f;
                positions[p++] = hz;
            }
            Geometry grid = new Geometry(vertexCount,
                    new VBO(GL_ARRAY_BUFFER, positions, GL_STATIC_DRAW, VertexFormat.position3()));
            grid.setPrimitive(GL_LINES);
            grid.setBounds3D(-hx, 0f, -hz, hx, 0f, hz);
            return grid;
        });
    }

    /**
     * 沿 3D 折线生成水平带状的 ribbon/轨道网格（顶点格式：位置 + UV + 法线）
     * <p>
     * points 为紧密排列的 x,y,z 三元组（至少 2 个点），width 为带宽。
     * 与缓存几何体不同，返回的 Geometry 为独立实例，由调用方负责释放
     * （例如使用 {@code new Mesh(geometry, true)}）。
     */
    public static Geometry ribbon(float[] points, float width) {
        if (points == null || points.length < 6 || points.length % 3 != 0)
            throw new IllegalArgumentException("Ribbon requires at least 2 3D points (x,y,z)");
        if (width <= 0f)
            throw new IllegalArgumentException("Ribbon width must be positive");

        int pointCount = points.length / 3;
        int vertexCount = pointCount * 2;
        float[] positions = new float[vertexCount * 3];
        float[] uvs = new float[vertexCount * 2];
        float[] normals = new float[vertexCount * 3];
        int[] indices = new int[(pointCount - 1) * 6];
        float halfWidth = width * 0.5f;

        float lastDirX = 0f;
        float lastDirZ = 1f;
        float accumulated = 0f;
        float prevX = 0f, prevY = 0f, prevZ = 0f;
        float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY,
                minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY,
                maxZ = Float.NEGATIVE_INFINITY;

        for (int i = 0; i < pointCount; i++) {
            float x = points[i * 3];
            float y = points[i * 3 + 1];
            float z = points[i * 3 + 2];

            float tx, ty, tz;
            if (i == 0) {
                tx = points[3] - x;
                ty = points[4] - y;
                tz = points[5] - z;
            } else if (i == pointCount - 1) {
                tx = x - points[(i - 1) * 3];
                ty = y - points[(i - 1) * 3 + 1];
                tz = z - points[(i - 1) * 3 + 2];
            } else {
                tx = points[(i + 1) * 3] - points[(i - 1) * 3];
                ty = points[(i + 1) * 3 + 1] - points[(i - 1) * 3 + 1];
                tz = points[(i + 1) * 3 + 2] - points[(i - 1) * 3 + 2];
            }
            float horizontalLen = (float) Math.sqrt(tx * tx + tz * tz);
            if (horizontalLen > 1e-6f) {
                lastDirX = tx / horizontalLen;
                lastDirZ = tz / horizontalLen;
            }
            float tLen = (float) Math.sqrt(tx * tx + ty * ty + tz * tz);
            float ntx = tLen > 1e-6f ? tx / tLen : lastDirX;
            float nty = tLen > 1e-6f ? ty / tLen : 0f;
            float ntz = tLen > 1e-6f ? tz / tLen : lastDirZ;
            // 水平方向垂直于路径的宽度轴
            float wx = -lastDirZ;
            float wz = lastDirX;
            float px = wx * halfWidth;
            float pz = wz * halfWidth;
            // 法线 = 宽度轴 × 3D 切线
            float nx = -wz * nty;
            float ny = wz * ntx - wx * ntz;
            float nz = wx * nty;
            float nLen = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (nLen > 1e-6f) {
                nx /= nLen;
                ny /= nLen;
                nz /= nLen;
            } else {
                nx = 0f;
                ny = 1f;
                nz = 0f;
            }

            if (i > 0) {
                float dx = x - prevX, dy = y - prevY, dz = z - prevZ;
                accumulated += (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            }
            prevX = x;
            prevY = y;
            prevZ = z;

            int v = i * 2;
            setVertex(positions, v, x + px, y, z + pz);
            setVertex(positions, v + 1, x - px, y, z - pz);
            setNormal(normals, v, nx, ny, nz);
            setNormal(normals, v + 1, nx, ny, nz);
            uvs[v * 2] = 0f;
            uvs[v * 2 + 1] = accumulated;
            uvs[(v + 1) * 2] = 1f;
            uvs[(v + 1) * 2 + 1] = accumulated;

            for (int s = 0; s < 2; s++) {
                int base3 = (v + s) * 3;
                float vx = positions[base3];
                float vy = positions[base3 + 1];
                float vz = positions[base3 + 2];
                if (vx < minX) minX = vx;
                if (vy < minY) minY = vy;
                if (vz < minZ) minZ = vz;
                if (vx > maxX) maxX = vx;
                if (vy > maxY) maxY = vy;
                if (vz > maxZ) maxZ = vz;
            }
        }

        int idx = 0;
        for (int i = 0; i < pointCount - 1; i++) {
            int base = i * 2;
            indices[idx++] = base;       // L_i
            indices[idx++] = base + 2;   // L_{i+1}
            indices[idx++] = base + 3;   // R_{i+1}
            indices[idx++] = base;       // L_i
            indices[idx++] = base + 3;   // R_{i+1}
            indices[idx++] = base + 1;   // R_i
        }

        Geometry ribbon = new Geometry(vertexCount,
                new EBO(indices),
                new VBO(GL_ARRAY_BUFFER, positions, GL_STATIC_DRAW, VertexFormat.position3()),
                new VBO(GL_ARRAY_BUFFER, uvs, GL_STATIC_DRAW, VertexFormat.texCoord2()),
                new VBO(GL_ARRAY_BUFFER, normals, GL_STATIC_DRAW, VertexFormat.normal3()));
        ribbon.setBounds3D(minX, minY, minZ, maxX, maxY, maxZ);
        return ribbon;
    }

    private static Geometry buildBoxGeometry(float width, float height, float depth) {
        float hx = width * 0.5f;
        float hy = height * 0.5f;
        float hz = depth * 0.5f;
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
                {{-hx, -hy, hz}, {hx, -hy, hz}, {hx, hy, hz}, {-hx, hy, hz}},
                {{hx, -hy, -hz}, {-hx, -hy, -hz}, {-hx, hy, -hz}, {hx, hy, -hz}},
                {{hx, -hy, hz}, {hx, -hy, -hz}, {hx, hy, -hz}, {hx, hy, hz}},
                {{-hx, -hy, -hz}, {-hx, -hy, hz}, {-hx, hy, hz}, {-hx, hy, -hz}},
                {{-hx, hy, hz}, {hx, hy, hz}, {hx, hy, -hz}, {-hx, hy, -hz}},
                {{-hx, -hy, -hz}, {hx, -hy, -hz}, {hx, -hy, hz}, {-hx, -hy, hz}}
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

        Geometry box = new Geometry(24,
                new EBO(indices),
                new VBO(GL_ARRAY_BUFFER, positions, GL_STATIC_DRAW, VertexFormat.position3()),
                new VBO(GL_ARRAY_BUFFER, uvs, GL_STATIC_DRAW, VertexFormat.texCoord2()),
                new VBO(GL_ARRAY_BUFFER, normals, GL_STATIC_DRAW, VertexFormat.normal3()));
        box.setBounds3D(-hx, -hy, -hz, hx, hy, hz);
        return box;
    }

    private static void setVertex(float[] positions, int vertex, float x, float y, float z) {
        positions[vertex * 3] = x;
        positions[vertex * 3 + 1] = y;
        positions[vertex * 3 + 2] = z;
    }

    private static void setNormal(float[] normals, int vertex, float x, float y, float z) {
        normals[vertex * 3] = x;
        normals[vertex * 3 + 1] = y;
        normals[vertex * 3 + 2] = z;
    }

    /**
     * 释放全部共享几何体（通常在程序退出时调用）
     */
    public static void disposeShared() {
        GeometryCache.disposeAll();
    }
}
