package com.preshale.timerrepeater.client;

import com.preshale.timerrepeater.TimerRepeaterBlockEntity;
import com.preshale.timerrepeater.TimerRepeaterMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;

public class TimerRepeaterClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // Transparent torch pixels, like the vanilla repeater.
        BlockRenderLayerMap.INSTANCE.putBlock(TimerRepeaterMod.TIMER_REPEATER, RenderType.cutout());

        TimerRepeaterMod.openScreen = pos -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && mc.level.getBlockEntity(pos) instanceof TimerRepeaterBlockEntity timer) {
                mc.setScreen(new TimerRepeaterScreen(pos, timer.getDelay()));
            }
        };
    }
}
