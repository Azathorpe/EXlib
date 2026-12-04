package com.azathorpe.game.system.ui.uis;

import com.azathorpe.game.opengl.shader.Texture;
import com.azathorpe.game.system.ui.UIElement;
import com.azathorpe.game.system.ui.UIRenderer;
import com.azathorpe.utils.struct.color.FarbeN;
import com.azathorpe.utils.struct.color.Pal;
import org.joml.Vector4f;

public class UIImage extends UIElement {
    private Texture current;
    private final FarbeN tint = new FarbeN(1, 1, 1, 1);

    public UIImage(float x, float y, float w, float h, Texture normal) {
        super(x, y, w, h);
        this.current = normal;
    }

    public UIImage(float x, float y, float w, float h) {
        super(x, y, w, h);
    }

    @Override
    public void render(UIRenderer r) {
        if (!visible) return;
        if (current != null) {
            r.drawQuad(current, x, y, width, height, 0, 0, 1, 1, tint);
        } else {
            r.drawColorQuad(x, y, width, height, Pal.AQUA.normalize());
        }
    }
}
