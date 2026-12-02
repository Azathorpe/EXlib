package com.azathorpe.game.manage.game;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.system.GameInstance;
import com.azathorpe.game.system.ui.UISystem;
import org.lwjgl.opengl.GL;
import org.lwjgl.system.MemoryStack;

import java.nio.IntBuffer;

import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL11C.GL_DEPTH_TEST;
import static org.lwjgl.opengl.GL11C.GL_LESS;
import static org.lwjgl.opengl.GL11C.glDepthFunc;
import static org.lwjgl.opengl.GL11C.glEnable;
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

    @Override
    public final void initGame() {
        // 系统级初始化
        window.run();
        // 保存静态Game
        GameInstance.setInstance(this);
        GL.createCapabilities();
        sceneManager.setScene(new Scene.defaultScene(this));

        // FIXME: 这里需要抽象为对window的设置
//        if (window.enableDepthTest) {
//             Enable depth test
//            glEnable(GL_DEPTH_TEST);
//             Accept fragment if it closer to the camera than the former one
//            glDepthFunc(GL_LESS);
//        }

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

        // 初始化uiSystem
        uiSystem.init(window);
        // 初始化input
        input.init(window, () -> this);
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
            getCurrentScene().update(getWindow());         // 世界逻辑

            // 2. 再渲染：世界 pass（深度测试开）→ UI pass（内部关深度）
            getCurrentScene().render();                    // 用深度
            uiSystem.render(getCurrentScene());            // begin 关深度 → 画 → end 恢复

            getSceneManager().nxtFrame(this);

            glfwSwapBuffers(getWindow().getHandle());
            glfwPollEvents();
        }

        // 退出游戏 清理资源
        quit();
    }

    @Override
    public void quit() {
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

    @Override
    public long getWindowHandle() {
        return window.getHandle();
    }
}
