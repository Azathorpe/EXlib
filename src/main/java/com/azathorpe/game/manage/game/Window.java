package com.azathorpe.game.manage.game;

import org.lwjgl.Version;
import org.lwjgl.glfw.GLFWErrorCallback;
import org.lwjgl.glfw.GLFWVidMode;
import org.lwjgl.system.MemoryStack;

import java.nio.IntBuffer;

import static org.lwjgl.glfw.Callbacks.glfwFreeCallbacks;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL11C.*;
import static org.lwjgl.system.MemoryStack.stackPush;
import static org.lwjgl.system.MemoryUtil.NULL;

/**
 * Window 强制被Game类管理
 */
public final class Window {
    // The window handle
    private long window;

    public int WINDOW_WIDTH = 800;
    public int WINDOW_HEIGHT = 600;
    // 实际帧缓冲像素尺寸（HiDPI/系统缩放下可能大于逻辑窗口尺寸）
    public int FRAMEBUFFER_WIDTH = 800;
    public int FRAMEBUFFER_HEIGHT = 600;

    // 窗口配置（由 Game 在创建窗口前设置，也可由子类覆写 Game 配置钩子提供）
    private String title = "LWJGL Game";
    private boolean visible = true;

    /**
     * 设置窗口标题；窗口已创建时会立即应用
     */
    public Window setTitle(String title) {
        this.title = title == null ? "" : title;
        if (window != NULL)
            glfwSetWindowTitle(window, this.title);
        return this;
    }

    public String getTitle() {
        return title;
    }

    /**
     * 设置初始逻辑窗口尺寸（应在创建窗口前调用）
     */
    public Window setInitialSize(int width, int height) {
        if (width <= 0 || height <= 0)
            throw new IllegalArgumentException("Window size must be positive");
        this.WINDOW_WIDTH = width;
        this.WINDOW_HEIGHT = height;
        return this;
    }

    /**
     * 设置窗口是否可见；窗口已创建时会立即显示/隐藏
     */
    public Window setVisible(boolean visible) {
        this.visible = visible;
        if (window != NULL) {
            if (visible)
                glfwShowWindow(window);
            else
                glfwHideWindow(window);
        }
        return this;
    }

    public boolean isVisible() {
        return visible;
    }

    public void run() {
        System.out.println("Hello LWJGL " + Version.getVersion() + "!");
        init();
    }

    public void init() {
        // Setup an error callback. The default implementation
        // will print the error message in System.err.
        GLFWErrorCallback.createPrint(System.err).set();

        // Initialize GLFW. Most GLFW functions will not work before doing this.
        if (!glfwInit())
            throw new IllegalStateException("Unable to initialize GLFW");

        // Configure GLFW
        glfwDefaultWindowHints(); // optional, the current window hints are already the default
        glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE); // the window will stay hidden after creation
        glfwWindowHint(GLFW_RESIZABLE, GLFW_TRUE); // the window will be resizable

        // Create the window
        window = glfwCreateWindow(WINDOW_WIDTH, WINDOW_HEIGHT, title, NULL, NULL);
        if (window == NULL)
            throw new RuntimeException("Failed to create the GLFW window");

        // Get the thread stack and push a new frame
        try (MemoryStack stack = stackPush()) {
            IntBuffer pWidth = stack.mallocInt(1); // int*
            IntBuffer pHeight = stack.mallocInt(1); // int*

            // Get the window size passed to glfwCreateWindow
            if (glfwGetPlatform() != GLFW_PLATFORM_WAYLAND)
                glfwGetWindowSize(window, pWidth, pHeight);

            // Get the resolution of the primary monitor
            GLFWVidMode vidmode = glfwGetVideoMode(glfwGetPrimaryMonitor());

            // Center the window
            if (glfwGetPlatform() != GLFW_PLATFORM_WAYLAND)
                glfwSetWindowPos(
                        window,
                        (vidmode.width() - pWidth.get(0)) / 2,
                        (vidmode.height() - pHeight.get(0)) / 2
                );
        } // the stack frame is popped automatically

        // Make the OpenGL context current
        glfwMakeContextCurrent(window);
        // 记录真实窗口与帧缓冲尺寸，供所有后续创建的 Scene 与摄像机系统使用
        try (MemoryStack stack = stackPush()) {
            IntBuffer w = stack.mallocInt(1);
            IntBuffer h = stack.mallocInt(1);
            glfwGetWindowSize(window, w, h);
            if (w.get(0) > 0 && h.get(0) > 0) {
                WINDOW_WIDTH = w.get(0);
                WINDOW_HEIGHT = h.get(0);
            }
            glfwGetFramebufferSize(window, w, h);
            if (w.get(0) > 0 && h.get(0) > 0) {
                FRAMEBUFFER_WIDTH = w.get(0);
                FRAMEBUFFER_HEIGHT = h.get(0);
            }
        }
        // Enable v-sync
        glfwSwapInterval(1);

        // Make the window visible
        if (visible)
            glfwShowWindow(window);
        else
            glfwHideWindow(window);
    }

    public void quit() {
        // Free the window callbacks and destroy the window
        glfwFreeCallbacks(window);
        glfwDestroyWindow(window);

        // Terminate GLFW and free the error callback
        glfwTerminate();
        glfwSetErrorCallback(null).free();
    }

    public long getHandle() {
        return window;
    }
}
