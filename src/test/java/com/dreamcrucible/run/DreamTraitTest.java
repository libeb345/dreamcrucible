package com.dreamcrucible.run;

import com.dreamcrucible.LangFiles;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The night's trait must be deterministic, rule-shaped, and readable in both languages. */
class DreamTraitTest {

    private static Map<String, String> zh;
    private static Map<String, String> en;

    @BeforeAll
    static void load() {
        zh = LangFiles.load("dreamcrucible", "zh_cn");
        en = LangFiles.load("dreamcrucible", "en_us");
    }

    @Test
    void theSameSeedAlwaysDrawsTheSameTrait() {
        for (long seed = 0; seed < 32; seed++) {
            assertEquals(DreamTrait.pick(seed), DreamTrait.pick(seed));
        }
        assertEquals(DreamTrait.pick(-8), DreamTrait.pick(-8));
    }

    @Test
    void everyTraitCanComeUp() {
        Set<DreamTrait> seen = LongStream.range(0, DreamTrait.values().length)
                .mapToObj(DreamTrait::pick)
                .collect(Collectors.toSet());
        assertEquals(DreamTrait.values().length, seen.size());
    }

    @Test
    void eachTraitBendsExactlyItsOwnRule() {
        assertTrue(DreamTrait.LUCID.lucidityBonus() > 0);
        assertEquals(0, DreamTrait.LUCID.extraMobsPerLayer());
        assertEquals(0, DreamTrait.LUCID.extraErosionPerLayer());
        assertFalse(DreamTrait.LUCID.bellAlwaysCosts());

        assertTrue(DreamTrait.ECHOING.extraMobsPerLayer() > 0);
        assertEquals(0, DreamTrait.ECHOING.lucidityBonus());
        assertFalse(DreamTrait.ECHOING.bellAlwaysCosts());

        assertTrue(DreamTrait.THIN.extraErosionPerLayer() > 0);
        assertEquals(0, DreamTrait.THIN.extraMobsPerLayer());

        assertTrue(DreamTrait.DEAF_BELL.bellAlwaysCosts());
        assertEquals(0, DreamTrait.DEAF_BELL.lucidityBonus());
    }

    @Test
    void everyTraitHasANameAndADescriptionInBothLanguages() {
        for (DreamTrait trait : DreamTrait.values()) {
            for (String suffix : new String[]{"", ".desc"}) {
                String key = "dreamcrucible.trait." + trait.id() + suffix;
                assertTrue(zh.containsKey(key) && !zh.get(key).isBlank(), "missing from zh_cn: " + key);
                assertTrue(en.containsKey(key) && !en.get(key).isBlank(), "missing from en_us: " + key);
            }
            assertTrue(DreamTrait.byId(trait.id()).isPresent());
        }
        assertTrue(zh.containsKey("dreamcrucible.msg.trait"));
        assertTrue(en.containsKey("dreamcrucible.msg.trait"));
    }
}
