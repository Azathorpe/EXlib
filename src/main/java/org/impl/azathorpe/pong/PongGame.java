package org.impl.azathorpe.pong;

import com.azathorpe.game.manage.game.Game;
import com.azathorpe.game.opengl.shader.Texture;
import com.azathorpe.game.system.ui.UILayer;
import com.azathorpe.game.system.ui.uis.UIButton;
import org.impl.azathorpe.pong.scene.FinishScene;
import org.impl.azathorpe.pong.scene.GameScene;
import org.impl.azathorpe.pong.scene.MenuScene;

public class PongGame extends Game {
    @Override
    public void init() {
        getSceneManager().setScene(new MenuScene(this));
        getAudioSystem().playMusic("music/bgm.mp3", true, 0.5f);
    }

    public static void main(String[] args) {
        new PongGame().initGame();
    }

}