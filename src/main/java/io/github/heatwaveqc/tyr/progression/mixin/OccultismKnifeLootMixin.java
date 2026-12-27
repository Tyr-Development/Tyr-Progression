package io.github.heatwaveqc.tyr.progression.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.serialization.JsonOps;
import io.github.heatwaveqc.tyr.progression.data.KnifePredicate;
import io.github.heatwaveqc.tyr.progression.runtime.SoulHarvestRuntime;
import java.util.function.Predicate;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.LootModifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Evaluate the remaining native conditions exactly once. No extra loot table or reroll. */
@Mixin(value=LootModifier.class,remap=false)
abstract class OccultismKnifeLootMixin {
    @Shadow @Final protected LootItemCondition[] conditions;
    @Unique private Boolean tyr$knifeCheck;

    @WrapOperation(method="apply",at=@At(value="INVOKE",target="Ljava/util/function/Predicate;test(Ljava/lang/Object;)Z"),require=0,remap=false)
    private boolean tyr$knife(Predicate<?> combined,Object argument,Operation<Boolean> original){
        if(!getClass().getName().equals("com.klikli_dev.occultism.loot.AddItemModifier")
                ||conditions.length<2||!(argument instanceof LootContext context)
                ||!(context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof LivingEntity victim))
            return original.call(combined,argument);
        var source=context.getParamOrNull(LootContextParams.DAMAGE_SOURCE);
        if(source==null||source.getEntity()!=context.getParamOrNull(LootContextParams.ATTACKING_ENTITY))
            return original.call(combined,argument);
        if(tyr$knifeCheck==null){
            var ops=RegistryOps.create(JsonOps.INSTANCE,context.getLevel().registryAccess());
            var json=LootItemCondition.DIRECT_CODEC.encodeStart(ops,conditions[0]);
            tyr$knifeCheck=json.result().map(KnifePredicate::accepts).orElse(false);
        }
        if(!tyr$knifeCheck||!SoulHarvestRuntime.knife(victim,source))return original.call(combined,argument);
        for(int i=1;i<conditions.length;i++)if(!conditions[i].test(context))return false;
        return true;
    }
}
