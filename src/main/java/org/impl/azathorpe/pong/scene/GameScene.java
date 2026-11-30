package org.impl.azathorpe.pong.scene;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.gameobj.components.UpdateComponent;
import com.azathorpe.game.manage.game.Game;
import com.azathorpe.game.manage.game.Scene;
import com.azathorpe.utils.struct.color.Pal;
import org.impl.azathorpe.pong.entities.Ball;
import org.impl.azathorpe.pong.entities.Paddle;
import org.impl.azathorpe.pong.prefab.Menu;
import org.lwjgl.glfw.GLFW;


import java.awt.Color;

import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_UP;
import static org.lwjgl.glfw.GLFW.GLFW_PRESS;

public class GameScene extends Scene {
    float playerSpeed = 0.5f;

    public GameScene(Game game) {
        super(game);
    }

    @Override
    public void putGameObject(Game game) {
        Paddle player1 = new Paddle(Pal.LIGHT_RED);
        player1.addComponent(new UpdateComponent() {
            @Override
            public void input(long window) {
                GameObject parent = getOwner();
                Transform transform = parent.getComponent(Transform.class);
                if (GLFW.glfwGetKey(window, GLFW_KEY_W) == GLFW_PRESS)
                    if (transform.position.y <= 0.9)
                        transform.position.add(0, 0.1f * playerSpeed, 0);
                if (GLFW.glfwGetKey(window, GLFW_KEY_S) == GLFW_PRESS)
                    if (transform.position.y >= -0.9)
                        transform.position.add(0, -0.1f * playerSpeed, 0);
            }
        });
        player1.getComponent(Transform.class).position.set(-0.9f, 0, 0);

        Paddle player2 = new Paddle(Pal.LIGHT_GREEN);
        player2.addComponent(new UpdateComponent() {
            @Override
            public void input(long window) {
                GameObject parent = getOwner();
                Transform transform = parent.getComponent(Transform.class);
                if (GLFW.glfwGetKey(window, GLFW_KEY_UP) == GLFW_PRESS)
                    if (transform.position.y <= 0.9)
                        transform.position.add(0, 0.1f * playerSpeed, 0);
                if (GLFW.glfwGetKey(window, GLFW_KEY_DOWN) == GLFW_PRESS)
                    if (transform.position.y >= -0.9)
                        transform.position.add(0, -0.1f * playerSpeed, 0);
            }
        });
        player2.getComponent(Transform.class).position.set(0.9f, 0, 0);

        Ball ball = new Ball(0.02f, 24, 24, new Color(10, 120, 150));

        float aspect = (float) game.getWindow().WINDOW_WIDTH / (float) game.getWindow().WINDOW_HEIGHT;
        this.getCamera()
                .getProjection().ortho(
                        -aspect, aspect,
                        -1, 1,
                        -1, 1
                );
        this.addGameObject(player1, player2, ball);

        this.sceneCallBackRegister(game, GLFW_KEY_ESCAPE, (myGame, key, action, mods) -> {
            myGame.getCurrentScene().addGameObject(new Menu().getGameObjects());
        });
    }
}
