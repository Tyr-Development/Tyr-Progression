package io.github.heatwaveqc.tyr.progression;

import io.github.heatwaveqc.tyr.progression.core.ProgressionMath;
import io.github.heatwaveqc.tyr.progression.core.RankFeedback;
import io.github.heatwaveqc.tyr.progression.data.ChannelConfig;
import io.github.heatwaveqc.tyr.progression.model.Definition;
import io.github.heatwaveqc.tyr.progression.state.Track;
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

    @Test void binaryOnlyShowsActualCompletion(){
        var pending=START.withCounter(ProgressionMath.counterKey("test:binary",0),1);
        assertTrue(RankFeedback.changed(PATH,START,pending,INDEX).isEmpty());
        assertTrue(RankFeedback.changed(PATH,START,pending.complete("test:binary"),INDEX).isEmpty());
        var done=pending.complete("test:binary").withSkill("test:form",1,0);
        assertTrue(RankFeedback.changed(PATH,START,done,INDEX).getFirst().complete());
    }
}
