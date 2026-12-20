package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import java.util.HashMap;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Pre-break captures actor and original hardness; only verified removal pays. */
public final class VerifiedMiningXp {
    private VerifiedMiningXp() {}
    private record Pending(ServerLevel level,BlockPos pos,BlockState state,
                           boolean barehand,double hardness,long tick,BigDecimal multiplier) {}
    private static final Map<UUID,Map<Long,Pending>> PENDING=new HashMap<>();
    private static final int MAX_PER_PLAYER=8192;

    public static boolean participates(ServerPlayer player) {
        for(String path:PathRegistry.trainingXp().keySet())
            if(TrainingRewards.eligible(player,path))return true;
        return false;
    }
    public static void beforeBreak(BlockEvent.BreakEvent event){
        // Native spell boundaries own their receipts, including empty-hand training.
        if(event.getLevel() instanceof ServerLevel spellLevel&&SpellMiningScope.captures(spellLevel,event.getPos())){
            SpellMiningScope.observe(event);return;
        }
        if(event.isCanceled()||!(event.getPlayer() instanceof ServerPlayer player)
                ||!(event.getLevel() instanceof ServerLevel level)
                ||!participates(player)||event.getState().isAir())return;
        BlockPos pos=event.getPos();
        if(!level.hasChunkAt(pos))return;
        double hardness=event.getState().getDestroySpeed(level,pos);
        if(!Double.isFinite(hardness)||hardness<0)return;
        var queue=PENDING.computeIfAbsent(player.getUUID(),ignored->new HashMap<>());
        if(queue.size()>=MAX_PER_PLAYER&&!queue.containsKey(pos.asLong()))return;
        queue.put(pos.asLong(),new Pending(level,pos.immutable(),event.getState(),
            player.getMainHandItem().isEmpty(),hardness,level.getGameTime(),TrainingRewards.physicalMultiplier(player)));
    }
    public static void drops(BlockDropsEvent event){
        if(event.isCanceled()||!(event.getBreaker() instanceof ServerPlayer player)
                ||!participates(player))return;
        var level=event.getLevel();BlockPos pos=event.getPos();
        if(SpellMiningScope.captures(level,pos)||!level.hasChunkAt(pos)||event.getState().isAir()
                ||!removed(event.getState(),level.getBlockState(pos)))return;
        double hardness=event.getState().getDestroySpeed(level,pos);
        boolean bare=event.getTool().isEmpty()&&player.getMainHandItem().isEmpty();
        var pending=PENDING.getOrDefault(player.getUUID(),Map.of()).get(pos.asLong());
        boolean verified=pending!=null&&pending.level()==level&&pending.state().equals(event.getState())
                &&pending.barehand()&&level.getGameTime()>=pending.tick()&&level.getGameTime()-pending.tick()<=3;
        // Preserve ordinary unweighted fallback for drops-only adapters; a
        // multiplier needs matching pre-break physical evidence.
        credit(player,level,pos,event.getState(),hardness,bare,
                verified?pending.tick():level.getGameTime(),
                verified?pending.multiplier():BigDecimal.ONE);
    }
    static boolean removed(BlockState original,BlockState result){
        // A waterlogged solid is not a removed block; only the fluid's own
        // legacy block state (or air), with an actual change, qualifies.
        return !original.equals(result)&&(result.isAir()
            ||!result.getFluidState().isEmpty()&&result.equals(result.getFluidState().createLegacyBlock()));
    }
    private static void credit(ServerPlayer player,ServerLevel level,BlockPos pos,
                               BlockState state,double hardness,boolean barehand,long originalTick,BigDecimal multiplier){
        if(!barehand||!Double.isFinite(hardness)||hardness<0
            ||!RecentBlockCredits.first(player.getUUID(),
                level.dimension().location().toString(),pos.asLong(),originalTick))return;
        ProgressionApi.record(player,Selectors.blockBreak(state));
        ProgressionApi.record(player,Selectors.barehandBlockBreak(state));
        if(player.isUnderWater())MonkTraining.event(player,"underwater");
        TrainingRewards.mining(player,hardness,multiplier);
    }
    public static void tick(ServerPlayer player){
        Map<Long,Pending> entries=PENDING.remove(player.getUUID());
        if(entries==null)return;
        for(Pending item:List.copyOf(entries.values())){
            ServerLevel level=item.level();long now=level.getGameTime();
            if(!participates(player)||player.serverLevel()!=level
                    ||now<item.tick()||now-item.tick()>3||!level.hasChunkAt(item.pos())
                    ||!removed(item.state(),level.getBlockState(item.pos())))continue;
            credit(player,level,item.pos(),item.state(),item.hardness(),item.barehand(),item.tick(),item.multiplier());
        }
    }
    /**
     * Trusted server-only adapter for a spell or modded AoE producer which has
     * independently verified player ownership and original state. Distinct from
     * barehand trial counting and from MXP for consumed magical resources.
     * An unremoved/protected block is never credited.
     */
    public static boolean spellBreakCommitted(ServerPlayer owner,ServerLevel level,
            BlockPos pos,BlockState original,long originalTick){
        if(level==null||original==null||pos==null||!level.hasChunkAt(pos))return false;
        return spellBreakCommitted(owner,level,pos,original,original.getDestroySpeed(level,pos),originalTick);
    }
    /** Prefer a hardness snapshot captured before native mutation. */
    public static boolean spellBreakCommitted(ServerPlayer owner,ServerLevel level,
            BlockPos pos,BlockState original,double hardness,long originalTick){
        return spellBreakCommitted(owner,level,pos,original,hardness,originalTick,false);
    }
    static boolean spellBreakCommitted(ServerPlayer owner,ServerLevel level,BlockPos pos,
            BlockState original,double hardness,long originalTick,boolean unarmed){
        if(owner==null||level==null||original==null||original.isAir()
                ||owner.serverLevel()!=level||!participates(owner)
                ||!level.hasChunkAt(pos)||!removed(original,level.getBlockState(pos))
                ||level.getGameTime()<originalTick||level.getGameTime()-originalTick>3)return false;
        if(!Double.isFinite(hardness)||hardness<0
                ||!RecentBlockCredits.first(owner.getUUID(),
                    level.dimension().location().toString(),pos.asLong(),originalTick))return false;
        var broken=Selectors.blockBreak(original);
        ProgressionApi.record(owner,unarmed?broken.asUnarmedCast():broken);
        if(unarmed&&owner.isUnderWater())MonkTraining.event(owner,"underwater");
        TrainingRewards.mining(owner,hardness,false);
        return true;
    }

    public static void forget(ServerPlayer player){PENDING.remove(player.getUUID());}
}
