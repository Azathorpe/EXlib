package org.impl.azathorpe.arkanoid.entities;

import com.azathorpe.game.gameobj.components.BoxCollider2D;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.manage.game.Game;
import com.azathorpe.utils.struct.color.Farbe;
import com.azathorpe.utils.struct.color.Pal;

import java.util.Arrays;

public enum ItemType {
    EXPAND_PADDLE(Pal.GREEN) {   // 加长球拍

        @Override
        public void apply(Game game) {
            // 找到场景里的 Paddle，把 scale.x 放大
            Arrays.stream(game.getCurrentScene().getGameObject()).forEach(go -> {
                if (go instanceof Paddle p) {
                    var t = p.getComponent(Transform.class);
                    t.scale.x *= 1.5f;
                    BoxCollider2D component = p.getComponent(BoxCollider2D.class);
                    component.halfWidth *= 1.5f;
                }
            });
        }
    },
    MULTI_BALL(Pal.YELLOW) {     // 多球（简化：加速球/复制球）

        @Override
        public void apply(Game game) {
            // 简化：只加球速，真正多球要复制 Ball 实体
//            Arrays.stream(game.getCurrentScene().getGameObject()).forEach(go -> {
//                if (go instanceof Ball b) {
//                    Ball ball;
//                    ball = new Ball(0.02f, 16, 16, Pal.WHITE);
//                    ball.setParent(game);
//                    game.getCurrentScene().addGameObject(ball);
//                    b.mulBallSpeed(1.2f);
//                }
//            });
            for (int i = 0; i < 50; i++) {
                Ball ball;
                ball = new Ball(0.02f, 16, 16, Pal.WHITE);
                ball.setParent(game);
                game.getCurrentScene().addGameObject(ball);
            }
        }
    },
    SLOW_BALL(Pal.BLUE) {        // 减速球

        @Override
        public void apply(Game game) {
            Arrays.stream(game.getCurrentScene().getGameObject()).forEach(go -> {
                if (go instanceof Ball b) b.mulBallSpeed(0.8f);
            });
        }
    },
    EXTRA_LIFE(Pal.RED) {        // 加命（简化：打印）

        @Override
        public void apply(Game game) {
            System.out.println("Extra life!");
        }
    };

    public final Farbe color;

    ItemType(Farbe color) {
        this.color = color;
    }

    public abstract void apply(Game game);
}