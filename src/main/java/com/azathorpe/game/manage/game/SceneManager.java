package com.azathorpe.game.manage.game;

/**
 * 场景管理器
 */
public final class SceneManager {
    // 当前场景
    private Scene currentScene;

    // 是否切换
    boolean pendingSwitch = false;
    // 是否关闭原来的场景
    boolean dispose = false;
    // 下一个场景
    Scene nxtScene = null;

    public SceneManager(Scene currentScene) {
        this.currentScene = currentScene;
    }

    /**
     * 确保一帧结束之后, 才进行场景的切换
     */
    public void nxtFrame(Game game) {
        if (pendingSwitch) {
            if (dispose)
                currentScene.dispose(game);
            dispose = false;
            pendingSwitch = false;
            currentScene = nxtScene;
            nxtScene = null;
        }
    }

    /**
     * 切换场景 但是不关闭原来的场景
     *
     * @param scene 新的场景
     * @return 原来场景的标识
     */
    public String switchScene(Scene scene) {
        if (!pendingSwitch) {
            nxtScene = scene;
            pendingSwitch = true;
        }

        return currentScene.getIdentifier();
    }

    /**
     * 切换场景 关闭原来的场景
     *
     * @param scene 新的场景
     * @return 原来场景的标识
     */
    public String switchSceneAndDispose(Scene scene) {
        if (!pendingSwitch) {
            nxtScene = scene;
            pendingSwitch = true;
            dispose = true;
        }

        return currentScene.getIdentifier();
    }

    public void setScene(Scene scene) {
        currentScene = scene;
    }

    public Scene getCurrentScene() {
        return currentScene;
    }
}
