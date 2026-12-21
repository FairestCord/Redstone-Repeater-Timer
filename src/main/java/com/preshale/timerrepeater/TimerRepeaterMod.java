package com.preshale.timerrepeater;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

public class TimerRepeaterMod implements ModInitializer {
    public static final String MODID = "timerrepeater";
    public static final ResourceLocation SET_DELAY_PACKET = new ResourceLocation(MODID, "set_delay");

    public static final Block TIMER_REPEATER = Registry.register(BuiltInRegistries.BLOCK,
            new ResourceLocation(MODID, "timer_repeater"),
            new TimerRepeaterBlock(BlockBehaviour.Properties.copy(Blocks.REPEATER)));

    public static final Item TIMER_REPEATER_ITEM = Registry.register(BuiltInRegistries.ITEM,
            new ResourceLocation(MODID, "timer_repeater"),
            new BlockItem(TIMER_REPEATER, new Item.Properties()));

    @SuppressWarnings("DataFlowIssue")
    public static final BlockEntityType<TimerRepeaterBlockEntity> TIMER_REPEATER_BE = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            new ResourceLocation(MODID, "timer_repeater"),
            BlockEntityType.Builder.of(TimerRepeaterBlockEntity::new, TIMER_REPEATER).build(null));

    /** Opens the delay screen. Does nothing on a dedicated server; the client entrypoint replaces it. */
    public static Consumer<BlockPos> openScreen = pos -> { };

    @Override
    public void onInitialize() {
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.REDSTONE_BLOCKS)
                .register(entries -> entries.accept(TIMER_REPEATER_ITEM));

        // Client -> server: "set the timer repeater at pos to this many ticks".
        ServerPlayNetworking.registerGlobalReceiver(SET_DELAY_PACKET, (server, player, handler, buf, sender) -> {
            BlockPos pos = buf.readBlockPos();
            int delay = buf.readVarInt();
            server.execute(() -> applyDelay(player, pos, delay));
        });
    }

    private static void applyDelay(ServerPlayer player, BlockPos pos, int delay) {
        if (delay < 1 || !player.getAbilities().mayBuild) return;
        Level level = player.level();
        if (!level.hasChunkAt(pos)) return;
        // Must be within reach (8 blocks).
        if (player.distanceToSqr(Vec3.atCenterOf(pos)) > 64.0) return;
        if (level.getBlockEntity(pos) instanceof TimerRepeaterBlockEntity timer) {
            timer.setDelay(delay);
            player.displayClientMessage(Component.translatable("message.timerrepeater.set",
                    delay, DelayParser.describe(delay)), true);
        }
    }
}
