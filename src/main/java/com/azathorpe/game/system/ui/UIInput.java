package com.azathorpe.game.system.ui;

/**
 * UI 输入状态（hover/按下），由 UISystem 每帧更新。
 */
public class UIInput {
    public float mouseX, mouseY;
    public boolean mouseDown;
    // 可加 hovered/pressed 元素追踪
}