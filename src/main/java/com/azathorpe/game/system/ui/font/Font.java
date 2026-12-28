package com.azathorpe.game.system.ui.font;

import com.azathorpe.game.system.ui.UIRenderer;
import com.azathorpe.utils.io.Resources;
import com.azathorpe.utils.struct.color.FarbeN;
import org.lwjgl.BufferUtils;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.freetype.*;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;

import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL12C.GL_CLAMP_TO_EDGE;
import static org.lwjgl.opengl.GL33C.GL_TEXTURE_SWIZZLE_A;
import static org.lwjgl.opengl.GL33C.GL_TEXTURE_SWIZZLE_B;
import static org.lwjgl.opengl.GL33C.GL_TEXTURE_SWIZZLE_G;
import static org.lwjgl.opengl.GL33C.GL_TEXTURE_SWIZZLE_R;
import static org.lwjgl.util.freetype.FreeType.*;

public class Font {
    private final long library;
    private final FT_Face face;
    private final int fontSize;
    private final Map<Character, Glyph> glyphs = new HashMap<>();
    // 保持字体文件内存引用，防止被 GC 回收导致 FreeType 访问失效
    private final ByteBuffer fontData;

    // 图集
    private static final int ATLAS_SIZE = 1024;
    private final ByteBuffer atlasBuffer = BufferUtils.createByteBuffer(ATLAS_SIZE * ATLAS_SIZE);
    private int atlasX = 1, atlasY = 1, rowHeight = 0;   // 图集打包游标
    private boolean atlasDirty = true;
    private int atlasTex = 0;

