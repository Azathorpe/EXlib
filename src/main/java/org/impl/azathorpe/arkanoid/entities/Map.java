package org.impl.azathorpe.arkanoid.entities;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.utils.struct.color.Farbe;
import com.azathorpe.utils.struct.color.Pal;
import org.impl.azathorpe.arkanoid.utils.MapLoader;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class Map extends GameObject {
    private final String name;
    private final int mapWidth;
    private final int mapHeight;
    private final float cellW;
    private final float cellH;

    /**
     * 地图布局（0 空，1 普通砖块，2 不可破坏砖块）
     */
    private final int[][] layout;

    /**
     * 默认生成地图（保持旧的 30x30 布局，使用固定种子保证确定性）
     */
    public Map() {
        this(defaultData());
    }

    /**
     * 使用关卡文件解析结果创建地图
     */
    public Map(MapLoader.MapData data) {
        this.name = data.name;
        this.mapWidth = data.width;
        this.mapHeight = data.height;
        this.cellW = 2.0f / mapWidth;   // 可视区 x∈[-1,1]
        this.cellH = 2.0f / mapHeight;
        this.layout = new int[mapHeight][mapWidth];
        for (int y = 0; y < mapHeight; y++)
            System.arraycopy(data.layout[y], 0, layout[y], 0, mapWidth);
    }

    private static MapLoader.MapData defaultData() {
        int width = 30, height = 30;
        int[][] layout = new int[height][width];
        Random rand = new Random(20241228L);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (y >= 2 && y <= 10 && x >= 1 && x <= width - 2) {
                    layout[y][x] = rand.nextFloat() < 0.1f ? 2 : 1;
                }
            }
        }
        return new MapLoader.MapData("Default", width, height, layout);
    }

    /**
     * 返回所有砖块（由 Scene 加进 gameObjects）
     */
    public List<Block> createBlocks() {
        List<Block> blocks = new ArrayList<>();
        Farbe[] rowColors = {Pal.RED, Pal.ORANGE, Pal.YELLOW, Pal.GREEN, Pal.BLUE};
        for (int y = 0; y < mapHeight; y++) {
            for (int x = 0; x < mapWidth; x++) {
                int cell = layout[y][x];
                if (cell == 0) continue;
                // 格子中心在世界坐标（可视区 -1~1）
                float wx = -1.0f + (x + 0.5f) * cellW;
                float wy = 1.0f - (y + 0.5f) * cellH;   // y 向下 → 世界 y 向上，从上往下排
                Block b;
                if (cell == 1)
                    b = new Block(rowColors[y % rowColors.length], cell);
                else
                    b = new Block(Pal.BROWN, cell);
                b.setDropSeed(((long) x * 73856093L) ^ ((long) y * 19349663L));
                b.getComponent(Transform.class)
                        .position.set(wx, wy, 0);
                blocks.add(b);
            }
        }
        return blocks;
    }

    public String getName() {
        return name;
    }

    public int getWidth() {
        return mapWidth;
    }

    public int getHeight() {
        return mapHeight;
    }

    public float getCellW() {
        return cellW;
    }

    public float getCellH() {
        return cellH;
    }
}
