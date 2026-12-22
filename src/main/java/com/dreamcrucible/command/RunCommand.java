package com.dreamcrucible.command;

import com.dreamcrucible.DreamCrucible;
import com.dreamcrucible.content.Blueprints;
import com.dreamcrucible.registry.ModBlocks;
import com.dreamcrucible.registry.ModItems;
import com.dreamcrucible.run.ArenaBuilder;
import com.dreamcrucible.run.RunSession;
import com.dreamcore.api.DreamCoreApi;
import com.dreamcore.content.Affinity;
import com.dreamcore.narration.DreamScript;
import net.minecraft.ChatFormatting;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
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
                .then(Commands.literal("enter").executes(ctx -> enter(ctx.getSource())))
                .then(Commands.literal("scroll").executes(ctx -> scroll(ctx.getSource())))
                .then(Commands.literal("relic").executes(ctx -> relic(ctx.getSource())))
                .then(Commands.literal("skill")
                        .then(Commands.argument("skill", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                        com.dreamcrucible.run.Skills.all().stream()
                                                .map(com.dreamcrucible.run.Skills::slug).toList(), builder))
                                .executes(ctx -> skill(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "skill")))))
                .then(Commands.literal("lead")
                        .executes(ctx -> lead(ctx.getSource(), null))
                        .then(Commands.argument("pair", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                        com.dreamcrucible.content.Leads.all().stream()
                                                .map(com.dreamcrucible.content.Leads.Place::pairKey).toList(),
                                        builder))
                                .executes(ctx -> lead(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "pair"))))));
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

    /** Hands over every blueprint and the knowledge behind it, for checking the forge without dreaming. */
    private static int scroll(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            return 0;
        }
        com.dreamcore.data.PlayerDreamData data = com.dreamcore.data.PlayerDreamData.load(player);
        int handed = 0;
        for (Blueprints.Blueprint blueprint : Blueprints.all()) {
            data.learn(blueprint.pairKey());
            ItemStack scroll = ModItems.blueprintScroll(blueprint);
            if (!player.getInventory().add(scroll)) {
                player.drop(scroll, false);
            }
            handed++;
        }
        data.save(player);
        int count = handed;
        source.sendSuccess(() -> Component.translatable("dreamcrucible.cmd.scroll.given", count)
                .withStyle(ChatFormatting.GRAY), false);
        return handed;
    }

    /** Hands over every relic, so the active halves can be tried without walking to an altar. */
    private static int relic(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            return 0;
        }
        int handed = 0;
        for (com.dreamcrucible.run.RelicType type : com.dreamcrucible.run.RelicType.all()) {
            ItemStack stack = new ItemStack(ModItems.itemFor(type));
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
            handed++;
        }
        int count = handed;
        source.sendSuccess(() -> Component.translatable("dreamcrucible.cmd.relic.given", count)
                .withStyle(ChatFormatting.GRAY), false);
        return handed;
    }

    /** Fires one active relic without a client, which is how the lucidity cost is checked in a run. */
    private static int skill(CommandSourceStack source, String id) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            return 0;
        }
        com.dreamcrucible.run.Skills.Skill skill = com.dreamcrucible.run.Skills.Skill.byId(id).orElse(null);
        if (skill == null) {
            source.sendFailure(Component.translatable("dreamcrucible.cmd.skill.unknown", id));
            return 0;
        }
        boolean used = com.dreamcrucible.run.Skills.use(player, skill);
        source.sendSuccess(() -> Component.translatable(used ? "dreamcrucible.cmd.skill.used"
                        : "dreamcrucible.cmd.skill.failed", skill.displayName()).withStyle(ChatFormatting.GRAY), false);
        return used ? 1 : 0;
    }

    /**
     * Resolves a coordinate entry without dreaming: grants the knowledge and asks the world where the
     * nearest place is, which is how the structure search is checked on a server with no client.
     */
    private static int lead(CommandSourceStack source, String pairKey) {
        com.dreamcrucible.content.Leads.Place place = pairKey == null
                ? com.dreamcrucible.content.Leads.all().stream().findFirst().orElse(null)
                : com.dreamcrucible.content.Leads.find(pairKey).orElse(null);
        if (place == null) {
            source.sendFailure(Component.translatable("dreamcrucible.cmd.lead.none"));
            return 0;
        }
        ServerPlayer player = source.getPlayer();
        if (player != null) {
            com.dreamcore.data.PlayerDreamData data = com.dreamcore.data.PlayerDreamData.load(player);
            data.learn(place.pairKey());
            data.save(player);
            boolean found = com.dreamcrucible.event.LeadEvents.resolve(player, data, place);
            source.sendSuccess(() -> Component.translatable(found ? "dreamcrucible.cmd.lead.found"
                            : "dreamcrucible.cmd.lead.blank", place.pairKey())
                    .withStyle(ChatFormatting.GRAY), false);
            return found ? 1 : 0;
        }
        // From the console there is no library to write to, so only the search itself is reported.
        net.minecraft.resources.ResourceLocation dimension =
                net.minecraft.resources.ResourceLocation.tryParse(place.dimension());
        ServerLevel level = dimension == null ? null : source.getServer().getLevel(
                net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                        dimension));
        if (level == null) {
            source.sendFailure(Component.translatable("dreamcrucible.cmd.lead.nowhere", place.dimension()));
            return 0;
        }
        java.util.Optional<BlockPos> found = com.dreamcrucible.event.LeadEvents.locate(level, place,
                source.getLevel().dimension().equals(level.dimension()) ? BlockPos.containing(source.getPosition())
                        : new BlockPos(0, level.getSeaLevel(), 0));
        found.ifPresentOrElse(
                pos -> source.sendSuccess(() -> Component.translatable("dreamcrucible.cmd.lead.at",
                        place.pairKey(), place.structure(), pos.getX(), pos.getY(), pos.getZ())
                        .withStyle(ChatFormatting.GRAY), false),
                () -> source.sendSuccess(() -> Component.translatable("dreamcrucible.cmd.lead.blank",
                        place.pairKey()).withStyle(ChatFormatting.GRAY), false));
        return found.isPresent() ? 1 : 0;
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
