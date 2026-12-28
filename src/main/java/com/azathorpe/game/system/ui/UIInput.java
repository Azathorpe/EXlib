package com.azathorpe.game.system.ui;

/**
 * UI 输入状态（hover/按下），由 UISystem 每帧更新。
 */
public class UIInput {
    public float mouseX, mouseY;
    public boolean mouseDown;

    /**
     * 本帧输入的文本（由 UISystem 从 Input 队列填充）
     */
    public String textInput = "";
    /**
     * 本帧是否按下退格 / 回车
     */
    public boolean backspacePressed;
    public boolean enterPressed;
}