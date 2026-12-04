package com.azathorpe.game.system.ui.uis;

import com.azathorpe.game.opengl.shader.Texture;
import com.azathorpe.game.system.ui.*;
import com.azathorpe.utils.struct.color.FarbeN;
import org.joml.Vector4f;

public class UIButton extends UIElement {
    private Texture normal, hover, pressed;
    private Texture current;
    private final FarbeN tint = new FarbeN(1, 1, 1, 1);
    private Runnable onClick;
    private boolean isHovered, isPressed;

    // 无纹理：用纯色画（调试/占位用）
    private FarbeN normalColor = new FarbeN(0.2f, 0.6f, 1.0f, 1.0f);
    private FarbeN hoverColor = new FarbeN(0.3f, 0.7f, 1.0f, 1.0f);
    private FarbeN pressedColor = new FarbeN(0.1f, 0.4f, 0.8f, 1.0f);

    public UIButton(float x, float y, float w, float h, Texture normal) {
        super(x, y, w, h);
        this.normal = this.hover = this.pressed = this.current = normal;
    }

    public UIButton(float x, float y, float w, float h,
                    Texture normal, Texture hover, Texture pressed) {
        super(x, y, w, h);
        this.normal = normal;
        this.hover = hover;
        this.pressed = pressed;
        this.current = normal;
    }

    /**
     * 纯色按钮（无纹理）
     */
    public UIButton(float x, float y, float w, float h) {
        super(x, y, w, h);
    }

    public void setOnClick(Runnable r) {
        this.onClick = r;
    }

    @Override
    public void update(float dt, UIInput input) {
        boolean h = hitTest(input.mouseX, input.mouseY);
        if (h != isHovered) {
            isHovered = h;
            if (current != null) current = h ? (isPressed ? pressed : hover) : normal;
        }
    }

    @Override
    public void render(UIRenderer r) {
        if (!visible) return;
        if (current != null) {
            r.drawQuad(current, x, y, width, height, 0, 0, 1, 1, tint);
        } else {
            // 纯色：用一个 1x1 白色纹理或让 renderer 支持纯色
            r.drawColorQuad(x, y, width, height,
                    isPressed ? pressedColor : (isHovered ? hoverColor : normalColor));
        }
    }

    @Override
    public boolean handleInput(UIInputEvent event, UIMouseType mouseType, float px, float py) {
        if (!enabled || !hitTest(px, py)) return false;
        switch (event) {
            case MOUSE_DOWN -> {
                isPressed = true;
                if (current != null) current = pressed;
                return true;
            }
            case MOUSE_UP -> {
                isPressed = false;
                if (current != null) current = isHovered ? hover : normal;
                return true;
            }
            case CLICK -> {
                if (onClick != null) onClick.run();
                return true;
            }
            default -> {
                return false;
            }
        }
    }
}