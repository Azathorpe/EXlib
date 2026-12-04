package org.impl.azathorpe.arkanoid.entities;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.manage.game.Game;

public interface Effect {
    void get(Game game, GameObject obj);
}
