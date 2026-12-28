package org.impl.azathorpe.arkanoid;

import org.impl.azathorpe.arkanoid.utils.MapLoader;
import org.junit.Test;

import static org.junit.Assert.*;

/**
 * Arkanoid MapLoader 关卡解析测试
 */
public class MapLoaderTest {
    @Test
    public void parseCustomLevelText() {
        String text = """
                # test level
                name=Test Level
                width=5
                height=4
                01110
                01210
                0 1 1 1 0
                """;
        MapLoader.MapData data = MapLoader.parse(text, "inline");
        assertEquals("Test Level", data.name);
        assertEquals(5, data.width);
        assertEquals(4, data.height);
        assertEquals(0, data.getCell(0, 0));
        assertEquals(1, data.getCell(1, 0));
        assertEquals(2, data.getCell(2, 1));
        assertEquals(0, data.getCell(4, 1));
        // 第 4 行缺失自动补 0
        assertEquals(0, data.getCell(2, 3));
    }

    @Test
    public void loadActualLevelFileResource() {
        MapLoader.MapData data = MapLoader.load("levels/arkanoid/level1.txt");
        assertEquals("Arkanoid Level 1", data.name);
        assertEquals(20, data.width);
        assertEquals(20, data.height);
        assertEquals(0, data.getCell(0, 2));
        assertEquals(1, data.getCell(1, 2));
        assertEquals(2, data.getCell(3, 5));
        int bricks = 0;
        for (int y = 0; y < data.height; y++)
            for (int x = 0; x < data.width; x++)
                if (data.getCell(x, y) != 0)
                    bricks++;
        assertTrue(bricks > 50);
    }

    @Test
    public void rejectsMalformedCells() {
        assertThrows(IllegalArgumentException.class,
                () -> MapLoader.parse("width=3\nheight=1\n01x\n", "bad"));
        assertThrows(IllegalArgumentException.class,
                () -> MapLoader.parse("width=2\nheight=1\n011\n", "too-wide"));
        assertThrows(IllegalArgumentException.class,
                () -> MapLoader.parse("# only comment\n", "empty"));
    }
}
