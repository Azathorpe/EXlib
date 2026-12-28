package com.azathorpe.game.system.ui.uis;

import com.azathorpe.game.system.ui.UIElement;
import com.azathorpe.game.system.ui.UIInput;
import com.azathorpe.game.system.ui.UIInputEvent;
import com.azathorpe.game.system.ui.UIMouseType;
import com.azathorpe.game.system.ui.UIRenderer;
import com.azathorpe.game.system.ui.font.Font;
import com.azathorpe.utils.struct.color.FarbeN;

import java.util.function.Consumer;

/**
 * 单行文本输入框：点击聚焦（焦点由 UISystem 统一管理），支持占位符、最大长度、
 * 密码掩码、退格、回车提交；文本过长时自动截掉左侧多余部分以适配宽度。
 */
public class UIInputField extends UIElement {
    private final Font font;
    private final StringBuilder text = new StringBuilder();

    private String placeholder = "";
    private int maxLength = 0;         // 0 表示不限
    private boolean password = false;
    private float padding = 8f;
    private float caretTimer = 0f;
    private boolean hovered = false;

    private Consumer<String> onSubmit;
    private Consumer<String> onTextChanged;

    private final FarbeN backgroundColor = new FarbeN(0.10f, 0.10f, 0.12f, 0.95f);
    private final FarbeN focusedColor = new FarbeN(0.13f, 0.13f, 0.16f, 1f);
    private final FarbeN borderColor = new FarbeN(0.35f, 0.35f, 0.4f, 1f);
    private final FarbeN focusedBorderColor = new FarbeN(0.25f, 0.55f, 1f, 1f);
    private final FarbeN textColor = new FarbeN(0.95f, 0.95f, 0.95f, 1f);
    private final FarbeN placeholderColor = new FarbeN(0.5f, 0.5f, 0.55f, 1f);
    private final FarbeN caretColor = new FarbeN(1f, 1f, 1f, 1f);

    {
        interactive = true;
    }

    public UIInputField(float x, float y, float w, float h, Font font) {
        super(x, y, w, h);
        this.font = font;
    }

    public UIInputField(float x, float y, float w, float h, Font font, String text) {
        this(x, y, w, h, font);
        setText(text);
    }

    /**
     * 设置文本内容（超过最大长度会被截断）
     */
    public UIInputField setText(String text) {
        this.text.setLength(0);
        if (text != null) {
            int count = 0;
            for (int i = 0; i < text.length(); ) {
                int cp = text.codePointAt(i);
                i += Character.charCount(cp);
                if (maxLength > 0 && count >= maxLength) break;
                this.text.appendCodePoint(cp);
                count++;
            }
        }
        caretTimer = 0f;
        return this;
    }

    public String getText() {
        return text.toString();
    }

    public UIInputField clear() {
        text.setLength(0);
        caretTimer = 0f;
        return this;
    }

    public UIInputField setPlaceholder(String placeholder) {
        this.placeholder = placeholder == null ? "" : placeholder;
        return this;
    }

    /**
     * 设置最大字符数，0 表示不限
     */
    public UIInputField setMaxLength(int maxLength) {
        if (maxLength < 0) throw new IllegalArgumentException("maxLength must be >= 0");
        this.maxLength = maxLength;
        return this;
    }

    public UIInputField setPassword(boolean password) {
        this.password = password;
        return this;
    }

    public UIInputField setPadding(float padding) {
        this.padding = Math.max(0f, padding);
        return this;
    }

    public UIInputField setOnSubmit(Consumer<String> onSubmit) {
        this.onSubmit = onSubmit;
        return this;
    }

    public UIInputField setOnTextChanged(Consumer<String> onTextChanged) {
        this.onTextChanged = onTextChanged;
        return this;
    }

    public UIInputField setBackgroundColor(float r, float g, float b, float a) {
        backgroundColor.set(r, g, b, a);
        return this;
    }

    public UIInputField setFocusedColor(float r, float g, float b, float a) {
        focusedColor.set(r, g, b, a);
        return this;
    }

    public UIInputField setBorderColor(float r, float g, float b, float a) {
        borderColor.set(r, g, b, a);
        return this;
    }

