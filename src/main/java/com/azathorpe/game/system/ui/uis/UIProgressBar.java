package com.azathorpe.game.system.ui.uis;

import com.azathorpe.game.opengl.shader.Texture;
import com.azathorpe.game.system.ui.UIElement;
import com.azathorpe.game.system.ui.UIRenderer;
import com.azathorpe.utils.struct.color.FarbeN;

/**
 * 进度条：从左到右按 0~1 的比例填充，不参与鼠标交互。
 * 支持纯色或纹理（纹理按比例裁剪 UV）。
 */
public class UIProgressBar extends UIElement {
    private float value = 0f;
    private Texture background;
    private Texture fill;
    private final FarbeN backgroundColor = new FarbeN(0.15f, 0.15f, 0.18f, 1f);
    private final FarbeN fillColor = new FarbeN(0.2f, 0.75f, 0.35f, 1f);
    private final FarbeN tint = new FarbeN(1, 1, 1, 1);

    public UIProgressBar(float x, float y, float w, float h) {
        super(x, y, w, h);
    }

    public UIProgressBar(float x, float y, float w, float h, float value) {
        super(x, y, w, h);
        setValue(value);
    }

    /**
     * 设置进度（自动钳制到 [0, 1]）
     */
    public UIProgressBar setValue(float value) {
        this.value = Math.max(0f, Math.min(1f, value));
        return this;
    }

    public float getValue() {
        return value;
    }

    public UIProgressBar setBackgroundColor(float r, float g, float b, float a) {
        backgroundColor.set(r, g, b, a);
        return this;
    }

    public UIProgressBar setFillColor(float r, float g, float b, float a) {
        fillColor.set(r, g, b, a);
        return this;
    }

    public UIProgressBar setBackgroundTexture(Texture background) {
        this.background = background;
        return this;
    }

    public UIProgressBar setFillTexture(Texture fill) {
        this.fill = fill;
        return this;
    }

    /**
     * 同时设置背景和填充纹理，传 null 表示使用纯色
     */
    public UIProgressBar setTextures(Texture background, Texture fill) {
        this.background = background;
        this.fill = fill;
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

        if (value <= 0f || width <= 0f) return;
        float fillWidth = width * value;

        if (fill != null) {
            // 通过 UV 裁剪只显示纹理左侧对应比例的部分
            r.drawQuad(fill, x, y, fillWidth, height, 0, 0, value, 1, tint);
        } else {
            r.drawColorQuad(x, y, fillWidth, height, fillColor);
        }
    }
}
