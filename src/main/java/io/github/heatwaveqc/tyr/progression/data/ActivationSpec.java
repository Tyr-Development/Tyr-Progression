package io.github.heatwaveqc.tyr.progression.data;
import com.google.gson.JsonObject;
import java.util.Set;

/** Optional activation for an owned skill, not a separate detachable power. */
public record ActivationSpec(String mode,int durationTicks,int cooldownTicks,int jawrBloodCost,double jawrHealOnActivation,String exclusiveGroup,boolean defaultOn) {
    public ActivationSpec(String mode,int durationTicks,int cooldownTicks,int cost,double heal,String group){
        this(mode,durationTicks,cooldownTicks,cost,heal,group,false);
    }
    public ActivationSpec(String mode,int durationTicks,int cooldownTicks,int jawrBloodCost,double jawrHealOnActivation){this(mode,durationTicks,cooldownTicks,jawrBloodCost,jawrHealOnActivation,"");}
    public ActivationSpec(String mode,int durationTicks,int cooldownTicks,int jawrBloodCost){this(mode,durationTicks,cooldownTicks,jawrBloodCost,0);}
    public ActivationSpec(String mode,int durationTicks,int cooldownTicks){this(mode,durationTicks,cooldownTicks,0);}
    public ActivationSpec {
        if(exclusiveGroup==null || !exclusiveGroup.isEmpty() && (!exclusiveGroup.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
            || exclusiveGroup.length()>128 || !mode.equals("toggle") || cooldownTicks!=0 || jawrBloodCost!=0 || jawrHealOnActivation!=0))
            throw new IllegalArgumentException("Exclusive activation group requires a free, cooldown-free toggle and namespaced ID");
        if(defaultOn&&(!mode.equals("toggle")||!exclusiveGroup.isEmpty()))
            throw new IllegalArgumentException("Default on requires a standalone toggle");
        if(!Set.of("toggle","timed").contains(mode)||durationTicks<0||durationTicks>72000||cooldownTicks<0||cooldownTicks>72000
            ||mode.equals("timed")&&durationTicks<1||mode.equals("toggle")&&durationTicks!=0
            ||jawrBloodCost<0||jawrBloodCost>1_000_000||jawrBloodCost>0&&!mode.equals("timed")
            ||!Double.isFinite(jawrHealOnActivation)||jawrHealOnActivation<0||jawrHealOnActivation>100||jawrHealOnActivation>0&&jawrBloodCost<=0)
            throw new IllegalArgumentException("Invalid activation spec");
    }
    public static ActivationSpec read(JsonObject skill){
        if(!skill.has("activation"))return null;
        var j=skill.getAsJsonObject("activation");
        for(var key:j.keySet())if(!Set.of("mode","duration_ticks","cooldown_ticks","jawr_blood_cost","jawr_heal_on_activation","exclusive_group","default_on").contains(key))
            throw new IllegalArgumentException("Unsupported activation field "+key);
        var initial=j.get("default_on");
        if(initial!=null&&(!initial.isJsonPrimitive()||!initial.getAsJsonPrimitive().isBoolean()))
            throw new IllegalArgumentException("default_on must be a boolean");
        boolean defaultOn=initial!=null&&initial.getAsBoolean();
        // Session effects and start hooks must still require an explicit activation.
        if(defaultOn&&(!skill.has("effects")||skill.getAsJsonArray("effects").asList().stream()
                .anyMatch(e->!passiveDefault(e.getAsJsonObject()))))
            throw new IllegalArgumentException("Default on requires passive effects");
        return new ActivationSpec(j.get("mode").getAsString(),j.has("duration_ticks")?j.get("duration_ticks").getAsInt():0,
            j.has("cooldown_ticks")?j.get("cooldown_ticks").getAsInt():0,
            j.has("jawr_blood_cost")?j.get("jawr_blood_cost").getAsBigDecimal().intValueExact():0,
            j.has("jawr_heal_on_activation")?j.get("jawr_heal_on_activation").getAsDouble():0,
            j.has("exclusive_group")?j.get("exclusive_group").getAsString():"",defaultOn);
    }
    private static boolean passiveDefault(JsonObject effect) {
        return switch (effect.get("type").getAsString()) {
            case "attribute", "purification" -> true;
            case "path_power" -> effect.has("params") && effect.getAsJsonObject("params").has("power")
                && "scholar/field_notes".equals(effect.getAsJsonObject("params").get("power").getAsString());
            default -> false;
        };
    }
    /** Applied only when there is no saved preference. An explicit off survives reload. */
    public State selection(String saved){
        return saved==null&&defaultOn?new State(Long.MAX_VALUE,0):State.decode(saved);
    }
    /** A group has one selection, not one independently enabled flag per member. */
    public static String toggleSelection(String selected,String member) {
        if(member==null||member.isBlank()||member.equals("off"))
            throw new IllegalArgumentException("Invalid toggle member");
        return member.equals(selected)?"off":member;
    }
    /** Toggle selection is a saved preference, except for runtime-session effects.
     * A dormant preference never confers eligibility or grants a rank.
     */
    public boolean persistentSelection(boolean sessionBoundEffect) {
        return mode.equals("toggle")&&!sessionBoundEffect;
    }
    public boolean shouldStop(State state,long now,boolean eligible,boolean respawning,boolean sessionBoundEffect) {
        return state.until()!=0&&(!state.active(now)||
            !persistentSelection(sessionBoundEffect)&&(respawning||!eligible));
    }
    public record State(long until,long ready){
        public State {if(until<0||ready<0)throw new IllegalArgumentException("Invalid activation state");}
        public static State empty(){return new State(0,0);}
        public boolean active(long now){return until==Long.MAX_VALUE||until>now;}
        public State stop(){return new State(0,ready);}
        public State request(ActivationSpec spec,long now){
            if(active(now))return spec.mode.equals("toggle")?stop():this;
            if(now<ready)return this;
            long end=spec.mode.equals("toggle")?Long.MAX_VALUE:Math.addExact(now,spec.durationTicks);
            return new State(end,Math.addExact(spec.mode.equals("timed")?end:now,spec.cooldownTicks));
        }
        public String encode(){return until+"/"+ready;}
        public static State decode(String raw){
            if(raw==null)return empty();
            try{var parts=raw.split("/",-1);if(parts.length!=2)return empty();
                return new State(Long.parseLong(parts[0]),Long.parseLong(parts[1]));}
            catch(RuntimeException bad){return empty();}
        }
    }
}
