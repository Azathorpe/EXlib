package com.azathorpe.game.system.ui;

import java.util.ArrayList;
import java.util.List;

/**
 * 分层的UI 依靠优先级/层级来确定渲染顺序
 */
public class UILayer {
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
     * 渲染：收集 quad 到 renderer（合批）
     */
    public void render(UIRenderer r) {
        if (!visible) return;
        for (UIElement e : children) e.render(r);
    }
}
