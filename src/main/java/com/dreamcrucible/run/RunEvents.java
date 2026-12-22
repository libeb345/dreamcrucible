package com.dreamcrucible.run;

import com.dreamcrucible.DreamCrucible;
import com.dreamcrucible.config.CrucibleConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Combat and consequence inside the dream: relics, the boss, and dying in bed without dying. */
@EventBusSubscriber(modid = DreamCrucible.MODID)
public final class RunEvents {

    private static long ticks;

    private RunEvents() {
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        ticks++;
        if (ticks % 20 != 0) {
            return;
        }
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (!RunSession.active(player) || !player.level().dimension().equals(RunSession.DREAM)) {
                continue;
            }
            RunSession.Run run = RunSession.run(player);
            if (run == null || run.arena == null) {
                continue;
            }
            RunSession.tick(player);
            if (player.getY() < CrucibleConfig.i(CrucibleConfig.VALUES.rescueBelowY)) {
                player.teleportTo(player.serverLevel(), run.arena.entrance().getX() + 0.5, run.arena.entrance().getY(),
                        run.arena.entrance().getZ() + 0.5, player.getYRot(), player.getXRot());
            }
        }
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !RunSession.active(player)) {
            return;
        }
        RunSession.Run run = RunSession.run(player);
        if (run == null) {
            return;
        }
        // /kill, the void, and anything another mod marks as unblockable stay the final word: a relic
        // must never turn an admin command or a script's instant kill into a no-op.
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        float amount = event.getAmount();

        if (player.getHealth() - amount <= 0.0F) {
            event.setCanceled(true);
            player.setHealth(1.0F);
            RunSession.die(player);
            return;
        }

        if (run.relics.contains(RelicType.SLAG_GLOVE) && event.getSource().is(DamageTypeTags.IS_FIRE)) {
            event.setAmount(amount * 0.5F);
        }
        if (run.relics.contains(RelicType.VOID_NEEDLE) && event.getSource().is(DamageTypeTags.IS_FALL)) {
            event.setCanceled(true);
        }
        if (run.relics.contains(RelicType.QUARTZ_PRISM) && run.freeHitLayer != run.layer) {
            run.freeHitLayer = run.layer;
            event.setCanceled(true);
            player.displayClientMessage(Component.translatable("dreamcrucible.msg.prism")
                    .withStyle(ChatFormatting.GRAY), true);
        }
    }

    @SubscribeEvent
    public static void onDamageDealt(LivingDamageEvent.Post event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || !RunSession.active(player)) {
            return;
        }
        RunSession.Run run = RunSession.run(player);
        if (run != null && run.relics.contains(RelicType.EMBER_HEART)) {
            event.getEntity().setRemainingFireTicks(80);
        }
    }

    @SubscribeEvent
    public static void onKill(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.getTags().contains(RunSession.BOSS_TAG) && event.getSource().getEntity() instanceof ServerPlayer killer) {
            RunSession.onBossKilled(killer);
        }
        if (event.getSource().getEntity() instanceof ServerPlayer player && RunSession.active(player)) {
            RunSession.Run run = RunSession.run(player);
            if (run != null && run.relics.contains(RelicType.HONEY_DROP)) {
                player.heal((float) CrucibleConfig.d(CrucibleConfig.VALUES.honeyHeal));
            }
        }
    }

    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        if (!(event.getNewAboutToBeSetTarget() instanceof ServerPlayer player) || !RunSession.active(player)) {
            return;
        }
        RunSession.Run run = RunSession.run(player);
        if (run != null && run.relics.contains(RelicType.SILENCE_BLANKET)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            RunSession.parkOnLogout(player);
        }
    }

    /** Clears a stranded player out of the dream dimension, e.g. after logging out mid-night. */
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            RunSession.rescue(player);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        RunSession.reset(event.getServer());
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !RunSession.active(player)) {
            return;
        }
        if (event.getFrom().equals(RunSession.DREAM) && !event.getTo().equals(RunSession.DREAM)) {
            RunSession.abort(player);
        }
    }
}
