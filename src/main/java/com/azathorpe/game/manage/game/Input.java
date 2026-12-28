package com.azathorpe.game.manage.game;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.BoxCollider2D;
import com.azathorpe.game.manage.MousePicker;
import com.azathorpe.game.system.CameraSystem;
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

    /**
     * 鼠标回调 全局通过这个注册
     */
    private final Map<String, MouseHandler> mouseHandlers = new HashMap<>();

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

        // TODO: Input整合所有输入
        glfwSetMouseButtonCallback(window.getHandle(), (win, button, action, mods) -> {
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
        Scene currentScene = game.getCurrentScene();
        Window window = game.getWindow();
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

        // 需要先知道当前鼠标世界坐标（用最新 cursor pos）
        glfwGetCursorPos(window.getHandle(), cursorX, cursorY);
        // 屏幕坐标 → 世界坐标（由摄像机系统转换）
        cameraSystem.screenToWorld(cursorX[0], cursorY[0], 0f, mouseWorld);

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
}