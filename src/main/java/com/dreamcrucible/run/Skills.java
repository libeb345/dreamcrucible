package com.dreamcrucible.run;

import com.dreamcrucible.advancement.Advancements;
import com.dreamcrucible.config.CrucibleConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Monster;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Lucidity spent on doing something, instead of only on going deeper.
 *
 * <p>Three relics carry an active half: the fold boots step through a wall, the honey drop denies a
 * wound, the silence blanket hides you for a few seconds. Each use costs lucidity, which is what
 * makes the number on the run mean something besides "the bell is cheaper". Outside a dream the ring
 * slots do nothing at all, so the same relics stay harmless in the overworld.
 */
public final class Skills {

    private Skills() {
    }

    /** The active half of a relic; the relic itself still decides what it does while carried. */
    public enum Skill {
        FOLD_STEP("fold_step", RelicType.FOLD_BOOTS),
        HONEY_MEND("honey_mend", RelicType.HONEY_DROP),
        SILENCE_VEIL("silence_veil", RelicType.SILENCE_BLANKET);

        private final String id;
        private final RelicType relic;

        Skill(String id, RelicType relic) {
            this.id = id;
            this.relic = relic;
        }

        public String id() {
            return id;
        }

        public RelicType relic() {
            return relic;
        }

        public Component displayName() {
            return Component.translatable("dreamcrucible.skill." + id);
        }

        public int cost() {
            return switch (this) {
                case FOLD_STEP -> CrucibleConfig.i(CrucibleConfig.VALUES.foldStepCost);
                case HONEY_MEND -> CrucibleConfig.i(CrucibleConfig.VALUES.honeyMendCost);
                case SILENCE_VEIL -> CrucibleConfig.i(CrucibleConfig.VALUES.silenceVeilCost);
            };
        }

        public static Optional<Skill> byId(String id) {
            for (Skill skill : values()) {
                if (skill.id.equalsIgnoreCase(id) || skill.relic.id().equalsIgnoreCase(id)) {
                    return Optional.of(skill);
                }
            }
            return Optional.empty();
        }

        public static Optional<Skill> of(RelicType relic) {
            for (Skill skill : values()) {
                if (skill.relic == relic) {
                    return Optional.of(skill);
                }
            }
            return Optional.empty();
        }
    }

    /** Why a skill did or did not fire; separated from the effect so the rules can be tested. */
    public enum Gate {
        OK,
        DORMANT,
        COOLDOWN,
        NO_LUCIDITY
    }

    public static Gate gate(boolean inRun, boolean enabled, int lucidity, int cost, long sinceUsed,
                            int cooldownTicks) {
        if (!enabled || !inRun) {
            return Gate.DORMANT;
        }
        if (sinceUsed < cooldownTicks) {
            return Gate.COOLDOWN;
        }
        if (lucidity < cost) {
            return Gate.NO_LUCIDITY;
        }
        return Gate.OK;
    }

    /**
     * Where a fold step lands: the furthest of {@code distance} blocks along {@code facing} where both
     * the feet and the head are free. Walking up to a wall and folding through it is the same move as
     * folding a few blocks in the open, which keeps the relic useful in a room with no walls at all.
     */
    public static Optional<BlockPos> foldTarget(BlockPos start, Direction facing, int distance,
                                                Predicate<BlockPos> blocked) {
        for (int step = Math.max(1, distance); step >= 1; step--) {
            BlockPos feet = start.relative(facing, step);
            if (!blocked.test(feet) && !blocked.test(feet.above())) {
                return Optional.of(feet);
            }
        }
        return Optional.empty();
    }

