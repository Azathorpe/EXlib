package org.impl.azathorpe.arkanoid.scene;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.Camera;
import com.azathorpe.game.gameobj.components.UpdateComponent;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.manage.game.Game;
import com.azathorpe.game.manage.game.Scene;
import com.azathorpe.utils.struct.color.Pal;
import org.impl.azathorpe.arkanoid.entities.*;
import org.lwjgl.glfw.GLFW;

import java.awt.*;

public class GameScene extends Scene {
    private Paddle player;
    private Ball ball;

    public GameScene(Game game) {
        super(game);
    }

    @Override
    public void putGameObject(Game game) {
        // 1. 球拍
        player = new Paddle(Pal.GREEN);
        player.setParent(game);
        player.getComponent(Transform.class).position.set(0, -0.85f, 0);
        addGameObject(player);

        player.addComponent(new UpdateComponent() {
            @Override
            public void input(Game g) {
                Transform t = player.getComponent(Transform.class);
                // 原每帧移动 0.02，换算为每秒 1.2
                float speed = 1.2f * g.getDeltaTime();
                if (GLFW.glfwGetKey(g.getWindowHandle(), GLFW.GLFW_KEY_LEFT) == GLFW.GLFW_PRESS)
                    t.position.x = Math.max(-0.9f, t.position.x - speed);
                if (GLFW.glfwGetKey(g.getWindowHandle(), GLFW.GLFW_KEY_RIGHT) == GLFW.GLFW_PRESS)
                    t.position.x = Math.min(0.9f, t.position.x + speed);
            }
        });

        // 2. 球
        ball = new Ball(0.02f, 16, 16, Pal.WHITE);
        ball.setParent(game);
        ball.getComponent(Transform.class).position.set(0, -0.5f, 0);
        addGameObject(ball);

        // 3. 砖块地图
        Map map = new Map();
        for (Block b : map.createBlocks()) {
            b.setParent(game);
            addGameObject(b);
        }

        // 4. 边界墙（左/右/上），用 Block 做不可破坏的墙
        // 简化：不加墙，靠 Ball 的边界反弹（Ball 已有 x/y 边界逻辑）

        // 5. 摄像机实体：2D 正交，可视区固定 x∈[-1,1] y∈[-1,1]
        GameObject cameraObject = new GameObject();
        cameraObject.setParent(game);
        cameraObject.addComponent(new Transform());
        cameraObject.addComponent(new Camera()
                .setOrthographicBounds(-1f, 1f, -1f, 1f, -1f, 1f));
        addGameObject(cameraObject);
    }

    public Ball getBall() { return ball; }
    public Paddle getPlayer() { return player; }
}