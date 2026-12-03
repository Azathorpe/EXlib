package org.impl.azathorpe.pong.scene;

import com.azathorpe.game.manage.game.Game;
import com.azathorpe.game.manage.game.Scene;
import com.azathorpe.game.system.ui.UILayer;
import com.azathorpe.game.system.ui.uis.UIButton;

import static org.lwjgl.glfw.GLFW.glfwSetWindowShouldClose;

public class FinishScene extends Scene {
    String winner = "";

    public FinishScene(Game game, String winner) {
        super(game);
        this.winner = winner;
    }

    @Override
    public void putGameSceneUI(Game game) {
        UILayer end = new UILayer("endLayer");

        UIButton newGame = new UIButton(0, 0, 100, 100);
        end.add(newGame);
        newGame.setOnClick(() -> {
            game.getSceneManager().switchScene(new GameScene(game));
        });
        UIButton exitGame = new UIButton(0, 200, 100, 100);
        end.add(exitGame);
        exitGame.setOnClick(() -> {
            glfwSetWindowShouldClose(game.getWindowHandle(), true);
            System.out.println("EXIT");
        });

        addSceneUI(end);
    }
}
