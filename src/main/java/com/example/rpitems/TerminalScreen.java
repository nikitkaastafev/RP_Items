package com.example.rpitems;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Client only: the seller's screen with the price field, "OK" and "Снять". */
public class TerminalScreen extends Screen {
    private final OpenTerminalPayload data;
    private EditBox priceBox;

    private TerminalScreen(OpenTerminalPayload data) {
        super(Component.literal("Терминал"));
        this.data = data;
    }

    public static void show(OpenTerminalPayload data) {
        Minecraft.getInstance().setScreen(new TerminalScreen(data));
    }

    @Override
    protected void init() {
        int x = width / 2;
        int y = height / 2;
        priceBox = new EditBox(font, x - 80, y - 20, 110, 20, Component.literal("Цена"));
        priceBox.setMaxLength(9);
        priceBox.setFilter(text -> text.matches("[0-9]*"));
        priceBox.setValue(Integer.toString(data.price()));
        addRenderableWidget(priceBox);
        setInitialFocus(priceBox);

        addRenderableWidget(Button.builder(Component.literal("OK"), button -> {
            if (!priceBox.getValue().isEmpty()) {
                send(false, Integer.parseInt(priceBox.getValue()));
            }
        }).bounds(x + 35, y - 20, 45, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Снять"), button -> send(true, 0))
                .bounds(x - 80, y + 25, 160, 20).build());
    }

    private void send(boolean withdraw, int price) {
        PacketDistributor.sendToServer(new TerminalActionPayload(data.pos(), withdraw, price));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, height / 2 - 50, 0xFFFFFF);
        graphics.drawCenteredString(font, "Цена, ₽", width / 2, height / 2 - 34, 0xAAAAAA);
        graphics.drawCenteredString(font, "В терминале: " + data.sum() + "₽", width / 2, height / 2 + 10, 0xFFFFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
