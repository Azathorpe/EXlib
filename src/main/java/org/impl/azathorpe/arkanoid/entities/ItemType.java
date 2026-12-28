package org.impl.azathorpe.arkanoid.entities;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.manage.game.Game;
import com.azathorpe.game.manage.game.Scene;
import com.azathorpe.utils.struct.color.Farbe;
import com.azathorpe.utils.struct.color.Pal;
import org.impl.azathorpe.arkanoid.scene.GameScene;

import java.util.ArrayList;
import java.util.List;

/**
 * Arkanoid 道具类型与效果
 */
public enum ItemType {
    EXPAND_PADDLE(Pal.GREEN) {   // 加长球拍（带上限）
        @Override
        public void apply(Game game) {
            Scene scene = game != null ? game.getCurrentScene() : null;
            if (scene == null) return;
            for (GameObject go : scene.getGameObjectList()) {
                if (go instanceof Paddle p)
                    p.expand(1.25f);
            }
        }
    },
    MULTI_BALL(Pal.YELLOW) {     // 分裂多球（限制最大球数，避免刷球失控）
        private static final int MAX_BALLS = 4;
        private static final float SPLIT_ANGLE_DEG = 25f;

        @Override
        public void apply(Game game) {
            Scene scene = game != null ? game.getCurrentScene() : null;
            if (scene == null) return;
            List<Ball> balls = new ArrayList<>();
            for (GameObject go : scene.getGameObjectList()) {
                if (go instanceof Ball b)
                    balls.add(b);
            }
            int slots = Math.max(0, MAX_BALLS - balls.size());
            int created = 0;
            for (Ball b : balls) {
                if (created >= slots)
                    break;
                float angle = (float) Math.toRadians(created % 2 == 0 ? SPLIT_ANGLE_DEG : -SPLIT_ANGLE_DEG);
                b.spawnSplit(game, angle);
                created++;
            }
        }
    },
    SLOW_BALL(Pal.BLUE) {        // 减速球
        @Override
        public void apply(Game game) {
            Scene scene = game != null ? game.getCurrentScene() : null;
            if (scene == null) return;
            for (GameObject go : scene.getGameObjectList()) {
                if (go instanceof Ball b)
                    b.mulBallSpeed(0.8f);
            }
        }
    },
    EXTRA_LIFE(Pal.RED) {        // 增加生命
        @Override
        public void apply(Game game) {
            if (game != null && game.getCurrentScene() instanceof GameScene scene)
                scene.addLife();
        }
    };

    public final Farbe color;

    ItemType(Farbe color) {
        this.color = color;
    }

    public abstract void apply(Game game);
}