    /** @return true when lucidity was spent and the relic's active half happened */
    public static boolean use(ServerPlayer player, Skill skill) {
        RunSession.Run run = RunSession.run(player);
        long now = player.level().getGameTime();
        long last = run == null ? 0L : run.skillUsedAt.getOrDefault(skill.id(), Long.MIN_VALUE / 2);
        Gate gate = gate(RunSession.active(player) && run != null,
                CrucibleConfig.b(CrucibleConfig.VALUES.skillsEnabled), run == null ? 0 : run.lucidity,
                skill.cost(), now - last,
                CrucibleConfig.i(CrucibleConfig.VALUES.skillCooldownTicks));
        if (gate == Gate.DORMANT) {
            return false;
        }
        if (gate == Gate.COOLDOWN) {
            long left = CrucibleConfig.i(CrucibleConfig.VALUES.skillCooldownTicks) - (now - last);
            player.displayClientMessage(Component.translatable("dreamcrucible.skill.cooldown",
                    Math.max(1, (left + 19) / 20)).withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        if (gate == Gate.NO_LUCIDITY) {
            player.displayClientMessage(Component.translatable("dreamcrucible.skill.no_lucidity",
                    skill.displayName(), skill.cost(), run.lucidity).withStyle(ChatFormatting.DARK_RED), true);
            return false;
        }
        if (!apply(player, skill)) {
            return false;
        }
        run.lucidity = Math.max(0, run.lucidity - skill.cost());
        run.skillUsedAt.put(skill.id(), now);
        player.displayClientMessage(Component.translatable("dreamcrucible.skill.used",
                skill.displayName(), skill.cost(), run.lucidity).withStyle(ChatFormatting.LIGHT_PURPLE), true);
        Advancements.award(player, "dream_logic");
        return true;
    }

    /** The effect itself; a skill that would do nothing does not cost lucidity. */
    private static boolean apply(ServerPlayer player, Skill skill) {
        ServerLevel level = player.serverLevel();
        return switch (skill) {
            case FOLD_STEP -> fold(player, level);
            case HONEY_MEND -> mend(player, level);
            case SILENCE_VEIL -> veil(player, level);
        };
    }

    private static boolean fold(ServerPlayer player, ServerLevel level) {
        Direction facing = player.getDirection();
        Optional<BlockPos> target = foldTarget(player.blockPosition(), facing,
                CrucibleConfig.i(CrucibleConfig.VALUES.foldStepDistance),
                pos -> !level.getBlockState(pos).isAir() || !level.getBlockState(pos.above()).isAir());
        if (target.isEmpty()) {
            player.displayClientMessage(Component.translatable("dreamcrucible.skill.blocked")
                    .withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        BlockPos pos = target.get();
        double x = pos.getX() + 0.5;
        double z = pos.getZ() + 0.5;
        player.teleportTo(level, x, pos.getY(), z, player.getYRot(), player.getXRot());
        level.playSound(null, x, pos.getY(), z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.4F, 1.4F);
        return true;
    }

    private static boolean mend(ServerPlayer player, ServerLevel level) {
        if (player.getHealth() >= player.getMaxHealth()) {
            player.displayClientMessage(Component.translatable("dreamcrucible.skill.unhurt")
                    .withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        float heal = (float) CrucibleConfig.d(CrucibleConfig.VALUES.honeyMendHeal);
        player.heal(heal);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.HONEY_DRINK,
                SoundSource.PLAYERS, 0.6F, 1.0F);
        return true;
    }

    private static boolean veil(ServerPlayer player, ServerLevel level) {
        int seconds = CrucibleConfig.i(CrucibleConfig.VALUES.silenceVeilSeconds);
        player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, seconds * 20, 0, false, false, true));
        List<Monster> watchers = level.getEntitiesOfClass(Monster.class, player.getBoundingBox().inflate(24));
        for (Monster mob : watchers) {
            if (player.equals(mob.getTarget())) {
                mob.setTarget(null);
            }
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WOOL_PLACE,
                SoundSource.PLAYERS, 0.7F, 0.8F);
        return true;
    }

    /** The tooltip line for a relic that has an active half. */
    public static Component hint(RelicType relic) {
        return Skill.of(relic)
                .<Component>map(skill -> Component.translatable(
                        "item.dreamcrucible.relic_" + relic.id() + ".active", skill.cost())
                        .withStyle(ChatFormatting.LIGHT_PURPLE))
                .orElseGet(() -> Component.empty());
    }

    public static List<Skill> all() {
        return List.of(Skill.values());
    }

    /** For logs and the test command: the skill id in its lower-case wire form. */
    public static String slug(Skill skill) {
        return skill.id().toLowerCase(Locale.ROOT);
    }
}
