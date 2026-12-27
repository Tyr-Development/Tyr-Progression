package io.github.heatwaveqc.tyr.progression.mixin.domestic;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.Kitchen;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import org.spongepowered.asm.mixin.Mixin;

/** A manually supplied ingredient can credit one successful stand operation. */
@Mixin(BrewingStandBlockEntity.class)
abstract class PreparedBrewMixin {
    @WrapMethod(method="doBrew")
    private static void tyr$brewed(Level level,BlockPos pos,NonNullList<ItemStack> slots,Operation<Void> original) {
        if (!(level instanceof ServerLevel server) || !(level.getBlockEntity(pos) instanceof BrewingStandBlockEntity stand)
                || !stand.getPersistentData().hasUUID("tyr_progression:brewer")) {
            original.call(level,pos,slots);
            return;
        }
        var data=stand.getPersistentData();
        var owner=data.getUUID("tyr_progression:brewer");
        data.remove("tyr_progression:brewer");
        boolean valid=data.getString("tyr_progression:ingredient").equals(slots.get(3).getItem().toString());
        data.remove("tyr_progression:ingredient");
        var before=slots.stream().limit(3).map(ItemStack::copy).toList();
        original.call(level,pos,slots);
        if (!valid || !(server.getPlayerByUUID(owner) instanceof ServerPlayer p)) return;
        var seen=new HashSet<String>();
        boolean potion=false;
        for (int i=0;i<3;i++)
            if (!ItemStack.isSameItemSameComponents(before.get(i),slots.get(i))) {
                potion |= slots.get(i).has(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
                Kitchen.brewed(p,pos,slots.get(i),seen);
            }
        if(potion)io.github.heatwaveqc.tyr.progression.runtime.MonkTraining.event(p,"brew");
    }
}
