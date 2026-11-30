package org.impl.azathorpe.pong.scene;

import com.azathorpe.game.manage.game.Game;
import com.azathorpe.game.manage.game.Scene;
import org.impl.azathorpe.pong.prefab.Menu;

public class MenuScene extends Scene {
    public MenuScene(Game game) {
        super(game);
    }

    @Override
    public void putGameObject(Game game) {
        Menu menu = new Menu();
        addGameObject(menu.getGameObjects());
    }
}
