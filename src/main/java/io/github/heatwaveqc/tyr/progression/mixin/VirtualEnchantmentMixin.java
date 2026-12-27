package io.github.heatwaveqc.tyr.progression.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.heatwaveqc.tyr.progression.runtime.NativeLootBonuses;
import io.github.heatwaveqc.tyr.progression.runtime.PrimalRunes;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import net.minecraft.world.item.enchantment.Enchantment;
import io.github.heatwaveqc.tyr.progression.foundation.PhysicalMasteryMath;
import io.github.heatwaveqc.tyr.progression.runtime.ActiveEffects;
import io.github.heatwaveqc.tyr.progression.runtime.ApothicTechniques;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import io.github.heatwaveqc.tyr.progression.runtime.NewbieMode;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Supply earned levels at the native calculation without changing equipped items. */
@Mixin(EnchantmentHelper.class)
public abstract class VirtualEnchantmentMixin {
    @ModifyVariable(method="modifyDamage(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;F)F",
            at=@At("HEAD"),argsOnly=true,ordinal=0)
    private static ItemStack tyr$judgment(ItemStack stack, ServerLevel level, ItemStack weapon,
                                           Entity target, DamageSource source, float amount) {
        return PrimalRunes.weapon(stack,target,source,false);
    }

    @ModifyVariable(method="doPostAttackEffectsWithItemSource(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/item/ItemStack;)V",
            at=@At("HEAD"),argsOnly=true,ordinal=0)
    private static ItemStack tyr$afterHit(ItemStack stack, ServerLevel level, Entity target,
                                          DamageSource source, ItemStack weapon) {
        return PrimalRunes.weapon(stack,target,source,true);
    }

    @Inject(method="doPostAttackEffectsWithItemSource",at=@At("RETURN"))
    private static void tyr$react(ServerLevel level, Entity victim, DamageSource source, ItemStack weapon, CallbackInfo callback) {
        ApothicTechniques.defend(level,victim,source);
    }

    @ModifyReturnValue(method="getEnchantmentLevel", at=@At("RETURN"))
    private static int tyr$effectiveLooting(int level, Holder<Enchantment> enchantment, LivingEntity attacker) {
        return NativeLootBonuses.weaponLevel(level,enchantment,attacker);
    }

    @Inject(method="getDamageProtection",at=@At("RETURN"),cancellable=true)
    private static void tmm$protection(ServerLevel level,LivingEntity entity,DamageSource source,CallbackInfoReturnable<Float> cir){
        if(!(entity instanceof ServerPlayer p)||!p.isAlive()||p.isCreative()||p.isSpectator()
            ||p instanceof net.neoforged.neoforge.common.util.FakePlayer||NewbieMode.isNewbie(p)
            ||source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))return;
        double earned=0;
        for(var a:ActiveEffects.type(p,"virtual_protection"))
            earned+=Math.max(0,a.effect().amountPerRank()*a.rank());
        earned=PrimalRunes.protection(p,source,earned);
        if(earned>0)cir.setReturnValue(PhysicalMasteryMath.protection(cir.getReturnValue(),PhysicalMasteryMath.earnedProtection(earned,apothicProtectionSupported())));
    }
    /** Pinned 2.11.0 native LivingEntityMixin passes raw EPF to ALCombatRules:
     * shred, then pierce, then reduction. Do not apply a second reduction. */
    private static boolean apothicProtectionSupported(){
        return net.neoforged.fml.ModList.get().getModContainerById("apothic_attributes")
            .filter(c->c.getModInfo().getVersion().toString().equals("2.11.0")).isPresent();
    }
}
