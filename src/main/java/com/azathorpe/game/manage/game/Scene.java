package com.azathorpe.game.manage.game;

import com.azathorpe.game.gameobj.components.BoxCollider2D;
import com.azathorpe.game.gameobj.components.UpdateComponent;
import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.base.Material;
import com.azathorpe.game.gameobj.components.base.Mesh;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.manage.debugger.DebugRenderer;
import com.azathorpe.game.opengl.VBO;
import com.azathorpe.game.opengl.VertexAttribPointer;
import com.azathorpe.game.opengl.shader.FragmentShader;
import com.azathorpe.game.opengl.shader.Program;
import com.azathorpe.game.opengl.shader.Texture;
import com.azathorpe.game.opengl.shader.VertexShader;
import com.azathorpe.game.system.PhysicsSystem;
import com.azathorpe.game.system.ui.UILayer;
import com.azathorpe.game.system.ui.uis.UIImage;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;

import java.nio.FloatBuffer;
import java.nio.file.Path;
import java.util.*;

import static org.lwjgl.opengl.GL11.GL_TRIANGLES;
import static org.lwjgl.opengl.GL11.glDrawArrays;
import static org.lwjgl.opengl.GL20C.*;
import static org.lwjgl.opengl.GL30C.glBindVertexArray;

/**
 * 场景
 */
public class Scene {
    // 唯一标识符
    private final String identifier;

    // 物体
    List<GameObject> gameObjects = new ArrayList<>();
    // 物理系统
    private final PhysicsSystem physics = new PhysicsSystem();

    // Scene级UI(会随着Scene的生命周期)
    private final List<UILayer> uiLayers = new ArrayList<>();

    Camera camera = new Camera();

    // Scene 的按键回调
    private final Map<Integer, List<Input.KeyHandler>> sceneCallBack = new HashMap<>();

    // Debug 模式
    boolean debugEnabled;
    DebugRenderer debugRenderer = new DebugRenderer();

    public Scene(Game game) {
        this.identifier = UUID.randomUUID().toString();
        putGameObject(game);
        putGameSceneUI(game);

        debugEnabled = game.debug;
    }

    public Scene(Game game, String identifier) {
        this.identifier = identifier;
        putGameObject(game);
        putGameSceneUI(game);

        debugEnabled = game.debug;
    }

    public void render() {
        for (GameObject gameObject : gameObjects) {
            Optional<Transform> transform = gameObject.getComponentSafely(Transform.class);
            Optional<Material> material = gameObject.getComponentSafely(Material.class);
            Optional<Mesh> mesh = gameObject.getComponentSafely(Mesh.class);

            // 如果有一个没有的话, 那就不渲染这个物体了
            if (!(transform.isPresent() && material.isPresent() && mesh.isPresent()))
                continue;

            int programId = gameObject.getComponent(Material.class).getProgram().getProgramId();

            Matrix4f mvp = camera.getMVP(transform.get().getModel());
            int mvpLocation = glGetUniformLocation(programId, "MVP");

            int modelLoc = glGetUniformLocation(programId, "MODEL");
            int lightDirLoc = glGetUniformLocation(programId, "uLightDir");
            int ambientLoc = glGetUniformLocation(programId, "uAmbient");

            // 上传 MODEL（model 矩阵，不含投影/视图）
            try (MemoryStack stack = MemoryStack.stackPush()) {
                FloatBuffer buf = stack.mallocFloat(16);
                Matrix4f model = transform.get().getModel();
                model.get(buf);
                glUniformMatrix4fv(modelLoc, false, buf);
            }
            glUniform3f(lightDirLoc, -0.5f, -1.0f, -0.3f);   // 光线方向
            glUniform1f(ambientLoc, 0.8f);                     // 环境光

            // 使用Program & Texture
            material.get().useMaterial();

            try (MemoryStack stack = MemoryStack.stackPush()) {
                FloatBuffer buffer = stack.mallocFloat(16);
                // 将 JOML 的 Matrix4f 数据写入缓冲区
                // JOML 默认也是列主序，与 OpenGL 兼容
                mvp.get(buffer);
                // 上传到 GPU
                // 参数: 位置, 是否转置(false), 数据缓冲区
                glUniformMatrix4fv(mvpLocation, false, buffer);
            }

            glBindVertexArray(mesh.get().getVao().getId());
            glDrawArrays(GL_TRIANGLES, 0, mesh.get().getVertexCount());
            glBindVertexArray(0);
        }

        // 2. 调试层：画所有 collider
        if (debugEnabled) {
            Matrix4f mvp = camera.getMVP(new Matrix4f());   // model = I
            for (GameObject go : gameObjects) {
                go.getComponentSafely(BoxCollider2D.class).ifPresent(c -> {
                    float r = c.isTrigger ? 0 : 1;   // 触发器绿色，实体红色
                    float g = c.isTrigger ? 1 : 0;
                    debugRenderer.drawBox(c.getCenterX(), c.getCenterY(),
                            c.halfWidth, c.halfHeight,
                            mvp, r, g, 0, 1);
                });
            }
        }
    }

