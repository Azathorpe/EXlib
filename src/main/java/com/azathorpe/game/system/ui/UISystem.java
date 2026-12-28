package com.azathorpe.game.system.ui;

import com.azathorpe.game.manage.game.*;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;

import java.nio.DoubleBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.lwjgl.glfw.GLFW.*;

/**
 * UI系统
 */
public class UISystem {
    /**
     * 全局UI层
     * (Tips: 另一个局部UI层分发到了Scene上)
     */
    final List<UILayer> globalLayers = new ArrayList<>();
    private static final Comparator<UILayer> LAYER_COMPARATOR =
            Comparator.comparingInt(l -> l.priority);

    private final UIRenderer renderer = new UIRenderer();
    private final UIInput uiInput = new UIInput();
    private final List<UILayer> orderedLayerBuffer = new ArrayList<>();
    private boolean initialized = false;
    private Input input;
    /**
     * 用于判断CLICK
     */
    private UIElement pressedElement;
    /**
     * 当前键盘焦点元素
     */
    private UIElement focusedElement;
    /**
     * 当前鼠标悬停元素，用于分发 MOUSE_ENTER / MOUSE_EXIT
     */
    private UIElement hoveredElement;

    public UISystem() {
    }


    public void init(Window window, Input input) {
        this.input = input;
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

            Scene scene = game.getCurrentScene();

            // 2. 按下：记录命中的元素，发 MOUSE_DOWN
            if (action == GLFW_PRESS) {
                pressedElement = findHit(scene, uiInput.mouseX, uiInput.mouseY);
                // 焦点转移：按下任意元素或空白处都会更新焦点
                if (focusedElement != pressedElement) {
                    if (focusedElement != null) focusedElement.setFocused(false);
                    focusedElement = pressedElement;
                    if (focusedElement != null) focusedElement.setFocused(true);
                }
                if (pressedElement != null) {
                    pressedElement.handleInput(UIInputEvent.MOUSE_DOWN, type, uiInput.mouseX, uiInput.mouseY);
                }
            }
            // 3. 松开：无条件向按下的元素发 MOUSE_UP，若松开和按下在同一元素则发 CLICK
            else if (action == GLFW_RELEASE) {
                UIElement pressed = pressedElement;
                pressedElement = null;
                if (pressed != null) {
                    pressed.handleInput(UIInputEvent.MOUSE_UP, type, uiInput.mouseX, uiInput.mouseY);
                }
                UIElement released = findHit(scene, uiInput.mouseX, uiInput.mouseY);
                if (pressed != null && pressed == released) {
                    pressed.handleInput(UIInputEvent.CLICK, type, uiInput.mouseX, uiInput.mouseY);
                }
            }
        });
    }

    /**
     * 按渲染顺序返回所有层：priority 升序；同优先级时场景层在下、全局层在上
     */
    private List<UILayer> orderedLayers(Scene scene) {
        orderedLayerBuffer.clear();
        if (scene != null)
            orderedLayerBuffer.addAll(scene.getUiLayers());
        orderedLayerBuffer.addAll(globalLayers);
        orderedLayerBuffer.sort(LAYER_COMPARATOR);   // List.sort 是稳定排序
        return orderedLayerBuffer;
    }

    /**
     * 从最上层往下找命中的元素（与渲染顺序严格相反）
     */
    private UIElement findHit(Scene scene, float x, float y) {
        List<UILayer> layers = orderedLayers(scene);
        for (int i = layers.size() - 1; i >= 0; i--) {
            UIElement e = layers.get(i).findHit(x, y);
            if (e != null) return e;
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
        update(window, curScene, 1f / 60f);
    }

    /**
     * 逻辑上的更新，使用真实帧间隔驱动 UI 动画
     */
    public void update(Window window, Scene curScene, float deltaTime) {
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

        // 分发键盘输入队列（由 Input 的 GLFW 回调收集）
        uiInput.textInput = input.consumeTypedText();
        var pressedKeys = input.consumePressedKeys();
        uiInput.backspacePressed = pressedKeys.contains(GLFW_KEY_BACKSPACE);
        uiInput.enterPressed = pressedKeys.contains(GLFW_KEY_ENTER) || pressedKeys.contains(GLFW_KEY_KP_ENTER);

        // 鼠标跨元素移动时分发 MOUSE_EXIT / MOUSE_ENTER
        UIElement currentHover = findHit(curScene, uiInput.mouseX, uiInput.mouseY);
        if (currentHover != hoveredElement) {
            if (hoveredElement != null)
                hoveredElement.handleInput(UIInputEvent.MOUSE_EXIT, UIMouseType.MOUSE_1,
                        uiInput.mouseX, uiInput.mouseY);
            hoveredElement = currentHover;
            if (hoveredElement != null)
                hoveredElement.handleInput(UIInputEvent.MOUSE_ENTER, UIMouseType.MOUSE_1,
                        uiInput.mouseX, uiInput.mouseY);
        }

        // 发送消息到所有UILayer
        for (UILayer layer : orderedLayers(curScene))
            layer.update(deltaTime, uiInput);
    }

    /**
     * 渲染
     */
    public void render(Scene curScene) {
        renderer.begin();
        for (UILayer layer : orderedLayers(curScene))
            layer.render(renderer);
        renderer.end();
    }

    public void addGlobalLayer(UILayer uiLayer) {
        globalLayers.add(uiLayer);
        globalLayers.sort(LAYER_COMPARATOR);   // 稳定排序，同优先级保持添加顺序
    }

    public void dispose() {
        pressedElement = null;
        focusedElement = null;
        hoveredElement = null;
        renderer.dispose();
    }
}
