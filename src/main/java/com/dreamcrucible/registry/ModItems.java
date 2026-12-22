package com.dreamcrucible.registry;

import com.dreamcrucible.DreamCrucible;
import com.dreamcrucible.content.Blueprints;
import com.dreamcrucible.item.BlueprintScrollItem;
import com.dreamcrucible.item.RelicItem;
import com.dreamcrucible.run.RelicType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.Map;

/** The ten relics, all plain items carrying a run-only effect. */
public final class ModItems {

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(DreamCrucible.MODID);
    public static final Map<RelicType, DeferredItem<Item>> RELICS = new EnumMap<>(RelicType.class);
    /** One item for every blueprint; which one it is lives in a data component. */
    public static final DeferredItem<Item> BLUEPRINT_SCROLL = ITEMS.register("blueprint_scroll",
            () -> new BlueprintScrollItem(new Item.Properties().stacksTo(1)));

    static {
        for (RelicType type : RelicType.values()) {
            RELICS.put(type, ITEMS.register("relic_" + type.id(),
                    () -> new RelicItem(type, new Item.Properties().stacksTo(1))));
        }
    }

    private ModItems() {
    }

    public static Item itemFor(RelicType type) {
        return RELICS.get(type).get();
    }

    public static ItemStack blueprintScroll(Blueprints.Blueprint blueprint) {
        ItemStack stack = new ItemStack(BLUEPRINT_SCROLL.get());
        stack.set(ModComponents.BLUEPRINT.get(), blueprint.pairKey());
        return stack;
    }
}
