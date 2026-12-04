package com.azathorpe.game.system.ui.uis;

import com.azathorpe.game.opengl.shader.Texture;
import com.azathorpe.game.system.ui.UIElement;
import com.azathorpe.game.system.ui.UIInputEvent;
import com.azathorpe.game.system.ui.UIMouseType;
import com.azathorpe.game.system.ui.UIRenderer;
import com.azathorpe.game.system.ui.font.Font;

public class UILabelButton extends UIElement {
    UIText text;
    UIButton button;

    public UILabelButton(UIText text, UIButton button) {
        this.text = text;
        this.button = button;
    }

    public UILabelButton(int x, int y, int w, int h, Font font, String text, Texture texture) {
        this.text = new UIText(x, y, text, font);
        this.button = new UIButton(x, y, w, h, texture);
    }

    public void setOnClick(Runnable r){
        this.button.setOnClick(r);
    }

    @Override
    public void render(UIRenderer r) {
        button.render(r);
        text.render(r);
    }

    @Override
    public boolean handleInput(UIInputEvent event, UIMouseType mouseType, float px, float py) {
        return button.handleInput(event, mouseType, px, py);
    }
}
