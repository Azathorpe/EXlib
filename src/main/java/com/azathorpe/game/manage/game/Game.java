package com.azathorpe.game.manage.game;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.opengl.GeometryCache;
import com.azathorpe.game.opengl.ResourceManager;
import com.azathorpe.game.opengl.shader.ProgramCache;
import com.azathorpe.game.system.audio.AudioSystem;
import com.azathorpe.game.system.ui.UISystem;
import com.azathorpe.utils.io.TextureLoader;
import com.azathorpe.game.system.ui.debug.DebugUI;
import com.azathorpe.game.system.ui.font.Font;
import org.lwjgl.opengl.GL;
import org.lwjgl.system.MemoryStack;

import java.nio.IntBuffer;

import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.system.MemoryStack.stackPush;

/**
 * 我们使用Game类来管理所有的输入 输出 渲染...
 * <p>
 * 此处继承GameObject有两种方案
 * 1. 作为根节点
 * 这个方案不需要用户调用get
 * 2. 额外实例化一个GameObject
 * 这个方案需要用户调用get
 * 但是可能会对未知的开销节省
 */
public abstract class Game extends GameObject implements IGame {
    // TODO: 可以设置一个初始Scene, 让用户知道必须要放一个Scene进去才可以
    final SceneManager sceneManager = new SceneManager(this);
    final Window window = new Window();
    final Input input = new Input();
    final UISystem uiSystem = new UISystem();
    final AudioSystem audioSystem = new AudioSystem();
    Font font;

    boolean debug = false;
    DebugUI debugUI;
    float fps = 0, tps = 0;
    int drawCalls = 0;

    // 时间系统
    private static final double MAX_FRAME_DELTA = 0.25;
    // 当前逻辑步长（固定步长模式下等于 fixedTimestep，否则等于真实帧间隔）
    private float deltaTime = 1f / 60f;
    // 当前渲染帧的真实间隔
    private float frameDeltaTime = 1f / 60f;
    // <= 0 表示不启用固定步长
    private float fixedTimestep = 0f;
    private double accumulator = 0.0;
    private long lastFrameNanos;

    // 调试面板
    int frames = 0, ticks = 0;
    long lastFpsTime = System.nanoTime();

    @Override
    public final void initGame() {
        // 应用可覆写的窗口配置钩子
        window.setTitle(getWindowTitle());
        window.setInitialSize(getWindowWidth(), getWindowHeight());
        window.setVisible(isWindowVisible());
        // 系统级初始化
        window.run();
        // 保存静态Game
        GL.createCapabilities();
        // 初始化音频系统（无设备时自动降级）
        audioSystem.init();
        sceneManager.setScene(new Scene.defaultScene(this, "default-scene-0"));

        // 设置视点：区分帧缓冲像素尺寸与逻辑窗口尺寸（HiDPI 下二者不同）
        try (MemoryStack stack = stackPush()) {
            IntBuffer w = stack.mallocInt(1);
            IntBuffer h = stack.mallocInt(1);
            IntBuffer winW = stack.mallocInt(1);
            IntBuffer winH = stack.mallocInt(1);
            glfwGetWindowSize(getWindowHandle(), winW, winH);
            if (winW.get(0) > 0 && winH.get(0) > 0) {
                window.WINDOW_WIDTH = winW.get(0);
                window.WINDOW_HEIGHT = winH.get(0);
                uiSystem.resize(window.WINDOW_WIDTH, window.WINDOW_HEIGHT);
            }
            glfwGetFramebufferSize(getWindowHandle(), w, h);   // ← 帧缓冲尺寸，不是窗口尺寸
            int fbW = Math.max(1, w.get(0));
            int fbH = Math.max(1, h.get(0));
            window.FRAMEBUFFER_WIDTH = fbW;
            window.FRAMEBUFFER_HEIGHT = fbH;
            glViewport(0, 0, fbW, fbH);
            Scene scene = getCurrentScene();
            if (scene != null) {
                scene.getCameraSystem().setViewportSize(window.WINDOW_WIDTH, window.WINDOW_HEIGHT);
                scene.getCameraSystem().setFramebufferSize(fbW, fbH);
            }
        }

        glfwSetFramebufferSizeCallback(getWindowHandle(), (win, width, height) -> {
            window.FRAMEBUFFER_WIDTH = width;
            window.FRAMEBUFFER_HEIGHT = height;
            glViewport(0, 0, width, height);
            Scene scene = getCurrentScene();
            if (scene != null)
                scene.getCameraSystem().setFramebufferSize(width, height);
        });

        // 窗口尺寸变化时同步逻辑尺寸并更新 UI 投影与摄像机视口
        glfwSetWindowSizeCallback(getWindowHandle(), (win, width, height) -> {
            window.WINDOW_WIDTH = width;
            window.WINDOW_HEIGHT = height;
            uiSystem.resize(width, height);
            Scene scene = getCurrentScene();
            if (scene != null)
                scene.getCameraSystem().setViewportSize(width, height);
        });

        // 初始化input
        input.init(window, () -> this);
        // 初始化uiSystem
        uiSystem.init(window, input);
        // DebugUI/ImGui 延迟到首次开启调试模式时再初始化，避免无 ImGui 原生库的平台启动失败
        // 注册字体（可通过覆写 getFontPath/getFontSize 自定义）
        font = new Font(getFontPath(), getFontSize());

        // 注册一个按键回调 让用户可以开关Debug模式 就用F9
        input.registerKeyCallBack(GLFW_KEY_F9, (game, key, action, mods) -> {
            if (action == GLFW_RELEASE) {
                game.debug = !game.debug;
//                System.out.println(game.debug ? "debug on" : "debug off");

                // 传递到Scene内
                getCurrentScene().debugEnabled = game.debug;
            }
        });

        // 用户级初始化, 用于执行用户自己的逻辑什么的
        init();

        // 之后进入游戏主循环
        loop();
    }

