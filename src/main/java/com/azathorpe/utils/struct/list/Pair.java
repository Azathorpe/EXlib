package com.azathorpe.utils.struct.list;

public class Pair<T, E> {
    T e1;
    E e2;

    public Pair() {
    }

    public Pair(T e1, E e2) {
        this.e1 = e1;
        this.e2 = e2;
    }

    public T getE1() {
        return e1;
    }

    public void setE1(T e1) {
        this.e1 = e1;
    }

    public E getE2() {
        return e2;
    }

    public void setE2(E e2) {
        this.e2 = e2;
    }
}
