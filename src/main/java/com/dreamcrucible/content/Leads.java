package com.dreamcrucible.content;

import com.dreamcrucible.config.CrucibleConfig;
import com.dreamcore.registry.Reaction;
import com.dreamcrucible.DreamCrucible;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Where a coordinate entry actually points.
 *
 * <p>"True coordinates of an abandoned mineshaft" is only knowledge if the mineshaft exists, so each
 * coordinate reaction names a structure tag and the dimension to search in, and the settle hook asks
 * the world where the nearest one is. Data lives in
 * {@code data/dreamcrucible/dream/leads.json}; an entry that names a pair which is not a coordinate
 * reaction is skipped with a warning rather than quietly paying nothing.
 */
public final class Leads {

    private static final Map<String, Place> BY_KEY = new LinkedHashMap<>();

    private Leads() {
    }

    /**
     * @param structure    structure tag to look for, e.g. {@code minecraft:mineshaft}
     * @param dimension    dimension id the search happens in
     * @param label        translation key naming what was found
     * @param radiusChunks how far to search, in chunks
     */
    public record Place(String a, String b, String structure, String dimension, String label, int radiusChunks) {

        public String pairKey() {
            return a.compareTo(b) <= 0 ? a + "__" + b : b + "__" + a;
        }
    }

    public static void load() {
        BY_KEY.clear();
        JsonObject root = CrucibleData.readJson("leads.json");
        if (root == null || !root.has("leads")) {
            return;
        }
        int defaultRadius = Math.max(1, CrucibleConfig.i(CrucibleConfig.VALUES.leadsSearchRadiusChunks));
        JsonArray array = root.getAsJsonArray("leads");
        for (JsonElement element : array) {
            JsonObject entry = element.getAsJsonObject();
            String a = string(entry, "a");
            String b = string(entry, "b");
            String structure = string(entry, "structure");
            String dimension = string(entry, "dimension");
            if (a.isBlank() || b.isBlank()) {
                continue;
            }
            Optional<Reaction> reaction = Reaction.find(a, b);
            if (reaction.isEmpty() || reaction.get().productKind() != Reaction.Kind.COORD) {
                DreamCrucible.LOGGER.warn("lead {}/{} does not name a coordinate reaction; skipped", a, b);
                continue;
            }
            if (ResourceLocation.tryParse(structure) == null || ResourceLocation.tryParse(dimension) == null) {
                DreamCrucible.LOGGER.warn("lead {}/{} has an unreadable structure {} or dimension {}; skipped",
                        a, b, structure, dimension);
                continue;
            }
            int radius = entry.has("radiusChunks") ? entry.get("radiusChunks").getAsInt() : defaultRadius;
            Place place = new Place(a, b, structure, dimension, string(entry, "label"), Math.max(1, radius));
            BY_KEY.put(place.pairKey(), place);
        }
        DreamCrucible.LOGGER.info("Dream Crucible leads: {} coordinates name a real place", BY_KEY.size());
    }

    public static Optional<Place> find(String pairKey) {
        return pairKey == null ? Optional.empty() : Optional.ofNullable(BY_KEY.get(pairKey));
    }

    public static Collection<Place> all() {
        return List.copyOf(BY_KEY.values());
    }

    public static int size() {
        return BY_KEY.size();
    }

    private static String string(JsonObject entry, String key) {
        return entry.has(key) && !entry.get(key).isJsonNull() ? entry.get(key).getAsString() : "";
    }
}
