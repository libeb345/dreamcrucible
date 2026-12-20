package com.dreamcrucible.content;

import com.dreamcrucible.DreamCrucible;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/**
 * Item groups the capture layer asks about, kept as tags so a pack can add its own food or crops
 * without touching code: {@code data/dreamcrucible/tags/item/cooked_food.json} and {@code harvestable.json}.
 */
public final class ModTags {

    public static final TagKey<Item> COOKED_FOOD = item("cooked_food");
    public static final TagKey<Item> HARVESTABLE = item("harvestable");

    private ModTags() {
    }

    private static TagKey<Item> item(String name) {
        return TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(DreamCrucible.MODID, name));
    }
}
