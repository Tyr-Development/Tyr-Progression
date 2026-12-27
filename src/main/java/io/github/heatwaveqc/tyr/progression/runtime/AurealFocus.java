package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.foundation.IntrinsicCasting;
import io.github.heatwaveqc.tyr.progression.foundation.MagicSkillMath;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Forbidden & Arcanus 2.6.1. The same physical release owns affordability,
 * projectile creation and consumption for the retained Magic Wand. */
public final class AurealFocus implements IntrinsicCasting.Adapter<ServerPlayer> {
    private static final String SKILL=IntrinsicFocus.ROOT+"aureal_focus";
    private static final String SPELL="forbidden_arcanus:magic_wand";
    private static final ResourceLocation WAND=ResourceLocation.parse(SPELL);
    private static final ResourceLocation COST=ResourceLocation.parse("forbidden_arcanus:aureal_cost");
    private static final Map<ServerPlayer,Channel> ACTIVE=new WeakHashMap<>();
    private record Channel(int start, ResourceLocation dimension, ItemStack wand) {}
    private static final boolean SUPPORTED=ModList.get().getModContainerById("forbidden_arcanus")
        .filter(c->"2.6.1".equals(c.getModInfo().getVersion().toString())).isPresent();

    AurealFocus() { NeoForge.EVENT_BUS.addListener(AurealFocus::tick); }
    @Override public String id(){return SKILL;}
    @Override public boolean supports(IntrinsicCasting.Input input){return input==IntrinsicCasting.Input.DEDICATED_KEY;}
    @Override public boolean available(ServerPlayer player){return SUPPORTED && BuiltInRegistries.ITEM.containsKey(WAND);}
    static boolean busy(ServerPlayer p){return ACTIVE.containsKey(p);}

    @Override public boolean initiate(ServerPlayer p, IntrinsicCasting.Input input){
        var wand=BuiltInRegistries.ITEM.get(WAND);
        if(!wand.isEnabled(p.level().enabledFeatures()) || p.getCooldowns().isOnCooldown(wand))return false;
        var stack=new ItemStack(wand);
        if(!Boolean.TRUE.equals(MxpReflect.staticCall("com.stal111.forbidden_arcanus.common.essence.EssenceHelper",
                "hasEnoughAureal",p.level(),p,quote(p,stack))))return false;
        ACTIVE.put(p,new Channel(p.tickCount,p.level().dimension().location(),stack));
        return true;
    }

    private static void tick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer p))return;
        var ch=ACTIVE.get(p);
        if(ch==null)return;
        int elapsed=p.tickCount-ch.start();
        var stack=ch.wand();
        if(!p.isAlive() || p.isUsingItem() || p.isSleeping() || p.containerMenu!=p.inventoryMenu
                || !p.level().dimension().location().equals(ch.dimension()) || elapsed<0 || elapsed>30
                || !p.getMainHandItem().isEmpty() || p.getCooldowns().isOnCooldown(stack.getItem())
                || PathPowers.rank(p,"monk/aureal_focus")<1){
            ACTIVE.remove(p);
        }else if(elapsed>=ticks(p)){
            ACTIVE.remove(p);
            stack.getItem().releaseUsing(stack,p.level(),p,stack.getUseDuration(p)-elapsed);
        }
    }

    public static int ticks(LivingEntity actor){
        if(!SUPPORTED)return 30;
        return actor instanceof ServerPlayer p ? (int)MagicSkillRuntime.castingTime(p,SPELL,30,.95)
                : ClientPowerSnapshot.aurealTicks(actor);
    }
    public static float damage(ServerPlayer owner,float amount){
        return SUPPORTED ? (float)MagicSkillRuntime.potency(owner,SPELL,amount,9) : amount;
    }

    /** Quote a temporary copy only. Never edit the inventory or global cost component. */
    @SuppressWarnings("unchecked")
    public static ItemStack quote(LivingEntity actor,ItemStack stack){
        if(!SUPPORTED || !(actor instanceof ServerPlayer p))return stack;
        double rate=MagicSkillRuntime.contribution(p,"magic_cost_discount",SPELL,.95);
        if(rate<=0)return stack;
        var type=(DataComponentType<Object>)BuiltInRegistries.DATA_COMPONENT_TYPE.get(COST);
        if(type==null)return stack;
        Object cost=stack.get(type);
        if(cost==null || !(MxpReflect.call(cost,"value") instanceof Integer raw))return stack;
        int reduced=(int)MagicSkillMath.reduce(raw,rate,.95);
        if(reduced==raw)return stack;
        try {
            var copy=stack.copy();
            copy.set(type,cost.getClass().getConstructor(int.class).newInstance(reduced));
            return copy;
        }catch(ReflectiveOperationException failure){return stack;}
    }
}
