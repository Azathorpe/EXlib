package com.azathorpe.utils.struct.list;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * 跳表
 */
public class SkipList<T extends Comparable<? super T>> {
    private static final Random rand = new Random();
    private static final int MAX_LV = 32;

    private final Node<T> head;
    private int level = 1;
    private float chance = 0.5f;
    private final Comparator<? super T> cmp;

    public SkipList(){
        this(null);
    }

    public SkipList(Comparator<? super T> cmp) {
        head = new Node<>(null, MAX_LV);
        this.cmp = cmp;
    }

    private int compare(T a, T b) {
        return cmp != null ? cmp.compare(a, b) : a.compareTo(b);
    }

    /**
     * int是否包含于此跳表
     *
     * @param target 目标值
     * @return contains?
     */
    public boolean contains(T target) {
        Node<T> cur = head;
        for (int i = level - 1; i >= 0; i--) {
            while (cur.next[i] != null && compare(cur.next[i].value, target) < 0) {
                cur = cur.next[i];
            }
        }
        Node<T> cand = cur.next[0];
        return cand != null && compare(cand.value, target) == 0;
    }

    public void add(T target) {
        Node<T>[] update = newArray(MAX_LV);
        Node<T> cur = head;
        for (int i = level - 1; i >= 0; i--) {
            while (cur.next[i] != null && compare(cur.next[i].value, target) < 0) {
                cur = cur.next[i];
            }
            update[i] = cur;
        }

        int newLv = randomLevel();
        if (newLv > level) {
            for (int i = level; i < newLv; i++) update[i] = head;
            level = newLv;
        }

        Node<T> node = new Node<>(target, newLv);
        for (int i = 0; i < newLv; i++) {
            node.next[i] = update[i].next[i];
            update[i].next[i] = node;
        }
    }

    public boolean remove(T target) {
        Node<T>[] update = newArray(MAX_LV);
        Node<T> cur = head;
        for (int i = level - 1; i >= 0; i--) {
            while (cur.next[i] != null && compare(cur.next[i].value, target) < 0) {
                cur = cur.next[i];
            }
            update[i] = cur;
        }
        Node<T> targetNode = cur.next[0];
        if (targetNode == null || compare(targetNode.value, target) != 0) return false;

        for (int i = 0; i < targetNode.next.length; i++) {
            if (update[i].next[i] == targetNode) {
                update[i].next[i] = targetNode.next[i];
            }
        }
        while (level > 1 && head.next[level - 1] == null) level--;
        return true;
    }

    public int size() {
        int n = 0;
        Node<T> cur = head.next[0];
        while (cur != null) {
            n++;
            cur = cur.next[0];
        }
        return n;
    }

    @SuppressWarnings("unchecked")
    private Node<T>[] newArray(int len) {
        return (Node<T>[]) new Node[len];
    }

    public void setUpChance(float chance) {
        if (chance <= 0 || chance >= 1)
            throw new IllegalArgumentException("chance 必须在 (0,1)");
        this.chance = chance;
    }

    public int level() {
        return level;
    }

    public List<T> layer(int lv) {
        List<T> list = new ArrayList<>();
        if (lv < 0 || lv >= level) return list;
        Node<T> cur = head.next[lv];
        while (cur != null) {
            list.add(cur.value);
            cur = cur.next[lv];
        }
        return list;
    }

    public int randomLevel() {
        int lv = 1;
        while (rand.nextFloat() < chance)
            lv++;
        return Math.min(lv, MAX_LV);
    }

    @Override
    public @NotNull Iterator<T> iterator() {
        return new SkipListIterator();
    }

    private class SkipListIterator implements Iterator<T> {
        private Node<T> next;              // 下一个要返回的节点

        SkipListIterator() {
            this.next = head.next[0];      // 从第 0 层第一个真实节点开始
        }

        @Override
        public boolean hasNext() {
            return next != null;
        }

        @Override
        public T next() {
            if (next == null) throw new NoSuchElementException();
            T val = next.value;
            next = next.next[0];           // 沿第 0 层前进
            return val;
        }
    }

    static class Node<T> {
        T value;
        Node<T>[] next;

        public Node() {
            this.value = null;
        }

        @SuppressWarnings("unchecked")
        public Node(T value, int level) {
            this.value = value;
            this.next = (Node<T>[]) new Node[level];
        }
    }
}
