package org.impl.azathorpe.arkanoid;

import com.azathorpe.game.manage.game.Game;

public class Arkanoid extends Game {
    @Override
    protected void init() {
        System.out.println(this.getCurrentScene().getIdentifier() + " initialized.");
    }

    public static void main(String[] args) {
        new Arkanoid().initGame();
    }
}
