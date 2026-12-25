package com.dreamcrucible;

import com.dreamcrucible.content.Blueprints;
import com.dreamcrucible.content.CrucibleData;
import com.dreamcrucible.content.Lures;
import com.dreamcrucible.run.RelicType;
import com.dreamcore.content.Affinity;
import com.dreamcore.content.MemoryTag;
import com.dreamcore.narration.DreamNarrator;
import com.dreamcore.narration.DreamPage;
import com.dreamcore.narration.DreamRequest;
import com.dreamcore.narration.DreamScript;
import com.dreamcore.api.DreamTuning;
import com.dreamcore.registry.MemoryRegistry;
import com.dreamcore.registry.Reaction;
import com.dreamcore.registry.ThemeRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Content-side guarantees: no orphan memories, no dead-end pair, no hint that points at what you hold. */
class ContentTest {

    private static java.util.Map<String, String> zh;
    private static java.util.Map<String, String> en;

    @BeforeAll
    static void load() {
        CrucibleData.load();
        zh = LangFiles.load("dreamcrucible", "zh_cn");
        en = LangFiles.load("dreamcrucible", "en_us");
    }

    @Test
    void thirtySixMemoriesAreRegisteredAndDistinct() {
        assertEquals(36, MemoryRegistry.size());
        Set<String> unique = new HashSet<>(MemoryRegistry.ids());
        assertEquals(36, unique.size());
        for (MemoryTag tag : MemoryRegistry.all()) {
            assertEquals(3, tag.fragments().size());
            // The wording lives in the language files, not in the data or the code.
            assertTrue(zh.containsKey("memory." + tag.id() + ".name"), tag.id());
            assertFalse(zh.get("memory." + tag.id() + ".name").isBlank(), tag.id());
            assertTrue(tag.strength() >= 1 && tag.strength() <= 3);
        }
    }

    @Test
    void everyMemoryAppearsInAtLeastOneReaction() {
        for (MemoryTag tag : MemoryRegistry.all()) {
            boolean used = Reaction.all().stream()
                    .anyMatch(reaction -> reaction.a().equals(tag.id()) || reaction.b().equals(tag.id()));
            assertTrue(used, "no reaction uses " + tag.id() + ", so that memory can never pay out");
        }
    }

    @Test
    void thirtyOneReactionsReferenceRegisteredMemoriesOnly() {
        assertEquals(31, Reaction.size());
        Set<String> pairs = new HashSet<>();
        for (Reaction reaction : Reaction.all()) {
            assertNotNull(MemoryRegistry.get(reaction.a()), "unknown memory " + reaction.a());
            assertNotNull(MemoryRegistry.get(reaction.b()), "unknown memory " + reaction.b());
            assertFalse(reaction.a().equals(reaction.b()));
            assertTrue(pairs.add(reaction.a() + "|" + reaction.b()), "duplicate pair " + reaction.a() + "/" + reaction.b());
            assertTrue(zh.containsKey("reaction." + reaction.pairKey() + ".product"), reaction.pairKey());
        }
    }

    @Test
    void thereAreQuietDayMemoriesThatNeverOutrankDrama() {
        long quiet = MemoryRegistry.all().stream().filter(tag -> tag.strength() == 1).count();
        assertTrue(quiet >= 16, "expected at least sixteen strength-1 memories, found " + quiet);
        for (MemoryTag tag : MemoryRegistry.all()) {
            if (tag.strength() == 1) {
                assertTrue(Reaction.all().stream()
                                .anyMatch(reaction -> reaction.a().equals(tag.id()) || reaction.b().equals(tag.id())),
                        "quiet memory " + tag.id() + " has no reaction");
            }
        }
    }

    @Test
    void sixThemesAreRegistered() {
        assertEquals(6, ThemeRegistry.size());
        for (Affinity affinity : Affinity.values()) {
            String id = ThemeRegistry.get(affinity).id();
            assertTrue(zh.containsKey("theme." + id + ".name"), id);
            for (int i = 0; i < ThemeRegistry.get(affinity).lineCount(); i++) {
                assertTrue(zh.containsKey("theme." + id + ".scene." + i), id + " scene " + i);
            }
        }
    }

    @Test
    void everyFailedPairPointsAtAMemoryThatWouldCompleteIt() {
        Random rng = new Random(11);
        for (MemoryTag a : MemoryRegistry.all()) {
            for (MemoryTag b : MemoryRegistry.all()) {
                if (a.id().equals(b.id()) || Reaction.find(a.id(), b.id()).isPresent()) {
                    continue;
                }
                Optional<Reaction.Hint> hint = Reaction.hint(a.id(), b.id(), rng);
                assertTrue(hint.isPresent(), "no hint for " + a.id() + "/" + b.id());
                String missing = hint.get().tagId();
                assertFalse(missing.equals(a.id()) || missing.equals(b.id()));
                assertTrue(Reaction.find(a.id(), missing).isPresent() || Reaction.find(b.id(), missing).isPresent());
            }
        }
    }

