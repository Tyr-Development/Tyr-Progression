package io.github.heatwaveqc.tyr.progression.foundation;

import io.github.heatwaveqc.tyr.progression.model.Definition;
import java.util.Map;
import java.util.Set;

/** Configurable boolean entitlement; only separately verified native offensive attacks may be named. */
public final class SoulHarvestPolicy {
    private SoulHarvestPolicy(){}
    public static final String MALUM="malum_soul_harvest", EIDOLON="eidolon_soul_harvest";
    public static final String ARTHANA="arthana_soul_harvest";
    /** This release handles spectral dust in the item's lethal hit callback. */
    public static boolean arthanaSupported(String version){
        return "0.5.42".equals(version)||"0.5.42+mc1.21.1".equals(version);
    }
    public static final String SERVANT="lich_servant_soul_harvest";
    /** Separate automatic, ranked entitlement; native player fist/spell rules remain boolean. */
    public static void validateServant(Definition.Effect e){
        double chance=e.amountPerRank();
        if(!Double.isFinite(chance)||chance<=0||chance>.5||!e.attribute().isEmpty()||
            !e.weapon().isEmpty()||!e.damageTag().isEmpty()||e.emptyHand()||e.unarmored()||!e.params().isEmpty())
            throw new IllegalArgumentException("Servant harvest requires a positive chance and optional servant selector");
    }
    public static double servantChance(double chance){
        return Double.isFinite(chance)?Math.max(0,Math.min(.5,chance)):0;
    }
    public static boolean servantRoll(double chance,double random){
        return Double.isFinite(random)&&random>=0&&random<servantChance(chance);
    }
    public static final Set<String> SPIRITS=Set.of("malum:aerial_spirit","malum:aqueous_spirit","malum:arcane_spirit",
        "malum:earthen_spirit","malum:eldritch_spirit","malum:infernal_spirit","malum:sacred_spirit","malum:umbral_spirit","malum:wicked_spirit");
    public static final String COMBAT="tyr_progression:combat_spirit/";
    public static String combatSignal(String item){
        if(!SPIRITS.contains(item)||item.equals("malum:umbral_spirit"))return "";
        return COMBAT+item.substring("malum:".length(),item.length()-"_spirit".length());
    }
    // In a mixed ground stack count unverified items first. Replaying the
    // same remaining quantity cannot spend the same units a second time.
    public static int transferred(int pending,int before,int remaining){
        return Math.max(0,Math.min(pending,before)-Math.max(0,remaining));
    }
    private static final Map<String,String> SPELLS=Map.of(
        "com.Polarice3.Goety.common.magic.spells.necromancy.KillingSpell","goety:killing_focus",
        "com.Polarice3.Goety.common.magic.spells.necromancy.LeechingSpell","goety:leeching_focus");
    public static String nativeSpell(String exactClass){return exactClass==null?null:SPELLS.get(exactClass);}
    public static boolean collection(Map<String,Integer> counts){
        return SPIRITS.stream().allMatch(id->counts.getOrDefault(id,0)>=5);
    }
    private static Set<String> spells(Map<String,String> p){
        String raw=p.getOrDefault("spells","");
        if(raw.isEmpty())return Set.of();
        var ids=new java.util.HashSet<String>();
        for(String id:raw.split(",",-1))if(!SPELLS.containsValue(id)||!ids.add(id))
            throw new IllegalArgumentException("Unsupported/duplicate soul-harvest spell "+id);
        return Set.copyOf(ids);
    }
    public static void validate(Definition.Effect e){
        var p=e.params();
        if(e.amountPerRank()!=1||!e.selector().isEmpty()||!e.attribute().isEmpty()||!e.weapon().isEmpty()||
            !e.damageTag().isEmpty()||e.emptyHand()||e.unarmored()||
            !Set.of("attack_mode","spells").containsAll(p.keySet()))
            throw new IllegalArgumentException("Soul harvesting is a boolean native entitlement");
        String mode=p.get("attack_mode");
        if(ARTHANA.equals(e.type())&&!"fist".equals(mode))
            throw new IllegalArgumentException("An intrinsic Arthana requires a direct fist kill");
        var spells=spells(p);
        if(!("fist".equals(mode)&&spells.isEmpty()||"spell".equals(mode)&&!spells.isEmpty()))
            throw new IllegalArgumentException("Soul harvest needs exact fists or a verified spell allowlist");
    }
    public static boolean matches(Map<String,String> params,boolean fist,String spell){
        return "fist".equals(params.get("attack_mode"))?fist:
            "spell".equals(params.get("attack_mode"))&&spell!=null&&spells(params).contains(spell);
    }
}
