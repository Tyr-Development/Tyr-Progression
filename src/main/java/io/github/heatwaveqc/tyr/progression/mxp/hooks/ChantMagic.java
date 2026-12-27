package io.github.heatwaveqc.tyr.progression.mxp.hooks;

import io.github.heatwaveqc.tyr.library.compat.NeoForgeProviderVersions;
import io.github.heatwaveqc.tyr.library.compat.ProviderVersions;
import io.github.heatwaveqc.tyr.progression.runtime.MagicSkillRuntime;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Native personal effects only. Leave transformations, conversions, commands,
 * altar rewards, word knowledge, durability and item targets alone. */
public final class ChantMagic {
    private ChantMagic(){}
    private static final String CHANT="eidolon_repraised:chant";
    private static final class Versions {
        static final ProviderVersions MODS=ProviderVersions.from(NeoForgeProviderVersions.runtime());
        static final boolean EIDOLON=MODS.exact("eidolon_repraised","0.5.0.8");
        static final boolean SCRIPTOR=MODS.exact("scriptor","2.0.14-1.21.1");
    }
    static boolean personal(String name){
        return switch(name){
            case "alexthw.eidolon_repraised.common.spell.FrostSpell",
                "alexthw.eidolon_repraised.common.spell.HealSpell",
                "alexthw.eidolon_repraised.common.spell.FireTouchSpell",
                "alexthw.eidolon_repraised.common.spell.LightSpell",
                "alexthw.eidolon_repraised.common.spell.WaterSpell" -> true;
            default -> false;
        };
    }
    public static int cost(Object spell,Player player,int amount){
        return amount>0 && player instanceof ServerPlayer p && Versions.EIDOLON && personal(spell.getClass().getName())
            ? MagicCostPolicy.quote(p,CHANT,amount) : amount;
    }
    public static int delay(Object spell,Player player,int ticks){
        return ticks>0 && player instanceof ServerPlayer p && Versions.EIDOLON && personal(spell.getClass().getName())
            ? (int)MagicSkillRuntime.castingTime(p,CHANT,ticks,.95) : ticks;
    }
    public static float heal(Player player,float amount){
        return player instanceof ServerPlayer p && Versions.EIDOLON
            ? (float)MagicSkillRuntime.potency(p,"eidolon_repraised:heal",amount,4) : amount;
    }
    // SpellbookHelper and Artifact pass a SpellbookTargetable, whose
    // ItemTargetable superclass passes the actual player to EntityTargetable.
    static boolean playerCarrier(String name){
        return switch(name){
            case "com.ssblur.scriptor.helpers.targetable.EntityTargetable",
                "com.ssblur.scriptor.helpers.targetable.ItemTargetable",
                "com.ssblur.scriptor.helpers.targetable.SpellbookTargetable" -> true;
            default -> false;
        };
    }
    public static float written(Object caster,float amount){
        if(!Versions.SCRIPTOR || caster==null || !playerCarrier(caster.getClass().getName()))return amount;
        return MxpReflect.call(caster,"getTargetEntity") instanceof ServerPlayer p
            ? (float)MagicSkillRuntime.potency(p,"scriptor:personal_spell",amount,4) : amount;
    }
}
