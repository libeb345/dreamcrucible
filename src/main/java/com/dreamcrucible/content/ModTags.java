package com.dreamcrucible.content;

import com.dreamcrucible.DreamCrucible;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * Groups the capture layer asks about, kept as tags so a pack can add its own food, crops or stone
 * without touching code: {@code data/dreamcrucible/tags/item/cooked_food.json} and
 * {@code harvestable.json}, plus {@code data/dreamcrucible/tags/block/dream_stone.json}.
 */
public final class ModTags {

    public static final TagKey<Item> COOKED_FOOD = item("cooked_food");
    public static final TagKey<Item> HARVESTABLE = item("harvestable");
    /** What counts as quarrying: vanilla stone plus whatever a pack calls stone. */
    public static final TagKey<Block> DREAM_STONE = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(DreamCrucible.MODID, "dream_stone"));

    private ModTags() {
    }

    private static TagKey<Item> item(String name) {
        return TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(DreamCrucible.MODID, name));
    }
}
