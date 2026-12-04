package org.impl.azathorpe.arkanoid.entities;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.BoxCollider2D;
import com.azathorpe.game.gameobj.components.UpdateComponent;
import com.azathorpe.game.gameobj.components.base.Material;
import com.azathorpe.game.gameobj.components.base.Mesh;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.manage.game.Game;
import com.azathorpe.game.opengl.VBO;
import com.azathorpe.game.opengl.VertexAttribPointer;
import com.azathorpe.game.opengl.shader.FragmentShader;
import com.azathorpe.game.opengl.shader.Program;
import com.azathorpe.game.opengl.shader.VertexShader;
import com.azathorpe.utils.struct.color.FarbeN;

import java.nio.file.Path;

import static org.lwjgl.opengl.GL11C.GL_FLOAT;
import static org.lwjgl.opengl.GL15C.GL_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15C.GL_STATIC_DRAW;

public class Item extends GameObject {
    private static final float HALF = 0.03f;   // 掉落物大小
    private static final float FALL_SPEED = 0.008f;
    private final ItemType type;
    private boolean collected = false;

    public Item(ItemType type) {
        this.type = type;

        // 顶点：小方块
        float[] vertex = {
                -HALF, -HALF, 0, HALF, -HALF, 0, -HALF, HALF, 0,
                HALF, -HALF, 0, HALF, HALF, 0, -HALF, HALF, 0
        };
        FarbeN c = type.color.normalize();
        float[] colors = new float[vertex.length];
        for (int i = 0; i < colors.length; i += 3) {
            colors[i] = c.r;
            colors[i + 1] = c.g;
            colors[i + 2] = c.b;
        }

        addComponent(new Mesh(
                vertex.length / 3,
                new VBO(GL_ARRAY_BUFFER, vertex, GL_STATIC_DRAW,
                        new VertexAttribPointer(0, 3, GL_FLOAT, false, 0, 0)),
                new VBO(GL_ARRAY_BUFFER, colors, GL_STATIC_DRAW,
                        new VertexAttribPointer(1, 3, GL_FLOAT, false, 0, 0))
        ));
        addComponent(new Material(new Program(
                new VertexShader(Path.of("/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/resources/VertexShader/MainVertexShader.GLSL")),
                new FragmentShader(Path.of("/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/resources/FragmentShader/MainFragmentShader.GLSL"))
        ), type.color));
        addComponent(new Transform());

        // 下落 + 越界销毁
        addComponent(new UpdateComponent() {
            @Override
            public void input(Game game) {
                if (collected) return;
                Transform t = getComponent(Transform.class);
                t.position.y -= FALL_SPEED;
                if (t.position.y < -1.1f) {   // 掉出屏幕底部
                    collected = true;
                    game.getCurrentScene().disposeGameObject(Item.this);
                }
            }
        });

        // 碰撞：被 Paddle 接到就触发效果
        addComponent(new BoxCollider2D() {
            {
                halfWidth = HALF;
                halfHeight = HALF;
                isTrigger = true;
            }

            @Override
            public void onEnterCollider2D(BoxCollider2D other) {
                if (collected) return;
                if (other.getOwner() instanceof Paddle) {
                    collected = true;
                    Game root = (Game) getRoot();
                    type.apply(root);
                    root.getCurrentScene().disposeGameObject(Item.this);
                }
            }
        });
    }

    public ItemType getType() {
        return type;
    }
}