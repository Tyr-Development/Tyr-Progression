package io.github.heatwaveqc.tyr.progression.mxp.hooks;

import io.github.heatwaveqc.tyr.progression.foundation.RootsResourceMath;
import io.github.heatwaveqc.tyr.progression.network.RootsResourceNetwork;
import io.github.heatwaveqc.tyr.progression.runtime.MagicSkillRuntime;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;

/** Native attachment remains the single source of truth. Staff skills adjust the native cast inputs. */
public final class RootsResourceSkills {
    private RootsResourceSkills(){}
    public static final String SOURCE="rootsclassic:terra";
    // Roots 1.5.10 registers a non-serialized attachment. Track ownership per live attachment,
    // not in player NBT; weak keys release old entities after respawn/disconnect.
    private static final Map<Object,Float> OWNED=Collections.synchronizedMap(new WeakHashMap<>());
    public static boolean supported(){
        return ModList.get().getModContainerById("rootsclassic")
            .filter(c->c.getModInfo().getVersion().toString().equals("1.21.1-1.5.10")).isPresent();
    }
    /** Both 1.5.10 staffs require remaining < 71988 within a 72000 tick use. */
    public static int charge(net.minecraft.world.entity.LivingEntity player) {
        return supported()?1+NativeSpellTiming.strictCastThreshold(player,SOURCE,12):13;
    }
    public static double potency(Object component,net.minecraft.world.entity.Entity caster,double nativeValue){
        if(!supported())return nativeValue;
        double bonus=caster instanceof ServerPlayer p
            ?MagicSkillRuntime.contribution(p,"magic_potency",SOURCE,4):0;
        return RootsResourceMath.potency(nativeValue,bonus,
            component.getClass().getName().equals("elucent.rootsclassic.component.components.ComponentLilac"));
    }
    public static void regen(LivingEntity entity,Object attachment,float target,Consumer<Float> nativeSet){
        if(!(entity instanceof ServerPlayer p)||!supported()){nativeSet.accept(target);return;}
        Object m=MxpReflect.call(attachment,"getMaxMana"),v=MxpReflect.call(attachment,"getMana");
        if(!(m instanceof Float max)||!(v instanceof Float current)){nativeSet.accept(target);return;}
        float previous=OWNED.getOrDefault(attachment,0f);
        double cap=MagicSkillRuntime.contribution(p,"magic_resource_capacity",SOURCE,RootsResourceMath.CAPACITY_LIMIT);
        double recovery=MagicSkillRuntime.contribution(p,"magic_resource_recovery",SOURCE,RootsResourceMath.RECOVERY_LIMIT);
        var plan=RootsResourceMath.regen(max,current,target,previous,cap,recovery);
        if(plan==null){OWNED.remove(attachment);nativeSet.accept(target);return;}
        if(plan.maximum()!=max){
            MxpReflect.call(attachment,"setMaxMana",plan.maximum());
            if(!Float.valueOf(plan.maximum()).equals(MxpReflect.call(attachment,"getMaxMana"))){
                nativeSet.accept(target);return;
            }
        }
        if(plan.owned())OWNED.put(attachment,plan.maximum());else OWNED.remove(attachment);
        nativeSet.accept(plan.current());
        if(plan.current()>current && MxpReflect.call(attachment,"getMana") instanceof Float stored)
            io.github.heatwaveqc.tyr.progression.runtime.MonkTraining.units(p,"recovery",stored-current);
        // Native client predicts independently; send actual server snapshot for active modifiers,
        // cap removal, and periodic baseline after entity replacement. No client-to-server writer.
        if(cap>0||recovery>0||previous>0||p.tickCount%20==0){
            Object accepted=MxpReflect.call(attachment,"getMana");
            if(accepted instanceof Float actual)
                RootsResourceNetwork.send(p,actual,plan.maximum());
        }
    }
    public static void accept(Player p,float current,float maximum){
        if(p==null||!p.level().isClientSide||!supported()||!RootsResourceNetwork.valid(current,maximum))return;
        try{
            Object field=MxpReflect.field(Class.forName("elucent.rootsclassic.attachment.RootsAttachments"),"MANA");
            if(!(field instanceof java.util.function.Supplier<?> supplier))return;
            Object attachment=MxpReflect.call(p,"getData",supplier.get());
            if(attachment==null)return;
            MxpReflect.call(attachment,"setMaxMana",maximum);
            if(Float.valueOf(maximum).equals(MxpReflect.call(attachment,"getMaxMana")))
                MxpReflect.call(attachment,"setMana",current);
        }catch(ClassNotFoundException|RuntimeException|LinkageError ignored){/* optional provider */}
    }
}
