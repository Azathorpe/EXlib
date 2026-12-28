package org.impl.azathorpe.arkanoid.utils;

import com.azathorpe.utils.io.Resources;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Arkanoid 关卡文件解析器
 * <p>
 * 关卡文件为文本资源，支持以下格式：
 * <pre>
 * # 注释
 * name=Level 1
 * width=20
 * height=20
 * 00000000000000000000
 * 01111111111111111110
 * ...
 * </pre>
 * 网格字符：0 为空，1 为普通砖块，2 为不可破坏砖块。<br>
 * 未指定 width/height 时按网格推导；行不足时补 0。
 */
public final class MapLoader {
    private MapLoader() {
    }

    /**
     * 解析后的关卡数据
     */
    public static final class MapData {
        public final String name;
        public final int width;
        public final int height;
        public final int[][] layout;

        public MapData(String name, int width, int height, int[][] layout) {
            this.name = name;
            this.width = width;
            this.height = height;
            this.layout = new int[height][width];
            for (int y = 0; y < height; y++) {
                if (layout != null && y < layout.length)
                    System.arraycopy(layout[y], 0, this.layout[y], 0,
                            Math.min(width, layout[y].length));
            }
        }

        public int getCell(int x, int y) {
            if (x < 0 || x >= width || y < 0 || y >= height)
                return 0;
            return layout[y][x];
        }
    }

    /**
     * 从资源路径加载关卡文件
     *
     * @param path classpath 相对路径，如 levels/arkanoid/level1.txt
     */
    public static MapData load(String path) {
        return parse(Resources.readText(path), path);
    }

    /**
     * 解析关卡文本内容（不依赖 GL 上下文，便于单元测试）
     */
    public static MapData parse(String text, String sourceName) {
        if (text == null)
            throw new IllegalArgumentException("Level text is null: " + sourceName);

        String name = sourceName;
        Integer declaredWidth = null;
        Integer declaredHeight = null;
        List<int[]> rows = new ArrayList<>();
        String[] lines = text.split("\\r?\\n");
        for (int lineNo = 0; lineNo < lines.length; lineNo++) {
            String raw = lines[lineNo];
            int commentIndex = raw.indexOf('#');
            if (commentIndex >= 0)
                raw = raw.substring(0, commentIndex);
            String line = raw.trim();
            if (line.isEmpty())
                continue;

            int eq = line.indexOf('=');
            if (eq > 0) {
                String key = line.substring(0, eq).trim().toLowerCase(Locale.ROOT);
                String value = line.substring(eq + 1).trim();
                switch (key) {
                    case "name" -> name = value;
                    case "width" -> declaredWidth = parsePositiveInt(value, "width", sourceName, lineNo + 1);
                    case "height" -> declaredHeight = parsePositiveInt(value, "height", sourceName, lineNo + 1);
                    default -> { /* 忽略未知元数据，保持向前兼容 */ }
                }
                continue;
            }

            String compact = line.replaceAll("\\s+", "");
            int[] row = new int[compact.length()];
            for (int i = 0; i < compact.length(); i++) {
                char c = compact.charAt(i);
                if (c < '0' || c > '2') {
                    throw new IllegalArgumentException("Invalid level cell '" + c + "' at "
                            + sourceName + ":" + (lineNo + 1));
                }
                row[i] = c - '0';
            }
            rows.add(row);
        }

        if (rows.isEmpty())
            throw new IllegalArgumentException("Level has no grid rows: " + sourceName);

        int width = declaredWidth != null ? declaredWidth : maxRowLength(rows);
        int height = declaredHeight != null ? declaredHeight : rows.size();
        if (rows.size() > height) {
            throw new IllegalArgumentException("Level row count " + rows.size()
                    + " exceeds height " + height + ": " + sourceName);
        }

        int[][] layout = new int[height][width];
        for (int y = 0; y < rows.size(); y++) {
            int[] row = rows.get(y);
            if (row.length > width) {
                throw new IllegalArgumentException("Level row " + (y + 1) + " length " + row.length
                        + " exceeds width " + width + ": " + sourceName);
            }
            System.arraycopy(row, 0, layout[y], 0, row.length);
        }
        return new MapData(name, width, height, layout);
    }

    private static int parsePositiveInt(String value, String key, String sourceName, int lineNo) {
        try {
            int parsed = Integer.parseInt(value);
            if (parsed <= 0)
                throw new NumberFormatException();
            return parsed;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid " + key + " '" + value + "' at "
                    + sourceName + ":" + lineNo);
        }
    }

    private static int maxRowLength(List<int[]> rows) {
        int max = 0;
        for (int[] row : rows)
            max = Math.max(max, row.length);
        return max;
    }
}
