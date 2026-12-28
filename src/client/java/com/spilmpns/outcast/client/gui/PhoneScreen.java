package com.spilmpns.outcast.client.gui;

import com.spilmpns.outcast.client.PhoneHistory;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.List;

public final class PhoneScreen extends Screen {
    private boolean showingNotifications;
    private int scrollOffset;

    public PhoneScreen() {
        super(Text.literal("Грязный телефон"));
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(320, this.width - 24);
        int left = (this.width - panelWidth) / 2;
        int buttonWidth = Math.min(220, panelWidth - 24);

        if (!showingNotifications) {
            this.addDrawableChild(ButtonWidget.builder(Text.literal("Уведомления"), button -> {
                showingNotifications = true;
                clearAndInit();
            }).dimensions(this.width / 2 - buttonWidth / 2, this.height / 2 - 10, buttonWidth, 24).build());
        } else {
            this.addDrawableChild(ButtonWidget.builder(Text.literal("Назад"), button -> {
                showingNotifications = false;
                scrollOffset = 0;
                clearAndInit();
            }).dimensions(this.width / 2 - buttonWidth / 2, this.height - 42, buttonWidth, 20).build());
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);

        int panelWidth = Math.min(320, this.width - 24);
        int panelHeight = Math.min(250, this.height - 24);
        int left = (this.width - panelWidth) / 2;
        int top = (this.height - panelHeight) / 2;

        context.fill(left, top, left + panelWidth, top + panelHeight, 0xE51B1B1B);
        context.fill(left, top, left + panelWidth, top + 3, 0xFF777777);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, top + 14, 0xFFFFFF);

        if (showingNotifications) {
            List<String> messages = PhoneHistory.getMessages();
            if (messages.isEmpty()) {
                context.drawCenteredTextWithShadow(
                    this.textRenderer, Text.literal("Пока уведомлений нет."),
                    this.width / 2, top + 55, 0xAAAAAA
                );
            } else {
                int visible = Math.min(messages.size(), Math.max(1, (panelHeight - 92) / 13));
                int maxOffset = Math.max(0, messages.size() - visible);
                scrollOffset = Math.min(scrollOffset, maxOffset);
                int end = messages.size() - scrollOffset;
                int start = Math.max(0, end - visible);
                for (int i = start; i < end; i++) {
                    String line = messages.get(i);
                    if (line.length() > 44) line = line.substring(0, 41) + "...";
                    context.drawTextWithShadow(this.textRenderer, line, left + 12, top + 40 + (i - start) * 13, 0xE0E0E0);
                }
                context.drawTextWithShadow(
                    this.textRenderer, Text.literal("Колесо мыши — прокрутка"),
                    left + 12, top + panelHeight - 24, 0x888888
                );
            }
        } else {
            context.drawCenteredTextWithShadow(
                this.textRenderer, Text.literal("Тебе пришло новое сообщение?"),
                this.width / 2, top + 52, 0xAAAAAA
            );
        }

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (showingNotifications) {
            List<String> messages = PhoneHistory.getMessages();
            int panelHeight = Math.min(250, this.height - 24);
            int visible = Math.max(1, (panelHeight - 92) / 13);
            int maxOffset = Math.max(0, messages.size() - visible);
            scrollOffset = Math.max(0, Math.min(maxOffset,
                scrollOffset + (verticalAmount > 0 ? 3 : verticalAmount < 0 ? -3 : 0)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}