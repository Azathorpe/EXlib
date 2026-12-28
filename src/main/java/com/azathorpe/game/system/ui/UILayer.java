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

    // 层裁剪区域（逻辑 UI 坐标）
    private boolean clipEnabled = false;
    private float clipX, clipY, clipWidth, clipHeight;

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
     * 设置层裁剪区域（逻辑 UI 坐标）
     */
    public UILayer setClip(float x, float y, float width, float height) {
        this.clipEnabled = true;
        this.clipX = x;
        this.clipY = y;
        this.clipWidth = width;
        this.clipHeight = height;
        return this;
    }

    /**
     * 取消层裁剪
     */
    public UILayer clearClip() {
        this.clipEnabled = false;
        return this;
    }

    public boolean isClipEnabled() {
        return clipEnabled;
    }

    private boolean insideClip(float x, float y) {
        return !clipEnabled
                || (x >= clipX && x <= clipX + clipWidth
                && y >= clipY && y <= clipY + clipHeight);
    }

    /**
     * 水平排列所有子元素：按顺序设置 x，y 固定，spacing 为元素间距
     */
    public void layoutHorizontal(float startX, float y, float spacing) {
        float cursorX = startX;
        for (UIElement e : children) {
            e.setX(cursorX);
            e.setY(y);
            cursorX += e.getWidth() + spacing;
        }
    }

    /**
     * 垂直排列所有子元素：按顺序设置 y，x 固定，spacing 为元素间距
     */
    public void layoutVertical(float x, float startY, float spacing) {
        float cursorY = startY;
        for (UIElement e : children) {
            e.setX(x);
            e.setY(cursorY);
            cursorY += e.getHeight() + spacing;
        }
    }

    /**
     * 命中测试：从上层往下（后加的在上），命中即返回
     */
    public boolean hitTest(float x, float y) {
        if (!visible || !insideClip(x, y)) return false;
        for (int i = children.size() - 1; i >= 0; i--) {
            if (children.get(i).hitTest(x, y)) return true;
        }
        return false;
    }

    public UIElement findHit(float x, float y) {
        if (!visible || !insideClip(x, y)) return null;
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
        if (clipEnabled)
            r.pushClip(clipX, clipY, clipWidth, clipHeight);
        for (UIElement e : children) e.render(r);
        if (clipEnabled)
            r.popClip();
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
