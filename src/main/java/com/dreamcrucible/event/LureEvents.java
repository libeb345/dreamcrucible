package com.dreamcrucible.event;

import com.dreamcore.api.DreamCoreApi;
import com.dreamcore.content.Affinity;
import com.dreamcrucible.DreamCrucible;
import com.dreamcrucible.content.Lures;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;

import java.util.EnumMap;
import java.util.Map;

/**
 * What is lying by the bed steers the night: a bone drags the dream toward beasts, obsidian toward
 * the void. Dropped items and item frames both count, and one item is taken as an offering.
 *
 * <p>Runs at LOWEST so only a sleep every other mod allowed is read; a bed that gets vetoed leaves
 * its offering where it is.
 */
@EventBusSubscriber(modid = DreamCrucible.MODID)
public final class LureEvents {

    private static final double RADIUS = 5.0;

    private LureEvents() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onCanSleep(CanPlayerSleepEvent event) {
        if (event.getProblem() != null || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Level level = player.level();
        AABB box = new AABB(player.blockPosition()).inflate(RADIUS, 3.0, RADIUS);

        Map<Affinity, Integer> weights = new EnumMap<>(Affinity.class);
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, box)) {
            ItemStack stack = entity.getItem();
            Lures.affinityOf(idOf(stack)).ifPresent(affinity ->
                    weights.merge(affinity, stack.getCount(), Integer::sum));
        }
        for (ItemFrame frame : level.getEntitiesOfClass(ItemFrame.class, box)) {
            Lures.affinityOf(idOf(frame.getItem())).ifPresent(affinity ->
                    weights.merge(affinity, 1, Integer::sum));
        }
        if (weights.isEmpty()) {
            return;
        }
        Affinity winner = null;
        int best = 0;
        for (Map.Entry<Affinity, Integer> entry : weights.entrySet()) {
            if (entry.getValue() > best) {
                best = entry.getValue();
                winner = entry.getKey();
            }
        }
        if (winner == null) {
            return;
        }
        Affinity chosen = winner;
        Component name = takeOffering(level, box, chosen);
        DreamCoreApi.setLure(player, chosen, name);
        player.displayClientMessage(Component.translatable("dreamcrucible.msg.lure", name)
                .withStyle(ChatFormatting.DARK_PURPLE), true);
    }

    /** Consumes one item of the winning family and returns how the offering is named. */
    private static Component takeOffering(Level level, AABB box, Affinity affinity) {
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, box)) {
            if (Lures.affinityOf(idOf(entity.getItem())).orElse(null) != affinity) {
                continue;
            }
            ItemStack stack = entity.getItem();
            ItemStack sample = stack.copyWithCount(1);
            stack.shrink(1);
            if (stack.isEmpty()) {
                entity.discard();
            }
            return sample.getHoverName();
        }
        for (ItemFrame frame : level.getEntitiesOfClass(ItemFrame.class, box)) {
            ItemStack stack = frame.getItem();
            if (Lures.affinityOf(idOf(stack)).orElse(null) != affinity) {
                continue;
            }
            ItemStack sample = stack.copyWithCount(1);
            frame.setItem(ItemStack.EMPTY, false);
            return sample.getHoverName();
        }
        return affinity.displayName();
    }

    private static String idOf(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }
}
