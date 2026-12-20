package io.github.heatwaveqc.tyr.progression.runtime.paths.domestic;

import static io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.DomesticPaths.*;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/** Personal planting provenance, fractional successful growth and deliberate seeded harvests. */
public final class Garden {
    private Garden() {}
    private static final TagKey<Item> FRUIT=TagKey.create(Registries.ITEM,ResourceLocation.parse("c:foods/fruit"));
    private static final ThreadLocal<BlockPos> REPLANT=new ThreadLocal<>();

    static boolean plot(ServerPlayer p,BlockPos pos) {
        return PathPowers.active(p,HEARTH) && Kitchen.near(p,pos,8+hearth(p,"kitchen_plot"));
    }

    static void tend(ServerPlayer p,BlockPos pos,BlockState state) {
        if (!(state.getBlock() instanceof CropBlock) || !plot(p,pos)) return;
        var record=new CompoundTag();
        record.putUUID("gardener",p.getUUID());
        record.putString("plant",BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
        Household.of(p.serverLevel()).store(pos,record);
    }

    private static boolean matches(CompoundTag record,BlockState state) {
        return record.hasUUID("gardener") &&
                record.getString("plant").equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
    }

    public static void growth(ServerLevel level,BlockPos pos,BlockState old) {
        var current=level.getBlockState(pos);
        if (!(old.getBlock() instanceof CropBlock crop) || !current.is(crop)
                || crop.isMaxAge(current) || crop.getAge(current)<=crop.getAge(old)) return;
        var storage=Household.of(level);
        var record=storage.at(pos);
        if (!matches(record,current) || !(level.getPlayerByUUID(record.getUUID("gardener")) instanceof ServerPlayer p)
                || !plot(p,pos)) return;
        int rank=hearth(p,"greenhouse");
        if (rank<=0) return;
        int fifths=record.getInt("fifths")+rank*(crop.getAge(current)-crop.getAge(old));
        if (fifths>=5) level.setBlock(pos,crop.getStateForAge(Math.min(crop.getMaxAge(),crop.getAge(current)+fifths/5)),2);
        record.putInt("fifths",fifths%5);
        storage.setDirty();
    }

    public static ItemStack fruit(ServerPlayer p,BlockPos pos,ItemStack picked) {
        if (plot(p,pos) && p.getRandom().nextDouble()<.10*hearth(p,"orchard")) picked.grow(1);
        return picked;
    }

    static void harvest(BlockDropsEvent e) {
        if (e.isCanceled() || !(e.getState().getBlock() instanceof CropBlock crop)) return;
        var pos=e.getPos();
        var level=e.getLevel();
        var storage=Household.of(level);
        var record=storage.at(pos);
        if (!record.isEmpty()) storage.store(pos,new CompoundTag());
        if (!(e.getBreaker() instanceof ServerPlayer p) || !Kitchen.personal(p)
                || !(e.getTool().isEmpty() || e.getTool().is(ItemTags.HOES))
                || !crop.isMaxAge(e.getState()) || !plot(p,pos)) return;
        if (matches(record,e.getState()) && p.getUUID().equals(record.getUUID("gardener"))) {
            var state=data(p);
            var plants=state.getCompound("crops");
            plants.putBoolean(record.getString("plant"),true);
            state.put("crops",plants);
            if (plants.size()>=3) ProgressionApi.recordExternal(p,HEARTH+"/garden");
        }
        var seed=crop.getCloneItemStack(level,pos,e.getState());
        boolean seeded=false, picked=false;
        for (var entity:e.getDrops()) {
            var stack=entity.getItem().copy();
            if (!picked && stack.is(FRUIT)) {
                fruit(p,pos,stack);
                picked=true;
            }
            if (!seeded && stack.is(seed.getItem()) && !stack.isEmpty()) {
                seeded=true;
                if (p.getRandom().nextDouble()<.10*hearth(p,"seed_steward")) stack.grow(1);
                if (pos.equals(REPLANT.get()) && level.isEmptyBlock(pos)
                        && crop.getStateForAge(0).canSurvive(level,pos) && level.setBlock(pos,crop.getStateForAge(0),3)) {
                    stack.shrink(1);
                    tend(p,pos,crop.getStateForAge(0));
                }
            }
            entity.setItem(stack);
        }
        e.getDrops().removeIf(entity -> entity.getItem().isEmpty());
    }

    static void use(PlayerInteractEvent.RightClickBlock e) {
        if (e.isCanceled() || !(e.getEntity() instanceof ServerPlayer p) || !Kitchen.personal(p)
                || e.getHand()!=InteractionHand.MAIN_HAND || !e.getItemStack().isEmpty()
                || !(e.getLevel().getBlockState(e.getPos()).getBlock() instanceof CropBlock)
                || hearth(p,"kitchen_garden")==0 || !plot(p,e.getPos())) return;
        var pos=e.getPos();
        if (!pick(p,pos)) return;
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
        int basket=hearth(p,"market_basket");
        for (var next:BlockPos.betweenClosed(pos.offset(-1,0,-1),pos.offset(1,0,1))) {
            if (basket<=0) break;
            if (!next.equals(pos) && plot(p,next) && pick(p,next.immutable())) basket--;
        }
    }

    private static boolean pick(ServerPlayer p,BlockPos pos) {
        var level=p.serverLevel();
        if (!level.hasChunkAt(pos) || !p.canInteractWithBlock(pos,0) || !level.mayInteract(p,pos)) return false;
        var current=level.getBlockState(pos);
        if (!(current.getBlock() instanceof CropBlock crop) || !crop.isMaxAge(current)) return false;
        REPLANT.set(pos);
        try { return p.gameMode.destroyBlock(pos); }
        finally { REPLANT.remove(); }
    }
}
