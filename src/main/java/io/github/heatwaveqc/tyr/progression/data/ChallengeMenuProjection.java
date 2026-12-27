package io.github.heatwaveqc.tyr.progression.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.heatwaveqc.tyr.progression.core.ProgressionMath;
import io.github.heatwaveqc.tyr.progression.model.Definition;
import io.github.heatwaveqc.tyr.progression.state.Track;
import java.util.*;

/** Read-only projection of configured challenge lanes, real criteria and earned receipts. */
public final class ChallengeMenuProjection {
    private ChallengeMenuProjection(){}
    /** Display incomplete goals and shared counters directly on the skill they unlock. */
    public static List<String> practice(Definition.Path path,Track track,List<String> receipts){
        return new io.github.heatwaveqc.tyr.progression.core.SkillChallenges(path,track,Set.of(),List.of())
            .practice(receipts,Map.of());
    }
    public static JsonArray project(Definition.Path path,Track track,List<ChallengeHudSpec.Lane> lanes){
        var result=new JsonArray();
        if(!track.joined()||lanes.isEmpty())return result;
        var current=ProgressionMath.projectCompletionAliases(path,track);
        var milestones=new HashMap<String,Definition.Milestone>();
        path.milestones().forEach(m->milestones.put(m.id(),m));
        for(var lane:lanes){
            if(lane.menuSide().isEmpty())continue;
            var group=new JsonObject();
            group.addProperty("id",lane.id());group.addProperty("title",lane.title().text());
            group.addProperty("title_key",lane.title().key());group.addProperty("side",lane.menuSide());
            var entries=new JsonArray();
            for(var objective:lane.objectives()){
                var m=milestones.get(objective.milestone());
                if(m==null)continue;
                boolean done=current.completed(m.id());
                boolean ready=current.milestones().containsAll(m.after());
                var row=new JsonObject();
                row.addProperty("id",m.id());row.addProperty("title",m.title().isBlank()?m.id():m.title());
                row.addProperty("status",done?"complete":ready?"active":"locked");
                var after=new JsonArray();for(String id:m.after())after.add(id);row.add("after",after);
                boolean started=false;
                var criteria=new JsonArray();
                for(int i=0;i<m.criteria().size();i++){
                    var criterion=m.criteria().get(i);var text=objective.criteria().get(i);
                    var item=new JsonObject();
                    item.addProperty("text",text.text());item.addProperty("key",text.key());
                    item.addProperty("goal",criterion.count());
                    String key=ProgressionMath.counterKey(m.id(),i);
                    int value=done?criterion.count():Math.min(criterion.count(),current.criterionCount(key));
                    int thirds=done?0:current.criterionCount(key+"/thirds");
                    item.addProperty("current",value);
                    if(thirds>0)item.addProperty("fraction",io.github.heatwaveqc.tyr.progression.core.SkillChallenges
                            .progressText(value,thirds,criterion.count()));
                    started |= value>0 || thirds>0;
                    criteria.add(item);
                }
                row.addProperty("started",started);
                row.add("criteria",criteria);row.addProperty("xp",m.xp());row.addProperty("points",m.points());
                row.addProperty("fixed_xp",m.fixedRewardXp());row.addProperty("fixed_system",m.fixedRewardSystem());
                entries.add(row);
            }
            if(!entries.isEmpty()){group.add("entries",entries);result.add(group);}
        }
        return result;
    }
}
