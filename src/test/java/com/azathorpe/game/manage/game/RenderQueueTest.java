package com.azathorpe.game.manage.game;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.junit.Assert.*;

/**
 * RenderQueue 排序与合批键规则正式测试
 */
public class RenderQueueTest {
    private static final class Key {
        final String name;
        final boolean transparent;
        final float depth;
        final int program;
        final int texture;
        final String batchKey;

        Key(String name, boolean transparent, float depth, int program, int texture, String batchKey) {
            this.name = name;
            this.transparent = transparent;
            this.depth = depth;
            this.program = program;
            this.texture = texture;
            this.batchKey = batchKey;
        }
    }

    private static final Comparator<Key> ORDER = (a, b) -> RenderQueue.compareRenderOrder(
            a.transparent, a.depth, a.program, a.texture, a.batchKey,
            b.transparent, b.depth, b.program, b.texture, b.batchKey);

    @Test
    public void opaqueBeforeTransparentAndTransparentBackToFront() {
        assertEquals(-1, ORDER.compare(
                new Key("opaque", false, 1f, 5, 9, "z"),
                new Key("transparent", true, 100f, 0, 0, "a")));
        assertEquals(1, ORDER.compare(
                new Key("transparent", true, 100f, 0, 0, "a"),
                new Key("opaque", false, 1f, 5, 9, "z")));

        // 透明物体：depth 越大（越远）越先绘制
        assertTrue(ORDER.compare(
                new Key("far", true, 100f, 5, 2, "b"),
                new Key("near", true, 9f, 1, 1, "a")) < 0);

        List<Key> items = new ArrayList<>(List.of(
                new Key("nearGlass", true, 4f, 1, 1, "a"),
                new Key("cubeB", false, 50f, 2, 7, "ib"),
                new Key("farGlass", true, 100f, 1, 1, "a"),
                new Key("cubeA", false, 10f, 1, 3, "ia")
        ));
        items.sort(ORDER);
        assertEquals(List.of("cubeA", "cubeB", "farGlass", "nearGlass"),
                items.stream().map(k -> k.name).toList());
    }

    @Test
    public void opaqueSortsByProgramThenTextureThenBatchKey() {
        Key a = new Key("a", false, 0f, 1, 4, "x");
        Key b = new Key("b", false, 0f, 2, 1, "a");
        Key c = new Key("c", false, 0f, 1, 5, "a");
        Key d = new Key("d", false, 0f, 1, 4, "y");
        List<Key> items = new ArrayList<>(List.of(d, b, c, a));
        items.sort(ORDER);
        assertEquals(List.of("a", "d", "c", "b"),
                items.stream().map(k -> k.name).toList());
    }

    @Test
    public void layoutKeyDistinguishesAttributesPrimitiveAndIndexed() {
        String base = RenderQueue.buildLayoutKey(4, new int[]{0, 1}, new int[]{3, 2}, false);
        String same = RenderQueue.buildLayoutKey(4, new int[]{0, 1}, new int[]{3, 2}, false);
        String indexed = RenderQueue.buildLayoutKey(4, new int[]{0, 1}, new int[]{3, 2}, true);
        String differentOrder = RenderQueue.buildLayoutKey(4, new int[]{0, 2}, new int[]{3, 3}, false);
        String differentPrimitive = RenderQueue.buildLayoutKey(5, new int[]{0, 1}, new int[]{3, 2}, false);

        assertEquals(base, same);
        assertNotEquals(base, indexed);
        assertNotEquals(base, differentOrder);
        assertNotEquals(base, differentPrimitive);
        assertTrue(base.endsWith("0,3|1,2"));
        assertTrue(indexed.endsWith("|idx"));
    }
}
