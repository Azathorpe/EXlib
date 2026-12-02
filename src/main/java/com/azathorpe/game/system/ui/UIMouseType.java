package com.azathorpe.game.system.ui;

public enum UIMouseType {
    MOUSE_1, MOUSE_2, MOUSE_3, MOUSE_4, MOUSE_5;

    public static UIMouseType fromGlfw(int button) {
        if (button < 0 || button >= values().length) return null;
        return values()[button];
    }
}
