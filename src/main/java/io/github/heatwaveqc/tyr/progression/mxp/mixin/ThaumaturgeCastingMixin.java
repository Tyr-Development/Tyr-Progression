package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MagicCostPolicy;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.NativeSpellTiming;
import io.github.heatwaveqc.tyr.progression.runtime.MagicSkillRuntime;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** Thaumaturge 1.1.1. Use the same centivis rounding and aspect split at
 * instant admission and actual settlement. Never modify ambient aura. */
@Pseudo
@Mixin(targets="com.leclowndu93150.thaumaturge.content.spell.casting.SpellCasting",remap=false)
abstract class ThaumaturgeCastingMixin {
    @WrapOperation(method="use",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Player;startUsingItem(Lnet/minecraft/world/InteractionHand;)V"),require=0,remap=false)
    private static void tyr$start(Player p,net.minecraft.world.InteractionHand hand,Operation<Void> original){
        if(!io.github.heatwaveqc.tyr.progression.runtime.NativeWandFocus.start(p))original.call(p,hand);
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Player;stopUsingItem()V"),require=0,remap=false)
    private static void tyr$stop(Player p,Operation<Void> original){
        if(!io.github.heatwaveqc.tyr.progression.runtime.NativeWandFocus.stop(p))original.call(p);
    }
    @Unique private static boolean tyr$supported(Player actor) {
        return actor instanceof ServerPlayer && ModList.get().getModContainerById("thaumaturge")
            .filter(mod->"1.1.1".equals(mod.getModInfo().getVersion().toString())).isPresent();
    }

    @WrapOperation(method="affordable",at=@At(value="INVOKE",
        target="Lcom/leclowndu93150/thaumaturge/content/spell/item/FocusItems;visSplit(Lcom/leclowndu93150/thaumaturge/api/spell/SpellSummary;FLnet/minecraft/core/HolderLookup$Provider;)Ljava/util/Map;"),require=0,remap=false)
    private static Map<?,?> tyr$preview(@Coerce Object summary,float scale,HolderLookup.Provider registries,
                                         Operation<Map<?,?>> original,Player actor){
        if (tyr$supported(actor) && MxpReflect.call(summary,"vis") instanceof Number n) {
            float vis=n.floatValue();
            int price=Math.round(vis*scale*100f);
            if(price>0 && Float.isFinite(vis)){
                int reduced=MagicCostPolicy.quote((ServerPlayer)actor,"thaumaturge:focus",price);
                if(reduced!=price)scale=reduced/(100f*vis);
            }
        }
        return original.call(summary,scale,registries);
    }

    @ModifyExpressionValue(method="cast",at=@At(value="INVOKE",target="Ljava/lang/Math;round(F)I"),require=0,allow=1,remap=false)
    private static int tyr$vis(int centivis,Player actor) {
        return centivis>0 && tyr$supported(actor)
            ? MagicCostPolicy.quote((ServerPlayer)actor,"thaumaturge:focus",centivis) : centivis;
    }

    @ModifyExpressionValue(method="cast",at=@At(value="INVOKE",
        target="Lcom/leclowndu93150/thaumaturge/api/spell/event/SpellCastEvent$Pre;power()F"),require=0,allow=1,remap=false)
    private static float tyr$power(float power,Player actor) {
        return tyr$supported(actor) ? (float)MagicSkillRuntime.potency((ServerPlayer)actor,"thaumaturge:focus",power,4) : power;
    }

    @WrapMethod(method="startCooldown",require=0,remap=false)
    private static void tyr$cooldown(Player actor,ItemStack wand,int ticks,Operation<Void> original) {
        original.call(actor,wand,tyr$supported(actor) ? NativeSpellTiming.cooldown(actor,"thaumaturge:focus",ticks) : ticks);
    }
}
