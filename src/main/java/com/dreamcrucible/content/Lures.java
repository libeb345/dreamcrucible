package com.dreamcrucible.content;

import com.dreamcore.content.Affinity;
import com.dreamcrucible.DreamCrucible;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Things left at the pillow that pull a dream toward one family: a bone toward beasts, obsidian
 * toward the void, a flower toward bloom.
 *
 * <p>The table is data ({@code data/dreamcrucible/dream/lures.json}), so a pack can decide that its
 * own item smells of fire without touching code. One item is taken per night, which is what keeps a
 * lure an offering rather than a permanent setting.
 */
public final class Lures {

    private static final Map<String, Affinity> BY_ITEM = new LinkedHashMap<>();

    private Lures() {
    }

    public static void load() {
        BY_ITEM.clear();
        JsonObject root = CrucibleData.readJson("lures.json");
        if (root == null || !root.has("lures")) {
            return;
        }
        JsonArray array = root.getAsJsonArray("lures");
        for (JsonElement element : array) {
            JsonObject entry = element.getAsJsonObject();
            String item = string(entry, "item");
            String affinity = string(entry, "affinity");
            if (item.isBlank() || affinity.isBlank()) {
                continue;
            }
            BY_ITEM.put(item, Affinity.byId(affinity));
        }
        DreamCrucible.LOGGER.info("Dream Crucible lures: {} items steer a dream", BY_ITEM.size());
    }

    public static Optional<Affinity> affinityOf(String itemId) {
        return Optional.ofNullable(BY_ITEM.get(itemId));
    }

    public static Set<String> items() {
        return Set.copyOf(BY_ITEM.keySet());
    }

    public static int size() {
        return BY_ITEM.size();
    }

    private static String string(JsonObject entry, String key) {
        return entry.has(key) && !entry.get(key).isJsonNull() ? entry.get(key).getAsString() : "";
    }
}
