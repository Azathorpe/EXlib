package com.azathorpe.game.manage.game;

import com.azathorpe.game.gameobj.components.AudioSource;
import com.azathorpe.game.gameobj.components.BoxCollider2D;
import com.azathorpe.game.gameobj.components.Camera;
import com.azathorpe.game.gameobj.components.UpdateComponent;
import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.base.Material;
import com.azathorpe.game.gameobj.components.base.Mesh;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.manage.debugger.DebugRenderer;
import com.azathorpe.game.opengl.Geometry;
import com.azathorpe.game.opengl.ResourceManager;
import com.azathorpe.game.opengl.shader.Program;
import com.azathorpe.game.opengl.shader.Texture;
import com.azathorpe.game.system.CameraSystem;
import com.azathorpe.game.system.PhysicsSystem;
import com.azathorpe.game.system.ui.UILayer;
import com.azathorpe.game.system.ui.uis.UIImage;
import org.joml.Matrix4f;

import java.util.*;

import static org.lwjgl.opengl.GL11C.*;

/**
 * 场景
 */
public class Scene {
    // 唯一标识符
    private final String identifier;

    // 物体
    List<GameObject> gameObjects = new ArrayList<>();
    private final List<GameObject> gameObjectsView = Collections.unmodifiableList(gameObjects);
    // 等待销毁的物体 会在这帧渲染结束之后销毁
    List<GameObject> disposeObjects = new ArrayList<>();
    // 每帧复用的碰撞体/更新组件收集缓冲，避免每帧 new ArrayList
    private final List<BoxCollider2D> frameColliders = new ArrayList<>();
    private final List<UpdateComponent> frameUpdateComponents = new ArrayList<>();
    private final List<AudioSource> frameAudioSources = new ArrayList<>();
    // 本场景引用过的共享资源 key，dispose 时统一释放引用
    private final Set<String> trackedResourceKeys = new HashSet<>();
    // 物理系统
    private final PhysicsSystem physics = new PhysicsSystem();
    // 摄像机系统：管理场景中的 Camera 组件与活动摄像机矩阵
    private final CameraSystem cameraSystem = new CameraSystem();
    // 渲染队列：排序、状态缓存、视锥剔除与实例化合批
    private final RenderQueue renderQueue = new RenderQueue();
    // 每帧渲染共用的 view-projection 缓存
    private final Matrix4f frameViewProjection = new Matrix4f();

    // Scene级UI(会随着Scene的生命周期)
    private final List<UILayer> uiLayers = new ArrayList<>();

    // Scene 的按键回调
    private final Map<Integer, List<Input.KeyHandler>> sceneCallBack = new HashMap<>();

    // Debug 模式
    boolean debugEnabled;
    DebugRenderer debugRenderer;

    // 3D 背面剔除开关（默认关闭，避免影响 2D 平面物体；世界渲染 pass 结束会恢复关闭）
    private boolean cullFaceEnabled = false;

    // 生命周期状态
    private boolean active = false;
    private boolean disposed = false;

    public Scene(Game game) {
        this.identifier = UUID.randomUUID().toString();
        cameraSystem.setViewportSize(game.getWindow().WINDOW_WIDTH, game.getWindow().WINDOW_HEIGHT);
        cameraSystem.setFramebufferSize(game.getWindow().FRAMEBUFFER_WIDTH, game.getWindow().FRAMEBUFFER_HEIGHT);
        putGameObject(game);
        putGameSceneUI(game);

        debugEnabled = game.debug;
    }

    public Scene(Game game, String identifier) {
        this.identifier = identifier;
        cameraSystem.setViewportSize(game.getWindow().WINDOW_WIDTH, game.getWindow().WINDOW_HEIGHT);
        cameraSystem.setFramebufferSize(game.getWindow().FRAMEBUFFER_WIDTH, game.getWindow().FRAMEBUFFER_HEIGHT);
        putGameObject(game);
        putGameSceneUI(game);

        debugEnabled = game.debug;
    }