    public void update(Game game) {
        // 向所有GameObject广播操作
        for (GameObject gameObject : gameObjects)
            gameObject.getComponentSafely(UpdateComponent.class)
                    .ifPresent(ic -> ic.input(game));

        // 1. 收集所有 BoxCollider2D
        List<BoxCollider2D> colliders = new ArrayList<>();
        for (GameObject go : gameObjects) {
            go.getComponentSafely(BoxCollider2D.class).ifPresent(colliders::add);
        }
        // 2. 物理检测
        physics.update(colliders);
    }

    /**
     * 退出场景时
     * FIXME: 这里有些资源的释放需要优化
     *
     * @param game Game
     */
    public void dispose(Game game) {
        // 清除所有物体
        gameObjects.clear();

        // 清除UI
        uiLayers.clear();

        // 清除所有回调
        sceneCallBack.forEach((k, v) -> {
            v.forEach((listener) -> game.getInput().unregisterKeyCallBack(k, listener));
        });

        sceneCallBack.clear();
    }

    public void sceneCallBackRegister(Game game, int key, Input.KeyHandler lis) {
        game.getInput().registerKeyCallBack(key, lis);
        sceneCallBack.computeIfAbsent(key, k -> new ArrayList<>()).add(lis);
    }

    public void addGameObject(GameObject... gameObject) {
        gameObjects.addAll(List.of(gameObject));
    }

    public void removeGameObject(GameObject... gameObject) {
        for (GameObject go : gameObject)
            gameObjects.remove(go);
    }

    public GameObject[] getGameObject() {
        return gameObjects.toArray(new GameObject[0]);
    }

    public void addSceneUI(UILayer... uils) {
        for (UILayer uiLayer : uils) {
            uiLayers.add(uiLayer);
        }
        uiLayers.sort(Comparator.comparingInt(o -> o.priority));
    }

    public void removeSceneUI(UILayer... uils) {
        for (UILayer uiLayer : uils)
            uiLayers.remove(uiLayer);
    }

    /**
     * 放置物体调用这个方法
     */
    public void putGameObject(Game game) {

    }

    /**
     * 设置UI调用这个方法
     */
    public void putGameSceneUI(Game game) {

    }

    public Camera getCamera() {
        return camera;
    }

    public void setCamera(Camera camera) {
        this.camera = camera;
    }

    public String getIdentifier() {
        return identifier;
    }

    public List<UILayer> getUiLayers() {
        return uiLayers;
    }

    static class defaultScene extends Scene {
        GameObject tips;

        public defaultScene(Game game) {
            super(game);
        }

        public defaultScene(Game game, String identifier) {
            super(game, identifier);
        }

//        @Override
//        public void putGameObject(Game game) {
//
//            float[] vertex = {
//                    -1.0f, -1.0f, 0.0f,
//                    1.0f, -1.0f, 0.0f,
//                    -1.0f, 1.0f, 0.0f,
//
//                    1.0f, 1.0f, 0.0f,
//                    1.0f, -1.0f, 0.0f,
//                    -1.0f, 1.0f, 0.0f
//            };
//
//            float[] uv = {
//                    // 三角形 1：左下、右下、左上
//                    0.0f, 0.0f,
//                    1.0f, 0.0f,
//                    0.0f, 1.0f,
//                    // 三角形 2：右上、右下、左上
//                    1.0f, 1.0f,
//                    1.0f, 0.0f,
//                    0.0f, 1.0f
//            };
//
//            tips = new GameObject();
//            tips.setParent(game);
//
//            tips.addComponent(new Mesh(
//                    vertex.length / 3,
//                    new VBO(GL_ARRAY_BUFFER, vertex, GL_STATIC_DRAW,
//                            new VertexAttribPointer(0, 3, GL_FLOAT, false, 0, 0)),
//                    new VBO(GL_ARRAY_BUFFER, uv, GL_STATIC_DRAW,
//                            new VertexAttribPointer(1, 2, GL_FLOAT, false, 0, 0))
//            ));
//
//            tips.addComponent(new Material(
//                    new Program(
//                            new VertexShader(Path.of("/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/java/org/impl/azathorpe/pong/resources/vertex_v2.GLSL")),
//                            new FragmentShader(Path.of("/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/java/org/impl/azathorpe/pong/resources/frag.GLSL"))
//                    ),
//                    new Texture("/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/resources/img/defaultScene.png")
//            ));
//
//            tips.addComponent(new Transform());
//
//            tips.addComponent(new BoxCollider2D() {{
//                halfWidth = 0.5f;
//                halfHeight = 0.5f;
//            }});
//
//            addGameObject(tips);
//        }

        @Override
        public void putGameSceneUI(Game game) {
            UILayer layer = new UILayer("layer");

            UIImage image = new UIImage(0, 0, game.getWindow().WINDOW_WIDTH, game.getWindow().WINDOW_HEIGHT, new Texture("/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/resources/img/defaultScene.png"));
            layer.add(image);

            addSceneUI(layer);
        }
    }
}
