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
        var result=new ArrayList<String>();
        for(String id:receipts){
            if(track.completed(id))continue;
            var m=path.milestones().stream().filter(row->row.id().equals(id)).findFirst().orElse(null);
            if(m==null)continue;
            var progress=new StringJoiner(", ");
            for(int i=0;i<m.criteria().size();i++){
                var c=m.criteria().get(i);
                int current=track.criterionCount(ProgressionMath.counterKey(id,i));
                String name=c.selector().equals("*")?c.event():c.selector();
                name=name.substring(Math.max(name.lastIndexOf('/'),name.lastIndexOf(':'))+1).replace('_',' ');
                progress.add((m.criteria().size()>1?name+" ":"")+Math.min(current,c.count())+"/"+c.count());
            }
            String wait=m.after().stream().filter(key->!track.completed(key))
                .flatMap(key->path.milestones().stream().filter(prior->prior.id().equals(key)))
                .map(Definition.Milestone::title).collect(java.util.stream.Collectors.joining(", "));
            result.add(m.title()+" ("+progress+")"+(wait.isEmpty()?"":" after "+wait));
        }
        return result;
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
                var criteria=new JsonArray();
                for(int i=0;i<m.criteria().size();i++){
                    var criterion=m.criteria().get(i);var text=objective.criteria().get(i);
                    var item=new JsonObject();
                    item.addProperty("text",text.text());item.addProperty("key",text.key());
                    item.addProperty("goal",criterion.count());
                    item.addProperty("current",done?criterion.count():Math.min(criterion.count(),current.criterionCount(ProgressionMath.counterKey(m.id(),i))));
                    criteria.add(item);
                }
                row.add("criteria",criteria);row.addProperty("xp",m.xp());row.addProperty("points",m.points());
                row.addProperty("fixed_xp",m.fixedRewardXp());row.addProperty("fixed_system",m.fixedRewardSystem());
                entries.add(row);
            }
            if(!entries.isEmpty()){group.add("entries",entries);result.add(group);}
        }
        return result;
    }
}
