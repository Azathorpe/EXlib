package org.impl.azathorpe.pong;

import com.azathorpe.game.manage.game.Game;
import org.impl.azathorpe.pong.scene.GameScene;

public class PongGame extends Game {
    @Override
    public void init() {
        getSceneManager().setScene(new GameScene(this));
    }

    public static void main(String[] args) {
        new PongGame().initGame();
    }

}