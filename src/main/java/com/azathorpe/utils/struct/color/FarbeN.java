package com.azathorpe.utils.struct.color;

/**
 * 归一化之后的颜色
 */
public class FarbeN {
    public float r, g, b, a;

    public FarbeN() {
        this.r = 0;
        this.g = 0;
        this.b = 0;
        this.a = 0;
    }

    public FarbeN(float r, float g, float b) {
        this.r = r;
        this.g = g;
        this.b = b;
        this.a = 255;
    }

    public FarbeN(float r, float g, float b, float a) {
        this.r = r;
        this.g = g;
        this.b = b;
        this.a = a;
    }

    public FarbeN(Farbe farbe) {
        this.r = (float) farbe.r / 255;
        this.g = (float) farbe.g / 255;
        this.b = (float) farbe.b / 255;
        this.a = (float) farbe.a / 255;
    }

    public Farbe extend() {
        return new Farbe(this);
    }

    public FarbeN set(float r, float g, float b, float a) {
        this.r = r;
        this.g = g;
        this.b = b;
        this.a = a;
        return this;
    }
}
