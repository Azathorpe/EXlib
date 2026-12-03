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
    }

    @Override
    public void putGameSceneUI(Game game) {
        UILayer menu = new UILayer("menu");

        int height = game.getWindow().WINDOW_HEIGHT;
        int width = game.getWindow().WINDOW_WIDTH;

        menu.add(new UIButton((float) width / 2 - 200, (float) height / 3 - 100, 400, 200, new Texture("/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/resources/img/start.png")) {{
            setOnClick(() -> {
                // GOTO GAME
                game.getSceneManager().switchScene(new GameScene(game));

                // 销毁
                dispose(game);
            });
        }});

        menu.add(new UIButton((float) width / 2 - 200, (float) height / 3 + 100, 400, 200, new Texture("/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/resources/img/quit.png")) {{
            setOnClick(() -> {
                glfwSetWindowShouldClose(game.getWindowHandle(), true);
                System.out.println("EXIT");
            });
        }});

        addSceneUI(menu);
    }
}