    protected abstract void init();

    /**
     * 窗口标题，子类可覆写自定义
     */
    protected String getWindowTitle() {
        return "LWJGL Game";
    }

    /**
     * 初始逻辑窗口宽度（像素），子类可覆写自定义
     */
    protected int getWindowWidth() {
        return 800;
    }

    /**
     * 初始逻辑窗口高度（像素），子类可覆写自定义
     */
    protected int getWindowHeight() {
        return 600;
    }

    /**
     * 窗口创建后是否显示，子类可覆写自定义
     */
    protected boolean isWindowVisible() {
        return true;
    }

    /**
     * UI 字体资源路径（classpath 相对路径），子类可覆写替换中文字体等
     */
    protected String getFontPath() {
        return "font/advent.ttf";
    }

    /**
     * UI 字体字号，子类可覆写自定义
     */
    protected int getFontSize() {
        return 32;
    }

    @Override
    public void loop() {
        lastFrameNanos = System.nanoTime();
        if (fixedTimestep > 0f) {
            deltaTime = fixedTimestep;
            accumulator = fixedTimestep;   // 启用固定步长时首帧立即推进一次
        }

        while (!glfwWindowShouldClose(getWindow().getHandle())) {
            long nowNanos = System.nanoTime();
            double frameDelta = (nowNanos - lastFrameNanos) / 1_000_000_000.0;
            lastFrameNanos = nowNanos;
            if (frameDelta < 0.0)
                frameDelta = 0.0;
            if (frameDelta > MAX_FRAME_DELTA)
                frameDelta = MAX_FRAME_DELTA;
            frameDeltaTime = (float) frameDelta;

            glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);

            // 1. 输入和 UI 使用真实帧间隔
            input.update(this);
            uiSystem.update(window, getCurrentScene(), frameDeltaTime);   // 读鼠标、更新 hover、分发 click

            // 2. 世界逻辑：默认可变步长；设置固定步长后按累加器执行多次逻辑更新
            if (fixedTimestep > 0f) {
                accumulator += frameDeltaTime;
                int steps = 0;
                final int maxSteps = 5;
                while (accumulator >= fixedTimestep && steps < maxSteps) {
                    deltaTime = fixedTimestep;
                    getCurrentScene().update(this);
                    accumulator -= fixedTimestep;
                    steps++;
                }
                if (steps == maxSteps && accumulator >= fixedTimestep)
                    accumulator = 0.0;   // 防止长时间卡顿后的死亡螺旋
                deltaTime = fixedTimestep;
            } else {
                deltaTime = frameDeltaTime;
                getCurrentScene().update(this);         // 世界逻辑
            }
            audioSystem.updateListener(getCurrentScene().getCameraSystem()); // 监听器跟随活动摄像机
            audioSystem.update();                   // 音频更新：淡入淡出与 voice 回收

            // 3. 再渲染：世界 pass（深度测试开）→ UI pass（内部关深度）
            getCurrentScene().render();                    // 用深度
            uiSystem.render(getCurrentScene());            // begin 关深度 → 画 → end 恢复

            if (debug) {
                // 每帧 frames++
                frames++;
                // 固定 tick 更新 ticks++（如果你有固定步长逻辑）
                if (System.nanoTime() - lastFpsTime >= 1_000_000_000L) {
                    fps = frames;
                    tps = ticks;
                    frames = 0;
                    ticks = 0;
                    lastFpsTime = System.nanoTime();
                }

                ensureDebugUI();
                debugUI.beginFrame();
                debugUI.render(fps, tps, drawCalls, getCurrentScene().getGameObjectList().size());
                debugUI.endFrame();
            }

            // 销毁标记的物体
            ResourceManager.update();                 // 延迟卸载无引用的共享资源
            getCurrentScene().removeDisposedGameObject();
            getSceneManager().nxtFrame(this);

            glfwSwapBuffers(getWindow().getHandle());
            glfwPollEvents();
        }

