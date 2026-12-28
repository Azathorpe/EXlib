package com.azathorpe.game.manage.game;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.BoxCollider2D;
import com.azathorpe.game.manage.MousePicker;
import com.azathorpe.game.system.CameraSystem;
import org.joml.Vector2f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import static org.lwjgl.glfw.GLFW.*;

/**
 * Input
 * 管理全局的Input, 包括UI, 所以此处需要分发给UI部分
 * 不适合每帧都检测(as so far)
 */
public class Input {
    private final Map<Integer, List<KeyHandler>> keyHandlers = new HashMap<>();
    private Supplier<Game> getGame;
    // 采集鼠标动作 FIXME: 这里后面大概率不能留
    MousePicker mousePicker = new MousePicker();

    // 每帧复用缓冲，避免 GLFW 查询与拾取时分配临时对象
    private final double[] cursorX = new double[1];
    private final double[] cursorY = new double[1];
    private final Vector3f mouseWorld = new Vector3f();
    private final List<BoxCollider2D> colliderBuffer = new ArrayList<>();

    // 鼠标状态：逻辑窗口坐标（左上角原点）、按键按下状态、按下起点与滚轮累计
    private static final float DRAG_THRESHOLD = 4f;
    private final boolean[] mouseButtonsDown = new boolean[GLFW_MOUSE_BUTTON_LAST + 1];
    private final double[] mouseDownX = new double[GLFW_MOUSE_BUTTON_LAST + 1];
    private final double[] mouseDownY = new double[GLFW_MOUSE_BUTTON_LAST + 1];
    private double mouseX, mouseY;
    private double scrollDeltaX, scrollDeltaY;

    /**
     * 鼠标回调 全局通过这个注册
     */
    private final Map<String, MouseHandler> mouseHandlers = new HashMap<>();
    /**
     * 滚轮回调 全局通过这个注册
     */
    private final Map<String, ScrollHandler> scrollHandlers = new HashMap<>();

    // 文本输入队列（GLFW char 回调写入，UISystem 每帧消费后交给 UIInput）
    private final StringBuilder pendingTypedText = new StringBuilder();
    // 本批按下的按键（含重复），用于 UI 键盘操作
    private final Set<Integer> pendingPressedKeys = new HashSet<>();

    public void init(Window window, Supplier<Game> game) {
        getGame = game;
        glfwSetKeyCallback(window.getHandle(), (win, key, scancode, action, mods) -> {
            if (action == GLFW_PRESS || action == GLFW_REPEAT) pendingPressedKeys.add(key);
            List<KeyHandler> handlers = keyHandlers.get(key);
            if (handlers != null)
                for (KeyHandler h : handlers) h.handle(getGame.get(), key, action, mods);
        });

        // 字符输入（已处理 Shift/输入法等），供输入框使用
        glfwSetCharCallback(window.getHandle(), (win, codepoint) -> pendingTypedText.appendCodePoint(codepoint));

        // 鼠标坐标回调：业务层通过 getMouseX/Y 读取，避免直接调用 GLFW
        glfwSetCursorPosCallback(window.getHandle(), (win, xpos, ypos) -> {
            mouseX = xpos;
            mouseY = ypos;
        });

        // 滚轮回调：累计到 consumeScrollDelta，同时分发给注册的监听器
        glfwSetScrollCallback(window.getHandle(), (win, xoffset, yoffset) -> {
            scrollDeltaX += xoffset;
            scrollDeltaY += yoffset;
            if (!scrollHandlers.isEmpty())
                scrollHandlers.forEach((k, v) -> v.handle(getGame.get(), xoffset, yoffset));
        });

        glfwSetMouseButtonCallback(window.getHandle(), (win, button, action, mods) -> {
            // 先更新按键状态与拖拽起点，再分发回调，保证回调内可立即读到最新状态
            if (button >= 0 && button < mouseButtonsDown.length) {
                glfwGetCursorPos(win, cursorX, cursorY);
                mouseX = cursorX[0];
                mouseY = cursorY[0];
                if (action == GLFW_PRESS) {
                    mouseButtonsDown[button] = true;
                    mouseDownX[button] = mouseX;
                    mouseDownY[button] = mouseY;
                } else if (action == GLFW_RELEASE) {
                    mouseButtonsDown[button] = false;
                }
            }
            mouseHandlers.forEach((k, v) -> v.handle(getGame.get(), button, action, mods));
            // FIXME: 更改MousePicker的逻辑
            boolean pressed = (action == GLFW_PRESS);
            mousePicker.onMouseButton(game.get(), button, pressed);
        });
    }

