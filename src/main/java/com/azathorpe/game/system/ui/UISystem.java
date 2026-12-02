package com.azathorpe.game.system.ui;

import com.azathorpe.game.manage.game.Scene;
import com.azathorpe.game.manage.game.Window;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWMouseButtonCallback;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;

import static org.lwjgl.glfw.GLFW.glfwSetFramebufferSizeCallback;
import static org.lwjgl.glfw.GLFW.glfwSetMouseButtonCallback;

/**
 * UI系统
 */
public class UISystem {
    /**
     * 全局UI层
     * (Tips: 另一个局部UI层分发到了Scene上)
     */
    List<UILayer> globalLayers = new ArrayList<>();
    private final UIRenderer renderer = new UIRenderer();
    private final UIInput input = new UIInput();
    private boolean initialized = false;

    public UISystem() {
    }


    public void init(Window window) {
        int w = window.WINDOW_WIDTH, h = window.WINDOW_HEIGHT;
        renderer.init(w, h);
        initialized = true;

        // 注册系统级的UI回调
        // TODO : find way to shorten
        glfwSetMouseButtonCallback(window.getHandle(), new GLFWMouseButtonCallback() {
            @Override
            public void invoke(long window, int button, int action, int mods) {
                if (button == GLFW.GLFW_MOUSE_BUTTON_1) {
                    if (action == GLFW.GLFW_PRESS) {
                        handleInput(UIInputEvent.MOUSE_DOWN, UIMouseType.MOUSE_1);
                        handleInput(UIInputEvent.CLICK, UIMouseType.MOUSE_1);
                    } else
                        handleInput(UIInputEvent.MOUSE_UP, UIMouseType.MOUSE_1);
                } else if (button == GLFW.GLFW_MOUSE_BUTTON_2) {
                    if (action == GLFW.GLFW_PRESS) {
                        handleInput(UIInputEvent.MOUSE_DOWN, UIMouseType.MOUSE_2);
                        handleInput(UIInputEvent.CLICK, UIMouseType.MOUSE_2);
                    } else
                        handleInput(UIInputEvent.MOUSE_UP, UIMouseType.MOUSE_2);
                } else if (button == GLFW.GLFW_MOUSE_BUTTON_3) {
                    if (action == GLFW.GLFW_PRESS) {
                        handleInput(UIInputEvent.MOUSE_DOWN, UIMouseType.MOUSE_3);
                        handleInput(UIInputEvent.CLICK, UIMouseType.MOUSE_3);
                    } else
                        handleInput(UIInputEvent.MOUSE_UP, UIMouseType.MOUSE_3);
                } else if (button == GLFW.GLFW_MOUSE_BUTTON_4) {
                    if (action == GLFW.GLFW_PRESS) {
                        handleInput(UIInputEvent.MOUSE_DOWN, UIMouseType.MOUSE_4);
                        handleInput(UIInputEvent.CLICK, UIMouseType.MOUSE_4);
                    } else
                        handleInput(UIInputEvent.MOUSE_UP, UIMouseType.MOUSE_4);
                } else if (button == GLFW.GLFW_MOUSE_BUTTON_5) {
                    if (action == GLFW.GLFW_PRESS) {
                        handleInput(UIInputEvent.MOUSE_DOWN, UIMouseType.MOUSE_5);
                        handleInput(UIInputEvent.CLICK, UIMouseType.MOUSE_5);
                    } else
                        handleInput(UIInputEvent.MOUSE_UP, UIMouseType.MOUSE_5);
                }
            }
        });
    }

    public void resize(int width, int height) {
        renderer.resize(width, height);
    }

    /**
     * 逻辑上的更新(鼠标判定之类的)
     */
    public void update(Window window, Scene curScene) {
        // 获取当前鼠标的位置
        if (!initialized) return;
        // 读鼠标屏幕坐标
        try (var stack = org.lwjgl.system.MemoryStack.stackPush()) {
            var mx = stack.mallocDouble(1);
            var my = stack.mallocDouble(1);
            GLFW.glfwGetCursorPos(window.getHandle(), mx, my);
            input.mouseX = (float) mx.get(0);
            input.mouseY = (float) my.get(0);
        }
        input.mouseDown = GLFW.glfwGetMouseButton(window.getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;

        // 发送消息到所有UILayer
        for (UILayer layer : globalLayers)
            layer.update(0.016f, input);
        for (UILayer layer : curScene.getUiLayers())
            layer.update(0.016f, input);
    }

    /**
     * 渲染
     */
    public void render(Scene curScene) {
        renderer.begin();
        // 依照Layers绘制
        // 这里需要加上Scene内部的Layer一起考虑
        int sceneIndex = 0;
        for (int i = 0; i < globalLayers.size(); i++) {
            // 先把同级的所有Scene级UI渲染出来
            while (curScene.getUiLayers().size() > sceneIndex &&
                    curScene.getUiLayers().get(sceneIndex).priority <= globalLayers.get(i).priority) {
                curScene.getUiLayers().get(sceneIndex).render(renderer);
                sceneIndex++;
            }
            // 再渲染一层全局UI
            globalLayers.get(i).render(renderer);
        }
        // 把没渲染完的Scene UI渲染出来
        // Render all Scene UI which not finish yet
        while (curScene.getUiLayers().size() > sceneIndex) {
            curScene.getUiLayers().get(sceneIndex).render(renderer);
            sceneIndex++;
        }
        renderer.end();
    }

    public boolean handleInput(UIInputEvent event, UIMouseType mouseType) {
        // TODO: 也要为Scene级分发Input
        if (!initialized) return false;
        for (int i = globalLayers.size() - 1; i >= 0; i--) {
            if (globalLayers.get(i).handleInput(event, mouseType, input.mouseX, input.mouseY)) return true;
        }
        return false;
    }

    public void addGlobalLayer(UILayer uiLayer) {
        globalLayers.add(uiLayer);
        // sort
        globalLayers.sort((o1, o2) -> Integer.compare(o1.priority, o2.priority));
    }
}
