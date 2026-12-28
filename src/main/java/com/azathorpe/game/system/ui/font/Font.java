package com.azathorpe.game.system.ui.font;

import com.azathorpe.game.system.ui.UIRenderer;
import com.azathorpe.utils.io.Resources;
import com.azathorpe.utils.struct.color.FarbeN;
import org.lwjgl.BufferUtils;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.freetype.*;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL12C.GL_CLAMP_TO_EDGE;
import static org.lwjgl.opengl.GL33C.GL_TEXTURE_SWIZZLE_A;
import static org.lwjgl.opengl.GL33C.GL_TEXTURE_SWIZZLE_B;
import static org.lwjgl.opengl.GL33C.GL_TEXTURE_SWIZZLE_G;
import static org.lwjgl.opengl.GL33C.GL_TEXTURE_SWIZZLE_R;
import static org.lwjgl.util.freetype.FreeType.*;

/**
 * 字体与字形图集
 * <p>
 * 字形按需光栅化到多页 1024 图集，每页独立纹理；新增字形只按脏区域增量上传，
 * 避免每帧整张图集重新上传。
 */
public class Font {
    private final long library;
    private final FT_Face face;
    private final int fontSize;
    private final int atlasSize;
    private final Map<Character, Glyph> glyphs = new HashMap<>();
    // 保持字体文件内存引用，防止被 GC 回收导致 FreeType 访问失效
    private final ByteBuffer fontData;
    private final List<AtlasPage> pages = new ArrayList<>();
    private ByteBuffer regionScratch;
    private int atlasUploadCount = 0;

    private static final class AtlasPage {
        final ByteBuffer buffer;
        int cursorX = 1, cursorY = 1, rowHeight = 0;
        int texId = 0;
        boolean dirty = false;
        int dirtyMinX, dirtyMinY, dirtyMaxX, dirtyMaxY;

        AtlasPage(int size) {
            buffer = BufferUtils.createByteBuffer(size * size);
        }

        void markDirty(int x, int y, int w, int h) {
            if (!dirty) {
                dirty = true;
                dirtyMinX = x;
                dirtyMinY = y;
                dirtyMaxX = x + w - 1;
                dirtyMaxY = y + h - 1;
            } else {
                dirtyMinX = Math.min(dirtyMinX, x);
                dirtyMinY = Math.min(dirtyMinY, y);
                dirtyMaxX = Math.max(dirtyMaxX, x + w - 1);
                dirtyMaxY = Math.max(dirtyMaxY, y + h - 1);
            }
        }
    }

    /**
     * @param path     字体资源路径（classpath 相对路径，如 "font/advent.ttf"）
     * @param fontSize 字号
     */
    public Font(String path, int fontSize) {
        this(path, fontSize, 1024);
    }

    /**
     * @param path      字体资源路径
     * @param fontSize  字号
     * @param atlasSize 单页图集边长（像素）
     */
    public Font(String path, int fontSize, int atlasSize) {
        this.fontSize = fontSize;
        this.atlasSize = atlasSize;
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
        pages.add(new AtlasPage(this.atlasSize));
        regionScratch = BufferUtils.createByteBuffer(atlasSize * atlasSize);
    }

    /** 取字形（懒加载到图集，必要时自动新建图集页） */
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
                AtlasPage page = pages.get(pages.size() - 1);
                if (w + 2 > atlasSize || h + 2 > atlasSize)
                    throw new RuntimeException("Glyph too large for font atlas: " + w + "x" + h);
                // 行优先打包，1px padding 防采样串色；放不下就新建一页
                if (page.cursorX + w + 1 > atlasSize) {
                    page.cursorX = 1;
                    page.cursorY += page.rowHeight + 1;
                    page.rowHeight = 0;
                }
                if (page.cursorY + h + 1 > atlasSize) {
                    page = new AtlasPage(atlasSize);
                    pages.add(page);
                }

