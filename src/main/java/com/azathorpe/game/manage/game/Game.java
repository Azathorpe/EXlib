package com.azathorpe.game.manage.game;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.opengl.GeometryCache;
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
    final SceneManager sceneManager = new SceneManager(null);
    final Window window = new Window();
    final Input input = new Input();
    final UISystem uiSystem = new UISystem();
    final AudioSystem audioSystem = new AudioSystem();
    Font font;

    boolean debug = false;
    DebugUI debugUI;
    float fps = 0, tps = 0;
    int drawCalls = 0;
    // 调试面板
    long lastTime = System.nanoTime();
    int frames = 0, ticks = 0;
    long lastFpsTime = lastTime;

    @Override
    public final void initGame() {
        // 系统级初始化
        window.run();
        // 保存静态Game
        GL.createCapabilities();
        // 初始化音频系统（无设备时自动降级）
        audioSystem.init();
        sceneManager.setScene(new Scene.defaultScene(this, "default-scene-0"));

        // 设置视点
        try (MemoryStack stack = stackPush()) {
            IntBuffer w = stack.mallocInt(1);
            IntBuffer h = stack.mallocInt(1);
            glfwGetFramebufferSize(getWindowHandle(), w, h);   // ← 帧缓冲尺寸，不是窗口尺寸
            glViewport(0, 0, w.get(0), h.get(0));
        }

        glfwSetFramebufferSizeCallback(getWindowHandle(), (win, width, height) -> {
            glViewport(0, 0, width, height);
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
        debugUI = new DebugUI();
        debugUI.init(getWindowHandle());
        // 注册字体
        font = new Font("font/advent.ttf", 32);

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

    @Override
    public void loop() {
        while (!glfwWindowShouldClose(getWindow().getHandle())) {
            glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);

            // 1. 先更新输入和逻辑
            input.update(this);
            uiSystem.update(window, getCurrentScene());   // 读鼠标、更新 hover、分发 click
            getCurrentScene().update(this);         // 世界逻辑
            audioSystem.update();                   // 音频更新：淡入淡出与 voice 回收

            // 2. 再渲染：世界 pass（深度测试开）→ UI pass（内部关深度）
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

                debugUI.beginFrame();
                debugUI.render(fps, tps, drawCalls, getCurrentScene().getGameObject().length);
                debugUI.endFrame();
            }

            // 销毁标记的物体
            getCurrentScene().removeDisposedGameObject();
            getSceneManager().nxtFrame(this);

            glfwSwapBuffers(getWindow().getHandle());
            glfwPollEvents();
        }

        // 退出游戏 清理资源
        quit();
    }

    @Override
    public void quit() {
        // 先释放当前场景持有的资源，再统一释放共享缓存与全局渲染资源
        Scene scene = getCurrentScene();
        if (scene != null)
            scene.dispose(this);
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

    @Override
    public Font getFont() {
        return font;
    }

    @Override
    public long getWindowHandle() {
        return window.getHandle();
    }
}
