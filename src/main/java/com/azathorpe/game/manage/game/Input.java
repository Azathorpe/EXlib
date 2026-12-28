package com.azathorpe.game.manage.game;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.BoxCollider2D;
import com.azathorpe.game.manage.MousePicker;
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
        // 1. 收集所有 BoxCollider2D
        List<BoxCollider2D> colliders = new ArrayList<>();
        for (GameObject go : currentScene.getGameObject()) {
            go.getComponentSafely(BoxCollider2D.class).ifPresent(colliders::add);
        }

        // 需要先知道当前鼠标世界坐标（用最新 cursor pos）
        double[] mx = new double[1], my = new double[1];
        glfwGetCursorPos(window.getHandle(), mx, my);
        // 屏幕坐标 → 世界坐标（取决于你的投影）
        float worldX = (float) mx[0];
        float worldY = (float) my[0];
        Vector3f vector3f = currentScene.camera.screenToWorld(worldX, worldY,
                window.WINDOW_WIDTH, window.WINDOW_HEIGHT,
                currentScene.camera.projection, currentScene.camera.view);
        worldX = vector3f.x;
        worldY = vector3f.y;

        // 更新 hover（保证 pressed 时 hovered 是最新的）
        mousePicker.update(game, colliders, worldX, worldY);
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