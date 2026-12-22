package com.dreamcrucible.content;

import com.dreamcore.content.Affinity;
import com.dreamcore.content.DreamTheme;
import com.dreamcore.content.MemoryTag;
import com.dreamcore.content.Valence;
import com.dreamcore.registry.MemoryRegistry;
import com.dreamcore.registry.Reaction;
import com.dreamcore.registry.ThemeRegistry;
import com.dreamcrucible.DreamCrucible;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The content set as data: memories, places and knowledge live in
 * {@code data/dreamcrucible/dream/*.json}, not in Java.
 *
 * <p>Each entry is structure only — id, material, strength, which two memories react. The wording
 * lives in the language files ({@code memory.<id>.*}, {@code theme.<id>.*}, {@code reaction.<a>__<b>.*}),
 * so adding or retuning a memory is a data edit, and a pack that wants its own text can carry it in the
 * same JSON as {@code name}, {@code form}, {@code fragments}, {@code scenes} or {@code product}.
 */
public final class CrucibleData {

    private static final String ROOT = "/data/dreamcrucible/dream/";
    /** Where a pack may put its own copy of a content file, relative to the config directory. */
    private static final String CONFIG_ROOT = "dreamcrucible/dream/";

    private CrucibleData() {
    }

    public static void load() {
        int memories = memories();
        int themes = themes();
        int reactions = reactions();
        Lures.load();
        Blueprints.load();
        Leads.load();
        DreamCrucible.LOGGER.info("Dream Crucible data: {} memories, {} places, {} reactions", memories, themes, reactions);
    }

    private static int memories() {
        JsonArray array = array("memories.json", "memories");
        int count = 0;
        for (JsonElement element : array) {
            JsonObject entry = element.getAsJsonObject();
            String id = text(entry, "id");
            if (id.isBlank()) {
                DreamCrucible.LOGGER.warn("skipping a memory without an id in memories.json");
                continue;
            }
            MemoryTag tag = MemoryTag.data(id,
                    Affinity.byId(text(entry, "affinity")),
                    clamp(intValue(entry, "strength", 1), 1, 3),
                    Valence.byId(text(entry, "valence")),
                    strings(entry, "fragments"),
                    optional(entry, "name"),
                    optional(entry, "form"));
            MemoryRegistry.register(tag);
            count++;
        }
        return count;
    }

    private static int themes() {
        JsonArray array = array("themes.json", "themes");
        int count = 0;
        for (JsonElement element : array) {
            JsonObject entry = element.getAsJsonObject();
            String id = text(entry, "id");
            if (id.isBlank()) {
                DreamCrucible.LOGGER.warn("skipping a place without an id in themes.json");
                continue;
            }
            ThemeRegistry.register(Affinity.byId(text(entry, "affinity")),
                    DreamTheme.data(id, optional(entry, "name"), strings(entry, "scenes")));
            count++;
        }
        return count;
    }

    private static int reactions() {
        JsonArray array = array("reactions.json", "reactions");
        int count = 0;
        for (JsonElement element : array) {
            JsonObject entry = element.getAsJsonObject();
            String a = text(entry, "a");
            String b = text(entry, "b");
            if (!MemoryRegistry.has(a) || !MemoryRegistry.has(b)) {
                DreamCrucible.LOGGER.warn("reaction {}/{} names a memory that is not registered; skipped", a, b);
                continue;
            }
            Reaction.register(new Reaction(a, b, text(entry, "theme"),
                    optional(entry, "product"), Reaction.Kind.byId(text(entry, "kind"))));
            count++;
        }
        return count;
    }

    private static JsonArray array(String file, String key) {
        JsonObject root = read(file);
        if (root == null || !root.has(key)) {
            DreamCrucible.LOGGER.warn("{} has no '{}' array", file, key);
            return new JsonArray();
        }
        return root.getAsJsonArray(key);
    }

    /** Shared with the other data loaders, so every file is read the same way. */
    static JsonObject readJson(String file) {
        return read(file);
    }

    private static JsonObject read(String file) {
        JsonObject override = readOverride(file);
        if (override != null) {
            return override;
        }
        try (InputStream stream = CrucibleData.class.getResourceAsStream(ROOT + file)) {
            if (stream == null) {
                DreamCrucible.LOGGER.warn("missing data file {}", ROOT + file);
                return null;
            }
            return JsonParser.parseString(new String(stream.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException | RuntimeException e) {
            DreamCrucible.LOGGER.error("cannot read {}", ROOT + file, e);
            return null;
        }
    }

    /**
     * A pack can swap a whole content file without unpacking the jar: {@code config/dreamcrucible/dream/}
     * wins over the copy inside the jar, file by file. A file that does not parse is reported and the
     * jar copy is used instead, so one bad edit cannot take the memory registry down with it.
     */
    private static JsonObject readOverride(String file) {
        Path path;
        try {
            path = FMLPaths.CONFIGDIR.get().resolve(CONFIG_ROOT + file);
        } catch (RuntimeException e) {
            // No config directory yet (a test harness, an early loader phase): the jar copy stands.
            return null;
        }
        if (!Files.isRegularFile(path)) {
            return null;
        }
        try {
            JsonObject root = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
            DreamCrucible.LOGGER.info("content file {} comes from the config directory", file);
            return root;
        } catch (IOException | RuntimeException e) {
            DreamCrucible.LOGGER.error("cannot read {}; using the copy inside the jar", path, e);
            return null;
        }
    }

    private static String text(JsonObject entry, String key) {
        return entry.has(key) && !entry.get(key).isJsonNull() ? entry.get(key).getAsString() : "";
    }

    private static String optional(JsonObject entry, String key) {
        return entry.has(key) && !entry.get(key).isJsonNull() ? entry.get(key).getAsString() : null;
    }

    private static int intValue(JsonObject entry, String key, int fallback) {
        return entry.has(key) ? entry.get(key).getAsInt() : fallback;
    }

    private static List<String> strings(JsonObject entry, String key) {
        List<String> out = new ArrayList<>();
        if (entry.has(key) && entry.get(key).isJsonArray()) {
            for (JsonElement element : entry.getAsJsonArray(key)) {
                out.add(element.getAsString());
            }
        }
        return out;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
