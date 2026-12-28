package org.impl.azathorpe.arkanoid.entities;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.BoxCollider2D;
import com.azathorpe.game.gameobj.components.UpdateComponent;
import com.azathorpe.game.gameobj.components.base.Material;
import com.azathorpe.game.gameobj.components.base.Mesh;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.manage.game.Game;
import com.azathorpe.game.opengl.Geometry;
import com.azathorpe.game.opengl.MeshFactory;
import com.azathorpe.game.opengl.shader.Program;
import com.azathorpe.game.opengl.shader.ProgramCache;

public class Item extends GameObject {
    private static final float HALF = 0.03f;   // 掉落物大小
    private static final float FALL_SPEED = 0.48f;   // 世界坐标单位/秒（原每帧 0.008）

    // 共享几何体与着色器程序
    private static final Geometry QUAD = MeshFactory.quad();
    private static final Program PROGRAM = ProgramCache.getOrCreate(
            "VertexShader/MainVertexShader.GLSL",
            "FragmentShader/MainFragmentShader.GLSL");

    private final ItemType type;
    private boolean collected = false;

    public Item(ItemType type) {
        this.type = type;

        addComponent(new Mesh(QUAD));
        addComponent(new Material(PROGRAM, type.color));

        Transform transform = new Transform();
        transform.scale.set(HALF * 2f, HALF * 2f, 1f);
        addComponent(transform);

        // 下落 + 越界销毁
        addComponent(new UpdateComponent() {
            @Override
            public void input(Game game) {
                if (collected) return;
                Transform t = getComponent(Transform.class);
                t.position.y -= FALL_SPEED * game.getDeltaTime();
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
                    root.getAudioSystem().playSceneSound(root.getCurrentScene(),
                            "sounds/huh.mp3", 0.65f, 1.35f);
                    root.getCurrentScene().disposeGameObject(Item.this);
                }
            }
        });
    }

    public ItemType getType() {
        return type;
    }
}
