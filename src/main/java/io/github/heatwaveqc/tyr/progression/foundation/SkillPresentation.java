package io.github.heatwaveqc.tyr.progression.foundation;

import io.github.heatwaveqc.tyr.progression.core.BaselinePaths;
import java.util.*;

/** Presentation-only decisions. Never grants ownership or purchase eligibility. */
public final class SkillPresentation {
    private SkillPresentation() {}
    public enum State {
        UNTOUCHED(0xFF303030, 0xFFA5A5A5),
        LOCKED(0xFF292632, 0xFF827D90),
        AVAILABLE(0xFF234937, 0xFF78CA93),
        IN_PROGRESS(0xFF203C57, 0xFF81B9EF),
        MASTERED(0xFF51401F, 0xFFF1CF71),
        OWNED_BLOCKED(0xFF414B5D, 0xFFCBD5E1),
        DORMANT(0xFF303030, 0xFF969696);

        public final int fill, accent;
        State(int fill, int accent) {
            this.fill = fill;
            this.accent = accent;
        }
    }
    /** Availability and suspension are badges, independent of earned challenge color. */
    public static State challenge(boolean started, boolean complete) {
        return complete ? State.MASTERED : started ? State.IN_PROGRESS : State.UNTOUCHED;
    }
    public static final String HUB = "hub";
    public static final String CLASSIC = "classic";

    public static String page(String requested, boolean graduated, Collection<String> unlocked) {
        if (!graduated || requested.isEmpty() || CLASSIC.equals(requested)) return CLASSIC;
        return unlocked.contains(requested) ? requested : HUB;
    }

    public static State state(int owned,int maximum,boolean buyable,boolean dormant){
        return dormant ? State.DORMANT : state(owned,maximum,buyable);
    }
    public static State state(int owned,int maximum,boolean buyable){
        if(maximum>0&&owned>=maximum)return State.MASTERED;
        if(owned>0)return buyable?State.IN_PROGRESS:State.OWNED_BLOCKED;
        return buyable?State.AVAILABLE:State.LOCKED;
    }
    /** Only server-projected active paths may be selected; empty is an explicit empty view. */
    public static String activePath(List<String> active,String requested){
        return active.contains(requested)?requested:active.isEmpty()?"":active.getFirst();
    }
    /** Only a general open restores the preference. Dormant trees may still be viewable. */
    public static String activePath(List<String> visible,String requested,String remembered){
        if(!requested.isEmpty())return activePath(visible,requested);
        return visible.contains(remembered)?remembered:activePath(visible,BaselinePaths.CORE);
    }
    public record Choice(String id,String group,int owned,List<String> required,List<String> alternatives) {}
    /** Hide only unowned nodes excluded by a committed choice and its strictly impossible descendants. */
    public static Set<String> hiddenChoices(List<Choice> nodes){
        var selected=new HashMap<String,Set<String>>();
        for(var node:nodes)if(!node.group().isEmpty()&&node.owned()>0)
            selected.computeIfAbsent(node.group(),k->new HashSet<>()).add(node.id());
        var hidden=new HashSet<String>();
        for(var node:nodes)if(node.owned()==0&&selected.containsKey(node.group())
            &&!selected.get(node.group()).contains(node.id()))hidden.add(node.id());
        boolean changed;
        do {
            changed=false;
            for(var node:nodes)if(node.owned()==0&&!hidden.contains(node.id())
                &&(node.required().stream().anyMatch(hidden::contains)
                ||!node.alternatives().isEmpty()&&node.alternatives().stream().allMatch(hidden::contains)))
                changed|=hidden.add(node.id());
        }while(changed);
        return Set.copyOf(hidden);
    }
}
