package com.preshale.timerrepeater;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class TimerRepeaterBlockEntity extends BlockEntity {
    /** 20 ticks = 1 second. */
    public static final int DEFAULT_DELAY = 20;
    private int delay = DEFAULT_DELAY;

    public TimerRepeaterBlockEntity(BlockPos pos, BlockState state) {
        super(TimerRepeaterMod.TIMER_REPEATER_BE.get(), pos, state);
    }

    public int getDelay() {
        return delay;
    }

    public void setDelay(int ticks) {
        this.delay = Math.max(1, ticks);
        setChanged();
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Delay", delay);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        delay = tag.contains("Delay") ? Math.max(1, tag.getInt("Delay")) : DEFAULT_DELAY;
    }

    // Sync the delay to clients so the screen shows the current value.
    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