    public UIInputField setFocusedBorderColor(float r, float g, float b, float a) {
        focusedBorderColor.set(r, g, b, a);
        return this;
    }

    public UIInputField setTextColor(float r, float g, float b, float a) {
        textColor.set(r, g, b, a);
        return this;
    }

    public UIInputField setPlaceholderColor(float r, float g, float b, float a) {
        placeholderColor.set(r, g, b, a);
        return this;
    }

    public UIInputField setCaretColor(float r, float g, float b, float a) {
        caretColor.set(r, g, b, a);
        return this;
    }

    @Override
    public void update(float dt, UIInput input) {
        hovered = hitTest(input.mouseX, input.mouseY);

        if (!visible || !enabled || !isFocused()) {
            caretTimer = 0f;
            return;
        }
        caretTimer += dt;

        boolean changed = false;

        // 1. 追加输入字符
        if (input.textInput != null && !input.textInput.isEmpty()) {
            for (int i = 0; i < input.textInput.length(); ) {
                int cp = input.textInput.codePointAt(i);
                i += Character.charCount(cp);
                if (Character.isISOControl(cp)) continue;
                if (maxLength > 0 && text.codePointCount(0, text.length()) >= maxLength) break;
                text.appendCodePoint(cp);
                changed = true;
            }
        }

        // 2. 退格：按码点删除最后一个字符
        if (input.backspacePressed && text.length() > 0) {
            int cp = text.codePointBefore(text.length());
            text.delete(text.length() - Character.charCount(cp), text.length());
            changed = true;
        }

        if (changed) {
            caretTimer = 0f;
            if (onTextChanged != null) onTextChanged.accept(text.toString());
        }

        // 3. 回车提交
        if (input.enterPressed && onSubmit != null) {
            onSubmit.accept(text.toString());
        }
    }

    @Override
    public boolean handleInput(UIInputEvent event, UIMouseType mouseType, float px, float py) {
        if (!enabled || !visible || !hitTest(px, py)) return false;

        if (event == UIInputEvent.MOUSE_DOWN) {
            caretTimer = 0f;
            return true;
        }
        return event == UIInputEvent.CLICK;
    }

    @Override
    public void render(UIRenderer r) {
        if (!visible) return;

        boolean focused = enabled && isFocused();
        float borderWidth = focused ? 2f : 1f;

        // 背景
        r.drawColorQuad(x, y, width, height, focused ? focusedColor : backgroundColor);

        // 边框
        FarbeN border = focused ? focusedBorderColor : borderColor;
        r.drawColorQuad(x, y, width, borderWidth, border);
        r.drawColorQuad(x, y + height - borderWidth, width, borderWidth, border);
        r.drawColorQuad(x, y, borderWidth, height, border);
        r.drawColorQuad(x + width - borderWidth, y, borderWidth, height, border);

        float textX = x + padding;
        float available = Math.max(0f, width - padding * 2f);
        String display = password ? "*".repeat(text.codePointCount(0, text.length())) : text.toString();

        // 从左侧截断多余字符，保证末尾可见
        while (!display.isEmpty() && font.measureWidth(display) > available) {
            int cp = display.codePointAt(0);
            display = display.substring(Character.charCount(cp));
        }

        float baseline = y + (height - font.getFontSize()) / 2f + font.getAscent();

        if (display.isEmpty()) {
            if (!placeholder.isEmpty()) {
                String shownPlaceholder = placeholder;
                while (!shownPlaceholder.isEmpty() && font.measureWidth(shownPlaceholder) > available) {
                    int cp = shownPlaceholder.codePointAt(0);
                    shownPlaceholder = shownPlaceholder.substring(Character.charCount(cp));
                }
                font.drawText(r, shownPlaceholder, textX, baseline, placeholderColor);
            }
        } else {
            font.drawText(r, display, textX, baseline, textColor);
        }

        // 聚焦时绘制闪烁光标
        if (focused && (caretTimer % 1.0f) < 0.55f) {
            float caretX = textX + (display.isEmpty() ? 0f : font.measureWidth(display));
            caretX = Math.min(caretX, x + width - padding);
            float caretTop = y + (height - font.getFontSize()) / 2f;
            r.drawColorQuad(caretX, caretTop, 2f, font.getFontSize(), caretColor);
        }
    }
}
