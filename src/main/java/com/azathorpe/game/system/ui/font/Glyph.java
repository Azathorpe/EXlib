package com.azathorpe.game.system.ui.font;

public class Glyph {
    public int textureId;   // 图集纹理（多页时每个字形记自己那页）
    public int atlasPage = -1;   // 所属图集页索引
    public float u0, v0, u1, v1;   // 在图集中的 UV
    public int width, height;       // 像素尺寸
    public int bearingX, bearingY;  // 相对基线的偏移
    public int advance;             // 水平步进
}