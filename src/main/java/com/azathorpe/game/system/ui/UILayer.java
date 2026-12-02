package com.azathorpe.game.system.ui;

/**
 * 分层的UI 依靠优先级/层级来确定渲染顺序
 */
public class UILayer {
    /**
     * 优先级(默认0 会按照这个排序)
     */
    int priority = 0;

    /**
     * 渲染这一层的UI
     */
    protected void render(){

    }
}
