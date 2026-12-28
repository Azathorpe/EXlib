package com.azathorpe.game.system.ui.uis;

import com.azathorpe.game.opengl.shader.Texture;
import com.azathorpe.game.system.ui.UIElement;
import com.azathorpe.game.system.ui.UIRenderer;
import com.azathorpe.utils.struct.color.FarbeN;

/**
 * 面板：纯色或纹理背景 + 可选边框的基础背景元素，不参与鼠标交互。
 * 用于对话框背景、HUD 底板、半透明遮罩等常用场景。
 */
public class UIPanel extends UIElement {
    private Texture background;
    private final FarbeN backgroundColor = new FarbeN(0.12f, 0.12f, 0.15f, 0.9f);
    private final FarbeN borderColor = new FarbeN(0.35f, 0.35f, 0.4f, 1f);
    private final FarbeN tint = new FarbeN(1, 1, 1, 1);
    private float borderWidth = 1f;

    public UIPanel(float x, float y, float w, float h) {
        super(x, y, w, h);
    }

    public UIPanel(float x, float y, float w, float h, FarbeN backgroundColor) {
        super(x, y, w, h);
        this.backgroundColor.set(backgroundColor.r, backgroundColor.g, backgroundColor.b, backgroundColor.a);
    }

    public UIPanel(float x, float y, float w, float h, Texture background) {
        super(x, y, w, h);
        this.background = background;
    }

    public UIPanel setBackgroundColor(float r, float g, float b, float a) {
        backgroundColor.set(r, g, b, a);
        return this;
    }

    public UIPanel setBackgroundTexture(Texture background) {
        this.background = background;
        return this;
    }

    public UIPanel setBorderColor(float r, float g, float b, float a) {
        borderColor.set(r, g, b, a);
        return this;
    }

    public UIPanel setBorderWidth(float borderWidth) {
        this.borderWidth = Math.max(0f, borderWidth);
        return this;
    }

    @Override
    public void render(UIRenderer r) {
        if (!visible) return;

        if (background != null) {
            r.drawQuad(background, x, y, width, height, 0, 0, 1, 1, tint);
        } else {
            r.drawColorQuad(x, y, width, height, backgroundColor);
        }

        if (borderWidth > 0f && borderColor.a > 0f) {
            r.drawColorQuad(x, y, width, borderWidth, borderColor);
            r.drawColorQuad(x, y + height - borderWidth, width, borderWidth, borderColor);
            r.drawColorQuad(x, y, borderWidth, height, borderColor);
            r.drawColorQuad(x + width - borderWidth, y, borderWidth, height, borderColor);
        }
    }
}
