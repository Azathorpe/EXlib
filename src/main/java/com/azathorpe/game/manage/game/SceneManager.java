package com.azathorpe.game.manage.game;

/**
 * 场景管理器
 * <p>
 * 统一管理场景生命周期：切换场景时自动调用旧场景的 onExit/onDispose 并释放资源，
 * 新场景生效时调用 onEnter。
 */
public final class SceneManager {
    private final Game game;

    // 当前场景
    private Scene currentScene;

    // 是否切换
    boolean pendingSwitch = false;
    // 下一个场景
    Scene nxtScene = null;

    public SceneManager(Game game) {
        this.game = game;
    }

    /**
     * 确保一帧结束之后, 才进行场景的切换
     */
    public void nxtFrame(Game game) {
        if (!pendingSwitch)
            return;

        Scene oldScene = currentScene;
        Scene nextScene = nxtScene;
        pendingSwitch = false;
        nxtScene = null;

        if (oldScene != null)
            oldScene.dispose(game);
        currentScene = nextScene;
        if (currentScene != null)
            currentScene.enter(game);
    }

    /**
     * 切换场景；旧场景会在本帧结束时自动释放
     *
     * @param scene 新的场景
     * @return 原来场景的标识
     */
    public String switchScene(Scene scene) {
        if (scene == null)
            throw new IllegalArgumentException("Scene cannot be null");
        if (scene == currentScene || pendingSwitch)
            return currentScene != null ? currentScene.getIdentifier() : null;

        nxtScene = scene;
        pendingSwitch = true;
        return currentScene != null ? currentScene.getIdentifier() : null;
    }

    /**
     * 立即设置当前场景，自动释放原场景并触发新场景 onEnter
     */
    public void setScene(Scene scene) {
        if (scene == null)
            throw new IllegalArgumentException("Scene cannot be null");
        if (scene == currentScene)
            return;

        Scene dropped = nxtScene;
        pendingSwitch = false;
        nxtScene = null;
        if (dropped != null && dropped != scene)
            dropped.dispose(game);

        Scene oldScene = currentScene;
        currentScene = scene;
        if (oldScene != null)
            oldScene.dispose(game);
        scene.enter(game);
    }

    /**
     * 清理当前场景以及尚未生效的待切换场景
     */
    public void dispose(Game game) {
        Scene dropped = nxtScene;
        nxtScene = null;
        pendingSwitch = false;
        if (dropped != null && dropped != currentScene)
            dropped.dispose(game);

        Scene oldScene = currentScene;
        currentScene = null;
        if (oldScene != null)
            oldScene.dispose(game);
    }

    public Scene getCurrentScene() {
        return currentScene;
    }
}
