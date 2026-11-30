package com.azathorpe.utils.struct.color;

import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.Objects;

/**
 * 颜色
 * 0 - 255
 */
public class Farbe {
    int r, g, b, a;

    public Farbe() {
        this.r = 0;
        this.g = 0;
        this.b = 0;
        this.a = 0;
    }

    public Farbe(int r, int g, int b) {
        this.r = r;
        this.g = g;
        this.b = b;
        this.a = 255;
    }

    public Farbe(int r, int g, int b, int a) {
        this.r = r;
        this.g = g;
        this.b = b;
        this.a = a;
    }

    public Vector4f normalize() {
        return new Vector4f((float) r / 255, (float) g / 255, (float) b / 255, (float) a / 255);
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        Farbe farbe = (Farbe) o;
        return r == farbe.r && g == farbe.g && b == farbe.b && a == farbe.a;
    }

    @Override
    public int hashCode() {
        return Objects.hash(r, g, b, a);
    }
}
