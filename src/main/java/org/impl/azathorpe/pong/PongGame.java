package org.impl.azathorpe.pong;

import com.azathorpe.game.manage.game.Game;
import com.azathorpe.game.opengl.shader.Texture;
import com.azathorpe.game.system.ui.UILayer;
import com.azathorpe.game.system.ui.uis.UIButton;
import org.impl.azathorpe.pong.scene.GameScene;
import org.impl.azathorpe.pong.scene.MenuScene;

public class PongGame extends Game {
    @Override
    public void init() {
        getSceneManager().setScene(new MenuScene(this));
        UILayer layer1 = new UILayer("layer-1", 20);
        layer1.add(new UIButton(100, 75, 100, 100){{
            setOnClick(() -> {
                System.out.println("clicked");
            });
        }});
        UILayer layer2 = new UILayer("layer-2", -10);
        layer2.add(new UIButton(100, 125, 100, 100, new Texture("/home/azathorpe/Projects/LWJGL/LWJGL_First/src/main/resources/img/brick.png")));


        getUISystem().addGlobalLayer(layer1);
        getUISystem().addGlobalLayer(layer2);
    }

    public static void main(String[] args) {
        new PongGame().initGame();
    }

}