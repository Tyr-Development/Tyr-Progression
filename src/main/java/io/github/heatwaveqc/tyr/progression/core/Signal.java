package io.github.heatwaveqc.tyr.progression.core;

import java.util.Set;

/** Exact event identity + server-resolved tag membership, never client-provided. */
public record Signal(String event, String target, Set<String> tags, java.util.UUID subject, int units, boolean unarmedCast) {
    public Signal(String event,String target,Set<String> tags,java.util.UUID subject,int units){
        this(event,target,tags,subject,units,false);
    }
    public Signal asUnarmedCast(){return new Signal(event,target,tags,subject,units,true);}

    /** Only ordinary Monk criteria see the alias. Reward sources still match one native event. */
    public boolean matchesCriterion(String path,String kind,String selector){
        if(unarmedCast && "tyr_progression:monk".equals(path)
            && ((event.equals("kill") && kind.equals("unarmed_kill"))
             || (event.equals("block_break") && kind.equals("barehand_block_break"))))kind=event;
        return matches(kind,selector);
    }

    public Signal(String event,String target,Set<String> tags,java.util.UUID subject){this(event,target,tags,subject,1);}
    public static Signal training(String id,int amount){
        if(amount<=0)throw new IllegalArgumentException("Training requires positive units");
        return new Signal("external","tyr_progression:practice/"+id,Set.of(),null,amount);
    }
    public Signal(String event,String target,Set<String> tags){this(event,target,tags,null);}
    public Signal { tags = Set.copyOf(tags); }
    public static Signal external(String id) { return new Signal("external",id,Set.of()); }
    public boolean matches(String kind, String selector) {
        if (!event.equals(kind)) return false;
        if ("*".equals(selector)) return true;
        return selector.startsWith("#")
            ? tags.contains(selector.substring(1))
            : target.equals(selector);
    }
}
