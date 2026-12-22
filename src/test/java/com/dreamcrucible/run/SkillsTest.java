package com.dreamcrucible.run;

import com.dreamcrucible.LangFiles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lucidity spent on doing something: what may fire, what it costs, and where a fold step lands. */
class SkillsTest {

    @BeforeAll
    static void load() {
        com.dreamcrucible.content.CrucibleData.load();
    }

    @Test
    void aSkillOnlyFiresInARunWithLucidityAndOffCooldown() {
        assertEquals(Skills.Gate.DORMANT, Skills.gate(false, true, 10, 3, 999L, 100));
        assertEquals(Skills.Gate.DORMANT, Skills.gate(true, false, 10, 3, 999L, 100));
        assertEquals(Skills.Gate.COOLDOWN, Skills.gate(true, true, 10, 3, 40L, 100));
        assertEquals(Skills.Gate.NO_LUCIDITY, Skills.gate(true, true, 2, 3, 999L, 100));
        assertEquals(Skills.Gate.OK, Skills.gate(true, true, 3, 3, 100L, 100));
        // Zero lucidity still allows a skill that costs nothing, so a pack can hand them out free.
        assertEquals(Skills.Gate.OK, Skills.gate(true, true, 0, 0, 999L, 0));
    }

    @Test
    void aFoldStepLandsOnTheFarSideOfAWall() {
        // Two solid blocks in front, free behind them: the step reaches past both.
        Set<BlockPos> wall = Set.of(new BlockPos(1, 0, 0), new BlockPos(1, 1, 0),
                new BlockPos(2, 0, 0), new BlockPos(2, 1, 0));
        assertEquals(new BlockPos(3, 0, 0),
                Skills.foldTarget(BlockPos.ZERO, Direction.EAST, 3, wall::contains).orElseThrow());

        // Nothing solid: the step is simply the full distance.
        assertEquals(new BlockPos(3, 0, 0),
                Skills.foldTarget(BlockPos.ZERO, Direction.EAST, 3, pos -> false).orElseThrow());

        // A body-thick wall all the way out: nowhere to land.
        assertTrue(Skills.foldTarget(BlockPos.ZERO, Direction.EAST, 2, pos -> pos.getX() >= 1 && pos.getX() <= 2)
                .isEmpty());

        // Free feet but a blocked head is not a landing spot.
        Set<BlockPos> lowRoof = Set.of(new BlockPos(2, 1, 0), new BlockPos(3, 1, 0));
        assertEquals(new BlockPos(1, 0, 0),
                Skills.foldTarget(BlockPos.ZERO, Direction.EAST, 3, lowRoof::contains).orElseThrow());
    }

    @Test
    void aFoldStepFacesTheWayThePlayerLooks() {
        assertEquals(new BlockPos(0, 0, 3),
                Skills.foldTarget(BlockPos.ZERO, Direction.SOUTH, 3, pos -> false).orElseThrow());
        assertEquals(new BlockPos(-3, 0, 0),
                Skills.foldTarget(BlockPos.ZERO, Direction.WEST, 3, pos -> false).orElseThrow());
        assertEquals(new BlockPos(0, 0, -3),
                Skills.foldTarget(BlockPos.ZERO, Direction.NORTH, 3, pos -> false).orElseThrow());
    }

    @Test
    void everyActiveHalfBelongsToARealRelicAndCostsSomething() {
        assertEquals(3, Skills.all().size());
        for (Skills.Skill skill : Skills.all()) {
            assertTrue(RelicType.all().contains(skill.relic()), skill.id() + " names a relic that does not exist");
            assertEquals(skill, Skills.Skill.of(skill.relic()).orElseThrow(),
                    "one relic cannot carry two abilities");
            assertEquals(skill, Skills.Skill.byId(skill.id()).orElseThrow());
            assertEquals(skill, Skills.Skill.byId(skill.relic().id()).orElseThrow(),
                    "the relic id is an alias for the same ability");
            assertTrue(skill.cost() > 0, skill.id() + " is free, so lucidity would have no sink");
        }
        assertTrue(Skills.Skill.byId("no_such_skill").isEmpty());
        assertFalse(Skills.Skill.of(RelicType.EMBER_HEART).isPresent());
    }

    @Test
    void everyAbilityReadsInBothLanguages() {
        Map<String, String> zh = LangFiles.load("dreamcrucible", "zh_cn");
        Map<String, String> en = LangFiles.load("dreamcrucible", "en_us");
        for (Skills.Skill skill : Skills.all()) {
            assertTrue(zh.containsKey("dreamcrucible.skill." + skill.id()), skill.id());
            assertTrue(en.containsKey("dreamcrucible.skill." + skill.id()), skill.id());
            String hint = "item.dreamcrucible.relic_" + skill.relic().id() + ".active";
            assertTrue(zh.containsKey(hint), hint);
            assertTrue(en.containsKey(hint), hint);
        }
        for (String key : List.of("dreamcrucible.skill.used", "dreamcrucible.skill.no_lucidity",
                "dreamcrucible.skill.cooldown", "dreamcrucible.skill.blocked", "dreamcrucible.skill.unhurt",
                "dreamcrucible.cmd.skill.used", "dreamcrucible.cmd.skill.failed",
                "dreamcrucible.cmd.skill.unknown", "dreamcrucible.cmd.relic.given")) {
            assertTrue(zh.containsKey(key), key);
            assertTrue(en.containsKey(key), key);
        }
    }
}
