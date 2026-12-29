package com.spilmpns.outcast.client.gui;

import com.spilmpns.outcast.client.PhoneHistory;
import com.spilmpns.outcast.client.PhonePhotoCapture;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.util.List;

public final class PhoneScreen extends Screen {
    private static final int ACCENT = 0xFFFFC928;
    private static final int PANEL = 0xFF0D1118;
    private static final int CARD = 0xFF1B222D;
    private boolean showingNews;
    private int scrollOffset;

    public PhoneScreen() {
        super(Text.literal("OUTCAST PHONE"));
    }

    @Override
    protected void applyBlur(float delta) {
        // Keep the handheld interface and the world sharp.
    }

    private int phoneWidth() {
        return MathHelper.clamp((int)(this.width / 6.0), 150, 210);
    }

    private int phoneHeight() {
        return MathHelper.clamp((int)(this.height * 0.62), 250, 390);
    }

    private int phoneLeft() { return (this.width - phoneWidth()) / 2; }
    private int phoneTop() { return (this.height - phoneHeight()) / 2; }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, this.width, this.height, 0x9903070C);
        int x = phoneLeft(), y = phoneTop(), w = phoneWidth(), h = phoneHeight();

        rounded(context, x - 3, y + 3, w + 6, h + 6, 21, 0x66000000);
        rounded(context, x, y, w, h, 19, 0xFF05070A);
        rounded(context, x + 3, y + 3, w - 6, h - 6, 16, PANEL);

        rounded(context, x + w / 2 - 22, y + 8, 44, 6, 3, 0xFF030508);
        context.drawText(this.textRenderer, "OUTCAST", x + 12, y + 13, 0xFFFFD34D, false);
        context.drawText(this.textRenderer, "●", x + w - 23, y + 12, 0xFF65D68A, false);
        context.fill(x + 12, y + 27, x + w - 12, y + 28, 0xFF303946);

        if (!showingNews) renderHome(context, x, y, w, h, mouseX, mouseY);
        else renderNews(context, x, y, w, h);

        rounded(context, this.width / 2 - 17, y + h - 11, 34, 3, 2, 0xFF9BA4AF);
        super.render(context, mouseX, mouseY, delta);
    }

    private void renderHome(DrawContext context, int x, int y, int w, int h, int mouseX, int mouseY) {
        context.drawText(this.textRenderer, "СВОДКА ДНЯ", x + 12, y + 40, 0xFF9AA7B7, false);
        drawWrapped(context, "Тебя обсуждают. И это только начало.",
            x + 12, y + 56, w - 24, 11, 0xFFFFFFFF, 2);

        int tileW = w - 24;
        int tileH = 88;
        int tileX = x + 12;
        int tileY = y + (h - tileH) / 2 + 5;
        boolean hovered = mouseX >= tileX && mouseX <= tileX + tileW
            && mouseY >= tileY && mouseY <= tileY + tileH;
        rounded(context, tileX, tileY, tileW, tileH, 11, hovered ? 0xFF303B4A : CARD);
        rounded(context, tileX + 10, tileY + 10, 30, 30, 8, ACCENT);
        context.fill(tileX + 17, tileY + 17, tileX + 33, tileY + 20, 0xFF151A20);
        context.fill(tileX + 17, tileY + 24, tileX + 31, tileY + 26, 0xFF151A20);
        context.fill(tileX + 17, tileY + 29, tileX + 33, tileY + 31, 0xFF151A20);
        drawWrapped(context, "НОВОСТИ О ИЗГОЕ", tileX + 10, tileY + 47, tileW - 20, 11, 0xFFFFFFFF, 2);
        context.drawText(this.textRenderer, "Открыть →", tileX + 10, tileY + tileH - 16, ACCENT, false);

        drawWrapped(context, "СЕТЬ ИЗГОЯ • ПОДКЛЮЧЕНО",
            x + 10, y + h - 31, w - 20, 9, 0xFF687687, 1);
    }

    private void renderNews(DrawContext context, int x, int y, int w, int h) {
        context.drawText(this.textRenderer, "‹", x + 11, y + 36, ACCENT, false);
        drawWrapped(context, "НОВОСТИ О ИЗГОЕ", x + 27, y + 39, w - 39, 10, 0xFFFFFFFF, 2);
        context.drawText(this.textRenderer, "ЛЕНТА НАБЛЮДЕНИЙ", x + 12, y + 59, 0xFF8C9AAA, false);
        context.fill(x + 12, y + 72, x + w - 12, y + 73, 0xFF35404D);

        List<String> messages = PhoneHistory.getMessages();
        int contentTop = y + 80;
        int contentBottom = y + h - 25;
        int cardWidth = w - 24;

        var photoTexture = PhonePhotoCapture.getPhotoTexture();
        if (photoTexture != null && PhonePhotoCapture.getPhotoWidth() > 0 && PhonePhotoCapture.getPhotoHeight() > 0) {
            int imageWidth = cardWidth - 8;
            int imageHeight = Math.min(145,
                Math.max(90, imageWidth * PhonePhotoCapture.getPhotoHeight() / PhonePhotoCapture.getPhotoWidth()));
            int photoCardHeight = imageHeight + 27;
            rounded(context, x + 12, contentTop, cardWidth, photoCardHeight, 8, CARD);
            context.drawText(this.textRenderer, "СНИМОК • ВЗГЛЯД МОБА",
                x + 18, contentTop + 6, 0xFFFFD34D, false);
            context.drawTexture(photoTexture, x + 16, contentTop + 19, imageWidth, imageHeight,
                0.0F, 0.0F, PhonePhotoCapture.getPhotoWidth(), PhonePhotoCapture.getPhotoHeight(),
                PhonePhotoCapture.getPhotoWidth(), PhonePhotoCapture.getPhotoHeight());
            contentTop += photoCardHeight + 6;
        }

        int contentHeight = Math.max(1, contentBottom - contentTop);
        int cardHeight = 58, gap = 6;
        int visible = Math.max(1, (contentHeight + gap) / (cardHeight + gap));
        int maxOffset = Math.max(0, messages.size() - visible);
        scrollOffset = MathHelper.clamp(scrollOffset, 0, maxOffset);

        if (messages.isEmpty()) {
            context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("Пока тихо..."), this.width / 2, contentTop + 24, 0xFF9AA7B7);
            return;
        }

        int end = messages.size() - scrollOffset;
        int start = Math.max(0, end - visible);
        int row = 0;
        for (int i = end - 1; i >= start; i--) {
            int cardY = contentBottom - cardHeight - row * (cardHeight + gap);
            rounded(context, x + 12, cardY, cardWidth, cardHeight, 8, CARD);
            rounded(context, x + 12, cardY, 3, cardHeight, 2, ACCENT);
            context.drawText(this.textRenderer, "АНОНИМНЫЙ ИСТОЧНИК",
                x + 20, cardY + 7, 0xFF8E9BAA, false);
            drawWrapped(context, messages.get(i), x + 20, cardY + 21,
                cardWidth - 28, 10, 0xFFE6EAF0, 3);
            row++;
        }
        context.drawText(this.textRenderer, "КОЛЕСО — ЛИСТАТЬ",
            x + 13, y + h - 20, 0xFF687687, false);
    }

    private void drawWrapped(DrawContext context, String value, int x, int y,
                             int maxWidth, int lineHeight, int color, int maxLines) {
        var lines = this.textRenderer.wrapLines(Text.literal(value), Math.max(1, maxWidth));
        for (int i = 0; i < Math.min(maxLines, lines.size()); i++) {
            context.drawText(this.textRenderer, lines.get(i), x, y + i * lineHeight, color, false);
        }
    }

    private static void rounded(DrawContext context, int x, int y, int width, int height, int radius, int color) {
        int r = Math.min(radius, Math.min(width, height) / 2);
        for (int row = 0; row < height; row++) {
            int inset = 0;
            if (row < r) {
                double dy = r - row - 0.5;
                inset = r - (int)Math.sqrt(Math.max(0.0, r * r - dy * dy));
            } else if (row >= height - r) {
                double dy = row - (height - r) + 0.5;
                inset = r - (int)Math.sqrt(Math.max(0.0, r * r - dy * dy));
            }
            context.fill(x + inset, y + row, x + width - inset, y + row + 1, color);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);
        int x = phoneLeft(), y = phoneTop(), w = phoneWidth(), h = phoneHeight();
        if (!showingNews) {
            int tileX = x + 12, tileY = y + (h - 88) / 2 + 5;
            if (mouseX >= tileX && mouseX <= tileX + w - 24
                    && mouseY >= tileY && mouseY <= tileY + 88) {
                showingNews = true;
                scrollOffset = 0;
                return true;
            }
        } else if (mouseX >= x + 7 && mouseX <= x + 27 && mouseY >= y + 30 && mouseY <= y + 57) {
            showingNews = false;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (showingNews) {
            int h = phoneHeight();
            int contentHeight = h - 115;
            if (PhonePhotoCapture.getPhotoTexture() != null
                    && PhonePhotoCapture.getPhotoWidth() > 0 && PhonePhotoCapture.getPhotoHeight() > 0) {
                int imageWidth = phoneWidth() - 32;
                int imageHeight = Math.min(145,
                    Math.max(90, imageWidth * PhonePhotoCapture.getPhotoHeight() / PhonePhotoCapture.getPhotoWidth()));
                contentHeight -= imageHeight + 33;
            }
            int visible = Math.max(1, (contentHeight + 6) / 64);
            int maxOffset = Math.max(0, PhoneHistory.getMessages().size() - visible);
            scrollOffset = MathHelper.clamp(scrollOffset + (verticalAmount < 0 ? 1 : -1), 0, maxOffset);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean shouldPause() { return false; }
}
