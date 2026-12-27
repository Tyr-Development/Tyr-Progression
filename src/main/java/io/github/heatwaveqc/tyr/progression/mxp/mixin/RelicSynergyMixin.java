package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.relics.RelicAssimilation;
import static io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect.call;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Synergy conditions scan a list of permitted containers. Only a Curios condition
 * can see an active internal item. Inventory-only and held-item tests stay physical. */
@Pseudo
@Mixin(targets="it.hurts.sskirillss.relics.api.relics.data.SynergyData",remap=false)
public abstract class RelicSynergyMixin {
    @Inject(method="findRelicStacks(Lit/hurts/sskirillss/relics/api/relics/IRelicItem;Ljava/util/List;)Ljava/util/List;",
            at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void tyr$synergy(@Coerce Object target,List<?> containers,CallbackInfoReturnable<List<ItemStack>> result) {
        if (!result.getReturnValue().isEmpty() || !(target instanceof Item item)
                || containers.stream().noneMatch(c -> c!=null && c.getClass().getName()
                    .equals("it.hurts.sskirillss.relics.relic_containers.CuriosRelicContainer"))) return;
        var data = call(call(this,"getAbilitiesData"),"getRelicData");
        if (call(data,"getEntity") instanceof LivingEntity wearer) {
            var stack = RelicAssimilation.find(wearer,item);
            if (!stack.isEmpty()) result.setReturnValue(List.of(stack));
        }
    }
}
