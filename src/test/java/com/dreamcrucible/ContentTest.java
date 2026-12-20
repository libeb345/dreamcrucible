package com.dreamcrucible;

import com.dreamcrucible.content.CrucibleData;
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
            assertFalse(relic.zh().isBlank());
            assertFalse(relic.lore(true).isBlank());
            assertFalse(relic.lore(false).isBlank());
            assertTrue(relic.texture().contains(":"), "relic " + relic.id() + " has no texture path");
        }
        assertEquals(10, ids.size());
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
        assertEquals(count("memories.json", "memories"), MemoryRegistry.size());
        assertEquals(count("themes.json", "themes"), ThemeRegistry.size());
        assertEquals(count("reactions.json", "reactions"), Reaction.size());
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
    }
}
