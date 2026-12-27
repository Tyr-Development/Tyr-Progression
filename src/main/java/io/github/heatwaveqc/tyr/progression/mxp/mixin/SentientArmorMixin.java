package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.SentientPowers;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Limit virtual armor to these native handlers. Access to physical upgrades, socket
 * creation, flight, XP training, extraction and equipment changes stays untouched. */
@Pseudo
@Mixin(targets="com.breakinblocks.neovitae.common.sentient.SentientEventHandler",remap=false)
abstract class SentientArmorMixin {
    @WrapOperation(method={"onDamage","onExpPickup","onKnockback"},
        at=@At(value="INVOKE",target="Lcom/breakinblocks/neovitae/common/sentient/SentientHelper;hasFullSet(Lnet/minecraft/world/entity/player/Player;)Z"),
        require=0,remap=false)
    private static boolean tyr$set(Player player,Operation<Boolean> original) {
        return original.call(player) || SentientPowers.armor(player);
    }

    @WrapOperation(method="onDamage",
        at=@At(value="INVOKE",target="Lcom/breakinblocks/neovitae/common/sentient/SentientHelper;modifyDamageTaken(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/damagesource/DamageSource;F)F"),
        require=0,remap=false)
    private static float tyr$tough(Player p,DamageSource source,float value,Operation<Float> original) {
        return SentientPowers.adjust(p,"modifyDamageTaken",p,source,original.call(p,source,value));
    }

    @WrapOperation(method="onDamage",
        at=@At(value="INVOKE",target="Lcom/breakinblocks/neovitae/common/sentient/SentientHelper;modifyDamageDealt(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)F"),
        require=0,remap=false)
    private static float tyr$charge(Player p,LivingEntity victim,DamageSource source,float value,Operation<Float> original) {
        return SentientPowers.adjust(p,"modifyDamageDealt",victim,source,original.call(p,victim,source,value));
    }

    @WrapOperation(method="onKnockback",
        at=@At(value="INVOKE",target="Lcom/breakinblocks/neovitae/common/sentient/SentientHelper;modifyKnockback(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)F"),
        require=0,remap=false)
    private static float tyr$knockback(Player p,LivingEntity victim,DamageSource source,float value,Operation<Float> original) {
        return SentientPowers.adjust(p,"modifyKnockback",victim,source,original.call(p,victim,source,value));
    }

    @WrapOperation(method="onExpPickup",
        at=@At(value="INVOKE",target="Lcom/breakinblocks/neovitae/common/sentient/SentientHelper;modifyExperience(Lnet/minecraft/world/entity/player/Player;I)I"),
        require=0,remap=false)
    private static int tyr$experience(Player p,int value,Operation<Integer> original) {
        int nativeValue=original.call(p,value);
        float adjusted=SentientPowers.adjust(p,"modifyExperience",p,null,nativeValue);
        if (adjusted==nativeValue) return nativeValue;
        int whole=(int)adjusted;
        return whole<Integer.MAX_VALUE && p.getRandom().nextFloat()<adjusted-whole ? whole+1 : whole;
    }
}
