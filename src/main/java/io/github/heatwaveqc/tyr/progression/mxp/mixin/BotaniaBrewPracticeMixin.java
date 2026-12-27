package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.BrewingReceipts;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets="velrondevs.botania.common.block.block_entity.BreweryBlockEntity",remap=false)
abstract class BotaniaBrewPracticeMixin {
    @WrapMethod(method="addItem(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/InteractionHand;)Z",require=0,remap=false)
    private boolean tyr$manual(Player player,ItemStack input,InteractionHand hand,Operation<Boolean> original) {
        int before=input.getCount();
        boolean accepted=original.call(player,input,hand);
        // The pinned method may return true even if the input never reached a slot.
        if(accepted && before==input.getCount()+1) BrewingReceipts.supplied((BlockEntity)(Object)this,player);
        return accepted;
    }
    @WrapOperation(method="commonTick",at=@At(value="INVOKE",ordinal=1,
        target="Lvelrondevs/botania/common/block/block_entity/BreweryBlockEntity;receiveMana(I)V"),require=0,remap=false)
    private static void tyr$pay(@Coerce Object tile,int change,Operation<Void> original) {
        var batch=BrewingReceipts.batch((BlockEntity)tile);
        Object before=batch==null ? null : MxpReflect.call(tile,"getCurrentMana");
        original.call(tile,change);
        if(before instanceof Integer from && MxpReflect.call(tile,"getCurrentMana") instanceof Integer to)
            batch.debit(from,-change,to);
    }
    @WrapOperation(method="commonTick",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"),require=0,remap=false)
    private static boolean tyr$complete(Level level,Entity item,Operation<Boolean> original,
            Level world,BlockPos pos,BlockState state,@Coerce Object tile) {
        boolean spawned=original.call(level,item);
        if(level==world)BrewingReceipts.ejected((BlockEntity)tile,item,spawned);
        return spawned;
    }
}
