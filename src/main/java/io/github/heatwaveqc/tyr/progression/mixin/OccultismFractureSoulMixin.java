package io.github.heatwaveqc.tyr.progression.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpPlayerPolicy;
import io.github.heatwaveqc.tyr.progression.runtime.ActiveEffects;
import io.github.heatwaveqc.tyr.progression.runtime.NewbieMode;
import io.github.heatwaveqc.tyr.progression.runtime.SoulHarvestRuntime;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Supply only the missing weapon level. Occultism retains its deny list, chance and shard creation. */
@Pseudo
@Mixin(targets="com.klikli_dev.occultism.handlers.LootEventHandler",remap=false)
public abstract class OccultismFractureSoulMixin {
    @ModifyExpressionValue(method="handleCapturing", at=@At(value="INVOKE",
        target="Lnet/minecraft/world/item/ItemStack;getEnchantmentLevel(Lnet/minecraft/core/Holder;)I"),
        require=0, remap=false)
    private static int tyr$fractureSoul(int level, LivingDropsEvent event) {
        var source=event.getSource();
        if(level!=0 || !(source.getEntity() instanceof ServerPlayer player)
            || source.getDirectEntity()!=player || !source.is(DamageTypes.PLAYER_ATTACK)
            || !player.getMainHandItem().isEmpty() || !MxpPlayerPolicy.eligible(player)
            || NewbieMode.isNewbie(player) || !SoulHarvestRuntime.supported("occultism","1.227.0")) return level;
        int earned=0;
        for(var active:ActiveEffects.type(player,"fracture_soul")) earned=Math.max(earned,active.rank());
        return Math.min(5,earned);
    }
}
