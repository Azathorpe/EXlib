package com.azathorpe.utils.io;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.base.Material;
import com.azathorpe.game.gameobj.components.base.Mesh;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.opengl.VBO;
import com.azathorpe.game.opengl.VertexAttribPointer;
import com.azathorpe.game.opengl.shader.FragmentShader;
import com.azathorpe.game.opengl.shader.Program;
import com.azathorpe.game.opengl.shader.Texture;
import com.azathorpe.game.opengl.shader.VertexShader;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.lwjgl.opengl.GL11C.GL_FLOAT;
import static org.lwjgl.opengl.GL15C.GL_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15C.GL_STATIC_DRAW;

/**
 * OBJ 模型加载器。
 * 输出"非索引"的三角形顶点列表（位置/UV/法线各一份，每 3 个 float 一个顶点），
 * 可直接用于 glDrawArrays(GL_TRIANGLES, 0, vertexCount)。
 */
public class ObjectLoader {

    /**
     * 加载结果
     */
    public static class ObjModel {
        public final List<Float> vertices = new ArrayList<>();  // x,y,z 连续
        public final List<Float> uvs = new ArrayList<>();       // u,v 连续
        public final List<Float> normals = new ArrayList<>();   // nx,ny,nz 连续

        public int getVertexCount() {
            return vertices.size() / 3;
        }

        public float[] getVerticesArray() {
            return toArray(vertices);
        }

        public float[] getUvsArray() {
            return toArray(uvs);
        }

        public float[] getNormalsArray() {
            return toArray(normals);
        }

        private static float[] toArray(List<Float> l) {
            float[] a = new float[l.size()];
            for (int i = 0; i < a.length; i++) a[i] = l.get(i);
            return a;
        }
    }

