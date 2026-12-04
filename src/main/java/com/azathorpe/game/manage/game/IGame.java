package com.azathorpe.game.manage.game;

import com.azathorpe.game.system.ui.UISystem;
import com.azathorpe.game.system.ui.font.Font;

/**
 * 定义Game
 * 你可以自己实现IGame
 */
public interface IGame {
    void initGame();

    void loop();

    void quit();

    SceneManager getSceneManager();

    Scene getCurrentScene();

    Input getInput();

    Window getWindow();

    UISystem getUISystem();

    Font getFont();

    long getWindowHandle();
}
