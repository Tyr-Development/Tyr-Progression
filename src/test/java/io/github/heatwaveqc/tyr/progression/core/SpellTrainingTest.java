package io.github.heatwaveqc.tyr.progression.core;

import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SpellTrainingTest {
    private static final String MONK="tyr_progression:monk";

    @Test void spellFinishCountsForOrdinaryMonkPracticeWithoutAnotherReward(){
        var kill=new Signal("kill","minecraft:zombie",Set.of("minecraft:undead"));
        assertFalse(kill.matchesCriterion(MONK,"unarmed_kill","*"));
        var spell=kill.asUnarmedCast();
        assertTrue(spell.matchesCriterion(MONK,"unarmed_kill","#minecraft:undead"));
        assertFalse(spell.matchesCriterion(MONK,"unarmed_kill","minecraft:skeleton"));
        assertFalse(spell.matchesCriterion("tyr_progression:hunter","unarmed_kill","*"));
        assertTrue(spell.matches("kill","*"));
        assertFalse(spell.matches("unarmed_kill","*"));
    }

    @Test void spellMiningPreservesOriginalBlockAndOnlyAliasesMining(){
        var spell=new Signal("block_break","minecraft:stone",Set.of()).asUnarmedCast();
        assertTrue(spell.matchesCriterion(MONK,"barehand_block_break","minecraft:stone"));
        assertFalse(spell.matchesCriterion(MONK,"barehand_block_break","minecraft:obsidian"));
        assertFalse(spell.matchesCriterion(MONK,"unarmed_kill","*"));
        assertTrue(spell.matches("block_break","*"));
        assertFalse(spell.matches("barehand_block_break","*"));
    }
}
