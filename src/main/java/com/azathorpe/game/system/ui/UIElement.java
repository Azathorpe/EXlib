package com.azathorpe.game.system.ui;

public abstract class UIElement {
    protected float x, y, width, height;
    protected boolean visible = true;
    protected boolean enabled = true;
    /**
     * 是否参与鼠标命中（默认可视元素不拦截点击，交互控件需设为 true）
     */
    protected boolean interactive = false;
    /**
     * 是否拥有键盘焦点（由 UISystem 在鼠标按下命中时统一转移）
     */
    private boolean focused = false;

    public UIElement() {
    }

    public UIElement(float x, float y, float width, float height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    /**
     * 每帧更新（动画、hover 等），默认空
     */
    public void update(float dt, UIInput input) {
    }

    /**
     * 渲染：把自身 quad 交给 renderer
     */
    public abstract void render(UIRenderer r);

    /**
     * 命中测试（屏幕坐标）
     */
    public boolean hitTest(float px, float py) {
        return visible && enabled
                && px >= x && px <= x + width
                && py >= y && py <= y + height;
    }

    /**
     * 处理输入，返回是否消费
     */
    public boolean handleInput(UIInputEvent event, UIMouseType mouseType, float px, float py) {
        return false;
    }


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

    public boolean isInteractive() {
        return interactive;
    }

    public void setInteractive(boolean interactive) {
        this.interactive = interactive;
    }

    public boolean isFocused() {
        return focused;
    }

    public void setFocused(boolean focused) {
        this.focused = focused;
    }
}
