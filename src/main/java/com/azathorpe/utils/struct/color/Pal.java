package com.azathorpe.utils.struct.color;

/**
 * 画板（调色板）- 常用颜色常量
 * 所有颜色 alpha 默认 255（不透明）
 */
public class Pal {

    // ===== 基础色 =====
    public static Farbe TRANSPARENT = new Farbe(0, 0, 0, 0);
    public static Farbe BLACK       = new Farbe(0, 0, 0, 255);
    public static Farbe WHITE       = new Farbe(255, 255, 255, 255);
    public static Farbe RED         = new Farbe(255, 0, 0, 255);
    public static Farbe GREEN       = new Farbe(0, 255, 0, 255);
    public static Farbe BLUE        = new Farbe(0, 0, 255, 255);

    // ===== 次生色（RGB 混合）=====
    public static Farbe YELLOW      = new Farbe(255, 255, 0, 255);
    public static Farbe CYAN        = new Farbe(0, 255, 255, 255);
    public static Farbe MAGENTA     = new Farbe(255, 0, 255, 255);

    // ===== 灰度 =====
    public static Farbe GRAY        = new Farbe(128, 128, 128, 255);
    public static Farbe DARK_GRAY   = new Farbe(64, 64, 64, 255);
    public static Farbe LIGHT_GRAY  = new Farbe(192, 192, 192, 255);
    public static Farbe SILVER      = new Farbe(192, 192, 192, 255);

    // ===== 深浅变体 =====
    public static Farbe DARK_RED    = new Farbe(139, 0, 0, 255);
    public static Farbe DARK_GREEN  = new Farbe(0, 100, 0, 255);
    public static Farbe DARK_BLUE   = new Farbe(0, 0, 139, 255);

    public static Farbe LIGHT_RED   = new Farbe(255, 128, 128, 255);
    public static Farbe LIGHT_GREEN = new Farbe(144, 238, 144, 255);
    public static Farbe LIGHT_BLUE  = new Farbe(173, 216, 230, 255);

    // ===== 橙色系 =====
    public static Farbe ORANGE      = new Farbe(255, 165, 0, 255);
    public static Farbe DARK_ORANGE = new Farbe(255, 140, 0, 255);
    public static Farbe CORAL       = new Farbe(255, 127, 80, 255);
    public static Farbe SALMON      = new Farbe(250, 128, 114, 255);
    public static Farbe TOMATO      = new Farbe(255, 99, 71, 255);
    public static Farbe GOLD        = new Farbe(255, 215, 0, 255);

    // ===== 粉色系 =====
    public static Farbe PINK        = new Farbe(255, 192, 203, 255);
    public static Farbe HOT_PINK    = new Farbe(255, 105, 180, 255);
    public static Farbe DEEP_PINK   = new Farbe(255, 20, 147, 255);

    // ===== 紫色系 =====
    public static Farbe PURPLE      = new Farbe(128, 0, 128, 255);
    public static Farbe VIOLET      = new Farbe(238, 130, 238, 255);
    public static Farbe INDIGO      = new Farbe(75, 0, 130, 255);
    public static Farbe LAVENDER    = new Farbe(230, 230, 250, 255);

    // ===== 棕色系 =====
    public static Farbe BROWN       = new Farbe(165, 42, 42, 255);
    public static Farbe CHOCOLATE   = new Farbe(210, 105, 30, 255);
    public static Farbe TAN         = new Farbe(210, 180, 140, 255);
    public static Farbe BEIGE       = new Farbe(245, 245, 220, 255);

    // ===== 青色/蓝绿系 =====
    public static Farbe TEAL        = new Farbe(0, 128, 128, 255);
    public static Farbe TURQUOISE   = new Farbe(64, 224, 208, 255);
    public static Farbe AQUA        = new Farbe(0, 255, 255, 255);   // 同 CYAN
    public static Farbe NAVY        = new Farbe(0, 0, 128, 255);
    public static Farbe SKY_BLUE    = new Farbe(135, 206, 235, 255);
    public static Farbe ROYAL_BLUE  = new Farbe(65, 105, 225, 255);

    // ===== 绿色系扩展 =====
    public static Farbe LIME        = new Farbe(0, 255, 0, 255);      // 同 GREEN
    public static Farbe OLIVE       = new Farbe(128, 128, 0, 255);
    public static Farbe FOREST_GREEN = new Farbe(34, 139, 34, 255);
    public static Farbe MINT        = new Farbe(189, 252, 201, 255);

    // ===== 实用工具色 =====
    public static Farbe CLEAR       = new Farbe(0, 0, 0, 0);
    public static Farbe DEBUG_PINK  = new Farbe(255, 0, 255, 255);   // 用于调试边界
}