package com.dreamcrucible.event;

import com.dreamcore.api.DreamSettledEvent;
import com.dreamcore.narration.DreamScript;
import com.dreamcrucible.DreamCrucible;
import com.dreamcrucible.content.Blueprints;
import com.dreamcrucible.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * A deep dream that solves a blueprint leaves a scroll in the player's hands.
 *
 * <p>Knowledge itself is permanent and lives in the codex; the scroll is the physical copy that gets
 * spent at a bed. Dreaming the same pair again yields another scroll, which is how a player keeps
 * making the thing once the first one is gone.
 */
@EventBusSubscriber(modid = DreamCrucible.MODID)
public final class BlueprintEvents {

    private BlueprintEvents() {
    }

    @SubscribeEvent
    public static void onDreamSettled(DreamSettledEvent event) {
        DreamScript script = event.getScript();
        if (!script.hasKnowledge()) {
            return;
        }
        Blueprints.Blueprint blueprint = Blueprints.find(script.knowledgeKey()).orElse(null);
        if (blueprint == null) {
            return;
        }
        ServerPlayer player = event.getPlayer();
        ItemStack scroll = ModItems.blueprintScroll(blueprint);
        if (!player.getInventory().add(scroll)) {
            player.drop(scroll, false);
        }
        player.displayClientMessage(Component.translatable("dreamcrucible.msg.scroll.given",
                blueprint.productName()).withStyle(ChatFormatting.GOLD), true);
    }
}