    @Test
    void relicsAreDistinctAndSelfDescribing() {
        Set<String> ids = new HashSet<>();
        for (RelicType relic : RelicType.all()) {
            assertTrue(ids.add(relic.id()), "duplicate relic id " + relic.id());
            for (String suffix : List.of("", ".lore")) {
                String key = "item.dreamcrucible.relic_" + relic.id() + suffix;
                assertTrue(zh.containsKey(key) && !zh.get(key).isBlank(), "missing from zh_cn: " + key);
                assertTrue(en.containsKey(key) && !en.get(key).isBlank(), "missing from en_us: " + key);
            }
            assertTrue(relic.texture().contains(":"), "relic " + relic.id() + " has no texture path");
        }
        assertEquals(10, ids.size());
    }

    @Test
    void everyReactionLandsInAPlaceThatExists() {
        for (Reaction reaction : Reaction.all()) {
            assertTrue(ThemeRegistry.byId(reaction.theme()).isPresent(),
                    reaction.pairKey() + " names the place " + reaction.theme() + ", which is not registered");
        }
    }

    @Test
    void everyBlueprintInTheDataIsAForgeableReaction() {
        assertEquals(17, Blueprints.size());
        for (Blueprints.Blueprint blueprint : Blueprints.all()) {
            Optional<Reaction> reaction = Reaction.find(blueprint.a(), blueprint.b());
            assertTrue(reaction.isPresent(), blueprint.a() + "/" + blueprint.b() + " is not a reaction");
            assertEquals(Reaction.Kind.BLUEPRINT, reaction.get().productKind(),
                    blueprint.pairKey() + " is not a blueprint reaction");
            assertTrue(blueprint.itemId().matches("[a-z0-9_.-]+:[a-z0-9_./-]+"),
                    "bad product id " + blueprint.itemId());
            assertFalse(blueprint.cost().isEmpty(), blueprint.pairKey() + " costs nothing");
            for (String item : blueprint.cost().keySet()) {
                assertTrue(item.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"), "bad cost id " + item);
                assertTrue(blueprint.cost().get(item) > 0, item + " costs a non-positive amount");
            }
            assertTrue(blueprint.residue() >= 0);
            assertTrue(zh.containsKey("reaction." + blueprint.pairKey() + ".product"));
        }
    }

    @Test
    void theCaptureTagsCoverOtherModsFoodCropsAndStone() {
        // A pack's own crops, cooked food and stone are the whole point of these tags: without the
        // convention entries a 300-mod pack would never award 采石 or 丰收 again.
        assertTrue(values("item", "harvestable").contains("#c:crops"), "modded crops are not a harvest");
        Set<String> cooked = values("item", "cooked_food");
        assertTrue(cooked.contains("#c:foods/cooked_meat"), "modded cooked meat is not food");
        assertTrue(cooked.contains("#c:foods/cooked_fish"), "modded cooked fish is not food");
        assertTrue(cooked.contains("#c:foods/bread"), "modded bread is not food");
        Set<String> stone = values("block", "dream_stone");
        assertTrue(stone.contains("#c:stones"), "modded stone is not quarrying");
        assertTrue(stone.contains("#minecraft:base_stone_overworld"));
    }

    private static Set<String> values(String kind, String name) {
        try (java.io.InputStream stream = ContentTest.class.getResourceAsStream(
                "/data/dreamcrucible/tags/" + kind + "/" + name + ".json")) {
            assertNotNull(stream, "missing tag " + kind + "/" + name);
            String json = new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            Set<String> out = new LinkedHashSet<>();
            for (com.google.gson.JsonElement element : com.google.gson.JsonParser.parseString(json)
                    .getAsJsonObject().getAsJsonArray("values")) {
                out.add(element.getAsString());
            }
            return out;
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void everyCoordinateEntryNamesARealPlace() {

        Set<String> coordinatePairs = new LinkedHashSet<>();
        for (Reaction reaction : Reaction.all()) {
            if (reaction.productKind() == Reaction.Kind.COORD) {
                coordinatePairs.add(reaction.pairKey());
            }
        }
        assertFalse(coordinatePairs.isEmpty(), "the content set has coordinates to pay off");

        Set<String> named = new LinkedHashSet<>();
        for (com.dreamcrucible.content.Leads.Place place : com.dreamcrucible.content.Leads.all()) {
            assertTrue(coordinatePairs.contains(place.pairKey()),
                    place.pairKey() + " is not a coordinate reaction, so it has nowhere to point");
            assertTrue(named.add(place.pairKey()), "two leads for " + place.pairKey());
            assertNotNull(ResourceLocation.tryParse(place.structure()), "bad structure " + place.structure());
            assertNotNull(ResourceLocation.tryParse(place.dimension()), "bad dimension " + place.dimension());
            assertTrue(place.radiusChunks() > 0, place.pairKey() + " searches nothing");
            assertFalse(place.label().isBlank(), place.pairKey() + " does not name what it found");
            assertTrue(zh.containsKey(place.label()), place.label());
            assertTrue(en.containsKey(place.label()), place.label());
        }
        // A coordinate the content set never resolves would be paid in text only, which is the gap this
        // data file closes; the two sets have to be the same.
        assertEquals(coordinatePairs, named);
    }

    @Test
    void everyLureNamesAnItemAndAFamily() {
        assertTrue(Lures.size() >= 12, "expected a real table of lures, found " + Lures.size());
        for (String item : Lures.items()) {
            assertTrue(item.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"), "bad lure id " + item);
            assertTrue(Lures.affinityOf(item).isPresent(), item);
        }
    }

    @Test
    void everyRelicAndBlockHasItsOwnTexture() throws IOException {
        Path textures = sourceRoot().resolveSibling("resources")
                .resolve("assets/dreamcrucible/textures");
        for (RelicType relic : RelicType.all()) {
            String path = relic.texture().replace(':', '/').split("/", 2)[1];
            assertTrue(Files.isRegularFile(textures.resolve(path + ".png")),
                    "missing texture " + relic.texture());
        }
        for (String block : List.of("wake_bell", "dream_well", "relic_altar")) {
            assertTrue(Files.isRegularFile(textures.resolve("block/" + block + ".png")), block);
        }
        assertTrue(Files.isRegularFile(textures.resolve("item/blueprint_scroll.png")));
    }

    @Test
    void everyBlueprintAndLureNamesAnItemThatExists() {
        for (Blueprints.Blueprint blueprint : Blueprints.all()) {
            assertTrue(itemExists(blueprint.itemId()), "unknown product item " + blueprint.itemId());
            for (String cost : blueprint.cost().keySet()) {
                assertTrue(itemExists(cost), "unknown cost item " + cost);
            }
        }
        for (String lure : Lures.items()) {
            assertTrue(itemExists(lure), "unknown lure item " + lure);
        }
    }

    private static boolean itemExists(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        return key != null && BuiltInRegistries.ITEM.get(key) != Items.AIR;
    }

    @Test
    void theScrollIsFullyTranslated() {
        for (String key : List.of("item.dreamcrucible.blueprint_scroll",
                "item.dreamcrucible.blueprint_scroll.named", "item.dreamcrucible.blueprint_scroll.blank",
                "item.dreamcrucible.blueprint_scroll.cost", "item.dreamcrucible.blueprint_scroll.residue",
                "item.dreamcrucible.blueprint_scroll.hint")) {
            assertTrue(zh.containsKey(key), key);
            assertTrue(en.containsKey(key), key);
        }
    }

    @Test
    void aNightOfRealContentReadsCorrectly() {
        DreamScript script = DreamNarrator.narrate(new DreamRequest(
                List.of(MemoryRegistry.get("wolf_tamed"), MemoryRegistry.get("lava_escape")),
                true, 5, DreamRequest.seedFor(1L, 3L, List.of("wolf_tamed", "lava_escape"), true), 3,
                DreamTuning.DEFAULT));
        assertTrue(script.hasInsight());
        assertEquals("ashwood", script.themeId());
        assertTrue(script.baseResidue() >= 6);
        assertFalse(script.pages().isEmpty());
        for (DreamPage page : script.pages()) {
            assertFalse(page.lines().isEmpty());
        }
    }

    @Test
    void everyPieceOfContentReadsInBothLanguages() {
        Map<String, String> zh = LangFiles.load("dreamcrucible", "zh_cn");
        Map<String, String> en = LangFiles.load("dreamcrucible", "en_us");
        assertEquals(zh.keySet(), en.keySet(), "the two language files must define the same keys");

        Set<String> expected = new LinkedHashSet<>();
        for (MemoryTag tag : MemoryRegistry.all()) {
            expected.add("memory." + tag.id() + ".name");
            expected.add("memory." + tag.id() + ".form");
            for (int i = 0; i < tag.fragments().size(); i++) {
                expected.add("memory." + tag.id() + ".fragment." + i);
            }
        }
        for (Affinity affinity : Affinity.values()) {
            var theme = ThemeRegistry.get(affinity);
            expected.add("theme." + theme.id() + ".name");
            for (int i = 0; i < theme.lineCount(); i++) {
                expected.add("theme." + theme.id() + ".scene." + i);
            }
        }
        for (Reaction reaction : Reaction.all()) {
            expected.add("reaction." + reaction.pairKey() + ".product");
        }
        assertTrue(zh.keySet().containsAll(expected), "missing from zh_cn: " + minus(expected, zh.keySet()));
        assertTrue(en.keySet().containsAll(expected), "missing from en_us: " + minus(expected, en.keySet()));
    }

    @Test
    void everyKeyTheContentCodeMentionsIsTranslated() throws IOException {
        Map<String, String> zh = LangFiles.load("dreamcrucible", "zh_cn");
        Map<String, String> en = LangFiles.load("dreamcrucible", "en_us");
        Set<String> used = new LinkedHashSet<>();
        try (Stream<Path> files = Files.walk(sourceRoot())) {
            for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher matcher = Pattern.compile("\"(dreamcrucible\\.[a-z0-9_.]+)\"")
                        .matcher(Files.readString(file, StandardCharsets.UTF_8));
                while (matcher.find()) {
                    String key = matcher.group(1);
                    if (!key.endsWith(".")) {
                        used.add(key);
                    }
                }
            }
        }
        assertFalse(used.isEmpty(), "the scanner found no keys at all");
        assertTrue(zh.keySet().containsAll(used), "missing from zh_cn: " + minus(used, zh.keySet()));
        assertTrue(en.keySet().containsAll(used), "missing from en_us: " + minus(used, en.keySet()));
    }

    @Test
    void theEnglishSideIsReallyEnglish() {
        Map<String, String> en = LangFiles.load("dreamcrucible", "en_us");
        for (Map.Entry<String, String> entry : en.entrySet()) {
            assertFalse(entry.getValue().isBlank(), entry.getKey());
            if (entry.getKey().startsWith("memory.") || entry.getKey().startsWith("theme.")
                    || entry.getKey().startsWith("reaction.")) {
                assertFalse(entry.getValue().codePoints().anyMatch(cp -> cp >= 0x4E00 && cp <= 0x9FFF),
                        "untranslated line in en_us: " + entry.getKey());
            }
        }
    }

    private static Path sourceRoot() {
        for (Path dir = Path.of("").toAbsolutePath(); dir != null; dir = dir.getParent()) {
            Path candidate = dir.resolve("src/main/java");
            if (Files.isDirectory(candidate)) {
                return candidate;
            }
        }
        throw new AssertionError("src/main/java not found above " + Path.of("").toAbsolutePath());
    }

    private static Set<String> minus(Set<String> a, Set<String> b) {
        Set<String> out = new LinkedHashSet<>(a);
        out.removeAll(b);
        return out;
    }

    @Test
    void theContentSetComesFromDataFilesNotCode() {
        // The registry counts must equal the data files: nothing may be hardcoded in a class.
        assertEquals(36, count("memories.json", "memories"));
        assertEquals(6, count("themes.json", "themes"));
        assertEquals(31, count("reactions.json", "reactions"));
        assertEquals(2, count("leads.json", "leads"));
        assertEquals(count("memories.json", "memories"), MemoryRegistry.size());
        assertEquals(count("themes.json", "themes"), ThemeRegistry.size());
        assertEquals(count("reactions.json", "reactions"), Reaction.size());
        assertEquals(count("leads.json", "leads"), com.dreamcrucible.content.Leads.size());
    }

    private static int count(String file, String key) {
        try (java.io.InputStream stream = ContentTest.class.getResourceAsStream("/data/dreamcrucible/dream/" + file)) {
            assertNotNull(stream, "missing data file " + file);
            String json = new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            return com.google.gson.JsonParser.parseString(json).getAsJsonObject().getAsJsonArray(key).size();
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void theBalanceNumbersLiveInConfigNotInCode() {
        com.dreamcrucible.config.CrucibleConfig.Values values = com.dreamcrucible.config.CrucibleConfig.VALUES;
        assertNotNull(values);
        // Accessors return the defaults before the file is read, so a fresh server and a tuned one agree.
        assertEquals(16, com.dreamcrucible.config.CrucibleConfig.i(values.logsForADay));
        assertEquals(5, com.dreamcrucible.config.CrucibleConfig.i(values.maxLayers));
        assertEquals(90.0, com.dreamcrucible.config.CrucibleConfig.d(values.bossHealth));
        assertEquals(48, com.dreamcrucible.run.ArenaBuilder.footprint());
        assertEquals(96, com.dreamcrucible.config.CrucibleConfig.i(values.leadsSearchRadiusChunks));
        assertEquals(200, com.dreamcrucible.config.CrucibleConfig.i(values.doorplateCooldownTicks),
                "the old doorplate must not rescue the player more than once every ten seconds");
        assertEquals(3, com.dreamcrucible.config.CrucibleConfig.i(values.foldStepCost));
        assertFalse(com.dreamcrucible.config.CrucibleConfig.b(values.leadsSkipExistingChunks),
                "the default search behaves like /locate");
    }

    @Test
    void everySoundHasASubtitleInBothLanguages() throws IOException {
        Path relative = Path.of("src/main/resources/assets/dreamcrucible/sounds.json");
        Path sounds = null;
        for (Path dir = Path.of("").toAbsolutePath(); dir != null; dir = dir.getParent()) {
            Path candidate = dir.resolve(relative);
            if (Files.isRegularFile(candidate)) {
                sounds = candidate;
                break;
            }
        }
        assertTrue(sounds != null, "sounds.json not found");
        String json = Files.readString(sounds, StandardCharsets.UTF_8);
        for (var entry : com.dreamcrucible.registry.ModSounds.SOUNDS.getEntries()) {
            assertTrue(json.contains("\"" + entry.getId().getPath() + "\""),
                    "sounds.json has no entry for " + entry.getId());
        }
        Matcher matcher = Pattern.compile("\"subtitle\"\s*:\s*\"([^\"]+)\"").matcher(json);
        int count = 0;
        while (matcher.find()) {
            String key = matcher.group(1);
            assertTrue(zh.containsKey(key), "missing from zh_cn: " + key);
            assertTrue(en.containsKey(key), "missing from en_us: " + key);
            count++;
        }
        assertEquals(com.dreamcrucible.registry.ModSounds.SOUNDS.getEntries().size(), count);
    }

    @Test
    void everyAdvancementIsTranslatedAndTheCodeOnlyAwardsRealOnes() throws IOException {
        Path dir = findDir(Path.of("src/main/resources/data/dreamcrucible/advancement"));
        assertTrue(dir != null, "advancement folder not found");
        Set<String> files = new HashSet<>();
        try (Stream<Path> list = Files.list(dir)) {
            for (Path file : list.toList()) {
                if (file.toString().endsWith(".json")) {
                    files.add(file.getFileName().toString().replace(".json", ""));
                }
            }
        }
        assertFalse(files.isEmpty(), "no advancements shipped");
        for (String name : files) {
            String json = Files.readString(dir.resolve(name + ".json"), StandardCharsets.UTF_8);
            for (String suffix : List.of(".title", ".description")) {
                String key = "advancement.dreamcrucible." + name + suffix;
                assertTrue(json.contains(key), name + " does not reference " + key);
                assertTrue(zh.containsKey(key) && !zh.get(key).isBlank(), "missing from zh_cn: " + key);
                assertTrue(en.containsKey(key) && !en.get(key).isBlank(), "missing from en_us: " + key);
            }
            Matcher parent = Pattern.compile("\"parent\"\s*:\s*\"dreamcrucible:([a-z0-9_]+)\"").matcher(json);
            if (parent.find()) {
                assertTrue(files.contains(parent.group(1)), name + " names a missing parent " + parent.group(1));
            }
        }
        Path source = findDir(Path.of("src/main/java/com/dreamcrucible"));
        assertTrue(source != null, "content source not found");
        Set<String> awarded = new HashSet<>();
        try (Stream<Path> walk = Files.walk(source)) {
            for (Path file : walk.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher matcher = Pattern.compile("Advancements\\.award\\([^,]+,\\s*\"([a-z0-9_]+)\"\\)")
                        .matcher(Files.readString(file, StandardCharsets.UTF_8));
                while (matcher.find()) {
                    awarded.add(matcher.group(1));
                }
            }
        }
        assertFalse(awarded.isEmpty(), "no advancement is ever awarded");
        for (String name : awarded) {
            assertTrue(files.contains(name), "the code awards " + name + ", which has no file");
        }
    }

    private static Path findDir(Path relative) {
        for (Path dir = Path.of("").toAbsolutePath(); dir != null; dir = dir.getParent()) {
            Path candidate = dir.resolve(relative);
            if (Files.isDirectory(candidate)) {
                return candidate;
            }
        }
        return null;
    }
}