    /**
     * 更新input(暂时主要是关于鼠标的, 键盘部分交给GLFW的回调了)
     */
    public void update(Game game) {
        Window window = game.getWindow();
        // 先读取鼠标坐标，保证无摄像机场景也能获取鼠标位置
        glfwGetCursorPos(window.getHandle(), cursorX, cursorY);
        mouseX = cursorX[0];
        mouseY = cursorY[0];

        Scene currentScene = game.getCurrentScene();
        if (currentScene == null)
            return;
        CameraSystem cameraSystem = currentScene.getCameraSystem();
        if (cameraSystem.getActiveCamera() == null)
            return;

        // 1. 收集所有 BoxCollider2D（复用缓冲）
        colliderBuffer.clear();
        for (GameObject go : currentScene.getGameObjectList()) {
            BoxCollider2D collider = go.getComponentOrNull(BoxCollider2D.class);
            if (collider != null)
                colliderBuffer.add(collider);
        }

        // 屏幕坐标 → 世界坐标（由摄像机系统转换）
        cameraSystem.screenToWorld(mouseX, mouseY, 0f, mouseWorld);

        // 更新 hover（保证 pressed 时 hovered 是最新的）
        mousePicker.update(game, colliderBuffer, mouseWorld.x, mouseWorld.y);
    }

    /**
     * 注册某个键的回调(全局)
     */
    public void registerKeyCallBack(int key, KeyHandler handler) {
        keyHandlers.computeIfAbsent(key, k -> new ArrayList<>()).add(handler);
    }

    /**
     * 注销某个键的回调
     */
    public void unregisterKeyCallBack(int key, KeyHandler handler) {
        List<KeyHandler> list = keyHandlers.get(key);
        if (list != null) list.remove(handler);
    }

    public void registerMouseCallBack(String name, MouseHandler handler) {
        mouseHandlers.put(name, handler);
    }

    public boolean unregisterMouseCallBack(String name) {
        return mouseHandlers.remove(name) != null;
    }

    /**
     * 注册滚轮回调（全局）
     */
    public void registerScrollCallBack(String name, ScrollHandler handler) {
        scrollHandlers.put(name, handler);
    }

    public boolean unregisterScrollCallBack(String name) {
        return scrollHandlers.remove(name) != null;
    }

    /**
     * 当前鼠标逻辑窗口坐标 X（左上角原点）
     */
    public float getMouseX() {
        return (float) mouseX;
    }

    /**
     * 当前鼠标逻辑窗口坐标 Y（左上角原点）
     */
    public float getMouseY() {
        return (float) mouseY;
    }

    /**
     * 读取当前鼠标逻辑窗口坐标
     */
    public Vector2f getMousePosition(Vector2f dest) {
        return dest.set((float) mouseX, (float) mouseY);
    }

    /**
     * 指定鼠标按键当前是否按下（参数为 GLFW 鼠标按键常量）
     */
    public boolean isMouseButtonDown(int button) {
        return button >= 0 && button < mouseButtonsDown.length && mouseButtonsDown[button];
    }

    /**
     * 指定鼠标按键是否处于拖拽状态（按下且移动超过阈值）
     */
    public boolean isMouseDragging(int button) {
        if (!isMouseButtonDown(button))
            return false;
        float dx = (float) (mouseX - mouseDownX[button]);
        float dy = (float) (mouseY - mouseDownY[button]);
        return dx * dx + dy * dy >= DRAG_THRESHOLD * DRAG_THRESHOLD;
    }

    /**
     * 读取指定鼠标按键本次按下的起点坐标
     */
    public Vector2f getMouseDownPosition(int button, Vector2f dest) {
        if (button < 0 || button >= mouseButtonsDown.length)
            return dest.set(0f, 0f);
        return dest.set((float) mouseDownX[button], (float) mouseDownY[button]);
    }

    /**
     * 读取指定鼠标按键从按下起点到当前位置的位移
     */
    public Vector2f getMouseDragDelta(int button, Vector2f dest) {
        if (button < 0 || button >= mouseButtonsDown.length)
            return dest.set(0f, 0f);
        return dest.set((float) (mouseX - mouseDownX[button]),
                (float) (mouseY - mouseDownY[button]));
    }

    /**
     * 取出并清空自上次调用以来累计的滚轮偏移（x/y）
     */
    public Vector2f consumeScrollDelta(Vector2f dest) {
        dest.set((float) scrollDeltaX, (float) scrollDeltaY);
        scrollDeltaX = 0;
        scrollDeltaY = 0;
        return dest;
    }

    /**
     * 是否有尚未消费的滚轮偏移
     */
    public boolean hasScrollDelta() {
        return scrollDeltaX != 0 || scrollDeltaY != 0;
    }

    /**
     * 取出并清空自上次调用以来输入的文本
     */
    public String consumeTypedText() {
        if (pendingTypedText.isEmpty()) return "";
        String text = pendingTypedText.toString();
        pendingTypedText.setLength(0);
        return text;
    }

    /**
     * 取出并清空本批按下的按键（GLFW key，包含按住重复）
     */
    public Set<Integer> consumePressedKeys() {
        if (pendingPressedKeys.isEmpty()) return Set.of();
        Set<Integer> keys = new HashSet<>(pendingPressedKeys);
        pendingPressedKeys.clear();
        return keys;
    }

    /**
     * 清空所有（场景切换时用）
     */
    public void clear() {
        keyHandlers.clear();
    }

    @FunctionalInterface
    public interface KeyHandler {
        void handle(Game game, int key, int action, int mods);
    }

    @FunctionalInterface
    public interface MouseHandler {
        void handle(Game game, int button, int action, int mods);
    }

    @FunctionalInterface
    public interface ScrollHandler {
        void handle(Game game, double xOffset, double yOffset);
    }
}