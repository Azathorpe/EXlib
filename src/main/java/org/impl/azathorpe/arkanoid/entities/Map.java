package org.impl.azathorpe.arkanoid.entities;

import com.azathorpe.game.gameobj.GameObject;
import com.azathorpe.game.gameobj.components.base.Transform;
import com.azathorpe.utils.struct.color.Farbe;
import com.azathorpe.utils.struct.color.Pal;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class Map extends GameObject {
    private static final int MAP_WIDTH = 30;
    private static final int MAP_HEIGHT = 30;
    private static final float CELL_W = 2.0f / MAP_WIDTH;   // 可视区 x∈[-1,1]
    private static final float CELL_H = 2.0f / MAP_HEIGHT;

    /**
     * 生成的地图布局（1=砖块）
     */
    private final int[][] layout = new int[MAP_HEIGHT][MAP_WIDTH];
    Random rand = new Random();

    public Map() {
        // 初始化：上几行砖块，四周留空
        for (int y = 0; y < MAP_HEIGHT; y++) {
            for (int x = 0; x < MAP_WIDTH; x++) {
                if (y >= 2 && y <= 10 && x >= 1 && x <= MAP_WIDTH - 2) {
                    layout[y][x] = 1;

                    if (rand.nextFloat() < 0.1)
                        layout[y][x] = 2;
                }
            }
        }
    }

    /**
     * 返回所有砖块（由 Scene 加进 gameObjects）
     */
    public List<Block> createBlocks() {
        List<Block> blocks = new ArrayList<>();
        Farbe[] rowColors = {Pal.RED, Pal.ORANGE, Pal.YELLOW, Pal.GREEN, Pal.BLUE};
        for (int y = 0; y < MAP_HEIGHT; y++) {
            for (int x = 0; x < MAP_WIDTH; x++) {
                if (layout[y][x] == 0) continue;
                // 格子中心在世界坐标（可视区 -1~1）
                float wx = -1.0f + (x + 0.5f) * CELL_W;
                float wy = 1.0f - (y + 0.5f) * CELL_H;   // y 向下 → 世界 y 向上，从上往下排
                Block b;
                if (layout[y][x] == 1)
                    b = new Block(rowColors[y % rowColors.length], layout[y][x]);
                else
                    b = new Block(Pal.BROWN, layout[y][x]);
                b.getComponent(Transform.class)
                        .position.set(wx, wy, 0);
                blocks.add(b);
            }
        }
        return blocks;
    }

    public int getWidth() {
        return MAP_WIDTH;
    }

    public int getHeight() {
        return MAP_HEIGHT;
    }

    public float getCellW() {
        return CELL_W;
    }

    public float getCellH() {
        return CELL_H;
    }
}