                ByteBuffer src = bitmap.buffer(w * h);
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        int px = page.cursorX + x, py = page.cursorY + y;
                        page.buffer.put(py * atlasSize + px, src.get(y * w + x));   // 灰度 alpha
                    }
                }

                g.atlasPage = pages.indexOf(page);
                g.u0 = page.cursorX / (float) atlasSize;
                g.v0 = page.cursorY / (float) atlasSize;
                g.u1 = (page.cursorX + w) / (float) atlasSize;
                g.v1 = (page.cursorY + h) / (float) atlasSize;
                page.markDirty(page.cursorX, page.cursorY, w, h);

                page.cursorX += w + 1;
                page.rowHeight = Math.max(page.rowHeight, h);
            }
            glyphs.put(c, g);
            return g;
        }
    }

    /** 把各页图集的脏区域上传/更新到纹理 */
    private void updateAtlas() {
        glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
        for (int pageIndex = 0; pageIndex < pages.size(); pageIndex++) {
            AtlasPage page = pages.get(pageIndex);
            if (page.texId == 0) {
                page.texId = glGenTextures();
                glBindTexture(GL_TEXTURE_2D, page.texId);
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
                        atlasSize, atlasSize, 0, GL_RED, GL_UNSIGNED_BYTE, page.buffer);
                page.dirty = false;
                atlasUploadCount++;
            } else if (page.dirty) {
                int w = page.dirtyMaxX - page.dirtyMinX + 1;
                int h = page.dirtyMaxY - page.dirtyMinY + 1;
                copyRegion(page, page.dirtyMinX, page.dirtyMinY, w, h);
                glBindTexture(GL_TEXTURE_2D, page.texId);
                glTexSubImage2D(GL_TEXTURE_2D, 0,
                        page.dirtyMinX, page.dirtyMinY, w, h,
                        GL_RED, GL_UNSIGNED_BYTE, regionScratch);
                page.dirty = false;
                atlasUploadCount++;
            }
            // 同步字形纹理 id
            for (Glyph glyph : glyphs.values()) {
                if (glyph.atlasPage == pageIndex)
                    glyph.textureId = page.texId;
            }
        }
        glPixelStorei(GL_UNPACK_ALIGNMENT, 4);
    }

    private void copyRegion(AtlasPage page, int x, int y, int w, int h) {
        regionScratch.position(0);
        regionScratch.limit(regionScratch.capacity());
        ByteBuffer src = page.buffer.duplicate();
        ByteBuffer dst = regionScratch.duplicate();
        for (int row = 0; row < h; row++) {
            src.limit(src.capacity());
            src.position((y + row) * atlasSize + x);
            src.limit(src.position() + w);
            dst.limit(dst.capacity());
            dst.position(row * w);
            dst.put(src);
        }
        regionScratch.position(0);
        regionScratch.limit(w * h);
    }

    /** 用 UIRenderer 画一段文字，返回总宽度 */
    public float drawText(UIRenderer r, String text, float x, float y, FarbeN color) {
        // 先把本次要用的字形全部装入图集，再统一增量上传，避免新字形晚一帧显示
        for (char c : text.toCharArray()) {
            if (c != '\n') getGlyph(c);
        }
        updateAtlas();

        float penX = x;
        float penY = y;   // y 是基线（UI 坐标 y 向下）
        for (char c : text.toCharArray()) {
            if (c == '\n') {
                penX = x;
                penY += fontSize * 1.2f;
                continue;
            }
            Glyph g = getGlyph(c);
            if (g.width > 0 && g.height > 0 && g.atlasPage >= 0 && g.atlasPage < pages.size()) {
                AtlasPage page = pages.get(g.atlasPage);
                if (page.texId == 0)
                    continue;
                // FreeType bearingY 是相对基线向上，UI y 向下，所以 y 要减
                float drawX = penX + g.bearingX;
                float drawY = penY - g.bearingY;
                r.drawQuadById(page.texId, drawX, drawY, g.width, g.height,
                        g.u0, g.v1, g.u1, g.v0, color);
            }
            penX += g.advance;
        }
        return penX - x;
    }

    public void dispose() {
        for (AtlasPage page : pages) {
            if (page.texId != 0)
                glDeleteTextures(page.texId);
            page.texId = 0;
        }
        pages.clear();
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

    /** 当前图集页数（用于验证多页图集） */
    public int getAtlasPageCount() {
        return pages.size();
    }

    /** 图集纹理上传次数（用于验证脏区域增量上传） */
    public int getAtlasUploadCount() {
        return atlasUploadCount;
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