    public void render() {
        // 没有活动摄像机时跳过世界渲染（UI 由 UISystem 独立渲染）
        List<Camera> cameras = cameraSystem.getActiveCameras();
        if (cameras.isEmpty())
            return;

        // 渲染视口必须使用真实帧缓冲像素尺寸，HiDPI/缩放屏下不能使用逻辑窗口尺寸
        int fbWidth = cameraSystem.getFramebufferWidth();
        int fbHeight = cameraSystem.getFramebufferHeight();

        // 世界渲染 pass 显式设置深度/剔除状态，不依赖上一帧 UI pass 遗留状态
        glEnable(GL_DEPTH_TEST);
        glDepthFunc(GL_LEQUAL);
        glDepthMask(true);
        if (cullFaceEnabled) {
            glCullFace(GL_BACK);
            glFrontFace(GL_CCW);
            glEnable(GL_CULL_FACE);
        } else {
            glDisable(GL_CULL_FACE);
        }

        for (Camera camera : cameras) {
            int vpX = Math.round(camera.getViewportX() * fbWidth);
            int vpY = Math.round(camera.getViewportY() * fbHeight);
            int vpW = Math.max(1, Math.round(camera.getViewportWidth() * fbWidth));
            int vpH = Math.max(1, Math.round(camera.getViewportHeight() * fbHeight));

            glViewport(vpX, vpY, vpW, vpH);
            glEnable(GL_SCISSOR_TEST);
            glScissor(vpX, vpY, vpW, vpH);

            cameraSystem.getViewProjection(camera, frameViewProjection);
            int renderMask = camera.getRenderMask();

            renderQueue.begin(frameViewProjection, cameraSystem, camera);
            for (GameObject gameObject : gameObjects) {
                if ((gameObject.renderLayer & renderMask) == 0)
                    continue;
                Transform transform = gameObject.getComponentOrNull(Transform.class);
                Material material = gameObject.getComponentOrNull(Material.class);
                Mesh mesh = gameObject.getComponentOrNull(Mesh.class);

                // 如果有一个没有的话, 那就不渲染这个物体了
                if (transform == null || material == null || mesh == null)
                    continue;

                Geometry geometry = mesh.getGeometry();
                ResourceManager.acquire(trackedResourceKeys, geometry.getResourceKey());
                Program program = material.getProgram();
                if (program != null)
                    ResourceManager.acquire(trackedResourceKeys, program.getResourceKey());
                Texture texture = material.getTexture();
                if (texture != null)
                    ResourceManager.acquire(trackedResourceKeys, texture.getResourceKey());

                renderQueue.submit(transform, geometry, material);
            }
            renderQueue.flush();

            // 调试层：画所有 collider
            if (debugEnabled) {
                if (debugRenderer == null)
                    debugRenderer = new DebugRenderer();
                Matrix4f mvp = frameViewProjection;   // model = I
                for (GameObject go : gameObjects) {
                    BoxCollider2D c = go.getComponentOrNull(BoxCollider2D.class);
                    if (c == null)
                        continue;
                    float r = c.isTrigger ? 0 : 1;   // 触发器绿色，实体红色
                    float g = c.isTrigger ? 1 : 0;
                    debugRenderer.drawBox(c.getCenterX(), c.getCenterY(),
                            c.halfWidth, c.halfHeight,
                            mvp, r, g, 0, 1);
                }
            }
        }

        // 恢复全屏视口与裁剪状态，关闭背面剔除，避免影响后续 UI 渲染
        glDisable(GL_CULL_FACE);
        glDisable(GL_SCISSOR_TEST);
        glViewport(0, 0, fbWidth, fbHeight);
    }

    public void update(Game game) {
        // 向所有GameObject的全部UpdateComponent广播操作
        frameUpdateComponents.clear();
        for (GameObject gameObject : gameObjects)
            gameObject.getComponentsInto(UpdateComponent.class, frameUpdateComponents);
        for (UpdateComponent updateComponent : frameUpdateComponents)
            updateComponent.input(game);

        // 1. 收集所有 BoxCollider2D（复用缓冲，避免每帧分配）
        frameColliders.clear();
        for (GameObject go : gameObjects) {
            BoxCollider2D collider = go.getComponentOrNull(BoxCollider2D.class);
            if (collider != null)
                frameColliders.add(collider);
        }
        // 2. 物理检测（传入步长以驱动 Rigidbody2D 积分与碰撞响应）
        physics.update(frameColliders, game.getDeltaTime());

        // 3. 更新摄像机系统（在逻辑更新之后、渲染之前）
        cameraSystem.update(this, game.getDeltaTime());

        // 4. 更新音频源组件
        frameAudioSources.clear();
        for (GameObject go : gameObjects)
            go.getComponentsInto(AudioSource.class, frameAudioSources);
        for (AudioSource audioSource : frameAudioSources)
            audioSource.update(game.getAudioSystem());
    }

