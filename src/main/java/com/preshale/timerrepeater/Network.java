package com.preshale.timerrepeater;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

public final class Network {
    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(TimerRepeaterMod.MODID, "main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private Network() {}

    public static void register() {
        CHANNEL.messageBuilder(SetDelayPacket.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SetDelayPacket::encode)
                .decoder(SetDelayPacket::decode)
                .consumerMainThread(SetDelayPacket::handle)
                .add();
    }

    /** Client -> server: "set the timer repeater at pos to this many ticks". */
    public record SetDelayPacket(BlockPos pos, int delay) {
        public static void encode(SetDelayPacket msg, FriendlyByteBuf buf) {
            buf.writeBlockPos(msg.pos);
            buf.writeVarInt(msg.delay);
        }

        public static SetDelayPacket decode(FriendlyByteBuf buf) {
            return new SetDelayPacket(buf.readBlockPos(), buf.readVarInt());
        }

        public static void handle(SetDelayPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || msg.delay < 1 || !player.getAbilities().mayBuild) return;
            Level level = player.level();
            if (!level.hasChunkAt(msg.pos)) return;
            // Must be within reach (8 blocks) — stops editing repeaters from across the map.
            if (player.distanceToSqr(Vec3.atCenterOf(msg.pos)) > 64.0) return;
            if (level.getBlockEntity(msg.pos) instanceof TimerRepeaterBlockEntity timer) {
                timer.setDelay(msg.delay);
                player.displayClientMessage(Component.translatable("message.timerrepeater.set",
                        msg.delay, DelayParser.describe(msg.delay)), true);
            }
        }
    }
}
