package com.dreamcrucible.run;

import com.dreamcore.api.DreamCoreApi;
import com.dreamcore.api.DreamRunLauncher;
import com.dreamcore.content.Affinity;
import com.dreamcore.data.PlayerDreamData;
import com.dreamcore.narration.DreamScript;
import com.dreamcore.registry.ThemeRegistry;
import com.dreamcrucible.config.CrucibleConfig;
import com.dreamcrucible.item.RelicItem;
import com.dreamcrucible.registry.ModBlocks;
import com.dreamcrucible.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * One night of walking around inside the dream.
 *
 * The text dream decides what the night is made of; this decides what you do with it: one bell that
 * ends the night, one well that goes deeper, one altar that lends you a relic, and erosion that makes
 * the well more expensive every time you take it.
 */
public final class RunSession {

    public static final ResourceKey<Level> DREAM = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath("dreamcrucible", "reaction"));
    public static final String BOSS_TAG = "dreamcrucible_boss";
    private static final Map<UUID, Run> RUNS = new HashMap<>();
    private static final java.util.concurrent.atomic.AtomicInteger NEXT_RUN_ID =
            new java.util.concurrent.atomic.AtomicInteger();

    private RunSession() {
    }

    public static final class Run {
        final DreamScript script;
        final Affinity affinity;
        final long seed;
        /** Scoreboard tag on every mob this run spawned, so the night can take its own monsters away. */
        final String mobTag;
        final List<RelicType> relics = new ArrayList<>();
        /** Every layer built so far: each one spawns its own mobs in its own arena. */
        final List<BlockPos> origins = new ArrayList<>();
        int layer = 1;
        int erosion;
        int lucidity = 10;
        boolean bossKilled;
        boolean bossSpawned;
        int freeHitLayer = -1;
        BlockPos origin = BlockPos.ZERO;
        ArenaBuilder.Arena arena;

        Run(DreamScript script, Affinity affinity, long seed, String mobTag) {
            this.script = script;
            this.affinity = affinity;
            this.seed = seed;
            this.mobTag = mobTag;
        }
    }

    public static boolean active(ServerPlayer player) {
        return RUNS.containsKey(player.getUUID());
    }

    public static Run run(ServerPlayer player) {
        return RUNS.get(player.getUUID());
    }

    // ---- lifecycle -----------------------------------------------------------

    public static boolean start(ServerPlayer player, DreamScript script) {
        ServerLevel level = player.getServer().getLevel(DREAM);
        if (level == null) {
            return false;
        }
        // Entering the dream while the player is still lying in a bed leaves the sleeping state on
        // an entity that is no longer in that bed, so another mod's sleep handler can keep ticking.
        if (player.isSleeping()) {
            player.stopSleeping();
        }
        Affinity affinity = affinityOf(script);
        Run run = new Run(script, affinity,
                player.getServer().overworld().getSeed() ^ script.baseResidue() ^ player.getId(),
                "dreamcrucible_run_" + NEXT_RUN_ID.incrementAndGet());
        run.lucidity = CrucibleConfig.i(CrucibleConfig.VALUES.startingLucidity)
                + (PlayerDreamData.load(player).hasUnlock("deep_lucidity")
                ? CrucibleConfig.i(CrucibleConfig.VALUES.lucidityUnlockBonus) : 0);
        RUNS.put(player.getUUID(), run);
        buildLayer(level, player, run);
        player.displayClientMessage(Component.translatable("dreamcrucible.msg.layer", 1, script.themeName())
                .withStyle(ChatFormatting.LIGHT_PURPLE), true);
        return true;
    }

    /** The scene the text dream landed in already names its material family. */
    private static Affinity affinityOf(DreamScript script) {
        return ThemeRegistry.affinityOf(script.themeId()).orElse(Affinity.VOID);
    }

    private static void buildLayer(ServerLevel level, ServerPlayer player, Run run) {
        // One arena per player per layer, with room for a big server: sixteen slots meant two
        // players could hash into the same room and overwrite each other's bell, well and altar.
        int stride = CrucibleConfig.i(CrucibleConfig.VALUES.roomSize)
                * CrucibleConfig.i(CrucibleConfig.VALUES.roomsPerSide) + 8;
        int slot = Math.floorMod(player.getUUID().hashCode(), CrucibleConfig.i(CrucibleConfig.VALUES.arenaSlots));
        BlockPos origin = new BlockPos(slot * stride,
                CrucibleConfig.i(CrucibleConfig.VALUES.baseY), run.layer * stride);
        run.origin = origin;
        run.origins.add(origin);
        run.arena = ArenaBuilder.build(level, origin, run.affinity, run.layer, run.seed,
                ModBlocks.WAKE_BELL.get().defaultBlockState(),
                ModBlocks.DREAM_WELL.get().defaultBlockState(),
                ModBlocks.RELIC_ALTAR.get().defaultBlockState());
        player.teleportTo(level, run.arena.entrance().getX() + 0.5, run.arena.entrance().getY(),
                run.arena.entrance().getZ() + 0.5, player.getYRot(), player.getXRot());
        spawnMobs(level, player, run);
    }

    private static void spawnMobs(ServerLevel level, ServerPlayer player, Run run) {
        int count = CrucibleConfig.i(CrucibleConfig.VALUES.mobsBase)
                + CrucibleConfig.i(CrucibleConfig.VALUES.mobsPerLayer) * run.layer;
        List<EntityType<? extends Mob>> roster = rosterFor(run.affinity);
        for (int i = 0; i < count; i++) {
            BlockPos spot = run.arena.spawnPoints().get(i % run.arena.spawnPoints().size());
            EntityType<? extends Mob> type = roster.get((i + run.layer) % roster.size());
            Mob mob = type.create(level);
            if (mob == null) {
                continue;
            }
            mob.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, player.getYRot() + 180.0F, 0.0F);
            mob.setPersistenceRequired();
            mob.addTag(run.mobTag);
            boost(mob, run);
            level.addFreshEntity(mob);
        }
        if (run.layer >= CrucibleConfig.i(CrucibleConfig.VALUES.bossLayer) && !run.bossSpawned) {
            spawnBoss(level, player, run);
        }
    }

    private static void boost(LivingEntity mob, Run run) {
        var health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            health.setBaseValue(health.getBaseValue()
                    + CrucibleConfig.d(CrucibleConfig.VALUES.mobHealthPerLayer) * (run.layer - 1));
            mob.setHealth((float) health.getValue());
        }
        var attack = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack != null) {
            attack.setBaseValue(attack.getBaseValue()
                    + CrucibleConfig.d(CrucibleConfig.VALUES.mobDamagePerLayer) * run.layer);
        }
        if (run.erosion >= CrucibleConfig.i(CrucibleConfig.VALUES.erosionNightmare)) {
            mob.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, -1, 1, false, false));
        }
    }

    private static void spawnBoss(ServerLevel level, ServerPlayer player, Run run) {
        Wolf wolf = EntityType.WOLF.create(level);
        if (wolf == null) {
            return;
        }
        BlockPos spot = run.arena.bossSpot();
        wolf.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, player.getYRot() + 180.0F, 0.0F);
        wolf.setCustomName(Component.translatable("entity.dreamcrucible.molten_shadow_wolf"));
        wolf.setCustomNameVisible(true);
        wolf.setPersistenceRequired();
        wolf.addTag(BOSS_TAG);
        wolf.addTag(run.mobTag);
        var health = wolf.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            double bossHealth = CrucibleConfig.d(CrucibleConfig.VALUES.bossHealth);
            health.setBaseValue(bossHealth);
            wolf.setHealth((float) bossHealth);
        }
        var attack = wolf.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack != null) {
            attack.setBaseValue(CrucibleConfig.d(CrucibleConfig.VALUES.bossDamage));
        }
        var speed = wolf.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(CrucibleConfig.d(CrucibleConfig.VALUES.bossSpeed));
        }
        wolf.setTarget(player);
        level.addFreshEntity(wolf);
        run.bossSpawned = true;
        player.displayClientMessage(Component.translatable("dreamcrucible.msg.boss.rise")
                .withStyle(ChatFormatting.RED), true);
    }

    private static List<EntityType<? extends Mob>> rosterFor(Affinity affinity) {
        return switch (affinity) {
            case FIRE -> List.of(EntityType.HUSK, EntityType.ZOMBIE, EntityType.MAGMA_CUBE, EntityType.SKELETON);
            case BEAST -> List.of(EntityType.SPIDER, EntityType.CAVE_SPIDER, EntityType.ZOMBIE, EntityType.SILVERFISH);
            case STONE -> List.of(EntityType.SKELETON, EntityType.STRAY, EntityType.CAVE_SPIDER, EntityType.ZOMBIE);
            case VOID -> List.of(EntityType.ENDERMAN, EntityType.SKELETON, EntityType.CAVE_SPIDER, EntityType.SILVERFISH);
            case BLOOM -> List.of(EntityType.SPIDER, EntityType.CAVE_SPIDER, EntityType.ZOMBIE, EntityType.SILVERFISH);
            case HOME -> List.of(EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SPIDER, EntityType.HUSK);
        };
    }

    // ---- actions -------------------------------------------------------------

    public static boolean descend(ServerPlayer player) {
        Run run = run(player);
        if (run == null) {
            return false;
        }
        if (run.layer >= CrucibleConfig.i(CrucibleConfig.VALUES.maxLayers)) {
            player.displayClientMessage(Component.translatable("dreamcrucible.msg.well.bottom")
                    .withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        run.layer++;
        int erosionStep = PlayerDreamData.load(player).hasUnlock("dream_margin")
                ? CrucibleConfig.i(CrucibleConfig.VALUES.erosionPerLayerWithMargin)
                : CrucibleConfig.i(CrucibleConfig.VALUES.erosionPerLayer);
        run.erosion = Math.min(CrucibleConfig.i(CrucibleConfig.VALUES.erosionMax), run.erosion + erosionStep);
        ServerLevel level = player.getServer().getLevel(DREAM);
        if (level == null) {
            return false;
        }
        // buildLayer already puts the player at the new layer's entrance, off the well they used.
        buildLayer(level, player, run);
        if (run.relics.contains(RelicType.THUNDER_BELL)) {
            level.getEntitiesOfClass(Monster.class, player.getBoundingBox().inflate(24))
                    .forEach(mob -> mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 3, false, false)));
        }
        String stateKey = run.erosion >= CrucibleConfig.i(CrucibleConfig.VALUES.erosionNightmare)
                ? "dreamcrucible.msg.state.eroded"
                : run.erosion >= CrucibleConfig.i(CrucibleConfig.VALUES.bellLucidityThreshold)
                ? "dreamcrucible.msg.state.eroding" : "dreamcrucible.msg.state.calm";
        Component state = Component.translatable(stateKey, run.erosion);
        player.displayClientMessage(Component.translatable("dreamcrucible.msg.layer", run.layer, state)
                .withStyle(ChatFormatting.LIGHT_PURPLE), true);
        return true;
    }

    public static boolean ring(ServerPlayer player) {
        Run run = run(player);
        if (run == null) {
            return false;
        }
        if (run.erosion >= CrucibleConfig.i(CrucibleConfig.VALUES.erosionNightmare)) {
            player.displayClientMessage(Component.translatable("dreamcrucible.msg.bell.mute")
                    .withStyle(ChatFormatting.DARK_RED), true);
            return false;
        }
        if (run.erosion >= CrucibleConfig.i(CrucibleConfig.VALUES.bellLucidityThreshold)) {
            if (run.lucidity < 1) {
                player.displayClientMessage(Component.translatable("dreamcrucible.msg.bell.no_lucidity")
                        .withStyle(ChatFormatting.DARK_RED), true);
                return false;
            }
            run.lucidity--;
        }
        finishRun(player, run, false);
        return true;
    }

    public static boolean takeRelic(ServerPlayer player, BlockPos pos) {
        Run run = run(player);
        if (run == null) {
            return false;
        }
        List<RelicType> pool = new ArrayList<>();
        for (RelicType type : RelicType.values()) {
            if (!run.relics.contains(type)) {
                pool.add(type);
            }
        }
        if (pool.isEmpty()) {
            player.displayClientMessage(Component.translatable("dreamcrucible.msg.altar.empty")
                    .withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        RelicType type = pool.get(Math.floorMod(pos.hashCode() + run.layer * 31, pool.size()));
        run.relics.add(type);
        player.addItem(new ItemStack(ModItems.itemFor(type)));
        player.displayClientMessage(Component.translatable("dreamcrucible.msg.relic",
                        Component.translatable("item.dreamcrucible.relic_" + type.id()),
                        Component.translatable("item.dreamcrucible.relic_" + type.id() + ".lore"))
                .withStyle(ChatFormatting.GOLD), true);
        return true;
    }

    public static void onBossKilled(ServerPlayer player) {
        Run run = run(player);
        if (run == null) {
            return;
        }
        run.bossKilled = true;
        run.erosion = Math.max(0, run.erosion - CrucibleConfig.i(CrucibleConfig.VALUES.bossErosionRelief));
        player.displayClientMessage(Component.translatable("dreamcrucible.msg.boss.dead")
                .withStyle(ChatFormatting.GOLD), true);
    }

    public static void die(ServerPlayer player) {
        Run run = run(player);
        if (run == null) {
            return;
        }
        finishRun(player, run, true);
    }

    private static void finishRun(ServerPlayer player, Run run, boolean failure) {
        RUNS.remove(player.getUUID());
        despawn(player.getServer() == null ? null : player.getServer().getLevel(DREAM), run);
        int extra = failure ? 0 : payoutFor(run);
        DreamCoreApi.settleDream(player, extra, failure);

        PlayerDreamData data = PlayerDreamData.load(player);
        if (failure) {
            data.addJournal(List.of(Component.translatable("dreamcrucible.journal.burned", run.script.themeName())));
        } else if (run.layer >= 3 || run.bossKilled) {
            data.addJournal(List.of(Component.translatable("dreamcrucible.journal.insight",
                    run.script.themeName(), run.layer)));
        } else {
            data.addJournal(List.of(Component.translatable("dreamcrucible.journal.fragment",
                    Math.max(1, run.layer), run.script.themeName(), run.layer)));
        }
        data.save(player);

        clearRelics(player);
        sendHome(player);
    }

    /** What a night at this depth is worth before the script's own residue is added. */
    private static int payoutFor(Run run) {
        return CrucibleConfig.i(CrucibleConfig.VALUES.residuePerLayer) * run.layer
                + (run.bossKilled ? CrucibleConfig.i(CrucibleConfig.VALUES.bossResidueBonus) : 0);
    }

    public static void abort(ServerPlayer player) {
        Run run = RUNS.remove(player.getUUID());
        if (run == null) {
            return;
        }
        despawn(player.getServer() == null ? null : player.getServer().getLevel(DREAM), run);
        clearRelics(player);
        DreamCoreApi.settleDream(player, 0, true);
        sendHome(player);
    }

    /**
     * Leaving the server mid-run is not dying in the dream: it pays out at the depth reached, and the
     * teleport home waits for the next login (moving a player who is being removed can strand them).
     */
    public static void parkOnLogout(ServerPlayer player) {
        Run run = RUNS.remove(player.getUUID());
        if (run == null) {
            return;
        }
        despawn(player.getServer() == null ? null : player.getServer().getLevel(DREAM), run);
        clearRelics(player);
        DreamCoreApi.settleDream(player, payoutFor(run), false);
        PlayerDreamData data = PlayerDreamData.load(player);
        data.addJournal(List.of(Component.translatable("dreamcrucible.journal.disconnect",
                run.script.themeName(), run.layer)));
        data.save(player);
    }

    /**
     * Drops every run, for a server that is shutting down. The monsters go with them: they are marked
     * persistent, so whoever is left standing in an arena would otherwise be saved into the world and
     * greet the next night at full strength.
     */
    public static void reset(net.minecraft.server.MinecraftServer server) {
        ServerLevel level = server == null ? null : server.getLevel(DREAM);
        for (Run run : RUNS.values()) {
            despawn(level, run);
        }
        RUNS.clear();
    }

    /** Removes every mob this night spawned, in every layer it built. */
    private static void despawn(ServerLevel level, Run run) {
        if (level == null) {
            return;
        }
        for (BlockPos origin : run.origins) {
            net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(
                    origin.getX(), origin.getY() - 2.0, origin.getZ(),
                    origin.getX() + ArenaBuilder.footprint(), origin.getY() + 8.0,
                    origin.getZ() + ArenaBuilder.footprint())
                    .inflate(8.0);
            for (Mob mob : level.getEntitiesOfClass(Mob.class, box)) {
                if (mob.getTags().contains(run.mobTag)) {
                    mob.discard();
                }
            }
        }
    }

    /**
     * A player who is standing in the dream dimension without a run has nothing to wake up to: the
     * launcher was removed, or they logged out mid-night. Send them home instead of leaving them in
     * an empty void dimension with no way back.
     */
    public static void rescue(ServerPlayer player) {
        if (!RUNS.containsKey(player.getUUID()) && player.level().dimension().equals(DREAM)) {
            sendHome(player);
        }
    }

    public static void clearRelics(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).getItem() instanceof RelicItem) {
                player.getInventory().setItem(i, ItemStack.EMPTY);
            }
        }
        for (RelicType type : RelicType.values()) {
            type.unequip(player);
        }
        // Only our own pulses are ours to take away: the night vision and resistance the relics
        // hand out expire within seconds on their own, while removing the effect by id would also
        // strip the same potion when another mod (a race, a curio, a beacon) is the one keeping it.
    }

    public static void sendHome(ServerPlayer player) {
        ServerLevel home = player.getServer().getLevel(player.getRespawnDimension());
        BlockPos pos = player.getRespawnPosition();
        if (home == null || pos == null) {
            home = player.getServer().overworld();
            pos = home.getSharedSpawnPos();
        }
        player.teleportTo(home, pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5, player.getYRot(), player.getXRot());
    }

    public static void tick(ServerPlayer player) {
        Run run = run(player);
        if (run == null) {
            return;
        }
        for (RelicType type : run.relics) {
            type.pulse(player);
        }
        if (run.arena != null && run.relics.contains(RelicType.OLD_DOORPLATE)
                && player.getHealth() <= CrucibleConfig.d(CrucibleConfig.VALUES.doorplateHealth)) {
            BlockPos entrance = run.arena.entrance();
            ServerLevel level = player.getServer().getLevel(DREAM);
            if (level != null) {
                player.teleportTo(level, entrance.getX() + 0.5, entrance.getY(), entrance.getZ() + 0.5,
                        player.getYRot(), player.getXRot());
                player.displayClientMessage(Component.translatable("dreamcrucible.msg.doorplate")
                        .withStyle(ChatFormatting.GRAY), true);
            }
        }
    }

    /** Hands the parked dream over to the dimension when the player chooses to go deeper. */
    public static final class Launcher implements DreamRunLauncher {
        @Override
        public boolean launch(ServerPlayer player, DreamScript script) {
            return start(player, script);
        }
    }
}
