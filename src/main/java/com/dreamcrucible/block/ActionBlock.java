package com.dreamcrucible.block;

import com.dreamcrucible.run.RunSession;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The three things you can touch inside a dream: ring out, go deeper, take a relic. */
public class ActionBlock extends Block {

    public enum Action {
        WAKE_BELL,
        DREAM_WELL,
        RELIC_ALTAR
    }

    private final Action action;

    public ActionBlock(Action action, Properties properties) {
        super(properties);
        this.action = action;
    }

    public Action action() {
        return action;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof net.minecraft.server.level.ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        return switch (action) {
            case WAKE_BELL -> RunSession.ring(serverPlayer) ? InteractionResult.CONSUME : InteractionResult.FAIL;
            case DREAM_WELL -> RunSession.descend(serverPlayer) ? InteractionResult.CONSUME : InteractionResult.FAIL;
            case RELIC_ALTAR -> RunSession.takeRelic(serverPlayer, pos) ? InteractionResult.CONSUME : InteractionResult.FAIL;
        };
    }
}
