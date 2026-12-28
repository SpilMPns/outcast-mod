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

    /**
     * This is a handheld phone overlay, not a pause/menu screen.
     * Disable Minecraft's screen blur pass so both the world and the
     * phone UI remain sharp.
     */
    @Override
    protected void applyBlur(float delta) {
        // Intentionally empty.
    }

    private int phoneWidth() {
        return MathHelper.clamp((int)(this.width * 0.22), 190, 248);
    }

    private int phoneHeight() {
        return MathHelper.clamp((int)(this.height * 0.72), 300, 470);
    }

    private int phoneLeft() { return (this.width - phoneWidth()) / 2; }
    private int phoneTop() { return (this.height - phoneHeight()) / 2; }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, this.width, this.height, 0x9903070C);
        int x = phoneLeft();
        int y = phoneTop();
        int w = phoneWidth();
        int h = phoneHeight();

        // Soft shadow and rounded phone body.
        rounded(context, x - 4, y + 3, w + 8, h + 8, 24, 0x66000000);
        rounded(context, x, y, w, h, 22, 0xFF05070A);
        rounded(context, x + 4, y + 4, w - 8, h - 8, 19, PANEL);

        // Camera island and status line.
        rounded(context, this.width / 2 - 27, y + 10, 54, 7, 4, 0xFF030508);
        context.fill(x + 16, y + 29, x + w - 16, y + 30, 0xFF303946);
        context.drawText(this.textRenderer, "OUTCAST", x + 17, y + 15, 0xFFFFD34D, false);
        context.drawText(this.textRenderer, "●", x + w - 29, y + 14, 0xFF65D68A, false);

        if (!showingNews) {
            renderHome(context, x, y, w, h, mouseX, mouseY);
        } else {
            renderNews(context, x, y, w, h);
        }

        // Bottom gesture bar.
        rounded(context, this.width / 2 - 20, y + h - 14, 40, 3, 2, 0xFF9BA4AF);
        super.render(context, mouseX, mouseY, delta);
    }

    private void renderHome(DrawContext context, int x, int y, int w, int h, int mouseX, int mouseY) {
        context.drawText(this.textRenderer, "СВОДКА ДНЯ", x + 17, y + 48, 0xFF9AA7B7, false);
        context.drawText(this.textRenderer, "Тебя обсуждают.", x + 17, y + 64, 0xFFFFFFFF, false);
        context.drawText(this.textRenderer, "И это только начало.", x + 17, y + 77, 0xFFB7C0CC, false);

        int tileW = w - 34;
        int tileH = 104;
        int tileX = x + 17;
        int tileY = y + (h - tileH) / 2 + 5;
        boolean hovered = mouseX >= tileX && mouseX <= tileX + tileW
            && mouseY >= tileY && mouseY <= tileY + tileH;
        rounded(context, tileX, tileY, tileW, tileH, 13, hovered ? 0xFF303B4A : CARD);
        rounded(context, tileX + 13, tileY + 13, 39, 39, 11, 0xFFFFC928);
        // Minimal newspaper glyph.
        context.fill(tileX + 22, tileY + 21, tileX + 43, tileY + 24, 0xFF151A20);
        context.fill(tileX + 22, tileY + 28, tileX + 40, tileY + 30, 0xFF151A20);
        context.fill(tileX + 22, tileY + 34, tileX + 43, tileY + 36, 0xFF151A20);
        context.drawText(this.textRenderer, "НОВОСТИ О ИЗГОЕ", tileX + 13, tileY + 61, 0xFFFFFFFF, false);
        context.drawText(this.textRenderer, "Открыть ленту  →", tileX + 13, tileY + 78, ACCENT, false);

        context.drawCenteredTextWithShadow(this.textRenderer,
            Text.literal("СЕТЬ ИЗГОЯ  •  ПОДКЛЮЧЕНО"), this.width / 2, y + h - 37, 0xFF687687);
    }

    private void renderNews(DrawContext context, int x, int y, int w, int h) {
        context.drawText(this.textRenderer, "‹", x + 16, y + 43, ACCENT, false);
        context.drawText(this.textRenderer, "НОВОСТИ О ИЗГОЕ", x + 31, y + 46, 0xFFFFFFFF, false);
        context.drawText(this.textRenderer, "ЛЕНТА СЛУХОВ И НАБЛЮДЕНИЙ", x + 17, y + 61, 0xFF8C9AAA, false);
        context.fill(x + 15, y + 76, x + w - 15, y + 77, 0xFF35404D);

        List<String> messages = PhoneHistory.getMessages();
        int contentTop = y + 87;
        int contentBottom = y + h - 31;
        int cardWidth = w - 30;

        // A real framebuffer photo captured from the selected observer mob.
        var photoTexture = PhonePhotoCapture.getPhotoTexture();
        if (photoTexture != null && PhonePhotoCapture.getPhotoWidth() > 0 && PhonePhotoCapture.getPhotoHeight() > 0) {
            int imageWidth = cardWidth - 14;
            int imageHeight = Math.min(90,
                Math.max(52, imageWidth * PhonePhotoCapture.getPhotoHeight() / PhonePhotoCapture.getPhotoWidth()));
            int photoCardHeight = imageHeight + 28;
            rounded(context, x + 15, contentTop, cardWidth, photoCardHeight, 9, CARD);
            context.drawText(this.textRenderer, "СНИМОК • МОБ-НАБЛЮДАТЕЛЬ",
                x + 23, contentTop + 7, 0xFFFFD34D, false);
            context.drawTexture(photoTexture, x + 22, contentTop + 20, 0,
                0.0F, 0.0F, imageWidth, imageHeight,
                PhonePhotoCapture.getPhotoWidth(), PhonePhotoCapture.getPhotoHeight());
            contentTop += photoCardHeight + 7;
        }

        int contentHeight = contentBottom - contentTop;
        int cardHeight = 63;
        int gap = 7;
        int visible = Math.max(1, (contentHeight + gap) / (cardHeight + gap));
        int maxOffset = Math.max(0, messages.size() - visible);
        scrollOffset = MathHelper.clamp(scrollOffset, 0, maxOffset);

        if (messages.isEmpty()) {
            context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("Пока тихо. Но ненадолго..."), this.width / 2, contentTop + 35, 0xFF9AA7B7);
            return;
        }

        int end = messages.size() - scrollOffset;
        int start = Math.max(0, end - visible);
        int row = 0;
        for (int i = end - 1; i >= start; i--) {
            int cardY = contentBottom - cardHeight - row * (cardHeight + gap);
            rounded(context, x + 15, cardY, cardWidth, cardHeight, 9, CARD);
            rounded(context, x + 15, cardY, 3, cardHeight, 2, ACCENT);
            context.drawText(this.textRenderer, "АНОНИМНЫЙ ИСТОЧНИК",
                x + 25, cardY + 8, 0xFF8E9BAA, false);
            String message = messages.get(i);
            var lines = this.textRenderer.wrapLines(Text.literal(message), cardWidth - 20);
            int lineY = cardY + 23;
            for (int line = 0; line < Math.min(3, lines.size()) && lineY < cardY + cardHeight - 3; line++) {
                context.drawText(this.textRenderer, lines.get(line), x + 25, lineY,
                    0xFFE6EAF0, false);
                lineY += 10;
            }
            row++;
        }
        context.drawText(this.textRenderer, "КОЛЕСО — ПРОКРУТКА",
            x + 17, y + h - 26, 0xFF687687, false);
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
        int x = phoneLeft();
        int y = phoneTop();
        int w = phoneWidth();
        int h = phoneHeight();
        if (!showingNews) {
            int tileX = x + 17;
            int tileY = y + (h - 104) / 2 + 5;
            if (mouseX >= tileX && mouseX <= tileX + w - 34
                    && mouseY >= tileY && mouseY <= tileY + 104) {
                showingNews = true;
                scrollOffset = 0;
                return true;
            }
        } else if (mouseX >= x + 10 && mouseX <= x + 32 && mouseY >= y + 35 && mouseY <= y + 65) {
            showingNews = false;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (showingNews) {
            int x = phoneLeft();
            int y = phoneTop();
            int w = phoneWidth();
            int h = phoneHeight();
            List<String> messages = PhoneHistory.getMessages();
            int contentHeight = h - 118;
            if (PhonePhotoCapture.getPhotoTexture() != null
                    && PhonePhotoCapture.getPhotoWidth() > 0 && PhonePhotoCapture.getPhotoHeight() > 0) {
                int imageWidth = w - 44;
                int imageHeight = Math.min(90,
                    Math.max(52, imageWidth * PhonePhotoCapture.getPhotoHeight() / PhonePhotoCapture.getPhotoWidth()));
                contentHeight -= imageHeight + 35;
            }
            int visible = Math.max(1, (contentHeight + 7) / 70);
            int maxOffset = Math.max(0, messages.size() - visible);
            scrollOffset = MathHelper.clamp(scrollOffset + (verticalAmount < 0 ? 1 : -1), 0, maxOffset);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean shouldPause() { return false; }
}
