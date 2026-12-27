package io.github.heatwaveqc.tyr.progression.foundation;

/** Server-only mode values use lowercase paths. Preserve the block/tag distinction and nested IDs. */
public final class DivinationPolicy {
    public static final String OCCULT="occultism:divination_rod";
    public static final String AMETHYST="theurgy:amethyst_divination_rod";
    private DivinationPolicy(){}
    public static boolean valid(String id){
        return id.equals(OCCULT)||id.equals(AMETHYST)||id.matches("theurgy:divination_rod_t[1-4]")
            ||id.matches("theurgy:sulfur_attuned_divination_rod_(abundant|common|rare|precious)");
    }
    public static boolean fixed(String id){return id.equals(AMETHYST)||id.startsWith("theurgy:sulfur_attuned_divination_rod_");}
    public static String encode(String id){
        return (id.startsWith("#")?"t/"+id.substring(1):"b/"+id).replace(':','/');
    }
    public static String decode(String mode){
        if(!mode.startsWith("b/")&&!mode.startsWith("t/"))return "";
        return (mode.startsWith("t/")?"#":"")+mode.substring(2).replaceFirst("/",":");
    }
}