        // 退出游戏 清理资源
        quit();
    }

    private void ensureDebugUI() {
        if (debugUI == null) {
            DebugUI ui = new DebugUI();
            ui.init(getWindowHandle());
            debugUI = ui;
        }
    }

    @Override
    public void quit() {
        // 先释放当前场景（含待切换场景）持有的资源，再统一释放共享缓存与全局渲染资源
        sceneManager.dispose(this);
        if (font != null) {
            font.dispose();
            font = null;
        }
        uiSystem.dispose();
        if (debugUI != null) {
            debugUI.dispose();
            debugUI = null;
        }
        GeometryCache.disposeAll();
        ProgramCache.clear();
        TextureLoader.disposeAll();
        ResourceManager.clear();
        audioSystem.shutdown();
        window.quit();
    }

    @Override
    public SceneManager getSceneManager() {
        return sceneManager;
    }

    @Override
    public Scene getCurrentScene() {
        return sceneManager.getCurrentScene();
    }

    @Override
    public Input getInput() {
        return input;
    }

    @Override
    public Window getWindow() {
        return window;
    }

    @Override
    public UISystem getUISystem() {
        return uiSystem;
    }

    public AudioSystem getAudioSystem() {
        return audioSystem;
    }

    /**
     * 当前逻辑步长（秒）
     */
    public float getDeltaTime() {
        return deltaTime;
    }

    /**
     * 当前渲染帧的真实间隔（秒，已限制最大值）
     */
    public float getFrameDeltaTime() {
        return frameDeltaTime;
    }

    /**
     * 固定步长（秒）；返回 0 表示未启用固定步长
     */
    public float getFixedDeltaTime() {
        return fixedTimestep;
    }

    public boolean isFixedTimestepEnabled() {
        return fixedTimestep > 0f;
    }

    /**
     * 设置固定逻辑步长（秒）；传入 <= 0 可关闭固定步长，恢复为真实帧间隔
     */
    public void setFixedTimestep(float seconds) {
        this.fixedTimestep = seconds > 0f ? seconds : 0f;
        if (this.fixedTimestep > 0f) {
            this.deltaTime = this.fixedTimestep;
            this.accumulator = this.fixedTimestep;
        }
    }

    @Override
    public Font getFont() {
        return font;
    }

    @Override
    public long getWindowHandle() {
        return window.getHandle();
    }
}
