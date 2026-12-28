package com.azathorpe.game.system.ui.uis;

import com.azathorpe.game.system.ui.UIElement;
import com.azathorpe.game.system.ui.UIInput;
import com.azathorpe.game.system.ui.UIInputEvent;
import com.azathorpe.game.system.ui.UIMouseType;
import com.azathorpe.game.system.ui.UIRenderer;
import com.azathorpe.utils.struct.color.FarbeN;

/**
 * 滑动条：支持水平/垂直方向、点击跳转、按住拖动、步长与范围限制。
 */
public class UISlider extends UIElement {
    @FunctionalInterface
    public interface OnValueChanged {
        void accept(float value);
    }

    private float min = 0f;
    private float max = 1f;
    private float value = 0f;
    private float step = 0f;          // <= 0 表示连续
    private boolean vertical = false;
    private boolean hovered = false;
    private boolean dragging = false;
    private float dragOffset = 0f;    // 按住滑块时记录指针相对滑块中心的偏移

    private final FarbeN trackColor = new FarbeN(0.2f, 0.2f, 0.25f, 1f);
    private final FarbeN fillColor = new FarbeN(0.25f, 0.55f, 1f, 1f);
    private final FarbeN thumbColor = new FarbeN(0.85f, 0.85f, 0.9f, 1f);
    private final FarbeN thumbHoverColor = new FarbeN(1f, 1f, 1f, 1f);
    private final FarbeN thumbPressedColor = new FarbeN(0.75f, 0.85f, 1f, 1f);

    private OnValueChanged onValueChanged;

    {
        interactive = true;
    }

    public UISlider(float x, float y, float w, float h) {
        super(x, y, w, h);
    }

    public UISlider(float x, float y, float w, float h, float min, float max) {
        super(x, y, w, h);
        setRange(min, max);
        this.value = min;
    }

    public UISlider setRange(float min, float max) {
        if (max <= min) throw new IllegalArgumentException("Slider max must be greater than min");
        this.min = min;
        this.max = max;
        value = clampAndSnap(value);
        return this;
    }

    /**
     * 设置步长，0 或负数表示连续滑动
     */
    public UISlider setStep(float step) {
        this.step = step;
        value = clampAndSnap(value);
        return this;
    }

    public UISlider setValue(float value) {
        applyValue(clampAndSnap(value), true);
        return this;
    }

    public float getValue() {
        return value;
    }

    public float getMin() {
        return min;
    }

    public float getMax() {
        return max;
    }

    public UISlider setVertical(boolean vertical) {
        this.vertical = vertical;
        return this;
    }

    public UISlider setOnValueChanged(OnValueChanged onValueChanged) {
        this.onValueChanged = onValueChanged;
        return this;
    }

    public UISlider setTrackColor(float r, float g, float b, float a) {
        trackColor.set(r, g, b, a);
        return this;
    }

    public UISlider setFillColor(float r, float g, float b, float a) {
        fillColor.set(r, g, b, a);
        return this;
    }

    public UISlider setThumbColor(float r, float g, float b, float a) {
        thumbColor.set(r, g, b, a);
        return this;
    }

    private float thumbW() {
        return vertical ? width : Math.min(height, width);
    }

    private float thumbH() {
        return vertical ? Math.min(width, height) : height;
    }

    private float trackLength() {
        return Math.max(0f, (vertical ? height - thumbH() : width - thumbW()));
    }

    private float trackStart() {
        return vertical ? y + thumbH() / 2f : x + thumbW() / 2f;
    }

    private float ratio() {
        return (value - min) / (max - min);
    }

    private float thumbCenter() {
        float r = ratio();
        if (vertical) return trackStart() + (1f - r) * trackLength();   // 垂直：下小上大
        return trackStart() + r * trackLength();
    }

    private float clampAndSnap(float v) {
        v = Math.max(min, Math.min(max, v));
        if (step > 0f) {
            v = min + Math.round((v - min) / step) * step;
            v = Math.max(min, Math.min(max, v));
        }
        return v;
    }

    private void applyValue(float v, boolean notify) {
        if (v == value) return;
        value = v;
        if (notify && onValueChanged != null) onValueChanged.accept(value);
    }

    private void updateFromPointer(float px, float py, float offset) {
        float len = trackLength();
        if (len <= 0f) return;
        float coord = (vertical ? py : px) - offset;
        float r = (coord - trackStart()) / len;
        if (vertical) r = 1f - r;
        r = Math.max(0f, Math.min(1f, r));
        applyValue(clampAndSnap(min + r * (max - min)), true);
    }

    @Override
    public void update(float dt, UIInput input) {
        hovered = hitTest(input.mouseX, input.mouseY);
        if (dragging) {
            if (!input.mouseDown || !enabled) {
                dragging = false;
            } else {
                updateFromPointer(input.mouseX, input.mouseY, dragOffset);
            }
        }
    }

    @Override
    public boolean handleInput(UIInputEvent event, UIMouseType mouseType, float px, float py) {
        if (event == UIInputEvent.MOUSE_UP) {
            if (!dragging) return false;
            dragging = false;
            hovered = hitTest(px, py);
            return true;
        }

        if (!enabled || !hitTest(px, py)) return false;

        if (event == UIInputEvent.MOUSE_DOWN) {
            if (mouseType != null && mouseType != UIMouseType.MOUSE_1) return false;
            hovered = true;
            dragging = true;

            // 点在滑块上时保持相对偏移，避免滑块瞬移；点在轨道上则直接跳到该位置
            float pointer = vertical ? py : px;
            float center = thumbCenter();
            float halfThumb = (vertical ? thumbH() : thumbW()) / 2f;
            if (pointer >= center - halfThumb && pointer <= center + halfThumb) {
                dragOffset = pointer - center;
            } else {
                dragOffset = 0f;
                updateFromPointer(px, py, 0f);
            }
            return true;
        }

        return event == UIInputEvent.CLICK;
    }

    @Override
    public void render(UIRenderer r) {
        if (!visible) return;

        FarbeN thumbFill = dragging ? thumbPressedColor : (hovered ? thumbHoverColor : thumbColor);

        if (!vertical) {
            float trackH = Math.max(4f, Math.min(height * 0.35f, height));
            float trackY = y + (height - trackH) / 2f;
            r.drawColorQuad(x, trackY, width, trackH, trackColor);

            float centerX = thumbCenter();
            r.drawColorQuad(x, trackY, Math.max(0f, centerX - x), trackH, fillColor);

            float tw = thumbW();
            r.drawColorQuad(centerX - tw / 2f, y, tw, height, thumbFill);
        } else {
            float trackW = Math.max(4f, Math.min(width * 0.35f, width));
            float trackX = x + (width - trackW) / 2f;
            r.drawColorQuad(trackX, y, trackW, height, trackColor);

            float centerY = thumbCenter();
            r.drawColorQuad(trackX, centerY, trackW, Math.max(0f, y + height - centerY), fillColor);

            float th = thumbH();
            r.drawColorQuad(x, centerY - th / 2f, width, th, thumbFill);
        }
    }
}
