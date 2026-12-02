package com.azathorpe.game.system.ui;

public abstract class UIElement {
    protected float x, y, width, height;
    protected boolean visible = true;
    protected boolean enabled = true;

    public UIElement() {
    }

    public UIElement(float x, float y, float width, float height) {
        this.x = x;
    }

    /**
     * 每帧更新（动画、hover 等），默认空
     */
    public void update(float dt) {
    }

    /**
     * 渲染：把自身 quad 交给 renderer
     */
    public abstract void render(UIRenderer r);


    public float getX() {
        return x;
    }

    public void setX(float x) {
        this.x = x;
    }

    public float getY() {
        return y;
    }

    public void setY(float y) {
        this.y = y;
    }

    public float getWidth() {
        return width;
    }

    public void setWidth(float width) {
        this.width = width;
    }

    public float getHeight() {
        return height;
    }

    public void setHeight(float height) {
        this.height = height;
    }

    public boolean isVisible() {
        return visible;
    }

    public void setVisible(boolean visible) {
        this.visible = visible;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
}
