package org.impl.azathorpe.pong.scene;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.Camera;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.gameobj.components.UpdateComponent;
import com.azathorpe.game.manage.game.Game;
import com.azathorpe.game.manage.game.Scene;
import com.azathorpe.utils.struct.color.Pal;
import org.impl.azathorpe.pong.entities.Ball;
import org.impl.azathorpe.pong.entities.Obstacle;
import org.impl.azathorpe.pong.entities.Paddle;
import org.impl.azathorpe.pong.prefab.Menu;
import org.lwjgl.glfw.GLFW;


import java.awt.Color;
import java.util.stream.IntStream;

import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_UP;
import static org.lwjgl.glfw.GLFW.GLFW_PRESS;

public class GameScene extends Scene {
    float playerSpeed = 0.2f;
    public boolean freeze = false;
    GameObject remover;

    Paddle player1, player2;
    Ball ball;

    public GameScene(Game game) {
        super(game);
    }

    @Override
    public void putGameObject(Game game) {
        remover = new GameObject();
        remover.setParent(game);

        player1 = new Paddle(Pal.LIGHT_RED);
        player1.setParent(game);
        player1.addComponent(new UpdateComponent() {
            @Override
            public void input(Game game) {
                if (freeze)
                    return;
                GameObject parent = getOwner();
                Transform transform = parent.getComponent(Transform.class);
                // 原每帧 0.1 * playerSpeed，换算为每秒 6 * playerSpeed
                float step = 6f * playerSpeed * game.getDeltaTime();
                if (GLFW.glfwGetKey(game.getWindowHandle(), GLFW_KEY_W) == GLFW_PRESS)
                    transform.position.y = Math.min(0.8f, transform.position.y + step);
                if (GLFW.glfwGetKey(game.getWindowHandle(), GLFW_KEY_S) == GLFW_PRESS)
                    transform.position.y = Math.max(-0.8f, transform.position.y - step);
            }
        });
        player1.getComponent(Transform.class).position.set(-0.9f, 0, 0);

        player2 = new Paddle(Pal.LIGHT_GREEN);
        player2.setParent(game);
        player2.addComponent(new UpdateComponent() {
            @Override
            public void input(Game game) {
                if (freeze)
                    return;
                GameObject parent = getOwner();
                Transform transform = parent.getComponent(Transform.class);
                // 原每帧 0.1 * playerSpeed，换算为每秒 6 * playerSpeed
                float step = 6f * playerSpeed * game.getDeltaTime();
                if (GLFW.glfwGetKey(game.getWindowHandle(), GLFW_KEY_UP) == GLFW_PRESS)
                    transform.position.y = Math.min(0.8f, transform.position.y + step);
                if (GLFW.glfwGetKey(game.getWindowHandle(), GLFW_KEY_DOWN) == GLFW_PRESS)
                    transform.position.y = Math.max(-0.8f, transform.position.y - step);
            }
        });
        player2.getComponent(Transform.class).position.set(0.9f, 0, 0);

        ball = new Ball(0.02f, 24, 24, new Color(10, 120, 150));
        ball.setParent(game);

        // 摄像机实体：自动宽高比 2D 正交，可视区半高 1
        GameObject cameraObject = new GameObject();
        cameraObject.setParent(game);
        cameraObject.addComponent(new Transform());
        cameraObject.addComponent(new Camera().setOrthographicSize(1f));

        this.addGameObject(player1, player2, ball, cameraObject);

        this.sceneCallBackRegister(game, GLFW_KEY_ESCAPE, (myGame, key, action, mods) -> {
            if (action == GLFW_PRESS)
                Freeze(myGame);
        });

        IntStream.rangeClosed(0, 3).forEach(i -> {
            Obstacle obstacle = new Obstacle();
            this.addGameObject(obstacle);
        });
    }


    public void Freeze(Game game) {
        if (freeze) {
            // 恢复时 把这些都删掉
            for (GameObject obj : remover.getChildren())
                game.getCurrentScene().disposeGameObject(obj);
            ball.freeze = false;
            this.freeze = false;
        } else {
            // 暂停时 把菜单组件挂到remover上
            ball.freeze = true;
            this.freeze = true;
            GameObject[] menuObj = new Menu().getGameObjects();
            for (GameObject obj : menuObj)
                remover.addChild(obj);
            game.getCurrentScene().addGameObject(menuObj);
        }
    }
}
