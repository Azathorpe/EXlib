package com.azathorpe.game.system.ui.uis;

import com.azathorpe.game.opengl.shader.Texture;
import com.azathorpe.game.system.ui.UIElement;
import com.azathorpe.game.system.ui.UIInput;
import com.azathorpe.game.system.ui.UIInputEvent;
import com.azathorpe.game.system.ui.UIMouseType;
import com.azathorpe.game.system.ui.UIRenderer;
import com.azathorpe.game.system.ui.font.Font;

public class UILabelButton extends UIElement {
    UIText text;
    UIButton button;

    public UILabelButton(UIText text, UIButton button) {
        super(button.getX(), button.getY(), button.getWidth(), button.getHeight());
        this.text = text;
        this.button = button;
        this.interactive = true;
    }

    public UILabelButton(int x, int y, int w, int h, Font font, String text, Texture texture) {
        super(x, y, w, h);
        this.text = new UIText(x, y, text, font);
        this.button = new UIButton(x, y, w, h, texture);
        this.interactive = true;
    }

    public void setOnClick(Runnable r) {
        this.button.setOnClick(r);
    }

    @Override
    public void update(float dt, UIInput input) {
        if (!visible) return;
        button.update(dt, input);
        text.update(dt, input);
    }

    @Override
    public void render(UIRenderer r) {
        if (!visible) return;
        button.render(r);
        text.render(r);
    }

    @Override
    public boolean hitTest(float px, float py) {
        return visible && enabled && button.hitTest(px, py);
    }

    @Override
    public boolean handleInput(UIInputEvent event, UIMouseType mouseType, float px, float py) {
        return button.handleInput(event, mouseType, px, py);
    }
}
