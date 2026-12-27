package io.github.heatwaveqc.tyr.progression.mxp.hooks;

import io.github.heatwaveqc.tyr.progression.foundation.BrewingPractice;
import io.github.heatwaveqc.tyr.progression.runtime.MonkTraining;
import io.github.heatwaveqc.tyr.progression.runtime.SoulHarvestRuntime;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Server-only transient ownership. A reload, removed machine or changed recipe cannot transfer credit. */
public final class BrewingReceipts {
    private BrewingReceipts() {}
    private static final Map<BlockEntity,BrewingPractice.Batch> BOTANIA=new WeakHashMap<>();

    public static void complete(Player player,String mod,String version) {
        if(player instanceof ServerPlayer p && MxpPlayerPolicy.eligible(p) && p.isAlive()
                && (SoulHarvestRuntime.supported(mod,version)
                    || mod.equals("witchery") && SoulHarvestRuntime.supported("witchery","0.5.42")))
            MonkTraining.event(p,"brew");
    }
    public static void complete(BlockEntity tile,UUID owner,String mod,String version) {
        if(owner!=null && !tile.isRemoved() && tile.getLevel() instanceof ServerLevel level
                && level.getBlockEntity(tile.getBlockPos())==tile)
            complete(level.getPlayerByUUID(owner),mod,version);
    }
    public static String id(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }
    public static void supplied(BlockEntity tile,Player player) {
        if(!(tile.getLevel() instanceof ServerLevel))return;
        BOTANIA.remove(tile);
        if(!(player instanceof ServerPlayer p) || !MxpPlayerPolicy.eligible(p) || !SoulHarvestRuntime.supported("botania","3.0.1"))return;
        Object recipe=MxpReflect.field(tile,"recipe");
        if(recipe!=null)BOTANIA.put(tile,new BrewingPractice.Batch(p.getUUID(),recipe));
    }
    public static BrewingPractice.Batch batch(BlockEntity tile) {
        return tile.getLevel() instanceof ServerLevel ? BOTANIA.get(tile) : null;
    }
    public static void ejected(BlockEntity tile,Entity entity,boolean spawned) {
        if(!(tile.getLevel() instanceof ServerLevel))return;
        var batch=BOTANIA.remove(tile);
        if(batch!=null && entity instanceof ItemEntity item)
            complete(tile,batch.finish(MxpReflect.field(tile,"recipe"),id(item.getItem()),spawned),"botania","3.0.1");
    }
}
