package com.preshale.timerrepeater.client;

import com.preshale.timerrepeater.TimerRepeaterBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/** Client-only code. Only ever loaded through DistExecutor on the client. */
public final class ClientAccess {
    private ClientAccess() {}

    public static void openTimerScreen(BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getBlockEntity(pos) instanceof TimerRepeaterBlockEntity timer) {
            mc.setScreen(new TimerRepeaterScreen(pos, timer.getDelay()));
        }
    }
}
