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

    public Paddle() {
        this(new Farbe());
    }

    public Paddle(Farbe farbe) {
        this.addComponent(new Mesh(QUAD));
        this.addComponent(new Material(PROGRAM, farbe));

        // 单位四边形缩放后世界半宽 0.2、半高 0.02，与碰撞箱一致
        this.addComponent(new Transform(), Transform.class).scale.set(0.8f, 0.04f, 1f);

        this.addComponent(new BoxCollider2D() {
            {
                halfWidth = 0.4F;
                halfHeight = 0.02f;
            }
        });
    }
}
