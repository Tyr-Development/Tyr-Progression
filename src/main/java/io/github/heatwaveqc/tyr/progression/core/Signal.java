package io.github.heatwaveqc.tyr.progression.core;

import java.util.Set;

/** Exact event identity + server-resolved tag membership, never client-provided. */
public record Signal(String event, String target, Set<String> tags, java.util.UUID subject, int units, boolean unarmedCast,
                     boolean unclassifiedOpponent) {
    public Signal(String event,String target,Set<String> tags,java.util.UUID subject,int units,boolean unarmedCast){
        this(event,target,tags,subject,units,unarmedCast,false);
    }
    public Signal(String event,String target,Set<String> tags,java.util.UUID subject,int units){
        this(event,target,tags,subject,units,false);
    }
    public Signal asUnarmedCast(){return new Signal(event,target,tags,subject,units,true,unclassifiedOpponent);}

    private static final Set<String> STYLES=Set.of("tyr_progression:classic/force",
        "tyr_progression:classic/precision","tyr_progression:classic/chaos");

    /** Mark only the original kill. Never synthesize tags or a second reward event. */
    public Signal unclassifiedPractice(){
        if(!event.equals("kill")||tags.stream().anyMatch(STYLES::contains))return this;
        return new Signal(event,target,tags,subject,units,unarmedCast,true);
    }

    boolean fallback(String path,String kind){
        return unclassifiedOpponent && event.equals("kill") && path.equals("tyr_progression:monk")
            && (kind.equals("kill")||kind.equals("unarmed_kill"));
    }

    boolean styleThird(String path,String kind,String selector){
        return fallback(path,kind) && selector.startsWith("#") && STYLES.contains(selector.substring(1));
    }

    /** Only ordinary Monk criteria see the alias. Reward sources still match one native event. */
    public boolean matchesCriterion(String path,String kind,String selector){
        if(fallback(path,kind) && selector.equals("#tyr_progression:classic/hostiles")
                && !tags.contains("tyr_progression:classic/hostiles"))return true;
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