    public static ObjModel loadObject(String path) {
        ObjModel model = new ObjModel();

        // 原始数据（按 OBJ 文件顺序，1-based 索引指向这些列表）
        List<Float> rawV = new ArrayList<>();   // 每 3 个一组
        List<Float> rawVT = new ArrayList<>();  // 每 2 个一组
        List<Float> rawVN = new ArrayList<>();  // 每 3 个一组

        try (BufferedReader br = new BufferedReader(new FileReader(path))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;

                String[] parts = line.split("\\s+");
                switch (parts[0]) {
                    case "v" -> {  // 顶点位置
                        rawV.add(Float.parseFloat(parts[1]));
                        rawV.add(Float.parseFloat(parts[2]));
                        rawV.add(Float.parseFloat(parts[3]));
                    }
                    case "vt" -> { // 纹理坐标
                        rawVT.add(Float.parseFloat(parts[1]));
                        rawVT.add(Float.parseFloat(parts[2]));
                    }
                    case "vn" -> { // 法线
                        rawVN.add(Float.parseFloat(parts[1]));
                        rawVN.add(Float.parseFloat(parts[2]));
                        rawVN.add(Float.parseFloat(parts[3]));
                    }
                    case "f" -> {  // 面：三角化并展开
                        parseFace(parts, rawV, rawVT, rawVN, model);
                    }
                    // o/g/usemtl/mtllib/s 等暂忽略
                    default -> { /* 忽略 */ }
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to load OBJ: " + path, e);
        }

        return model;
    }

    /**
     * 解析一个面（支持 3+ 顶点，扇形三角化）。
     * 每个顶点引用格式：v、v/vt、v//vn、v/vt/vn，索引 1-based，可为负（相对）。
     */
    private static void parseFace(String[] parts,
                                  List<Float> rawV, List<Float> rawVT, List<Float> rawVN,
                                  ObjModel out) {
        int n = parts.length - 1;   // 顶点数
        if (n < 3) return;          // 退化面，跳过

        // 解析每个顶点的 (vIdx, vtIdx, vnIdx)，-1 表示没有
        int[] vIdx = new int[n], vtIdx = new int[n], vnIdx = new int[n];
        for (int i = 0; i < n; i++) {
            String[] comps = parts[i + 1].split("/", -1);
            vIdx[i] = parseIntOrMinus1(comps, 0);
            vtIdx[i] = parseIntOrMinus1(comps, 1);
            vnIdx[i] = parseIntOrMinus1(comps, 2);

            // 转成 0-based 绝对索引
            vIdx[i] = resolveIndex(vIdx[i], rawV.size() / 3);
            vtIdx[i] = resolveIndex(vtIdx[i], rawVT.size() / 2);
            vnIdx[i] = resolveIndex(vnIdx[i], rawVN.size() / 3);
        }

        // 扇形三角化：以第 0 个顶点为扇心，组成 (0, i, i+1) 三角形
        for (int i = 1; i < n - 1; i++) {
            emitVertex(vIdx[0], vtIdx[0], vnIdx[0], rawV, rawVT, rawVN, out);
            emitVertex(vIdx[i], vtIdx[i], vnIdx[i], rawV, rawVT, rawVN, out);
            emitVertex(vIdx[i + 1], vtIdx[i + 1], vnIdx[i + 1], rawV, rawVT, rawVN, out);
        }
    }

    /**
     * 取 comps[pos] 的整数，越界或空返回 -1
     */
    private static int parseIntOrMinus1(String[] comps, int pos) {
        if (pos >= comps.length || comps[pos].isEmpty()) return -1;
        return Integer.parseInt(comps[pos]);
    }

    /**
     * 把 OBJ 的索引转成 0-based 绝对索引。
     * OBJ: 正数 1-based；负数表示相对当前（-1 = 最后一个）。
     * 返回 -1 表示无该项。
     */
    private static int resolveIndex(int objIndex, int count) {
        if (objIndex == 0) return -1;          // 0 在 OBJ 里不合法，视为无
        if (objIndex > 0) return objIndex - 1; // 1-based → 0-based
        return count + objIndex;               // 负数：count - |objIndex|
    }

    /**
     * 把某个顶点的位置/UV/法线写入输出（UV/法线缺失时补默认值）
     */
    private static void emitVertex(int vIdx, int vtIdx, int vnIdx,
                                   List<Float> rawV, List<Float> rawVT, List<Float> rawVN,
                                   ObjModel out) {
        // 位置
        if (vIdx < 0 || vIdx * 3 + 2 >= rawV.size()) return; // 非法，跳过该顶点
        out.vertices.add(rawV.get(vIdx * 3));
        out.vertices.add(rawV.get(vIdx * 3 + 1));
        out.vertices.add(rawV.get(vIdx * 3 + 2));

        // UV（缺失补 0,0）
        if (vtIdx >= 0 && vtIdx * 2 + 1 < rawVT.size()) {
            out.uvs.add(rawVT.get(vtIdx * 2));
            out.uvs.add(rawVT.get(vtIdx * 2 + 1));
        } else {
            out.uvs.add(0f);
            out.uvs.add(0f);
        }

        // 法线（缺失补 0,0,1）
        if (vnIdx >= 0 && vnIdx * 3 + 2 < rawVN.size()) {
            out.normals.add(rawVN.get(vnIdx * 3));
            out.normals.add(rawVN.get(vnIdx * 3 + 1));
            out.normals.add(rawVN.get(vnIdx * 3 + 2));
        } else {
            out.normals.add(0f);
            out.normals.add(0f);
            out.normals.add(1f);
        }
    }

    /*这部分的思路是这样的
     * 类似于渲染管线 用户如果不传入着色器和纹理 我们就用预设的*/

    /**
     * 使用预设的着色器和紫黑格子纹理 直接加载GameObject
     *
     * @param path .obj路径
     * @return GameObject
     */
    public static GameObject loadGameObject(String path) {
        return loadGameObject(path, null);
    }

    public static GameObject loadGameObject(String path, String texture) {
        return loadGameObject(
                path,
                texture,
                "/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/resources/VertexShader/MainVertexShader.GLSL",
                "/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/resources/FragmentShader/MainFragmentShader.GLSL"
        );
    }

    public static GameObject loadGameObject(String path, String texturePath, String vertexShaderPath, String fragmentShaderPath) {
        ObjModel objModel = loadObject(path);

        GameObject gameObject = new GameObject();
        gameObject.addComponent(new Mesh(
                objModel.getVertexCount(),
                new VBO(GL_ARRAY_BUFFER, objModel.getVerticesArray(), GL_STATIC_DRAW,
                        new VertexAttribPointer(0, 3, GL_FLOAT, false, 0, 0)),
                new VBO(GL_ARRAY_BUFFER, objModel.getUvsArray(), GL_STATIC_DRAW,
                        new VertexAttribPointer(1, 2, GL_FLOAT, false, 0, 0)),
                new VBO(GL_ARRAY_BUFFER, objModel.getNormalsArray(), GL_STATIC_DRAW,
                        new VertexAttribPointer(2, 3, GL_FLOAT, false, 0, 0))
        ));

        if (texturePath != null) {
            // 有纹理 就用用户的纹理
            gameObject.addComponent(new Material(
                    new Program(
                            new VertexShader(Path.of(vertexShaderPath)),
                            new FragmentShader(Path.of(fragmentShaderPath))
                    ),
                    new Texture(texturePath)
            ));
        }
        else {
            // 没有纹理就用紫黑格子
            gameObject.addComponent(new Material(
                    new Program(
                            new VertexShader(Path.of(vertexShaderPath)),
                            new FragmentShader(Path.of(fragmentShaderPath))
                    ),
                    new Texture()
            ));
        }

        gameObject.addComponent(new Transform());

        return gameObject;
    }

    /**
     * 上传2D
     * @param imagePath 图片路径
     * @return GameObject
     */
    public static GameObject loadGameObject2D(String imagePath) {
        // 1. 读图片宽高（不解码像素，只读头）
        int[] size = TextureLoader.getImageSizeSTB(imagePath);
        int w = size[0], h = size[1];

        // 2. 矩形顶点（z=0，居中在原点，宽高按像素）
        float hw = w / 2f, hh = h / 2f;
        float[] vertices = {
                -hw, -hh, 0f,   // 左下
                hw, -hh, 0f,   // 右下
                -hw,  hh, 0f,   // 左上
                hw, -hh, 0f,   // 右下
                hw,  hh, 0f,   // 右上
                -hw,  hh, 0f    // 左上
        };

        // 3. UV 整图铺满（和顶点顺序一一对应）
        float[] uvs = {
                0f, 0f,   // 左下
                1f, 0f,   // 右下
                0f, 1f,   // 左上
                1f, 0f,   // 右下
                1f, 1f,   // 右上
                0f, 1f    // 左上
        };

        // 4. 法线全指向 +Z（2D 平面朝屏幕）
        float[] normals = {
                0,0,1, 0,0,1, 0,0,1,
                0,0,1, 0,0,1, 0,0,1
        };

        GameObject go = new GameObject();
        go.addComponent(new Mesh(
                6,
                new VBO(GL_ARRAY_BUFFER, vertices, GL_STATIC_DRAW,
                        new VertexAttribPointer(0, 3, GL_FLOAT, false, 0, 0)),
                new VBO(GL_ARRAY_BUFFER, uvs, GL_STATIC_DRAW,
                        new VertexAttribPointer(1, 2, GL_FLOAT, false, 0, 0)),
                new VBO(GL_ARRAY_BUFFER, normals, GL_STATIC_DRAW,
                        new VertexAttribPointer(2, 3, GL_FLOAT, false, 0, 0))
        ));

        // 5. 材质 + 纹理（用这张图）
        go.addComponent(new Material(
                new Program(
                        new VertexShader(Path.of("/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/resources/VertexShader/MainVertexShader.GLSL")),
                        new FragmentShader(Path.of("/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/resources/FragmentShader/MainFragmentShader.GLSL"))
                ),
                new Texture(imagePath)
        ));

        go.addComponent(new Transform());
        return go;
    }

}