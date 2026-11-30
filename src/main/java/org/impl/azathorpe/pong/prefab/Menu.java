package org.impl.azathorpe.pong.prefab;

import com.azathorpe.game.gameobj.components.BoxCollider2D;
import com.azathorpe.game.gameobj.components.base.Material;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.manage.Prefab;
import com.azathorpe.game.manage.game.Game;
import com.azathorpe.game.opengl.shader.Texture;
import com.azathorpe.utils.struct.color.Pal;
import org.impl.azathorpe.pong.entities.MenuBar;
import org.impl.azathorpe.pong.scene.GameScene;
import org.lwjgl.glfw.GLFW;

import static org.lwjgl.glfw.GLFW.glfwSetWindowShouldClose;

public class Menu extends Prefab {

    public Menu() {
        init();
    }

    @Override
    public void init() {
        MenuBar newGame = new MenuBar(Pal.GREEN);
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
        newGame.getComponent(Material.class)
                .setTexture(new Texture("/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/resources/img/start.png"));


        MenuBar exitGame = new MenuBar(Pal.RED);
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
        exitGame.getComponent(Material.class)
                .setTexture(new Texture("/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/resources/img/quit.png"));

    }
}
