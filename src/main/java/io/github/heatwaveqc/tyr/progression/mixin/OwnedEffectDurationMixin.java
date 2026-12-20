package io.github.heatwaveqc.tyr.progression.mixin;
import io.github.heatwaveqc.tyr.progression.data.MechanicalSpec;
import io.github.heatwaveqc.tyr.progression.runtime.EffectRuntime;
import io.github.heatwaveqc.tyr.progression.runtime.NewbieMode;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import io.github.heatwaveqc.tyr.progression.runtime.paths.grove.GrovePaths;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
/** Copy incoming finite effects once before native applicability and merge.
 * Combine receiver policy and directly attributed caster bonuses against native duration.
 * Never extend queued hidden-effect chains.
 */
@Mixin(LivingEntity.class)
public abstract class OwnedEffectDurationMixin {
    @ModifyVariable(method="addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private MobEffectInstance tmm$adjust(MobEffectInstance input,MobEffectInstance original,Entity source){
        if(input.getDuration()<=1
            ||((MobEffectDurationAccess)(Object)input).tmm$getHiddenEffect()!=null)return input;
        MobEffectCategory category=input.getEffect().value().getCategory();
        if(category!=MobEffectCategory.HARMFUL&&category!=MobEffectCategory.BENEFICIAL)return input;
        var recipient=(LivingEntity)(Object)this;
        double caster=category==MobEffectCategory.BENEFICIAL && source instanceof ServerPlayer owner
            ? GrovePaths.helpfulDuration(owner,recipient) : 0;
        double rate=0;
        if(recipient instanceof ServerPlayer p && !p.isCreative() && !p.isSpectator() && !NewbieMode.isNewbie(p)){
            String id=BuiltInRegistries.MOB_EFFECT.getKey(input.getEffect().value()).toString();
            for(var a:EffectRuntime.active(p)){
                var fx=a.effect();
                if(category==MobEffectCategory.HARMFUL&&fx.type().equals("status_duration_reduction")&&fx.selector().equals(id))
                    rate+=MechanicalSpec.scaled(fx.amountPerRank(),a.rank(),0.95);
                else if(category==MobEffectCategory.HARMFUL&&fx.type().equals("path_power")
                    &&"vampire/pale_resilience".equals(fx.params().get("power")))
                    rate+=.08*a.rank();
                else if(category==MobEffectCategory.HARMFUL&&fx.type().equals("path_power")
                    &&"bare_zerker/hex_shatter".equals(fx.params().get("power"))
                    &&input.getEffect().is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.MOB_EFFECT,
                        net.minecraft.resources.ResourceLocation.parse("tyr_progression:spell_only"))))
                    rate+=.10*a.rank();
                else if(category==MobEffectCategory.BENEFICIAL&&fx.type().equals("beneficial_duration_bonus")
                    &&(fx.selector().isEmpty()||fx.selector().equals("*")||fx.selector().equals(id)))
                    rate+=MechanicalSpec.scaled(fx.amountPerRank(),a.rank(),0.95);
            }
        }
        if(rate<=0 && caster<=0)return input;
        int duration=category==MobEffectCategory.HARMFUL
            ?MechanicalSpec.reducedDuration(input.getDuration(),rate)
            :(int)Math.min(Integer.MAX_VALUE,(long)MechanicalSpec.increasedDuration(input.getDuration(),rate)
                +Math.round(input.getDuration()*caster));
        var copy=new MobEffectInstance(input);
        ((MobEffectDurationAccess)(Object)copy).tmm$setDuration(duration);
        return copy;
    }
}
