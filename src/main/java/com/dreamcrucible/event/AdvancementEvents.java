package com.dreamcrucible.event;

import com.dreamcore.api.DreamSettledEvent;
import com.dreamcrucible.DreamCrucible;
import com.dreamcrucible.advancement.Advancements;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** Guides the first steps: a night was had, and maybe a reaction was solved. */
@EventBusSubscriber(modid = DreamCrucible.MODID)
public final class AdvancementEvents {

    private AdvancementEvents() {
    }

    @SubscribeEvent
    public static void onDreamSettled(DreamSettledEvent event) {
        Advancements.award(event.getPlayer(), "first_dream");
        if (event.getScript().hasKnowledge()) {
            Advancements.award(event.getPlayer(), "first_knowledge");
        }
    }
}
