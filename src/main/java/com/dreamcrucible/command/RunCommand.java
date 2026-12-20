package com.dreamcrucible.command;

import com.dreamcrucible.DreamCrucible;
import com.dreamcrucible.registry.ModBlocks;
import com.dreamcrucible.run.ArenaBuilder;
import com.dreamcrucible.run.RunSession;
import com.dreamcore.api.DreamCoreApi;
import com.dreamcore.content.Affinity;
import com.dreamcore.narration.DreamScript;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.List;

/** {@code /dreamtest} — build arenas without a client, and jump into a run for debugging. */
@EventBusSubscriber(modid = DreamCrucible.MODID)
public final class RunCommand {

    private RunCommand() {
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("dreamtest")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("arena").executes(ctx -> arena(ctx.getSource())))
                .then(Commands.literal("enter").executes(ctx -> enter(ctx.getSource()))));
    }

    /** Builds one arena per affinity and reports how much of it is solid. */
    private static int arena(CommandSourceStack source) {
        ServerLevel level = source.getServer().getLevel(RunSession.DREAM);
        if (level == null) {
            source.sendFailure(Component.translatable("dreamcrucible.cmd.no_dimension"));
            return 0;
        }
        StringBuilder report = new StringBuilder();
        int index = 0;
        for (Affinity affinity : Affinity.values()) {
            BlockPos origin = new BlockPos(30000 + index * (ArenaBuilder.footprint() + 32),
                    com.dreamcrucible.config.CrucibleConfig.i(
                            com.dreamcrucible.config.CrucibleConfig.VALUES.baseY), 30000);
            ArenaBuilder.Arena arena = ArenaBuilder.build(level, origin, affinity, 1, 4242L + index,
                    ModBlocks.WAKE_BELL.get().defaultBlockState(),
                    ModBlocks.DREAM_WELL.get().defaultBlockState(),
                    ModBlocks.RELIC_ALTAR.get().defaultBlockState());
            int solid = 0;
            for (int dx = 0; dx < 48; dx++) {
                for (int dz = 0; dz < 48; dz++) {
                    for (int dy = -1; dy < 6; dy++) {
                        BlockPos pos = origin.offset(dx, dy, dz);
                        if (!level.getBlockState(pos).isAir()) {
                            solid++;
                        }
                    }
                }
            }
            boolean bell = level.getBlockState(arena.bell()).getBlock() == ModBlocks.WAKE_BELL.get();
            boolean altar = level.getBlockState(arena.altar()).getBlock() == ModBlocks.RELIC_ALTAR.get();
            boolean well = level.getBlockState(arena.well().below()).getBlock() == ModBlocks.DREAM_WELL.get();
            report.append(affinity.id()).append(": solid=").append(solid)
                    .append(" bell=").append(bell).append(" altar=").append(altar).append(" well=").append(well)
                    .append("; ");
            index++;
        }
        source.sendSuccess(() -> Component.literal(report.toString()).withStyle(ChatFormatting.GRAY), false);
        return index;
    }

    /** Starts a dream run straight from a made-up pair of memories. */
    private static int enter(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            return 0;
        }
        DreamScript script = DreamCoreApi.preview(List.of("wolf_tamed", "lava_escape"), true, 99L, 1L);
        boolean started = new RunSession.Launcher().launch(player, script);
        source.sendSuccess(() -> Component.translatable(started ? "dreamcrucible.cmd.enter.ok" : "dreamcrucible.cmd.enter.failed")
                .withStyle(ChatFormatting.GRAY), false);
        return started ? 1 : 0;
    }
}
