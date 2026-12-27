package io.github.heatwaveqc.tyr.progression;

import io.github.heatwaveqc.tyr.progression.core.ProgressionMath;
import io.github.heatwaveqc.tyr.progression.core.SkillChallenges;
import io.github.heatwaveqc.tyr.progression.model.Definition;
import io.github.heatwaveqc.tyr.progression.model.Definition.Criterion;
import io.github.heatwaveqc.tyr.progression.model.Definition.Milestone;
import io.github.heatwaveqc.tyr.progression.state.Track;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SkillChallengesTest {
    private static final Criterion MATERIAL = new Criterion("offer_item", "test:scrap", 5);
    private static final Criterion BOOK = new Criterion("offer_book", "test:boon", 3);
    private static final Milestone FRONTIER = new Milestone("test:frontier", List.of(MATERIAL), List.of("test:mastery"), 0, 0);
    private static final Milestone BOON = new Milestone("test:boon", List.of(BOOK), List.of(FRONTIER.id()), 0, 0);

    private static Definition.Path path(List<Milestone> milestones) {
        return new Definition.Path("test:path", "", List.of(0L), 0, List.of(), milestones, List.of());
    }

    @Test void firstStyleThirdCountsBeforeAnyRankOrWholeKill() {
        var deed=new Milestone("test:style", List.of(new Criterion("unarmed_kill","test:mob",4)),List.of(),0,0);
        var path=path(List.of(deed));
        var ranks=List.of(deed.id());
        var fresh=ProgressionMath.join(path,Track.empty());
        var empty=new SkillChallenges(path,fresh,Set.of(),List.of(ranks));
        assertFalse(empty.started(ranks,deed));
        var partial=fresh.withCounter(ProgressionMath.counterKey(deed.id(),0)+"/thirds",1);
        var menu=new SkillChallenges(path,partial,Set.of(),List.of(ranks));
        assertTrue(menu.started(ranks,deed));
        assertTrue(menu.describe(deed).contains("1/3 of 4"));
        assertEquals("2 1/3 of 4",SkillChallenges.progressText(2,1,4));
        assertEquals("4/4",SkillChallenges.progressText(4,1,4));
    }

    @Test void onlyTheExactStackOrMatchingBookCanPay() {
        assertEquals(0, SkillChallenges.payment(MATERIAL, 4, true, 0));
        assertEquals(0, SkillChallenges.payment(MATERIAL, 64, false, 3));
        assertEquals(5, SkillChallenges.payment(MATERIAL, 5, true, 0));
        assertEquals(5, SkillChallenges.payment(MATERIAL, 64, true, 0));
        assertEquals(0, SkillChallenges.payment(BOOK, 1, true, 0));
        assertEquals(0, SkillChallenges.payment(BOOK, 1, false, 2));
        assertEquals(1, SkillChallenges.payment(BOOK, 1, false, 3));
        assertEquals(1, SkillChallenges.payment(BOOK, 2, false, 5));
    }

    @Test void unboundEarlierPaymentIsReachedOnlyAfterMasteryAndCannotBeReplayed() {
        var path = path(List.of(FRONTIER, BOON));
        var ranks = List.of(BOON.id());
        var joined = ProgressionMath.join(path, Track.empty());
        var novice = new SkillChallenges(path, joined, Set.of(), List.of(ranks));
        assertFalse(novice.payable(novice.next(ranks)));
        assertFalse(new SkillChallenges(path, Track.empty(), Set.of("test:mastery"), List.of(ranks)).payable(FRONTIER));
        var first = new SkillChallenges(path, joined.complete("test:mastery"), Set.of(), List.of(ranks));
        assertFalse(first.started(ranks,first.next(ranks)));
        assertEquals(FRONTIER, first.next(ranks));
        assertTrue(first.payable(FRONTIER));
        assertFalse(first.payable(BOON));
        var paid = new SkillChallenges(path, joined.complete(FRONTIER.id()), Set.of("test:mastery"), List.of(ranks));
        assertTrue(paid.started(ranks,paid.next(ranks)));
        assertFalse(paid.payable(FRONTIER));
        assertEquals(BOON, paid.next(ranks));
        assertTrue(paid.payable(BOON));
        var rejoined = new SkillChallenges(path, joined, Set.of(FRONTIER.id(), BOON.id()), List.of(ranks));
        assertNull(rejoined.next(ranks));
        assertFalse(rejoined.payable(BOON));
        assertThrows(IllegalArgumentException.class, () -> SkillChallenges.validate(
                new Milestone("test:dup", List.of(BOOK, MATERIAL), List.of(), 0, 0)));
        assertThrows(IllegalArgumentException.class, () -> SkillChallenges.validate(
                new Milestone("test:reward", List.of(BOOK), List.of(), 5, 0)));
        assertThrows(IllegalArgumentException.class, () -> SkillChallenges.validate(
                new Milestone("test:any", List.of(new Criterion("offer_item","*",1)), List.of(), 0, 0)));
    }

    @Test void aDifferentNodesPaymentCannotBeTriggeredFromItsDescendant() {
        var path = path(List.of(FRONTIER, BOON));
        var state = ProgressionMath.join(path, Track.empty()).complete("test:mastery");
        var first = List.of(FRONTIER.id());
        var second = List.of(BOON.id());
        var menu = new SkillChallenges(path, state, Set.of(), List.of(first, second));
        assertTrue(menu.payable(menu.next(first)));
        assertFalse(menu.payable(menu.next(second)));
        var opened = new SkillChallenges(path,state.complete(FRONTIER.id()),Set.of(),List.of(first,second));
        assertTrue(opened.payable(opened.next(second)));
        assertFalse(opened.started(second,opened.next(second)));
    }

    @Test void nextRankShowsActualTrainingProgressInALargeTree() {
        var rows = IntStream.range(0, 1000).mapToObj(i -> new Milestone("test:practice/" + i,
                List.of(new Criterion("unarmed_kill", "*", 10)), List.of(), 0, 0,
                "Frontier • Barehanded victories", true)).toList();
        var path = path(rows);
        var state = ProgressionMath.join(path, Track.empty())
                .withCounter(ProgressionMath.counterKey("test:practice/999", 0), 6);
        var challenges = new SkillChallenges(path, state, Set.copyOf(rows.subList(0, 999).stream().map(Milestone::id).toList()), List.of());
        var next = challenges.next(rows.subList(970, 1000).stream().map(Milestone::id).toList());
        assertEquals(rows.getLast(), next);
        assertTrue(challenges.started(List.of(next.id()),next));
        assertEquals(0,state.skillRank("test:practice"));
        assertFalse(challenges.payable(next));
        assertEquals("Frontier • Barehanded victories (6/10)", challenges.describe(next));
    }

    @Test void independentGoalsSurviveWhileLaterStepsWaitForTheirPrerequisite(){
        var lake=new Milestone("test:lake",List.of(new Criterion("external","test:swim",1)),
            List.of("test:gate"),0,0,"Swim",true);
        var gate=new Milestone("test:gate",List.of(new Criterion("external","test:join",1)),
            List.of(),0,0,"Join the guild",true);
        var gather=new Milestone("test:gather",List.of(new Criterion("block_break","#test:logs",10),
            new Criterion("block_break","minecraft:stone",5)),List.of(),0,0,"Gather",true);
        var build=new Milestone("test:build",List.of(new Criterion("external","test:home",1)),
            List.of(gather.id()),0,0,"Build",true);
        var path=path(List.of(lake,gate,gather,build));
        var ranks=List.of(lake.id(),gather.id(),build.id());
        var state=ProgressionMath.join(path,Track.empty())
            .withCounter(ProgressionMath.counterKey(gather.id(),0),6)
            .withCounter(ProgressionMath.counterKey(gather.id(),1),2);
        var hints=java.util.Map.of(lake.id(),"Cross the lake");
        var goals=new SkillChallenges(path,state,Set.of(),List.of(ranks)).practice(ranks,hints);
        assertEquals(2,goals.size());
        assertTrue(goals.stream().anyMatch(g->g.contains("Cross the lake")&&g.contains("Join the guild")&&!g.contains("0/1")));
        assertTrue(goals.stream().anyMatch(g->g.contains("6/10")&&g.contains("2/5")));
        var later=new SkillChallenges(path,state.complete(lake.id()),Set.of(gather.id()),List.of(ranks));
        assertEquals(List.of("Build"),later.practice(ranks,hints));
        assertTrue(new SkillChallenges(path,state,Set.copyOf(ranks),List.of(ranks)).practice(ranks,hints).isEmpty());
    }
}
