package io.github.heatwaveqc.tyr.progression.mxp.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.runtime.SoulHarvestRuntime;
import io.github.heatwaveqc.tyr.progression.runtime.CombatSpirits;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import io.github.heatwaveqc.tyr.progression.foundation.SoulHarvestPolicy;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
@Pseudo
@Mixin(targets="com.sammy.malum.core.handlers.SoulHarvestHandler",remap=false)
public abstract class MalumSoulHarvestMixin {
    // Native isSoulless/spawner/player checks precede this single predicate in 1.8.2.
    @WrapOperation(method="onDeath(Lnet/neoforged/neoforge/event/entity/living/LivingDeathEvent;)V",
        at=@At(value="INVOKE",target="Lcom/sammy/malum/common/data/attachment/soul_data/LivingSoulData;shouldDropSpirits()Z"),require=0,allow=1,remap=false)
    private static boolean tyr$qualified(@Coerce Object data,Operation<Boolean> original,LivingDeathEvent event){
        return original.call(data)||!event.isCanceled()&&SoulHarvestRuntime.supported("malum","1.8.2")&&
            SoulHarvestRuntime.allowed(SoulHarvestPolicy.MALUM,event.getEntity(),event.getSource());
    }

    @WrapOperation(method="dropSpirits",at=@At(value="INVOKE",
        target="Lcom/sammy/malum/core/handlers/SoulHarvestHandler$SpiritSpawner;spawnSpirits(Lnet/minecraft/world/level/Level;)V"),
        require=0,allow=1,remap=false)
    private static void tyr$harvest(@Coerce Object spawner,Level level,Operation<Void> original){
        CombatSpirits.harvest(spawner,()->original.call(spawner,level));
    }

    @WrapOperation(method="pickupSpirit",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/player/Player;addItem(Lnet/minecraft/world/item/ItemStack;)Z"),
        require=0,allow=1,remap=false)
    private static boolean tyr$received(Player player,ItemStack stack,Operation<Boolean> original){
        int before=stack.getCount();
        boolean result=original.call(player,stack);
        CombatSpirits.inserted(player,stack,before);
        return result;
    }
}
