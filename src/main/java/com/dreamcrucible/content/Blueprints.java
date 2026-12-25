package com.dreamcrucible.content;

import com.dreamcore.data.PlayerDreamData;
import com.dreamcore.registry.Reaction;
import com.dreamcrucible.DreamCrucible;
import com.dreamcrucible.advancement.Advancements;
import com.dreamcrucible.registry.ModSounds;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * What a blueprint is worth once the dream is over: a scroll you can carry into the waking world and
 * spend at a bed, where real material turns it into the thing the dream taught you.
 *
 * <p>A blueprint is knowledge plus cost — the dream decides the recipe, the world still supplies the
 * ingredients and the residue. Data lives in {@code data/dreamcrucible/dream/blueprints.json} and is
 * keyed by the same pair key the codex uses, so an entry that names a pair which does not react is
 * skipped with a warning instead of inventing a recipe.
 */
public final class Blueprints {

    private static final Map<String, Blueprint> BY_KEY = new LinkedHashMap<>();

    private Blueprints() {
    }

    public record Blueprint(String a, String b, String item, int residue, Map<String, Integer> cost) {

        public Blueprint {
            cost = Map.copyOf(cost);
        }

        public String pairKey() {
            return a.compareTo(b) <= 0 ? a + "__" + b : b + "__" + a;
        }

        /** The knowledge's own wording; the reaction owns the translation keys. */
        public Component productName() {
            return Reaction.find(a, b).map(Reaction::productName)
                    .orElse(Component.literal(pairKey()));
        }

        public Item product() {
            return resolveItem(itemId());
        }

        public String itemId() {
            return item;
        }
    }

    public static void load() {
        BY_KEY.clear();
        JsonObject root = CrucibleData.readJson("blueprints.json");
        if (root == null || !root.has("blueprints")) {
            return;
        }
        JsonArray array = root.getAsJsonArray("blueprints");
        for (JsonElement element : array) {
            JsonObject entry = element.getAsJsonObject();
            String a = string(entry, "a");
            String b = string(entry, "b");
            String item = string(entry, "item");
            if (a.isBlank() || b.isBlank() || item.isBlank()) {
                continue;
            }
            if (Reaction.find(a, b).isEmpty()) {
                DreamCrucible.LOGGER.warn("blueprint {}/{} does not name a registered reaction; skipped", a, b);
                continue;
            }
            Map<String, Integer> cost = new LinkedHashMap<>();
            if (entry.has("cost") && entry.get("cost").isJsonObject()) {
                for (Map.Entry<String, JsonElement> item2 : entry.getAsJsonObject("cost").entrySet()) {
                    cost.put(item2.getKey(), Math.max(1, item2.getValue().getAsInt()));
                }
            }
            Blueprint blueprint = new Blueprint(a, b, item,
                    Math.max(0, entry.has("residue") ? entry.get("residue").getAsInt() : 0), cost);
            BY_KEY.put(blueprint.pairKey(), blueprint);
        }
        DreamCrucible.LOGGER.info("Dream Crucible blueprints: {} reactions can be forged", BY_KEY.size());
    }

    public static Optional<Blueprint> find(String pairKey) {
        return pairKey == null ? Optional.empty() : Optional.ofNullable(BY_KEY.get(pairKey));
    }

    public static Collection<Blueprint> all() {
        return List.copyOf(BY_KEY.values());
    }

    public static int size() {
        return BY_KEY.size();
    }

    /**
     * Spends a blueprint's cost out of a player standing at a bed.
     *
     * @return true when the product was handed over and the cost taken
     */
    public static boolean forge(ServerPlayer player, String pairKey) {
        Blueprint blueprint = BY_KEY.get(pairKey);
        PlayerDreamData data = PlayerDreamData.load(player);
        if (blueprint == null || !data.knowsKnowledge(pairKey)) {
            player.displayClientMessage(Component.translatable("dreamcrucible.msg.scroll.unread")
                    .withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        List<Component> missing = new ArrayList<>();
        for (Map.Entry<String, Integer> need : blueprint.cost().entrySet()) {
            Item item = resolveItem(need.getKey());
            int have = count(player, item);
            if (have < need.getValue()) {
                missing.add(Component.translatable("dreamcrucible.msg.scroll.need",
                        new ItemStack(item).getHoverName(), need.getValue() - have, need.getValue()));
            }
        }
        if (!missing.isEmpty()) {
            player.displayClientMessage(Component.translatable("dreamcrucible.msg.scroll.missing")
                    .withStyle(ChatFormatting.GRAY), true);
            missing.forEach(line -> player.sendSystemMessage(line.copy().withStyle(ChatFormatting.DARK_GRAY)));
            return false;
        }
        if (data.residue() < blueprint.residue()) {
            player.displayClientMessage(Component.translatable("dreamcrucible.msg.scroll.residue",
                    blueprint.residue() - data.residue(), blueprint.residue()).withStyle(ChatFormatting.GRAY), true);
            return false;
        }

        for (Map.Entry<String, Integer> need : blueprint.cost().entrySet()) {
            take(player, resolveItem(need.getKey()), need.getValue());
        }
        data.spendResidue(blueprint.residue());
        data.save(player);
        ItemStack product = new ItemStack(blueprint.product());
        if (!player.getInventory().add(product)) {
            player.drop(product, false);
        }
        player.displayClientMessage(Component.translatable("dreamcrucible.msg.scroll.forged",
                blueprint.productName()).withStyle(ChatFormatting.GOLD), true);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.FORGE.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
        Advancements.award(player, "first_forge");
        return true;
    }

    /** Only a blueprint is forged at a bed; a coordinate or a piece of intel is its own payoff. */
    public static boolean forgeable(String pairKey) {
        return BY_KEY.containsKey(pairKey);
    }

    private static int count(ServerPlayer player, Item item) {
        if (item == Items.AIR) {
            return 0;
        }
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.getItem() == item) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static void take(ServerPlayer player, Item item, int amount) {
        int left = amount;
        for (int i = 0; i < player.getInventory().getContainerSize() && left > 0; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.getItem() != item) {
                continue;
            }
            int taken = Math.min(left, stack.getCount());
            stack.shrink(taken);
            left -= taken;
        }
    }

    /** Item lookup shared with the scroll, which shows the same costs in its tooltip. */
    public static Item resolveItem(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        return key == null ? Items.AIR : BuiltInRegistries.ITEM.get(key);
    }

    private static String string(JsonObject entry, String key) {
        return entry.has(key) && !entry.get(key).isJsonNull() ? entry.get(key).getAsString() : "";
    }
}