    /**
     * @param path     字体资源路径（classpath 相对路径，如 "font/advent.ttf"）
     * @param fontSize 字号
     */
    public Font(String path, int fontSize) {
        this.fontSize = fontSize;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var p = stack.mallocPointer(1);
            if (FT_Init_FreeType(p) != FT_Err_Ok)
                throw new RuntimeException("FT_Init_FreeType failed");
            library = p.get(0);

            // 从内存加载字体，支持 classpath / jar 内资源
            fontData = Resources.toDirectBuffer(path);
            var faceP = stack.mallocPointer(1);
            if (FT_New_Memory_Face(library, fontData, 0, faceP) != FT_Err_Ok)
                throw new RuntimeException("FT_New_Memory_Face failed: " + path);
            face = FT_Face.create(faceP.get(0));

            FT_Set_Pixel_Sizes(face, 0, fontSize);
        }
    }

    /** 取字形（懒加载到图集） */
    private Glyph getGlyph(char c) {
        Glyph g = glyphs.get(c);
        if (g != null) return g;

        try (MemoryStack stack = MemoryStack.stackPush()) {
            int glyphIndex = FT_Get_Char_Index(face, c);
            if (FT_Load_Glyph(face, glyphIndex, FT_LOAD_RENDER) != FT_Err_Ok) {
                // 缺字，返回空白
                g = new Glyph();
                g.advance = fontSize / 2;
                glyphs.put(c, g);
                return g;
            }
            FT_GlyphSlot slot = face.glyph();
            FT_Bitmap bitmap = slot.bitmap();
            int w = bitmap.width(), h = bitmap.rows();

            g = new Glyph();
            g.width = w;
            g.height = h;
            g.bearingX = slot.bitmap_left();
            g.bearingY = slot.bitmap_top();
            g.advance = (int) (slot.advance().x() >> 6);   // 26.6 定点 → 像素

            if (w > 0 && h > 0) {
                // 打包到图集（行优先，1px padding 防采样串色）
                if (atlasX + w + 1 > ATLAS_SIZE) {
                    atlasX = 1;
                    atlasY += rowHeight + 1;
                    rowHeight = 0;
                }
                if (atlasY + h + 1 > ATLAS_SIZE)
                    throw new RuntimeException("Font atlas full, need multi-page");

                ByteBuffer src = bitmap.buffer(w * h);
                for (int y = 0; y < h; y++)
                    for (int x = 0; x < w; x++) {
                        int px = atlasX + x, py = atlasY + y;
                        atlasBuffer.put(py * ATLAS_SIZE + px, src.get(y * w + x));   // 灰度 alpha
                    }

                g.u0 = atlasX / (float) ATLAS_SIZE;
                g.v0 = atlasY / (float) ATLAS_SIZE;
                g.u1 = (atlasX + w) / (float) ATLAS_SIZE;
                g.v1 = (atlasY + h) / (float) ATLAS_SIZE;

                atlasX += w + 1;
                rowHeight = Math.max(rowHeight, h);
                atlasDirty = true;
            }
            glyphs.put(c, g);
            return g;
        }
    }

    /** 把图集上传/更新到纹理（有新增字形才更新） */
    private void updateAtlas() {
        if (!atlasDirty) return;
        if (atlasTex == 0) {
            atlasTex = org.lwjgl.opengl.GL11.glGenTextures();
            glBindTexture(GL_TEXTURE_2D, atlasTex);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
            // 单通道字形图集：采样时映射为 (1,1,1,R)，
            // 使 UI 着色器 texture(uTexture, vUV) * vColor 得到正确的文字颜色与 alpha 覆盖率
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_SWIZZLE_R, GL_ONE);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_SWIZZLE_G, GL_ONE);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_SWIZZLE_B, GL_ONE);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_SWIZZLE_A, GL_RED);
            glTexImage2D(GL_TEXTURE_2D, 0, GL_RED,
                    ATLAS_SIZE, ATLAS_SIZE, 0, GL_RED, GL_UNSIGNED_BYTE, atlasBuffer);
        } else {
            glBindTexture(GL_TEXTURE_2D, atlasTex);
            glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0,
                    ATLAS_SIZE, ATLAS_SIZE, GL_RED, GL_UNSIGNED_BYTE, atlasBuffer);
        }
        atlasDirty = false;
    }

    /** 用 UIRenderer 画一段文字，返回总宽度 */
    public float drawText(UIRenderer r, String text, float x, float y, FarbeN color) {
        // 先把本次要用的字形全部装入图集，再统一上传，避免新字形晚一帧显示
        for (char c : text.toCharArray()) {
            if (c != '\n') getGlyph(c);
        }
        updateAtlas();
        if (atlasTex == 0) return 0;

        float penX = x;
        float penY = y;   // y 是基线（UI 坐标 y 向下）
        for (char c : text.toCharArray()) {
            if (c == '\n') {
                penX = x;
                penY += fontSize * 1.2f;
                continue;
            }
            Glyph g = getGlyph(c);
            if (g.width > 0 && g.height > 0) {
                // FreeType bearingY 是相对基线向上，UI y 向下，所以 y 要减
                float drawX = penX + g.bearingX;
                float drawY = penY - g.bearingY;
                r.drawQuadById(atlasTex, drawX, drawY, g.width, g.height,
                        g.u0, g.v1, g.u1, g.v0, color);
            }
            penX += g.advance;
        }
        return penX - x;
    }

    public void dispose() {
        if (atlasTex != 0) org.lwjgl.opengl.GL11.glDeleteTextures(atlasTex);
        FT_Done_Face(face);
        FT_Done_FreeType(library);
    }

    /** 文本宽度（遍历字形 advance 求和） */
    public float measureWidth(String text) {
        float w = 0;
        for (char c : text.toCharArray()) {
            if (c == '\n') continue;
            w += getGlyph(c).advance;   // 懒加载，顺便把字形加进图集
        }
        return w;
    }

    public float getFontSize() {
        return fontSize;
    }

    /** 基线到顶部的高度（ascent） */
    public float getAscent() {
        // 用 'H' 的 bearingY 近似，或 FT_Face 的 size.metrics().ascender()
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FT_Size_Metrics m = face.size().metrics();
            return m.ascender() >> 6;   // 26.6 定点 → 像素
        }
    }
}