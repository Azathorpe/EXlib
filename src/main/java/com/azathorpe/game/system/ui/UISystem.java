package com.azathorpe.game.system.ui;

import com.azathorpe.game.manage.game.*;
import com.azathorpe.utils.struct.list.SkipList;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;

import java.nio.DoubleBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

import static org.lwjgl.glfw.GLFW.*;

/**
 * UI系统
 * 跳表这里还不能实现后序遍历
 * 所以如果UI渲染出bug(特别是不能按照优先级渲染, 问跳表去)
 */
public class UISystem {
    /**
     * 全局UI层
     * (Tips: 另一个局部UI层分发到了Scene上)
     */
    SkipList<UILayer> globalLayers = new SkipList<>();
    private final UIRenderer renderer = new UIRenderer();
    private final UIInput uiInput = new UIInput();
    private boolean initialized = false;
    /**
     * 用于判断CLICK
     */
    private UIElement pressedElement;

    public UISystem() {
    }


    public void init(Window window, SceneManager sceneManager, Input input) {
        int w = window.WINDOW_WIDTH, h = window.WINDOW_HEIGHT;
        renderer.init(w, h);
        initialized = true;

        // UI CallBack 通过Input分发事件
        input.registerMouseCallBack("ui-callback", (game, button, action, mods) -> {
            UIMouseType type = UIMouseType.fromGlfw(button);
            if (type == null) return;   // 超出 1~5 键，忽略

            // 1. 回调时鼠标坐标可能是上次 update 的旧值，重读一次
            try (MemoryStack stack = MemoryStack.stackPush()) {
                DoubleBuffer mx = stack.mallocDouble(1);
                DoubleBuffer my = stack.mallocDouble(1);
                GLFW.glfwGetCursorPos(game.getWindowHandle(), mx, my);
                uiInput.mouseX = (float) mx.get(0);
                uiInput.mouseY = (float) my.get(0);
            }

            // 2. 按下：记录命中的元素，发 MOUSE_DOWN
            if (action == GLFW_PRESS) {
                pressedElement = findHit(uiInput.mouseX, uiInput.mouseY, () -> sceneManager);
                if (pressedElement != null) {
                    pressedElement.handleInput(UIInputEvent.MOUSE_DOWN, type, uiInput.mouseX, uiInput.mouseY);
                }
            }
            // 3. 松开：发 MOUSE_UP，若松开和按下在同一元素则发 CLICK
            else if (action == GLFW_RELEASE) {
                UIElement released = findHit(uiInput.mouseX, uiInput.mouseY, () -> sceneManager);
                if (pressedElement != null) {
                    pressedElement.handleInput(UIInputEvent.MOUSE_UP, type, uiInput.mouseX, uiInput.mouseY);
                }
                if (pressedElement != null && pressedElement == released) {
                    pressedElement.handleInput(UIInputEvent.CLICK, type, uiInput.mouseX, uiInput.mouseY);
                }
                pressedElement = null;
            }
        });
    }

    /**
     * 从最上层往下找命中的元素：Global 优先（在上），再 Scene
     */
    private UIElement findHit(float x, float y, Supplier<SceneManager> sceneManagerSupplier) {
        SceneManager sceneManager = sceneManagerSupplier.get();
        if (sceneManager == null) {// 但是SceneManager不可能为Null, 他是final
            throw new IllegalArgumentException("Scene manager cannot be null");
        }
        Scene currentScene = sceneManager.getCurrentScene();

        for (UILayer layer : globalLayers) {
            UIElement e = layer.findHit(x, y);
            if (e != null) return e;
        }

//        for (int i = globalLayers.size() - 1; i >= 0; i--) {
//            UIElement e = globalLayers.get(i).findHit(x, y);
//            if (e != null) return e;
//        }
        if (currentScene != null) {
            List<UILayer> sceneLayers = currentScene.getUiLayers();
            for (int i = sceneLayers.size() - 1; i >= 0; i--) {
                UIElement e = sceneLayers.get(i).findHit(x, y);
                if (e != null) return e;
            }
        }
        return null;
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
            glfwGetCursorPos(window.getHandle(), mx, my);
            uiInput.mouseX = (float) mx.get(0);
            uiInput.mouseY = (float) my.get(0);
        }
        uiInput.mouseDown = GLFW.glfwGetMouseButton(window.getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;

        // 发送消息到所有UILayer
        for (UILayer layer : globalLayers)
            layer.update(0.016f, uiInput);
        for (UILayer layer : curScene.getUiLayers())
            layer.update(0.016f, uiInput);
    }

    /**
     * 渲染
     */
    public void render(Scene curScene) {
        renderer.begin();
        // 依照Layers绘制
        // 这里需要加上Scene内部的Layer一起考虑
        int sceneIndex = 0;
        for (UILayer layer : globalLayers) {// 先把同级的所有Scene级UI渲染出来
            while (curScene.getUiLayers().size() > sceneIndex &&
                    curScene.getUiLayers().get(sceneIndex).priority <= layer.priority) {
                curScene.getUiLayers().get(sceneIndex).render(renderer);
                sceneIndex++;
            }
            // 再渲染一层全局UI
            layer.render(renderer);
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
        for (UILayer layer : globalLayers)
            if (layer.handleInput(event, mouseType, uiInput.mouseX, uiInput.mouseY)) return true;
        return false;
    }

    public void addGlobalLayer(UILayer uiLayer) {
        globalLayers.add(uiLayer);
    }
}
