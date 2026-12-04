package com.azathorpe.game.system.ui.uis;

import com.azathorpe.game.system.ui.UIElement;
import com.azathorpe.game.system.ui.UIRenderer;
import com.azathorpe.game.system.ui.font.Font;
import com.azathorpe.utils.struct.color.FarbeN;
import org.joml.Vector4f;

public class UIText extends UIElement {
    private String text;
    private final Font font;
    private final FarbeN color = new FarbeN(1, 1, 1, 1);

    public UIText(float x, float y, String text, Font font) {
        super(x, y, 0, 0);   // 宽高由文本测量决定
        this.text = text;
        this.font = font;
        this.width = font.measureWidth(text);
        this.height = font.getFontSize();
    }

    public UIText setText(String text) {
        this.text = text;
        this.width = font.measureWidth(text);   // 更新宽高（命中测试/布局用）
        return this;
    }

    public String getText() { return text; }

    public UIText setColor(float r, float g, float b, float a) {
        color.set(r, g, b, a);
        return this;
    }

    @Override
    public void render(UIRenderer r) {
        if (!visible || text.isEmpty()) return;
        font.drawText(r, text, x, y + font.getAscent(), color);   // y 是顶部，加 ascent 到基线
    }
}