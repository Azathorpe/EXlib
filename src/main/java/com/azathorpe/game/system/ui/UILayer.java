package com.azathorpe.game.system.ui;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * 分层的UI 依靠优先级/层级来确定渲染顺序
 */
public class UILayer implements Comparable<UILayer> {
    /**
     * 优先级(默认0 会按照这个排序)
     */
    public final int priority;
    private final String name;
    private final List<UIElement> children = new ArrayList<>();
    private boolean visible = true;

    public UILayer(String name) {
        this.name = name;
        priority = 0;
    }

    public UILayer(String name, int priority) {
        this.name = name;
        this.priority = priority;
    }

    public void add(UIElement e) {
        children.add(e);
    }

    public void remove(UIElement e) {
        children.remove(e);
    }

    public void clear() {
        children.clear();
    }

    public void update(float dt, UIInput input) {
        if (!visible) return;
        for (UIElement e : children) e.update(dt, input);
    }

    /**
     * 命中测试：从上层往下（后加的在上），命中即返回
     */
    public boolean hitTest(float x, float y) {
        if (!visible) return false;
        for (int i = children.size() - 1; i >= 0; i--) {
            if (children.get(i).hitTest(x, y)) return true;
        }
        return false;
    }

    public UIElement findHit(float x, float y) {
        for (int i = children.size() - 1; i >= 0; i--) {
            UIElement e = children.get(i);
            if (e.isInteractive() && e.hitTest(x, y)) return e;
        }
        return null;
    }

    public boolean handleInput(UIInputEvent event, UIMouseType mouseType, float x, float y) {
        if (!visible) return false;
        for (int i = children.size() - 1; i >= 0; i--) {
            if (children.get(i).handleInput(event, mouseType, x, y)) return true;
        }
        return false;
    }


    /**
     * 渲染：收集 quad 到 renderer（合批）
     */
    public void render(UIRenderer r) {
        if (!visible) return;
        for (UIElement e : children) e.render(r);
    }

    /**
     * 通过优先级来比较和排序
     * @param o the object to be compared.
     */
    @Override
    public int compareTo(@NotNull UILayer o) {
        return Integer.compare(priority, o.priority);
    }
}
