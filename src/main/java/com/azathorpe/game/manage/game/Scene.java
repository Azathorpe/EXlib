package com.azathorpe.game.manage.game;

import com.azathorpe.game.gameobj.components.BoxCollider2D;
import com.azathorpe.game.gameobj.components.UpdateComponent;
import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.base.Material;
import com.azathorpe.game.gameobj.components.base.Mesh;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.manage.debugger.DebugRenderer;
import com.azathorpe.game.system.PhysicsSystem;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;

import java.nio.FloatBuffer;
import java.util.*;

import static org.lwjgl.opengl.GL11.GL_TRIANGLES;
import static org.lwjgl.opengl.GL11.glDrawArrays;
import static org.lwjgl.opengl.GL20C.*;
import static org.lwjgl.opengl.GL30C.glBindVertexArray;

/**
 * 场景
 */
public class Scene {
    private final String identifier;

    List<GameObject> gameObjects = new ArrayList<>();
    private final PhysicsSystem physics = new PhysicsSystem();
    Camera camera = new Camera();

    // Scene 的按键回调
    private final Map<Integer, List<Input.KeyHandler>> sceneCallBack = new HashMap<>();

    // Debug 模式
    boolean debugEnabled = true;
    DebugRenderer debugRenderer = new DebugRenderer();

    @Deprecated
    public Scene() {
        this.identifier = UUID.randomUUID().toString();
        putGameObject();
    }

    @Deprecated
    public Scene(String identifier) {
        this.identifier = identifier;
        putGameObject();
    }

    public Scene(Game game) {
        this.identifier = UUID.randomUUID().toString();
        putGameObject(game);
    }

    public Scene(Game game, String identifier) {
        this.identifier = identifier;
        putGameObject(game);
    }

    public void render() {
        for (GameObject gameObject : gameObjects) {
            Optional<Transform> transform = gameObject.getComponentSafely(Transform.class);
            Optional<Material> material = gameObject.getComponentSafely(Material.class);
            Optional<Mesh> mesh = gameObject.getComponentSafely(Mesh.class);

            // 如果有一个没有的话, 那就不渲染这个物体了
            if(!(transform.isPresent() && material.isPresent() && mesh.isPresent()))
                continue;

            Matrix4f mvp = camera.getMVP(transform.get().getModel());
            int mvpLocation = glGetUniformLocation(gameObject.getComponent(Material.class).getProgram().getProgramId(), "MVP");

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

    public void update(Window window) {
        // 向所有GameObject广播操作
        for (GameObject gameObject : gameObjects)
            gameObject.getComponentSafely(UpdateComponent.class)
                    .ifPresent(ic -> ic.input(window.getHandle()));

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
     * @param game Game
     */
    public void dispose(Game game) {
        // 清除所有物体
        gameObjects.clear();

        // 清除所有回调
        sceneCallBack.forEach((k, v) -> {
            v.forEach((listener) -> game.getInput().unregister(k, listener));
        });

        sceneCallBack.clear();
    }

    public void sceneCallBackRegister(Game game, int key, Input.KeyHandler lis){
        game.getInput().register(key, lis);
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

    /**
     * 放置物体调用这个方法
     */
    public void putGameObject(Game game) {

    }

    @Deprecated
    public void putGameObject() {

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
}
