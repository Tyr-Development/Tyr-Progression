package io.github.heatwaveqc.tyr.progression.runtime.forms;

import io.github.heatwaveqc.tyr.progression.foundation.Condition;
import io.github.heatwaveqc.tyr.progression.foundation.MagicSkillMath;
import io.github.heatwaveqc.tyr.progression.foundation.NativeAttackScope;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpPlayerPolicy;
import io.github.heatwaveqc.tyr.progression.runtime.ActiveEffects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.Level;
import io.github.heatwaveqc.tyr.progression.foundation.NativeProviderVersions;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import java.util.function.Supplier;

/** Only the DS secondary damage seams that omit the native ability
 * attribute. Ordinary direct DamageEffect and ProjectileDamageEffect already
 * scale natively; never intercept them again. */
public final class DragonSecondaryDamage {
    private DragonSecondaryDamage(){}
    private static final String ATTRIBUTE="dragonsurvival:dragon_ability_damage";
    private static final String EXPLOSION="dragon_ability_explosion";
    private static final NativeAttackScope SCOPE=new NativeAttackScope();

    private static double contribution(DamageSource source,Level world){
        if(!(source.getEntity() instanceof ServerPlayer p)||p.level()!=world||
            !MxpPlayerPolicy.eligible(p)||
            !ModList.get().getModContainerById("dragonsurvival")
                .filter(c->NativeProviderVersions.dragon(c.getModInfo().getVersion().toString())).isPresent()||
            ProviderFlags.nativeDragon(p)!=Condition.Result.PASS)return 0;
        double sum=0;
        for(var active:ActiveEffects.type(p,"attribute")){
            var effect=active.effect();
            if(ATTRIBUTE.equals(effect.attribute())&&"add_value".equalsIgnoreCase(effect.operation()))
                sum+=effect.amountPerRank()*active.rank();
        }
        // Only the configured skill's additional base contribution, not
        // gear/foreign attribute modifiers that never affected these seams.
        return MagicSkillMath.cap(sum,9);
    }
    public static float status(DamageSource source,Level world,float nativeDamage){
        return scale(nativeDamage,contribution(source,world));
    }
    public static <T> T explosion(DamageSource source,Level world,Supplier<T> action){
        return around(world,source,contribution(source,world),action);
    }
    public static void incoming(LivingIncomingDamageEvent event){
        if(event.isCanceled())return;
        double extra=scoped(event.getEntity().level(),event.getSource());
        if(extra>0)event.setAmount(scale(event.getAmount(),extra));
    }
    // The exact native DamageSource identity binds the blast. Other damage
    // from the same player/projectile or a nested blast does not inherit it.
    static <T> T around(Object world,Object source,double extra,Supplier<T> action){
        return SCOPE.around(EXPLOSION,MagicSkillMath.cap(extra,9),world,source,action);
    }
    static double scoped(Object world,Object source){
        Object value=SCOPE.owner(EXPLOSION,world,source);
        return value instanceof Double extra?extra:0;
    }
    static float scale(float nativeDamage,double extra){
        if(!Float.isFinite(nativeDamage)||nativeDamage<=0)return nativeDamage;
        return (float)Math.min(Float.MAX_VALUE,MagicSkillMath.increase(nativeDamage,extra,9));
    }
}
