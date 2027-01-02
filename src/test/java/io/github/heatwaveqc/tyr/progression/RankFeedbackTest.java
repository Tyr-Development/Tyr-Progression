package io.github.heatwaveqc.tyr.progression;

import io.github.heatwaveqc.tyr.progression.core.ProgressionMath;
import io.github.heatwaveqc.tyr.progression.core.RankFeedback;
import io.github.heatwaveqc.tyr.progression.data.ChannelConfig;
import io.github.heatwaveqc.tyr.progression.model.Definition;
import io.github.heatwaveqc.tyr.progression.state.Track;
import io.github.heatwaveqc.tyr.progression.core.Signal;
import io.github.heatwaveqc.tyr.progression.core.SkillChallenges;
import java.util.Set;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RankFeedbackTest {
    private static Definition.Milestone deed(String id,int count){
        return new Definition.Milestone(id,List.of(new Definition.Criterion("block_break","minecraft:stone",count)),List.of(),0,0);
    }
    private static final Definition.Path PATH=new Definition.Path("test:path","",List.of(0L),0,List.of(),
        List.of(deed("test:one",5),deed("test:two",10),deed("test:binary",1)),List.of());
    private static final Map<String,List<String>> INDEX=RankFeedback.index(new ChannelConfig(Map.of(),Map.of(),Map.of(),Map.of(
        new ChannelConfig.SkillKey(PATH.id(),"test:speed"),List.of("test:one","test:two"),
        new ChannelConfig.SkillKey(PATH.id(),"test:power"),List.of("test:one"),
        new ChannelConfig.SkillKey(PATH.id(),"test:form"),List.of("test:binary"))));
    private static final Track START=Track.empty().joinedAtRankOne(0);

    @Test void simultaneousAdvancesCompletionAndNextRank(){
        String first=ProgressionMath.counterKey("test:one",0),second=ProgressionMath.counterKey("test:two",0);
        var partial=START.withCounter(first,4);
        var rows=RankFeedback.changed(PATH,START,partial,INDEX);
        assertEquals(List.of("test:power","test:speed"),rows.stream().map(RankFeedback.Advance::skill).toList());
        assertTrue(rows.stream().allMatch(r->r.current()==4&&r.required()==5&&r.rank()==1&&!r.complete()));
        var earned=partial.withCounter(first,5).complete("test:one").withSkill("test:power",1,0).withSkill("test:speed",1,0);
        var full=RankFeedback.changed(PATH,partial,earned,INDEX);
        assertEquals(2,full.size());
        assertTrue(full.stream().allMatch(r->r.complete()&&r.rank()==1));
        assertEquals(List.of(new RankFeedback.Advance(PATH.id(),"test:speed",2,1,10)),
            RankFeedback.changed(PATH,earned,earned.withCounter(second,1),INDEX));
        assertTrue(RankFeedback.changed(PATH,earned,earned,INDEX).isEmpty());
        assertTrue(RankFeedback.changed(PATH,Track.empty(),earned,INDEX).isEmpty());
    }

    @Test void namedCombatChecklistCapsEachKindAndOnlyCelebratesAnEarnedRank(){
        var types=List.of("aerial","aqueous","arcane","earthen","eldritch","infernal","sacred","wicked");
        var criteria=types.stream().map(name->new Definition.Criterion("external",
            "tyr_progression:combat_spirit/"+name,5)).toList();
        var deed=new Definition.Milestone("test:one",criteria,List.of(),0,0);
        var path=new Definition.Path(PATH.id(),"",List.of(0L),0,List.of(),List.of(deed),List.of());
        var state=START;
        for(var c:criteria)
            state=ProgressionMath.collectMilestoneCriteria(path,state,
                new Signal("external",c.selector(),Set.of(),null,c==criteria.getLast()?4:12));
        var feedback=RankFeedback.changed(path,START,state,INDEX).getFirst();
        assertEquals(39,feedback.current());
        assertEquals(40,feedback.required());
        assertFalse(feedback.complete());
        var tooltip=new SkillChallenges(path,state,Set.of(),List.of()).describe(deed);
        for(var type:types)assertTrue(tooltip.contains(type+(type.equals("wicked")?" 4/5":" 5/5")),tooltip);
        assertFalse(tooltip.contains("umbral"));
        for(String unrelated:List.of("tyr_progression:combat_spirit/umbral","tyr_progression:malum_spirit_collection"))
            assertEquals(state,ProgressionMath.collectMilestoneCriteria(path,state,Signal.external(unrelated)));
        var last=Signal.external(criteria.getLast().selector());
        var full=ProgressionMath.collectMilestoneCriteria(path,state,last);
        assertTrue(RankFeedback.changed(path,state,full,INDEX).isEmpty());
        var earned=full.complete(deed.id()).withSkill("test:power",1,0);
        assertEquals(List.of(new RankFeedback.Advance(PATH.id(),"test:power",1,40,40)),
            RankFeedback.changed(path,state,earned,INDEX));
        var legacy=START.complete(deed.id()).withSkill("test:power",1,0);
        assertEquals(legacy,ProgressionMath.collectMilestoneCriteria(path,legacy,last));
        assertEquals(START.xp(),earned.xp());
    }

    @Test void fortunateHandsWeightsCappedCriteriaAndKeepsTooltipCounts(){
        var criteria=List.of(new Definition.Criterion("barehand_block_break","#c:ores",100),
            new Definition.Criterion("barehand_block_break","#test:precious",10));
        var deed=new Definition.Milestone("test:two",criteria,List.of("test:one"),0,0);
        var path=new Definition.Path(PATH.id(),"",List.of(0L),0,List.of(),List.of(deed),List.of());
        String ores=ProgressionMath.counterKey("test:two",0),rare=ProgressionMath.counterKey("test:two",1);
        var first=START.complete("test:one").withSkill("test:speed",1,0);
        var one=first.withCounter(ores,1);
        assertTrue(RankFeedback.changed(path,START,START.withCounter(ores,1),INDEX).isEmpty());
        assertEquals(50,RankFeedback.changed(path,first,one,INDEX).getFirst().current());
        var mixed=one.withCounter(ores,50).withCounter(rare,2);
        var row=RankFeedback.changed(path,one,mixed,INDEX).getFirst();
        assertTrue(row.percentage());
        assertEquals(2,row.rank());
        assertEquals(3500,row.current());
        assertEquals(10000,row.required());
        var tip=new SkillChallenges(path,mixed,Set.of(),List.of()).describe(deed);
        assertTrue(tip.contains("50/100")&&tip.contains("2/10"),tip);
        var capped=mixed.withCounter(ores,125);
        assertEquals(6000,RankFeedback.changed(path,mixed,capped,INDEX).getFirst().current());
        assertTrue(RankFeedback.changed(path,capped,capped.withCounter(ores,130),INDEX).isEmpty());
        var full=capped.withCounter(rare,10);
        assertTrue(RankFeedback.changed(path,capped,full,INDEX).isEmpty());
        assertTrue(RankFeedback.changed(path,full,full.complete(deed.id()).withSkill("test:speed",2,0),INDEX)
            .getFirst().complete());
    }

    @Test void fractionalPracticeDoesNotWaitForAWholeUnit(){
        String key=ProgressionMath.counterKey("test:one",0);
        var partial=START.withCounter(key+"/thirds",1);
        var row=RankFeedback.changed(PATH,START,partial,INDEX).getFirst();
        assertTrue(row.percentage());
        assertEquals(667,row.current());
        assertTrue(RankFeedback.changed(PATH,partial,START,INDEX).isEmpty());
    }

    @Test void swiftStepShowsOnlyTheCurrentIntervalAndKeepsSurplus() {
        var one=deed("test:one",8000);
        var two=new Definition.Milestone("test:two",deed("test:two",12000).criteria(),List.of(one.id()),0,0);
        var path=new Definition.Path(PATH.id(),"",List.of(0L),0,List.of(),List.of(one,two),List.of());
        String key=ProgressionMath.counterKey(two.id(),0);
        var ranks=List.of(one.id(),two.id());
        var state=START.complete(one.id()).withSkill("test:speed",1,0).withCounter(key,8000);
        assertTrue(new SkillChallenges(path,state,Set.of(),List.of(ranks)).practice(ranks,Map.of()).getFirst().contains("0/4000"));
        var partial=state.withCounter(key,9000);
        var bar=RankFeedback.changed(path,state,partial,INDEX).getFirst();
        assertEquals(1000,bar.current());
        assertEquals(4000,bar.required());
        assertTrue(new SkillChallenges(path,partial,Set.of(),List.of(ranks)).practice(ranks,Map.of()).getFirst().contains("1000/4000"));
        assertEquals(9000,partial.criterionCount(key));
        var thirds=state.withCounter(key+"/thirds",1);
        assertTrue(RankFeedback.changed(path,state,thirds,INDEX).getFirst().percentage());
        var full=partial.withCounter(key,12000).complete(two.id()).withSkill("test:speed",2,0);
        assertTrue(RankFeedback.changed(path,partial,full,INDEX).getFirst().complete());
        var other=new Definition.Milestone("test:two",List.of(new Definition.Criterion("block_break","test:ore",12000)),List.of(one.id()),0,0);
        var separate=new Definition.Path(PATH.id(),"",List.of(0L),0,List.of(),List.of(one,other),List.of());
        assertEquals(12000,RankFeedback.changed(separate,state,partial,INDEX).getFirst().required());
    }

    @Test void binaryOnlyShowsActualCompletion(){
        var pending=START.withCounter(ProgressionMath.counterKey("test:binary",0),1);
        assertTrue(RankFeedback.changed(PATH,START,pending,INDEX).isEmpty());
        assertTrue(RankFeedback.changed(PATH,START,pending.complete("test:binary"),INDEX).isEmpty());
        var done=pending.complete("test:binary").withSkill("test:form",1,0);
        assertTrue(RankFeedback.changed(PATH,START,done,INDEX).getFirst().complete());
    }
}
