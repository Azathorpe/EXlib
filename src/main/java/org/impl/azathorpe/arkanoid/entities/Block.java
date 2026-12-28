package org.impl.azathorpe.arkanoid.entities;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.BoxCollider2D;
import com.azathorpe.game.gameobj.components.base.Material;
import com.azathorpe.game.gameobj.components.base.Mesh;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.manage.game.Game;
import com.azathorpe.game.opengl.Geometry;
import com.azathorpe.game.opengl.MeshFactory;
import com.azathorpe.game.opengl.shader.Program;
import com.azathorpe.game.opengl.shader.ProgramCache;
import com.azathorpe.utils.struct.color.Farbe;

import java.util.Random;

public class Block extends GameObject {
    private static final float HALF_W = 0.045f;   // 半宽（格子尺寸）
    private static final float HALF_H = 0.045f;   // 半高

    // 共享几何体与着色器程序
    private static final Geometry QUAD = MeshFactory.quad();
    private static final Program PROGRAM = ProgramCache.getOrCreate(
            "VertexShader/MainVertexShader.GLSL",
            "FragmentShader/MainFragmentShader.GLSL");

    private boolean destroyed = false;
    private final Random dropRandom = new Random(1L);

    int blockType = -1;

    /**
     * 设置该砖块的掉落随机种子，保证同关卡地图掉落序列可复现
     */
    public void setDropSeed(long seed) {
        dropRandom.setSeed(seed);
    }

    public Block(Farbe color, int blockType) {
        addComponent(new Mesh(QUAD));
        addComponent(new Material(PROGRAM, color));

        Transform transform = new Transform();
        transform.scale.set(HALF_W * 2f, HALF_H * 2f, 1f);
        addComponent(transform);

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
                        if (dropRandom.nextFloat() < 0.3f) {
                            ItemType[] types = ItemType.values();
                            ItemType t = types[dropRandom.nextInt(types.length)];
                            Item item = new Item(t);
                            item.setParent(root);
                            item.getComponent(Transform.class).position.set(
                                    getComponent(Transform.class).position.x,
                                    getComponent(Transform.class).position.y, 0);
                            root.getCurrentScene().addGameObject(item);
                        }
//                        root.getCurrentScene().removeGameObject(this);
                    }

                    float pitch = 1.05f + Math.min(0.35f, Math.abs(getComponent(Transform.class).position.x) * 0.2f);
                    root.getAudioSystem().playSceneSound(root.getCurrentScene(),
                            "sounds/huh.mp3", 0.55f, pitch);
                    root.getCurrentScene().disposeGameObject(Block.this);
                }
            }
        });
    }
}
