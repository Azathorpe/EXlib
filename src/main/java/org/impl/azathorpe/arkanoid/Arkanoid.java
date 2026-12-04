package org.impl.azathorpe.arkanoid;

import com.azathorpe.game.manage.game.Game;
import org.impl.azathorpe.arkanoid.scene.GameScene;

public class Arkanoid extends Game {
    @Override
    protected void init() {
        getSceneManager().switchScene(new GameScene(this));
        System.out.println(this.getCurrentScene().getIdentifier() + " initialized.");
    }

    public static void main(String[] args) {
        new Arkanoid().initGame();
    }
}