    /**
     * 进入场景时调用（由 SceneManager 统一触发）
     */
    protected void onEnter(Game game) {
    }

    /**
     * 离开场景时调用
     */
    protected void onExit(Game game) {
    }

    /**
     * 场景自定义清理逻辑
     */
    protected void onDispose(Game game) {
    }

    /**
     * 激活场景（由 SceneManager 调用）
     */
    final void enter(Game game) {
        if (disposed)
            throw new IllegalStateException("Scene already disposed: " + identifier);
        if (active)
            return;
        active = true;
        onEnter(game);
    }

    /**
     * 退出场景并释放资源；重复调用安全
     *
     * @param game Game
     */
    public final void dispose(Game game) {
        if (disposed)
            return;
        disposed = true;

        if (active) {
            active = false;
            onExit(game);
        }
        onDispose(game);

        // 停止本场景音频源与场景归属音效
        frameAudioSources.clear();
        for (GameObject go : gameObjects)
            go.getComponentsInto(AudioSource.class, frameAudioSources);
        for (AudioSource audioSource : frameAudioSources)
            audioSource.stop();
        if (game != null)
            game.getAudioSystem().stopSceneAudio(this);

        // 释放物体持有的 GPU 资源
        for (GameObject go : gameObjects)
            go.getComponentSafely(Mesh.class).ifPresent(Mesh::dispose);
        for (GameObject go : disposeObjects)
            go.getComponentSafely(Mesh.class).ifPresent(Mesh::dispose);

        // 释放本场景对共享资源的引用（引用归零后由 ResourceManager 延迟卸载）
        ResourceManager.releaseAll(trackedResourceKeys);
        trackedResourceKeys.clear();

        // 释放渲染队列动态合批缓冲、摄像机系统与调试渲染器
        renderQueue.dispose();
        cameraSystem.clear();
        if (debugRenderer != null) {
            debugRenderer.close();
            debugRenderer = null;
        }

        // 清除所有物体
        gameObjects.clear();
        disposeObjects.clear();

        // 清除UI
        uiLayers.clear();

        // 清除所有回调
        sceneCallBack.forEach((k, v) -> {
            if (game != null)
                v.forEach((listener) -> game.getInput().unregisterKeyCallBack(k, listener));
        });

        sceneCallBack.clear();
    }

    public boolean isDisposed() {
        return disposed;
    }

    public void sceneCallBackRegister(Game game, int key, Input.KeyHandler lis) {
        game.getInput().registerKeyCallBack(key, lis);
        sceneCallBack.computeIfAbsent(key, k -> new ArrayList<>()).add(lis);
    }

    public void addGameObject(GameObject... gameObject) {
        gameObjects.addAll(List.of(gameObject));
    }

    /**
     * 注册等待销毁的物体
     */
    public void disposeGameObject(GameObject... gameObject) {
        disposeObjects.addAll(Arrays.asList(gameObject));
    }

    protected void removeDisposedGameObject() {
        for (GameObject go : disposeObjects) {
            Mesh mesh = go.getComponentOrNull(Mesh.class);
            if (mesh != null)
                mesh.dispose();
        }
        gameObjects.removeAll(disposeObjects);
        disposeObjects.clear();
    }

    public GameObject[] getGameObject() {
        return gameObjects.toArray(new GameObject[0]);
    }

    /**
     * 返回只读物体列表视图（不产生每帧数组拷贝，遍历时不要修改）
     */
    public List<GameObject> getGameObjectList() {
        return gameObjectsView;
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

    public CameraSystem getCameraSystem() {
        return cameraSystem;
    }

    /**
     * 设置世界渲染 pass 是否启用背面剔除（默认关闭；世界渲染结束后会自动关闭）
     */
    public void setCullFaceEnabled(boolean enabled) {
        this.cullFaceEnabled = enabled;
    }

    public boolean isCullFaceEnabled() {
        return cullFaceEnabled;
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
//                            new VertexShader("shaders/vertex_v2.GLSL"),
//                            new FragmentShader("shaders/frag.GLSL")
//                    ),
//                    new Texture("img/defaultScene.png")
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

            UIImage image = new UIImage(0, 0, game.getWindow().WINDOW_WIDTH, game.getWindow().WINDOW_HEIGHT, new Texture("img/defaultScene.png"));
            layer.add(image);

            addSceneUI(layer);
        }
    }
}
