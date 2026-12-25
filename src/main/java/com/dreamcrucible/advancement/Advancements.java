package com.dreamcrucible.advancement;

import com.dreamcrucible.DreamCrucible;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Small helper for the guide tab: every criterion is {@code minecraft:impossible} and the code
 * awards it at the moment the player has actually done the thing, so the toast doubles as a hint for
 * what the mod expects next.
 */
public final class Advancements {

    private Advancements() {
    }

    public static void award(ServerPlayer player, String name) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        AdvancementHolder holder = server.getAdvancements()
                .get(ResourceLocation.fromNamespaceAndPath(DreamCrucible.MODID, name));
        if (holder != null) {
            player.getAdvancements().award(holder, "triggered");
        }
    }
}
