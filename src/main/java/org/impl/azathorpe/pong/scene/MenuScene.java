package org.impl.azathorpe.pong.scene;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.BoxCollider2D;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.game.manage.game.Game;
import com.azathorpe.game.manage.game.Scene;
import com.azathorpe.game.opengl.shader.Texture;
import com.azathorpe.game.system.ui.UILayer;
import com.azathorpe.game.system.ui.uis.UIButton;
import com.azathorpe.utils.io.ObjectLoader;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import static org.lwjgl.glfw.GLFW.glfwSetWindowShouldClose;

public class MenuScene extends Scene {
    public MenuScene(Game game) {
        super(game);
    }

    @Override
    public void putGameObject(Game game) {
        Matrix4f projection = this.getCamera().getProjection();
        float zoom = 0.4f;   // 1 = 正常，>1 放大，<1 缩小
        float halfW = (float) 800 / 2 / zoom;
        float halfH = (float) 600 / 2 / zoom;
        projection.identity().ortho(
                -halfW, halfW,   // x 范围
                -halfH, halfH,   // y 范围
                -1, 1
        );
        this.getCamera().setProjection(projection);

        GameObject newGame = ObjectLoader.loadGameObject2D("/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/resources/img/start.png");
        newGame.setParent(game);
        addGameObject(newGame);
        newGame.getComponent(Transform.class).position.add(0, 0.3F, 0);
        newGame.addComponent(new BoxCollider2D() {
            @Override
            public void onMouseDown(Game game, int button) {
                if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                    // GOTO GAME
                    Game root = (Game) newGame.getRoot();
                    root.getSceneManager().switchScene(new GameScene(game));

                    // 销毁
                    dispose(game);
                }
            }
        });
        newGame.getComponent(BoxCollider2D.class)
                .halfHeight = 100F;
        newGame.getComponent(BoxCollider2D.class)
                .halfWidth = 200F;
        newGame.getComponent(Transform.class).position.add(0, 200F, 0);

        GameObject exitGame = ObjectLoader.loadGameObject2D("/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/resources/img/quit.png");
        exitGame.setParent(game);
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
                .halfHeight = 100F;
        exitGame.getComponent(BoxCollider2D.class)
                .halfWidth = 200F;
        exitGame.getComponent(Transform.class).position.add(0, -200F, 0);
    }

    @Override
    public void putGameSceneUI(Game game) {
    }
}
