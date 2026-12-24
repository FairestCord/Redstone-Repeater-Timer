package com.preshale.pyromines;

import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class PyroMineBlockEntity extends BlockEntity {
    private PyroSettings settings = new PyroSettings();
    /** Temporary light blocks placed along the burst path. */
    private final List<BlockPos> lights = new ArrayList<>();
    private long lightsOffAt = -1;

    public PyroMineBlockEntity(BlockPos pos, BlockState state) {
        super(PyroMinesMod.PYRO_MINE_BE, pos, state);
    }

    public PyroSettings getSettings() {
        return settings;
    }

    public void setSettings(PyroSettings newSettings) {
        settings = newSettings.copy();
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    /** Where the burst comes out: top-centre of the mine plus the offset, or the absolute position. */
    public Vec3 origin() {
        if (settings.absolute) return new Vec3(settings.x, settings.y, settings.z);
        return new Vec3(worldPosition.getX() + 0.5 + settings.x,
                worldPosition.getY() + 0.4375 + settings.y,
                worldPosition.getZ() + 0.5 + settings.z);
    }

    public void fire(ServerLevel level) {
        Vec3 o = origin();

        if (settings.sound.event != null && settings.volume > 0) {
            level.playSound(null, o.x, o.y, o.z, settings.sound.event, SoundSource.BLOCKS,
                    4.0f * settings.volume / 100f, settings.sound.pitch);
        }

        long seed = level.random.nextLong();
        for (ServerPlayer player : PlayerLookup.around(level, o, 192)) {
            FriendlyByteBuf buf = PacketByteBufs.create();
            buf.writeDouble(o.x);
            buf.writeDouble(o.y);
            buf.writeDouble(o.z);
            settings.write(buf);
            buf.writeLong(seed);
            ServerPlayNetworking.send(player, PyroMinesMod.FIRE_PACKET, buf);
        }

        if (settings.light) placeLights(level, o);
    }

    private void placeLights(ServerLevel level, Vec3 o) {
        double[] d = settings.direction();
        BlockState lightState = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, settings.lightLevel);
        for (double dist = 0.5; dist <= settings.height + 0.01; dist += 3) {
            BlockPos p = BlockPos.containing(o.x + d[0] * dist, o.y + d[1] * dist, o.z + d[2] * dist);
            if (p.equals(worldPosition) || lights.contains(p) || !level.isLoaded(p)) continue;
            if (level.getBlockState(p).isAir()) {
                level.setBlock(p, lightState, 3);
                lights.add(p.immutable());
            }
        }
        int onFor = settings.duration + 12;
        lightsOffAt = level.getGameTime() + onFor;
        level.scheduleTick(worldPosition, getBlockState().getBlock(), onFor);
        setChanged();
    }

    public void tickLights(ServerLevel level) {
        if (lightsOffAt >= 0 && level.getGameTime() >= lightsOffAt) clearLights(level);
    }

    public void clearLights(Level level) {
        for (BlockPos p : lights) {
            if (level.isLoaded(p) && level.getBlockState(p).is(Blocks.LIGHT)) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
        }
        lights.clear();
        lightsOffAt = -1;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Settings", settings.save());
        tag.putLong("MinePos", worldPosition.asLong()); // lets a copied mine know it was moved
        long[] packed = new long[lights.size()];
        for (int i = 0; i < packed.length; i++) packed[i] = lights.get(i).asLong();
        tag.putLongArray("Lights", packed);
        tag.putLong("LightsOffAt", lightsOffAt);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        settings = new PyroSettings();
        if (tag.contains("Settings")) settings.load(tag.getCompound("Settings"));
        lights.clear();
        lightsOffAt = -1;

        BlockPos from = tag.contains("MinePos") ? BlockPos.of(tag.getLong("MinePos")) : worldPosition;
        if (!from.equals(worldPosition)) {
            // This data came from another mine (Ctrl + middle-click copy, a picked-up mine, or a pasted build).
            // Move an absolute burst position by the same amount, so the copy fires from its own spot.
            if (settings.absolute) {
                settings.x += worldPosition.getX() - from.getX();
                settings.y += worldPosition.getY() - from.getY();
                settings.z += worldPosition.getZ() - from.getZ();
            }
            // The other mine's temporary lights are not ours to manage.
            return;
        }
        for (long l : tag.getLongArray("Lights")) lights.add(BlockPos.of(l));
        lightsOffAt = tag.contains("LightsOffAt") ? tag.getLong("LightsOffAt") : -1;
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        tag.put("Settings", settings.save());
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
