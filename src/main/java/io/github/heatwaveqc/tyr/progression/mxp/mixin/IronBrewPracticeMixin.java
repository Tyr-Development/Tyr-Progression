package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.foundation.BrewingPractice;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.BrewingReceipts;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpPlayerPolicy;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** Match the actual one-item split accepted from handleUse to the later boiling operation.
 * Automated insertions, ordinary filling, ink melting and retrieval never claim ownership. */
@Pseudo
@Mixin(targets="io.redspace.ironsspellbooks.block.alchemist_cauldron.AlchemistCauldronTile",remap=false)
abstract class IronBrewPracticeMixin {
    @Unique private final Map<ItemStack,UUID> tyr$brewers=new WeakHashMap<>();
    @Unique private boolean tyr$brewed;

    @WrapOperation(method="handleUse",at=@At(value="INVOKE",
        target="Lio/redspace/ironsspellbooks/block/alchemist_cauldron/AlchemistCauldronTile;insertOneInput(Lnet/minecraft/world/item/ItemStack;)Z"),require=0,remap=false)
    private boolean tyr$insert(@Coerce Object tile,ItemStack stack,Operation<Boolean> original,
            BlockState state,Level level,BlockPos pos,Player actor,InteractionHand hand) {
        Container slots=(Container)tile;
        int i=0;
        while(i<slots.getContainerSize()&&!slots.getItem(i).isEmpty())i++;
        int count=stack.getCount();
        boolean accepted=original.call(tile,stack);
        if(accepted && actor instanceof ServerPlayer p && MxpPlayerPolicy.eligible(p)
                && count==stack.getCount()+1 && i<slots.getContainerSize() && slots.getItem(i).getCount()==1)
            tyr$brewers.put(slots.getItem(i),p.getUUID());
        return accepted;
    }
    @WrapMethod(method="tryMeltInput(Lnet/minecraft/world/item/ItemStack;)V",require=0,remap=false)
    private void tyr$recipe(ItemStack input,Operation<Void> original) {
        UUID owner=tyr$brewers.get(input);
        boolean prior=tyr$brewed;
        tyr$brewed=false;
        try {
            original.call(input);
            if(owner!=null && input.isEmpty()){
                tyr$brewers.remove(input);
                if(tyr$brewed)BrewingReceipts.complete((BlockEntity)(Object)this,owner,"irons_spellbooks","1.21.1-3.16.4");
            }
        } finally { tyr$brewed=prior; }
    }
    // Only the second fill belongs to PotionBrewing.mix. The first is ordinary alchemy.
    @WrapOperation(method="tryMeltInput",at=@At(value="INVOKE",ordinal=1,
        target="Lio/redspace/ironsspellbooks/block/alchemist_cauldron/AlchemistCauldronTile$AlchemistCauldronFluidHandler;fill(Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)I"),require=0,remap=false)
    private int tyr$refill(@Coerce Object handler,FluidStack fluid,IFluidHandler.FluidAction action,Operation<Integer> original) {
        int expected=fluid.getAmount();
        int actual=original.call(handler,fluid,action);
        tyr$brewed|=BrewingPractice.filled(expected,actual,action==IFluidHandler.FluidAction.EXECUTE);
        return actual;
    }
}
