package io.github.heatwaveqc.tyr.progression.core;

import io.github.heatwaveqc.tyr.progression.model.Definition;
import io.github.heatwaveqc.tyr.progression.model.Definition.Milestone;
import io.github.heatwaveqc.tyr.progression.state.Track;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Per-menu projection of unfinished rank deeds, including explicit, single-stack sacrifices. */
public final class SkillChallenges {
    private final Map<String,Milestone> deeds = new HashMap<>();
    private final Set<String> done;
    private final Set<String> bound = new HashSet<>();
    private final Track state;

    public SkillChallenges(Definition.Path path, Track state, Set<String> achievements, Collection<List<String>> bindings) {
        this.state = state;
        done = new HashSet<>(state.milestones());
        done.addAll(achievements);
        bindings.forEach(bound::addAll);
        for (var deed : path.milestones()) deeds.put(deed.id(), deed);
    }

    public static boolean isOffering(String event) {
        return event.equals("offer_consolidation") || event.equals("offer_item") || event.equals("offer_book");
    }

    /** A price is never a passive observation or a source of currency. */
    public static void validate(Milestone deed) {
        for (var cost : deed.criteria()) {
            if (!isOffering(cost.event())) continue;
            boolean book = cost.event().equals("offer_book");
            if (deed.criteria().size() != 1 || deed.xp() != 0 || deed.points() != 0 || deed.fixedRewardXp() != 0
                    || cost.selector().equals("*") || book && cost.selector().startsWith("#")
                    || cost.count() < 1 || cost.count() > (book ? 255 : 99) || deed.id().length() > 128)
                throw new IllegalArgumentException("Invalid offering challenge " + deed.id());
        }
    }

    /** Follow unfinished prerequisite payments, e.g. each band of a two-band initiation.
     * Never skip across an unfinished ordinary trial to consume a later payment. */
    public Milestone next(List<String> ranks) {
        for (String id : ranks) {
            if (done.contains(id)) continue;
            var deed = deeds.get(id);
            if (deed == null) continue;
            while (!done.containsAll(deed.after())) {
                var parent = deed.after().stream().filter(key -> !done.contains(key)).findFirst().orElseThrow();
                var earlier = deeds.get(parent);
                if (earlier == null || bound.contains(parent) || !isOffering(earlier.criteria().getFirst().event())) break;
                deed = earlier;
            }
            return deed;
        }
        return null;
    }

    /** Count a paid installment, never the completed prerequisite of another skill. */
    public boolean started(List<String> ranks, Milestone next) {
        for (String id : ranks) {
            if (done.contains(id)) return true;
            var deed = deeds.get(id);
            if (deed == null) continue;
            for (int i = 0; i < deed.criteria().size(); i++) {
                String key = ProgressionMath.counterKey(id,i);
                if (state.criterionCount(key) > 0 || state.criterionCount(key+"/thirds") > 0) return true;
            }
        }
        // next() already followed any unbound installments. A bound parent unlocks
        // this skill but represents work on its own node.
        if (next != null && isOffering(next.criteria().getFirst().event())) {
            for (String parent : next.after()) {
                var part = deeds.get(parent);
                if (part != null && !bound.contains(parent) && done.contains(parent)
                        && isOffering(part.criteria().getFirst().event())) return true;
            }
        }
        return false;
    }

    public boolean prerequisitesMet(Milestone deed) { return done.containsAll(deed.after()); }

    public boolean payable(Milestone deed) {
        return state.joined() && deed != null && isOffering(deed.criteria().getFirst().event())
                && !done.contains(deed.id()) && prerequisitesMet(deed);
    }

    /** Item count or minimum stored enchantment level. A book always costs exactly one. */
    public static int payment(Definition.Criterion cost, int heldCount, boolean itemMatches, int bookLevel) {
        return switch (cost.event()) {
            case "offer_item" -> itemMatches && heldCount >= cost.count() ? cost.count() : 0;
            case "offer_book" -> heldCount > 0 && bookLevel >= cost.count() ? 1 : 0;
            default -> 0;
        };
    }

    private static String label(String id) {
        return id.substring(Math.max(id.lastIndexOf('/'),id.lastIndexOf(':'))+1).replace('_',' ');
    }

