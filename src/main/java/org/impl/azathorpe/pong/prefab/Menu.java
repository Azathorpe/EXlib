package org.impl.azathorpe.pong.prefab;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.BoxCollider2D;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.manage.Prefab;
import com.azathorpe.game.manage.game.Game;
import com.azathorpe.utils.io.ObjectLoader;
import org.impl.azathorpe.pong.scene.GameScene;
import org.lwjgl.glfw.GLFW;

import static org.lwjgl.glfw.GLFW.glfwSetWindowShouldClose;

public class Menu extends Prefab {

    public Menu() {
        init();
    }

    @Override
    public void init() {
        GameObject newGame = ObjectLoader.loadGameObject2D("/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/resources/img/start.png");
        addGameObject(newGame);
        newGame.getComponent(Transform.class).position.add(0, 0.3F, 0);
        newGame.addComponent(new BoxCollider2D() {
            @Override
            public void onMouseDown(Game game, int button) {
                if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                    Game root = (Game) newGame.getRoot();
                    GameScene gameScene = (GameScene) root.getCurrentScene();
                    gameScene.Freeze(game);
                }
            }
        });
        newGame.getComponent(BoxCollider2D.class)
                .halfHeight = 0.15F;
        newGame.getComponent(BoxCollider2D.class)
                .halfWidth = 0.3F;

        GameObject exitGame = ObjectLoader.loadGameObject2D("/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/resources/img/quit.png");
        addGameObject(exitGame);
        exitGame.getComponent(Transform.class).position.add(0, -0.3F, 0);
        exitGame.addComponent(new BoxCollider2D() {
            @Override
            public void onMouseDown(Game game, int button) {
                System.out.println("MOUSE DOWN");
                if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                    glfwSetWindowShouldClose(game.getWindowHandle(), true);
                    System.out.println("EXIT");
                }
            }
        });
        exitGame.getComponent(BoxCollider2D.class)
                .halfHeight = 0.15F;
        exitGame.getComponent(BoxCollider2D.class)
                .halfWidth = 0.3F;
    }
}
