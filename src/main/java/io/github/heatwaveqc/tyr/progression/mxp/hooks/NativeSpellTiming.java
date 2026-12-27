package io.github.heatwaveqc.tyr.progression.mxp.hooks;

import io.github.heatwaveqc.tyr.progression.foundation.NativeTimingMath;
import io.github.heatwaveqc.tyr.progression.data.MagicActionIdentity;
import io.github.heatwaveqc.tyr.progression.runtime.MagicSkillRuntime;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.fml.ModList;
import java.util.function.Supplier;

/** Only exact native spell admission/timer sites may call these helpers. */
public final class NativeSpellTiming {
    private NativeSpellTiming(){}
    public static int cooldown(Entity player,String source,int ticks){
        return player instanceof ServerPlayer p?(int)MagicSkillRuntime.cooldown(p,source,ticks,NativeTimingMath.LIMIT):ticks;
    }
    public static int strictCastThreshold(Entity player,String source,int threshold){
        if(!(player instanceof ServerPlayer p))return threshold;
        return NativeTimingMath.strictThreshold(threshold,MagicSkillRuntime.contribution(
            p,"magic_cast_time_reduction",source,NativeTimingMath.LIMIT));
    }
    private static boolean ironSupported(){
        return ModList.get().getModContainerById("irons_spellbooks")
            .filter(c->NativeTimingMath.supportedIron(c.getModInfo().getVersion().toString())).isPresent();
    }
    private static MagicActionIdentity ironIdentity(Object spell){
        // The same actual registry school and spell identity as existing magnitude/receipt hooks.
        return NativeMagicIdentity.iron(spell,MagicActionIdentity.Evidence.NATIVE_EFFECT_ACCEPTED);
    }
    public static int ironWindup(Object spell,Entity actor,int ticks){
        if(!(actor instanceof ServerPlayer p)||ticks<=0||!ironSupported())return ticks;
        Object type=MxpReflect.call(spell,"getCastType");
        if(!(type instanceof Enum<?> cast)||!"LONG".equals(cast.name()))return ticks;
        double rate=MagicSkillRuntime.contribution(p,"magic_cast_time_reduction","irons_spellbooks:spell",
            NativeTimingMath.LIMIT,ironIdentity(spell));
        return NativeTimingMath.ironWindup(ticks,cast.name(),rate);
    }
    public static int ironCooldown(Object spell,Entity actor,int ticks){
        if(!(actor instanceof ServerPlayer p)||ticks<=0||!ironSupported())return ticks;
        double rate=MagicSkillRuntime.contribution(p,"magic_cooldown_reduction","irons_spellbooks:spell",
            NativeTimingMath.LIMIT,ironIdentity(spell));
        return NativeTimingMath.cooldown(ticks,rate);
    }
    public static int goetyCooldown(Object spell,Entity actor,net.minecraft.world.item.ItemStack wand,int ticks){
        if(!(actor instanceof ServerPlayer p)||ticks<=0||wand.isEmpty()||
            !ModList.get().getModContainerById("goety")
                .filter(c->c.getModInfo().getVersion().toString().equals("3.2.3")).isPresent())return ticks;
        double rate=MagicSkillRuntime.contribution(p,"magic_cooldown_reduction","goety:spell",
            NativeTimingMath.LIMIT,NativeMagicIdentity.goety(spell,wand));
        return NativeTimingMath.cooldown(ticks,rate);
    }
    /** Only a source-audited charging preparation with no elapsed-dependent native callbacks.
     * Keep the actual native focus and all payment/channel timing unchanged. */
    public static int goetyChargePreparation(Object spell,Entity actor,net.minecraft.world.item.ItemStack wand,int ticks){
        if(!(actor instanceof ServerPlayer p)||!p.isAlive()||p.getServer()==null||
            !p.getServer().isSameThread()||ticks<=0||wand.isEmpty()||spell==null||
            !NativeTimingMath.goetyChargeSupported(spell.getClass().getName())||
            !ModList.get().getModContainerById("goety")
                .filter(c->c.getModInfo().getVersion().toString().equals("3.2.3")).isPresent())return ticks;
        // An event replacement may have a different preparation/stop contract.
        if(MxpReflect.call(wand.getItem(),"getSpell",wand)!=spell)return ticks;
        var identity=NativeMagicIdentity.goety(spell,wand);
        double rate=MagicSkillRuntime.contribution(p,"magic_cast_time_reduction","goety:spell",
            NativeTimingMath.LIMIT,identity);
        return NativeTimingMath.goetyChargePreparation(ticks,spell.getClass().getName(),rate);
    }
    public static int confluxChant(Object spell,Entity actor,int ticks){
        if(!(actor instanceof ServerPlayer p)||ticks<=0||
            !ModList.get().getModContainerById("ars_conflux")
                .filter(c->c.getModInfo().getVersion().toString().equals("0.1.56")).isPresent())return ticks;
        double rate=MagicSkillRuntime.contribution(p,"magic_cast_time_reduction","ars_nouveau:spell",
            NativeTimingMath.LIMIT,NativeMagicIdentity.arsSpell(spell,MagicActionIdentity.Evidence.NATIVE_EFFECT_ACCEPTED));
        return NativeTimingMath.cooldown(ticks,rate);
    }
    /** Result-specific cooldown only, while Conflux exposes the actual native Ars context.
     * Never infer a spell from the actor, a cooldown key or an earlier active attempt. */
    public static long confluxResultCooldown(Entity actor,long ticks){
        if(!(actor instanceof ServerPlayer p)||ticks<=0||
            !ModList.get().getModContainerById("ars_conflux")
                .filter(c->c.getModInfo().getVersion().toString().equals("0.1.56")).isPresent())return ticks;
        try{
            String contexts="dev.arsconflux.api.context.CastContexts";
            Object frame=MxpReflect.staticCall(contexts,"current");
            if(frame==null||MxpReflect.call(frame,"caster")!=p||MxpReflect.call(frame,"executor")!=p||
                MxpReflect.call(frame,"damageOwner")!=p)return ticks;
            Object ars=MxpReflect.call(frame,"ars");
            if(ars==null||MxpReflect.staticCall("dev.arsconflux.api.glyph.ArsSpellAccess","caster",ars)!=p||
                !Boolean.FALSE.equals(MxpReflect.staticCall(contexts,"isReflected",ars)))return ticks;
            var identity=NativeMagicIdentity.arsSpell(MxpReflect.call(ars,"getSpell"),
                MagicActionIdentity.Evidence.NATIVE_EFFECT_ACCEPTED);
            if(identity==null||identity.actions().isEmpty())return ticks;
            double rate=MagicSkillRuntime.contribution(p,"magic_cooldown_reduction","ars_nouveau:spell",
                NativeTimingMath.LIMIT,identity);
            return NativeTimingMath.cooldown(ticks,rate);
        }catch(RuntimeException|LinkageError unavailable){return ticks;}
    }
    private static final ThreadLocal<ServerPlayer> SCRIPTOR=new ThreadLocal<>();
    public static <T> T scriptorScope(Object actor,Supplier<T> action){
        ServerPlayer previous=SCRIPTOR.get();
        if(actor instanceof ServerPlayer p)SCRIPTOR.set(p);else SCRIPTOR.remove();
        try{return action.get();}finally{if(previous==null)SCRIPTOR.remove();else SCRIPTOR.set(previous);}
    }
    public static long scriptorCost(Entity actor,long raw){
        if(!(actor instanceof ServerPlayer p)||SCRIPTOR.get()!=p||ModList.get().isLoaded("scriptor_mana"))return raw;
        long divisor=1;
        for(var effect:p.getActiveEffects()){
            var key=BuiltInRegistries.MOB_EFFECT.getKey(effect.getEffect().value());
            if(key!=null&&key.toString().equals("scriptor:silver_tongue")){
                divisor=(long)effect.getAmplifier()+2;
                break;
            }
        }
        return NativeTimingMath.scriptorCost(raw,divisor,MagicSkillRuntime.contribution(
            p,"magic_cooldown_reduction","scriptor:personal_spell",NativeTimingMath.LIMIT));
    }
}
