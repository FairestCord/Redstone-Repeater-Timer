package com.preshale.timerrepeater.client;

import com.preshale.timerrepeater.DelayParser;
import com.preshale.timerrepeater.TimerRepeaterMod;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

public class TimerRepeaterScreen extends Screen {
    private static final int KEY_ENTER = 257;
    private static final int KEY_NUMPAD_ENTER = 335;

    private final BlockPos pos;
    private final int startDelay;
    private EditBox input;
    private Button doneButton;
    private int parsed;

    public TimerRepeaterScreen(BlockPos pos, int currentDelay) {
        super(Component.translatable("screen.timerrepeater.title"));
        this.pos = pos;
        this.startDelay = currentDelay;
        this.parsed = currentDelay;
    }

    @Override
    protected void init() {
        int cx = width / 2;
        int cy = height / 2;

        input = new EditBox(font, cx - 75, cy - 10, 150, 20, Component.translatable("screen.timerrepeater.input"));
        input.setMaxLength(20);
        input.setValue(String.valueOf(startDelay));
        input.setResponder(text -> {
            parsed = DelayParser.parse(text);
            if (doneButton != null) doneButton.active = parsed > 0;
        });
        addRenderableWidget(input);

        doneButton = addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> confirm())
                .bounds(cx - 75, cy + 30, 72, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(cx + 3, cy + 30, 72, 20).build());

        setInitialFocus(input);
    }

    private void confirm() {
        if (parsed > 0) {
            FriendlyByteBuf buf = PacketByteBufs.create();
            buf.writeBlockPos(pos);
            buf.writeVarInt(parsed);
            ClientPlayNetworking.send(TimerRepeaterMod.SET_DELAY_PACKET, buf);
            onClose();
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == KEY_ENTER || keyCode == KEY_NUMPAD_ENTER) {
            confirm();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        int cx = width / 2;
        int cy = height / 2;
        g.drawCenteredString(font, title, cx, cy - 45, 0xFFFFFF);
        g.drawCenteredString(font, Component.translatable("screen.timerrepeater.hint"), cx, cy - 28, 0xA0A0A0);
        Component preview = parsed > 0
                ? Component.translatable("screen.timerrepeater.preview", parsed, DelayParser.describe(parsed))
                : Component.translatable("screen.timerrepeater.invalid");
        g.drawCenteredString(font, preview, cx, cy + 15, parsed > 0 ? 0x55FF55 : 0xFF5555);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
