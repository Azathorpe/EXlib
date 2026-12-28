package org.impl.azathorpe.arkanoid.entities;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.BoxCollider2D;
import com.azathorpe.game.gameobj.components.base.Material;
import com.azathorpe.game.gameobj.components.base.Mesh;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.opengl.Geometry;
import com.azathorpe.game.opengl.MeshFactory;
import com.azathorpe.game.opengl.shader.Program;
import com.azathorpe.game.opengl.shader.ProgramCache;
import com.azathorpe.utils.struct.color.Farbe;

public class Paddle extends GameObject {
    // 共享几何体与着色器程序
    private static final Geometry QUAD = MeshFactory.quad();
    private static final Program PROGRAM = ProgramCache.getOrCreate(
            "VertexShader/MainVertexShader.GLSL",
            "FragmentShader/MainFragmentShader.GLSL");

    private static final float BASE_HALF_WIDTH = 0.4f;
    private static final float MAX_HALF_WIDTH = 0.68f;

    public Paddle() {
        this(new Farbe());
    }

    public Paddle(Farbe farbe) {
        this.addComponent(new Mesh(QUAD));
        this.addComponent(new Material(PROGRAM, farbe));

        // 单位四边形缩放后世界半宽 0.4、半高 0.02，与碰撞箱一致
        this.addComponent(new Transform(), Transform.class).scale.set(BASE_HALF_WIDTH * 2f, 0.04f, 1f);

        this.addComponent(new BoxCollider2D() {
            {
                halfWidth = BASE_HALF_WIDTH;
                halfHeight = 0.02f;
            }
        });
    }

    /**
     * 扩展球拍宽度（带上限），同步视觉尺寸与碰撞箱
     */
    public boolean expand(float factor) {
        BoxCollider2D collider = getComponent(BoxCollider2D.class);
        float newHalf = Math.min(MAX_HALF_WIDTH, collider.halfWidth * factor);
        if (newHalf <= collider.halfWidth + 1e-5f)
            return false;
        collider.halfWidth = newHalf;
        getComponent(Transform.class).scale.x = newHalf * 2f;
        return true;
    }

    /**
     * 恢复初始宽度
     */
    public void resetWidth() {
        getComponent(BoxCollider2D.class).halfWidth = BASE_HALF_WIDTH;
        getComponent(Transform.class).scale.x = BASE_HALF_WIDTH * 2f;
    }

    public float getHalfWidth() {
        return getComponent(BoxCollider2D.class).halfWidth;
    }
}
