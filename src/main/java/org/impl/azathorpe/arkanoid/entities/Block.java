package org.impl.azathorpe.arkanoid.entities;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.BoxCollider2D;
import com.azathorpe.game.gameobj.components.base.Material;
import com.azathorpe.game.gameobj.components.base.Mesh;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.manage.game.Game;
import com.azathorpe.game.opengl.VBO;
import com.azathorpe.game.opengl.VertexAttribPointer;
import com.azathorpe.game.opengl.shader.FragmentShader;
import com.azathorpe.game.opengl.shader.Program;
import com.azathorpe.game.opengl.shader.VertexShader;
import com.azathorpe.utils.struct.color.Farbe;
import com.azathorpe.utils.struct.color.FarbeN;

import java.nio.file.Path;

import static org.lwjgl.opengl.GL11C.GL_FLOAT;
import static org.lwjgl.opengl.GL15C.GL_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15C.GL_STATIC_DRAW;

public class Block extends GameObject {
    private static final float HALF_W = 0.045f;   // 半宽（格子尺寸）
    private static final float HALF_H = 0.045f;   // 半高

    private boolean destroyed = false;

    int blockType = -1;

    public Block(Farbe color, int blockType) {
        float[] vertex = {
                -HALF_W, -HALF_H, 0, HALF_W, -HALF_H, 0, -HALF_W, HALF_H, 0,
                HALF_W, -HALF_H, 0, HALF_W, HALF_H, 0, -HALF_W, HALF_H, 0
        };
        FarbeN c = color.normalize();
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
        ), color));
        addComponent(new Transform());

        addComponent(new BoxCollider2D() {
            {
                halfWidth = HALF_W;
                halfHeight = HALF_H;
                isTrigger = true;   // 不阻挡，只回调
            }

            @Override
            public void onEnterCollider2D(BoxCollider2D other) {
                if (other.getOwner() instanceof Ball && !destroyed) {
                    if (blockType == 2)
                        return;
                    Game root = (Game) getOwner().getRoot();

                    // Block.onEnterCollider2D 里，球撞砖块时
                    if (other.getOwner() instanceof Ball && !destroyed) {
                        destroyed = true;
                        if (Math.random() < 0.3) {
                            ItemType[] types = ItemType.values();
                            ItemType t = types[(int) (Math.random() * types.length)];
                            Item item = new Item(t);
                            item.setParent(root);
                            item.getComponent(Transform.class).position.set(
                                    getComponent(Transform.class).position.x,
                                    getComponent(Transform.class).position.y, 0);
                            root.getCurrentScene().addGameObject(item);
                        }
//                        root.getCurrentScene().removeGameObject(this);
                    }

                    root.getCurrentScene().disposeGameObject(Block.this);
                }
            }
        });
    }
}