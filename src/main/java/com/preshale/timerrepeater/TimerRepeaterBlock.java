package com.preshale.timerrepeater;

import com.preshale.timerrepeater.client.ClientAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.ticks.TickPriority;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.Nullable;

/**
 * Behaves like a vanilla repeater (same input/output rules, same tick priorities),
 * but the delay comes from the block entity instead of a 1-4 block state.
 */
public class TimerRepeaterBlock extends DiodeBlock implements EntityBlock {

    public TimerRepeaterBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED);
    }

    /** Required by DiodeBlock; only used as a fallback. Real delay comes from delayAt(). */
    @Override
    protected int getDelay(BlockState state) {
        return TimerRepeaterBlockEntity.DEFAULT_DELAY;
    }

    private int delayAt(Level level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        return be instanceof TimerRepeaterBlockEntity timer ? timer.getDelay() : TimerRepeaterBlockEntity.DEFAULT_DELAY;
    }

    // Copy of DiodeBlock#tick using our own delay.
    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (isLocked(level, pos, state)) return;
        boolean powered = state.getValue(POWERED);
        boolean shouldBeOn = shouldTurnOn(level, pos, state);
        if (powered && !shouldBeOn) {
            level.setBlock(pos, state.setValue(POWERED, false), 2);
        } else if (!powered) {
            level.setBlock(pos, state.setValue(POWERED, true), 2);
            if (!shouldBeOn) {
                level.scheduleTick(pos, this, delayAt(level, pos), TickPriority.VERY_HIGH);
            }
        }
    }

    // Copy of DiodeBlock#checkTickOnNeighbor using our own delay.
    @Override
    protected void checkTickOnNeighbor(Level level, BlockPos pos, BlockState state) {
        if (isLocked(level, pos, state)) return;
        boolean powered = state.getValue(POWERED);
        boolean shouldBeOn = shouldTurnOn(level, pos, state);
        if (powered != shouldBeOn && !level.getBlockTicks().willTickThisTick(pos, this)) {
            TickPriority priority = TickPriority.HIGH;
            if (shouldPrioritize(level, pos, state)) {
                priority = TickPriority.EXTREMELY_HIGH;
            } else if (powered) {
                priority = TickPriority.VERY_HIGH;
            }
            level.scheduleTick(pos, this, delayAt(level, pos), priority);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!player.getAbilities().mayBuild) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientAccess.openTimerScreen(pos));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TimerRepeaterBlockEntity(pos, state);
    }
}
