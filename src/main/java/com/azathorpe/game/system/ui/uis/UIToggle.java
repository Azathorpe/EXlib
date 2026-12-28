package com.azathorpe.game.system.ui.uis;

import com.azathorpe.game.system.ui.UIElement;
import com.azathorpe.game.system.ui.UIInput;
import com.azathorpe.game.system.ui.UIInputEvent;
import com.azathorpe.game.system.ui.UIMouseType;
import com.azathorpe.game.system.ui.UIRenderer;
import com.azathorpe.game.system.ui.font.Font;
import com.azathorpe.utils.struct.color.FarbeN;

/**
 * 开关/复选框：点击切换布尔值，可选右侧文字标签。
 */
public class UIToggle extends UIElement {
    @FunctionalInterface
    public interface OnChange {
        void accept(boolean value);
    }

    private boolean value = false;
    private boolean hovered = false;
    private boolean pressed = false;
    private Font font;
    private String label;
    private OnChange onChange;

    private final FarbeN boxColor = new FarbeN(0.15f, 0.15f, 0.18f, 1f);
    private final FarbeN boxHoverColor = new FarbeN(0.22f, 0.22f, 0.27f, 1f);
    private final FarbeN checkedColor = new FarbeN(0.25f, 0.55f, 1f, 1f);
    private final FarbeN borderColor = new FarbeN(0.5f, 0.5f, 0.58f, 1f);
    private final FarbeN checkColor = new FarbeN(1f, 1f, 1f, 1f);
    private final FarbeN labelColor = new FarbeN(0.95f, 0.95f, 0.95f, 1f);

    {
        interactive = true;
    }

    public UIToggle(float x, float y, float w, float h) {
        super(x, y, w, h);
    }

    public UIToggle(float x, float y, float w, float h, Font font, String label) {
        super(x, y, w, h);
        this.font = font;
        this.label = label;
    }

    public UIToggle setValue(boolean value) {
        if (this.value == value) return this;
        this.value = value;
        if (onChange != null) onChange.accept(value);
        return this;
    }

    public UIToggle toggle() {
        return setValue(!value);
    }

    public boolean getValue() {
        return value;
    }

    public UIToggle setOnChange(OnChange onChange) {
        this.onChange = onChange;
        return this;
    }

    public UIToggle setLabel(Font font, String label) {
        this.font = font;
        this.label = label;
        return this;
    }

    public UIToggle setBoxColor(float r, float g, float b, float a) {
        boxColor.set(r, g, b, a);
        return this;
    }

    public UIToggle setCheckedColor(float r, float g, float b, float a) {
        checkedColor.set(r, g, b, a);
        return this;
    }

    public UIToggle setBorderColor(float r, float g, float b, float a) {
        borderColor.set(r, g, b, a);
        return this;
    }

    public UIToggle setCheckColor(float r, float g, float b, float a) {
        checkColor.set(r, g, b, a);
        return this;
    }

    public UIToggle setLabelColor(float r, float g, float b, float a) {
        labelColor.set(r, g, b, a);
        return this;
    }

    private float boxSize() {
        return Math.max(0f, Math.min(width, height));
    }

    @Override
    public void update(float dt, UIInput input) {
        hovered = hitTest(input.mouseX, input.mouseY);
        if (pressed && !input.mouseDown) pressed = false;
    }

    @Override
    public boolean handleInput(UIInputEvent event, UIMouseType mouseType, float px, float py) {
        if (event == UIInputEvent.MOUSE_UP) {
            if (!pressed) return false;
            pressed = false;
            hovered = hitTest(px, py);
            return true;
        }

        if (!enabled || !hitTest(px, py)) return false;

        if (event == UIInputEvent.MOUSE_DOWN) {
            hovered = true;
            pressed = true;
            return true;
        }
        if (event == UIInputEvent.CLICK) {
            toggle();
            return true;
        }
        return false;
    }

    @Override
    public void render(UIRenderer r) {
        if (!visible) return;

        float size = boxSize();
        if (size <= 0f) return;

        // 外框
        r.drawColorQuad(x, y, size, size, borderColor);

        // 底色
        FarbeN bg = value ? checkedColor : (hovered ? boxHoverColor : boxColor);
        float inset = Math.min(1.5f, size / 4f);
        r.drawColorQuad(x + inset, y + inset, size - inset * 2f, size - inset * 2f, bg);

        // 选中标记（内嵌小方块）
        if (value) {
            float mark = size * 0.45f;
            r.drawColorQuad(x + (size - mark) / 2f, y + (size - mark) / 2f, mark, mark, checkColor);
        }

        // 文字标签
        if (label != null && !label.isEmpty() && font != null) {
            float baseline = y + (height - font.getFontSize()) / 2f + font.getAscent();
            font.drawText(r, label, x + size + 8f, baseline, labelColor);
        }
    }
}
