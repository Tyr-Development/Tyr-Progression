package io.github.heatwaveqc.tyr.progression.runtime.paths.grove;

import static io.github.heatwaveqc.tyr.progression.runtime.paths.grove.GrovePaths.*;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Personal cultivation receipts, bounded soil changes, sap and environmental nourishment. */
public final class Dryad {
    private Dryad() {}
    private static final TagKey<EntityType<?>> PLANTS = TagKey.create(Registries.ENTITY_TYPE,ResourceLocation.parse(NS+"plants"));
    private static final TagKey<EntityType<?>> FAE = TagKey.create(Registries.ENTITY_TYPE,ResourceLocation.parse(NS+"fae"));

    static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.LOWEST,Dryad::plant);
        bus.addListener(EventPriority.LOWEST,Dryad::drops);
        bus.addListener(Dryad::incoming);
        bus.addListener(Dryad::contact);
        bus.addListener(Dryad::friendly);
    }

    static int rank(ServerPlayer p,String key) { return PathPowers.rank(p,"dryad/"+key); }

    private static boolean growing;
    static boolean growing() { return growing; }

    private static void plant(BlockEvent.EntityPlaceEvent e) {
        if (growing || !(e.getLevel() instanceof ServerLevel level)) return;
        var block = e.getPlacedBlock().getBlock();
        if (!(block instanceof SaplingBlock || block instanceof CropBlock || block==Blocks.DIRT
            || block==Blocks.COARSE_DIRT || block==Blocks.GRASS_BLOCK)) return;
        var sites = GroveRecords.of(level);
        sites.remove(e.getPos());
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        // Retain player-built soil as ineligible for Greening, even if it is exposed to sky.
        if (!(block instanceof CropBlock || block instanceof SaplingBlock)) {
            sites.build(e.getPos());
            return;
        }
        if (block instanceof CropBlock && !active(p,DRYAD)) return;
        if (block instanceof SaplingBlock && (p.isCreative() || p.isSpectator())) return;
        sites.plant(e.getPos(),p.getUUID(),BuiltInRegistries.BLOCK.getKey(block).toString(),active(p,DRYAD));
    }

    private static boolean planted(ServerPlayer p,CompoundTag record,BlockState state) {
        String species = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        if (!record.hasUUID("owner") || !p.getUUID().equals(record.getUUID("owner"))
            || !species.equals(record.getString("plant"))) return false;
        if (record.getBoolean("enrolled") && active(p,DRYAD)) {
            reward(p,"species",species);
            if (state.getBlock() instanceof SaplingBlock) deed(p,"dryad/armor_absorption");
        }
        return true;
    }

    /** A stage advance alone does not count. The grown sapling must become a trunk. */
    public static void grown(ServerLevel level,BlockPos pos,BlockState state) {
        if (!level.getBlockState(pos).is(BlockTags.LOGS)) return;
        var record = GroveRecords.of(level).remove(pos);
        if (!record.hasUUID("owner")) return;
        var p = level.getServer().getPlayerList().getPlayer(record.getUUID("owner"));
        if (p==null || !planted(p,record,state)) return;
        int species = state.is(Blocks.OAK_SAPLING)?1:state.is(Blocks.BIRCH_SAPLING)?2:state.is(Blocks.SPRUCE_SAPLING)?4:0;
        data(p).putInt("trees",data(p).getInt("trees") | species);
        if (active(p,DRYAD)) reward(p,"tree",null);
    }

    static boolean offer(ServerPlayer p,BlockPos pos,ItemStack held) {
        long time = Math.floorMod(p.level().getDayTime(),24000L);
        if (!held.is(ItemTags.FLOWERS) || data(p).getInt("trees")!=7 || (time>1000 && time<23000)
            || !p.level().dimensionType().hasSkyLight() || !p.level().getBlockState(pos).is(BlockTags.LOGS)) return false;
        for (var site : BlockPos.betweenClosed(pos.offset(-2,0,-2),pos.offset(2,9,2))) {
            if (!p.level().hasChunkAt(site)) continue;
            var leaves = p.level().getBlockState(site);
            if (!leaves.is(BlockTags.LEAVES) || !leaves.hasProperty(LeavesBlock.PERSISTENT)
                || leaves.getValue(LeavesBlock.PERSISTENT)) continue;
            if (!join(p,DRYAD)) return false;
            held.shrink(1);
            return true;
        }
        return false;
    }

    static double points(boolean sun,boolean wet,boolean ground,boolean grass,int rank) {
        int base = (sun?1:0)+(wet?1:0)+(ground?1:0)+(sun?(grass?5:wet?2:0):0);
        return base*(1+rank*.2);
    }

    private static boolean sunny(ServerPlayer p) {
        return p.level().dimensionType().hasSkyLight() && p.level().isDay() && !p.level().isRaining()
            && p.level().canSeeSky(p.blockPosition().above());
    }

    static double nourishment(ServerPlayer p) {
        var ground = p.level().getBlockState(p.getOnPos());
        boolean on = p.onGround() && (ground.is(BlockTags.DIRT) || ground.is(BlockTags.LEAVES) || ground.is(Blocks.MOSS_BLOCK));
        return points(sunny(p),p.isInWater(),on,on && ground.is(Blocks.GRASS_BLOCK),rank(p,"broad_leaves"));
    }

    static void tick(ServerPlayer p) {
        var state = data(p);
        var food = p.getFoodData();
        float exhaustion = food.getExhaustionLevel();
        if (!p.level().canSeeSky(p.blockPosition()) && p.getY()<p.level().getSeaLevel()) {
            float added = Math.max(0,exhaustion-state.getFloat("exhaustion"));
            if (added>0) food.setExhaustion(exhaustion-added*.1f*rank(p,"deep_shade"));
        }
        state.putFloat("exhaustion",food.getExhaustionLevel());
        if (p.tickCount%20!=0) return;
        int exposed = p.onGround() && sunny(p) && p.level().getBlockState(p.getOnPos()).is(Blocks.DIRT)
            ? state.getInt("bare")+1 : 0;
        if (exposed==30 && rank(p,"greening")==0) deed(p,"dryad/greening");
        state.putInt("bare",exposed);
        double amount = state.getDouble("growth")+nourishment(p)/60;
        int whole = (int)(amount+1e-9);
        state.putDouble("growth",Math.max(0,amount-whole));
        int hunger = Math.min(20-food.getFoodLevel(),whole);
        if (whole>0) {
            food.setFoodLevel(food.getFoodLevel()+hunger);
            food.setSaturation(Math.min(30+4*rank(p,"winter_stores"),food.getSaturationLevel()+whole-hunger));
        }
        if (p.tickCount%100==0 && p.isInWater() && sunny(p) && rank(p,"morning_dew")>0)
            p.heal(rank(p,"morning_dew"));
        if (state.getBoolean("greening") && rank(p,"greening")>0
            && p.tickCount%(20*(20-3*rank(p,"spring_rain")))==0) green(p);
    }

    static boolean action(ServerPlayer p,String name) {
        if (name.equals("absorb") && rank(p,"armor_absorption")>0) {
            toggle(p,name);
            if (!data(p).getBoolean(name)) Absorption.release(p);
            return true;
        }
        if (name.equals("greening") && rank(p,name)>0) return toggle(p,name);
        if (!name.equals("sap") || rank(p,name)==0 || p.getFoodData().getSaturationLevel()<1
            || now(p)<data(p).getLong("sapReady")) return false;
        var target = aim(p,p.entityInteractionRange());
        if (target==null || target.getHealth()>=target.getMaxHealth()) return false;
        float before = target.getHealth();
        target.heal(2+2*rank(p,"sweet_sap"));
        if (target.getHealth()<=before) return false;
        int n = rank(p,"sheltering_bough");
        if (n>0 && !(target instanceof Enemy)) Hearth.shield(p,target,n,400);
        p.getFoodData().setSaturation(p.getFoodData().getSaturationLevel()-1);
        data(p).putLong("sapReady",now(p)+20*(10-rank(p,"quickening_sap")));
        return true;
    }

    private static void friendly(LivingChangeTargetEvent e) {
        if (e.getNewAboutToBeSetTarget() instanceof ServerPlayer p && e.getEntity() instanceof Mob mob
            && (mob instanceof Creeper || mob.getType().is(PLANTS) || mob.getType().is(FAE))
            && mob.getLastHurtByMob()!=p && active(p,DRYAD)) e.setCanceled(true);
    }

    private static void incoming(LivingIncomingDamageEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getSource().is(DamageTypeTags.IS_FIRE)
            && !p.fireImmune() && !p.hasEffect(MobEffects.FIRE_RESISTANCE) && active(p,DRYAD))
            e.setAmount(e.getAmount()*1.5f*(1-(p.isInWater()?.08f*rank(p,"firebreak"):0)));
    }

    private static void contact(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getSource().getDirectEntity() instanceof Mob mob)
            || !(mob instanceof Enemy) || e.getNewDamage()<=0 || !active(p,DRYAD)) return;
        var state = mob.getPersistentData();
        int n = rank(p,"thorn_coat");
        if (n>0 && now(p)>=state.getLong(NS+"thorns")) {
            state.putLong(NS+"thorns",now(p)+20);
            mob.hurt(p.damageSources().thorns(p),2*n);
        }
    }

    private static void drops(BlockDropsEvent e) {
        var state = e.getState();
        if (state.getBlock() instanceof CampfireBlock) GroveRecords.of(e.getLevel()).storeFire(e.getPos(),null);
        if (state.getBlock() instanceof SaplingBlock || state.is(Blocks.DIRT)
            || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.GRASS_BLOCK)) GroveRecords.of(e.getLevel()).remove(e.getPos());
        var planting = state.getBlock() instanceof CropBlock ? GroveRecords.of(e.getLevel()).remove(e.getPos()) : null;
        if (state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state) && !Pixie.harvesting(e.getPos())
            && e.getBreaker() instanceof ServerPlayer p && (e.getTool().isEmpty() || e.getTool().is(ItemTags.HOES))
            && !e.getDrops().isEmpty() && !p.isCreative()) {
            planted(p,planting,state);
            if (active(p,DRYAD) || active(p,HEARTH)) reward(p,"hand_harvest",null);
            if (active(p,HEARTH) && p.getRandom().nextDouble()<.1*Hearth.rank(p,"bountiful_harvest"))
                extra(e,false);
        } else if (e.getBreaker()==null && state.getBlock() instanceof LeavesBlock && !state.getValue(LeavesBlock.PERSISTENT)
            && state.getValue(LeavesBlock.DISTANCE)==7) {
            for (var p : e.getLevel().players()) {
                if (!p.blockPosition().closerThan(e.getPos(),8) || !active(p,DRYAD) || rank(p,"wild_orchard")==0) continue;
                if (p.getRandom().nextDouble()<.1*rank(p,"wild_orchard")) extra(e,true);
                break;
            }
        }
    }

    private static void extra(BlockDropsEvent e,boolean orchard) {
        for (var drop : e.getDrops()) {
            var stack = drop.getItem();
            if (orchard ? !stack.is(ItemTags.SAPLINGS) && !stack.is(Items.APPLE)
                : stack.is(Items.WHEAT_SEEDS) || stack.is(Items.BEETROOT_SEEDS) || stack.is(Items.POISONOUS_POTATO)) continue;
            e.getDrops().add(new ItemEntity(e.getLevel(),drop.getX(),drop.getY(),drop.getZ(),stack.copyWithCount(1)));
            break;
        }
    }

    private static boolean change(ServerPlayer p,BlockPos pos,BlockState next) {
        var level = p.serverLevel();
        if (!p.mayBuild() || !level.mayInteract(p,pos) || !level.hasChunkAt(pos) || !next.canSurvive(level,pos)) return false;
        var snapshot = BlockSnapshot.create(level.dimension(),level,pos);
        if (!level.setBlock(pos,next,2)) return false;
        growing = true;
        try {
            if (EventHooks.onBlockPlace(p,snapshot,Direction.UP)) {
                snapshot.restore();
                return false;
            }
        } finally { growing = false; }
        level.updateNeighborsAt(pos,next.getBlock());
        return true;
    }

    static void grow(ServerPlayer p,BlockPos origin,int limit) {
        if (limit<=0) return;
        for (var pos : BlockPos.withinManhattan(origin,6,3,6)) {
            if (!pos.closerThan(origin,6.01) || !p.level().hasChunkAt(pos)) continue;
            var state = p.level().getBlockState(pos);
            if (state.getBlock() instanceof CropBlock crop && !crop.isMaxAge(state)
                && change(p,pos,crop.getStateForAge(crop.getAge(state)+1)) && --limit==0) return;
        }
    }

    private static void green(ServerPlayer p) {
        int radius = 2+rank(p,"spreading_green");
        for (var pos : BlockPos.withinManhattan(p.getOnPos(),radius,2,radius)) {
            if (!pos.closerThan(p.getOnPos(),radius+.01) || !p.level().hasChunkAt(pos)
                || !p.level().isEmptyBlock(pos.above()) || !p.level().canSeeSky(pos.above())) continue;
            var soil = p.level().getBlockState(pos);
            if (GroveRecords.of(p.serverLevel()).built(pos)) continue;
            if (soil.is(Blocks.GRASS_BLOCK)) {
                if (!change(p,pos.above(),Blocks.DANDELION.defaultBlockState())) continue;
                grow(p,pos,rank(p,"pollination"));
                return;
            }
            if ((soil.is(Blocks.COARSE_DIRT) || soil.is(Blocks.DIRT))
                && change(p,pos,(soil.is(Blocks.DIRT)?Blocks.GRASS_BLOCK:Blocks.DIRT).defaultBlockState())) return;
        }
    }
}
