package com.azathorpe.game.gameobj.components;

import com.azathorpe.game.gameobj.Component;
import com.azathorpe.game.manage.game.Game;
import com.azathorpe.game.manage.game.Window;

/**
 * 每帧更新调用所有挂有这个组件的对象
 */
public abstract class UpdateComponent extends Component {
    public abstract void input(Game game);
}