    /** One route per independent reward. Later steps wait for earlier ranks on the same skill. */
    public List<String> practice(List<String> ranks, Map<String,String> instructions) {
        var goals=new java.util.ArrayList<String>();
        for(String id:ranks){
            var deed=deeds.get(id);
            if(deed==null||done.contains(id))continue;
            if(deed.after().stream().anyMatch(prior->ranks.contains(prior)&&!done.contains(prior)))continue;
            goals.add(goal(deed,instructions.get(id),ranks));
        }
        return goals;
    }

    /** Show committed fractional style practice even before the first whole point. */
    public static String progressText(int current,int thirds,int goal) {
        int whole=Math.min(current,goal);
        if (whole>=goal || thirds==0) return whole+"/"+goal;
        return (whole==0?"":whole+" ")+thirds+"/3 of "+goal;
    }

    /** Only a linked earlier rank of this skill can supply a cumulative baseline.
     * Strict-order counters start collecting after their prerequisite. */
    static int baseline(Milestone deed,Definition.Criterion current,
            java.util.function.Function<String,Milestone> prior) {
        if(deed.strictOrder() || current.count()==1 || isOffering(current.event()))return 0;
        int floor=0;
        for(String id:deed.after()){
            var parent=prior.apply(id);
            if(parent==null || parent.strictOrder())continue;
            for(var c:parent.criteria())
                if(c.event().equals(current.event()) && c.selector().equals(current.selector())
                    && c.purchasedSlot().equals(current.purchasedSlot()) && c.count()<current.count())
                    floor=Math.max(floor,c.count());
        }
        return floor;
    }

    private String goal(Milestone deed,String instruction,List<String> ranks) {
        var first=deed.criteria().getFirst();
        String title=deed.title().isBlank()?label(first.event())+" "+label(first.selector()):deed.title();
        if(instruction==null&&deed.criteria().size()==1&&!first.selector().equals("*")){
            String target=label(first.selector());
            instruction=switch(first.event()){
                case "unarmed_kill" -> "Defeat "+target+" unarmed";
                case "strict_fist_victory" -> "Win with fists alone against "+target;
                case "barehand_block_break" -> "Break "+target+" barehanded";
                default -> null;
            };
        }
        if(instruction!=null&&!instruction.equals(title))title+=" — "+instruction;
        var progress=new java.util.StringJoiner(" and ");
        boolean multiple=deed.criteria().size()>1;
        for(int i=0;i<deed.criteria().size();i++){
            var c=deed.criteria().get(i);
            String key=ProgressionMath.counterKey(deed.id(),i);
            int thirds=state.criterionCount(key+"/thirds");
            if(!multiple&&c.count()==1&&thirds==0)continue;
            int base=baseline(deed,c,id->ranks.contains(id)?deeds.get(id):null);
            int raw=state.criterionCount(key);
            int current=Math.max(0,raw-base);
            if(raw<base)thirds=0;
            String name=c.selector().equals("*")?label(c.event()):label(c.selector());
            if(multiple&&!c.selector().equals("*")&&deed.criteria().stream().anyMatch(other->other.selector().equals(c.selector())&&!other.event().equals(c.event())))
                name=label(c.event())+" "+name;
            progress.add((multiple?name+" ":"")+progressText(current,thirds,c.count()-base));
        }
        if(progress.length()>0)title+=" ("+progress+")";
        var wait=new java.util.StringJoiner(" and ");
        for(String id:deed.after()){
            var parent=deeds.get(id);
            if(!done.contains(id))wait.add(parent==null||parent.title().isBlank()?label(id):parent.title());
        }
        return wait.length()==0?title:title+" — requires "+wait;
    }

    public String describe(Milestone deed) {
        var first=deed.criteria().getFirst();
        if(!isOffering(first.event()))return goal(deed,null,List.of());
        for(String id:deed.after()){
            var prerequisite=deeds.get(id);
            if(!done.contains(id)&&prerequisite!=null&&!prerequisite.title().isBlank())
                return "Requires "+prerequisite.title();
        }
        if(first.event().equals("offer_consolidation"))return "Pay vanilla XP for the next rank";
        return first.event().equals("offer_book")
            ? "Main hand • Book level "+first.count()+"+ • "+label(first.selector())
            : "Main hand • "+first.count()+" × "+label(first.selector())
                +(first.purchasedSlot().isEmpty()?"":" • Permanently lose one purchased "+first.purchasedSlot()+" slot");
    }
}
