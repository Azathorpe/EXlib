package com.azathorpe.utils.struct.color;

import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.Objects;

/**
 * 颜色
 * 0 - 255
 */
public class Farbe {
    public int r, g, b, a;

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

    public Farbe(FarbeN farbeN) {
        this.r = (int) (farbeN.r * 255);
        this.g = (int) (farbeN.g * 255);
        this.b = (int) (farbeN.b * 255);
        this.a = (int) (farbeN.a * 255);
    }

    public FarbeN normalize() {
        return new FarbeN(this);
    }

    public Farbe set(int r, int g, int b, int a) {
        this.r = r;
        this.g = g;
        this.b = b;
        this.a = a;
        return this;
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
