package com.azathorpe.game.system.ui.uis;

import com.azathorpe.game.opengl.shader.Texture;
import com.azathorpe.game.system.ui.UIElement;
import com.azathorpe.game.system.ui.UIInput;
import com.azathorpe.game.system.ui.UIInputEvent;
import com.azathorpe.game.system.ui.UIRenderer;
import org.joml.Vector4f;

public class UIButton extends UIElement {
    private final Texture normal, hover, pressed;
    private Texture current;
    private final Vector4f tint = new Vector4f(1, 1, 1, 1);
    private Runnable onClick;
    private boolean isHovered, isPressed;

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

    public void setOnClick(Runnable r) {
        this.onClick = r;
    }

    @Override
    public void update(float dt, UIInput input) {
        boolean h = hitTest(input.mouseX, input.mouseY);
        if (h != isHovered) {
            isHovered = h;
            current = h ? (isPressed ? pressed : hover) : normal;
        }
    }

    @Override
    public void render(UIRenderer r) {
        if (!visible) return;
        r.drawQuad(current, x, y, width, height, 0, 0, 1, 1, tint);
    }

    @Override
    public boolean handleInput(UIInputEvent event, float px, float py) {
        if (!enabled || !hitTest(px, py)) return false;
        switch (event) {
            case MOUSE_DOWN -> {
                isPressed = true;
                current = pressed;
                return true;
            }
            case MOUSE_UP -> {
                isPressed = false;
                current = isHovered ? hover : normal;
                return true;
            }
            case CLICK -> {
                System.out.println("Clicked");
                if (onClick != null) onClick.run();
                return true;
            }
            default -> {
                return false;
            }
        }
    }
}