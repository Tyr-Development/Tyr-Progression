package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.core.Signal;
import io.github.heatwaveqc.tyr.progression.runtime.paths.aberration.AberrationPaths;
import io.github.heatwaveqc.tyr.progression.runtime.taming.TamingRuntime;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.StatAwardEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** Turn confirmed server actions into Classic practice independently of XP settlement. */
public final class MonkTraining {
    private MonkTraining(){}
    static final String PATH="tyr_progression:monk";
    private static final class Practice {
        final Map<String,Double> fractions=new HashMap<>();
        int darkTicks;
    }
    private static final Map<ServerPlayer,Practice> PRACTICE=new WeakHashMap<>();
    static void forget(ServerPlayer p){PRACTICE.remove(p);}
    public static void event(ServerPlayer p,String key){units(p,key,1);}
    public static void cast(ServerPlayer p,double debit){
        event(p,"cast");
        units(p,"spent",debit);
    }
    public static void units(ServerPlayer p,String key,double amount){
        if(!Double.isFinite(amount)||amount<=0||!TrainingRewards.eligible(p,PATH))return;
        var carry=PRACTICE.computeIfAbsent(p,k->new Practice()).fractions;
        double sum=amount+carry.getOrDefault(key,0d);
        int whole=(int)(sum+1e-9);
        carry.put(key,Math.max(0,sum-whole));
        if(whole>0)ProgressionApi.recordFiltered(p,Signal.training(key,whole),path->PATH.equals(path.id()));
    }
    // Type tags identify the challenge. Tamed and raised mobs can keep their original type.
    static boolean opponent(ServerPlayer player,LivingEntity target){
        return VerifiedCombatXp.independent(target)
            && !player.isAlliedTo(target) && !target.isAlliedTo(player)
            && !(target instanceof Mob mob && (TamingRuntime.hasCompanionReceipt(mob)||AberrationPaths.isFragment(mob)))
            && !HunterNativePreyOwnership.excluded(target);
    }
    // For uncertain species require actual aggression against this Monk, not a spawn category.
    static boolean hostile(ServerPlayer player,LivingEntity target){
        if(!(target instanceof Mob mob))return false;
        if(mob.getTarget()==player)return true;
        return mob instanceof Enemy && !(mob instanceof NeutralMob)
            && !Selectors.entity("#tyr_progression:classic/requires_target",mob);
    }
    static ServerPlayer magicPractitioner(DamageSource source,LivingEntity target){
        var player=OwnedMagicDamage.practitioner(target,source);
        if(player==null)return null;
        // Drain Life's resistant-target follow-up is generic damage from the same spell.
        if(source.getEntity()!=null && !source.is(Tags.DamageTypes.IS_MAGIC)
            && !source.is(net.minecraft.world.damagesource.DamageTypes.INDIRECT_MAGIC))return null;
        return Selectors.entity("#tyr_progression:classic/hostiles",target)
            && opponent(player,target)?player:null;
    }
    static void stat(StatAwardEvent e){
        if(e.isCanceled()||e.getValue()<=0||!(e.getEntity() instanceof ServerPlayer p)
                ||e.getStat().getType()!=Stats.CUSTOM)return;
        // StatsCounter.setValue posts the proposed lifetime total before storing it.
        int gained=e.getValue()-p.getStats().getValue(e.getStat());
        if(gained<=0)return;
        var stat=e.getStat().getValue();
        if(Stats.JUMP.equals(stat))event(p,"jump");
        else if(Stats.ENCHANT_ITEM.equals(stat))event(p,"enchant");
        else {
            boolean sprint=Stats.SPRINT_ONE_CM.equals(stat), crouch=Stats.CROUCH_ONE_CM.equals(stat);
            boolean walk=Stats.WALK_ONE_CM.equals(stat);
            if(!walk&&!sprint&&!crouch&&!Stats.SWIM_ONE_CM.equals(stat))return;
            double meters=gained/100d;
            if(!walk)units(p,sprint?"sprint":crouch?"sneak":"swim",meters);
            if((walk||sprint||crouch)&&p.onGround()){
                var ground=p.getBlockStateOn();
                if(ground.is(Blocks.SOUL_SAND)||ground.is(Blocks.SOUL_SOIL))units(p,"soul",meters);
            }
        }
    }
    static void tick(ServerPlayer p){
        if(!TrainingRewards.eligible(p,PATH)){forget(p);return;}
        var practice=PRACTICE.computeIfAbsent(p,k->new Practice());
        var level=p.level();
        if(!level.isNight()||!level.dimensionType().hasSkyLight()
                ||level.getBrightness(LightLayer.BLOCK,p.blockPosition())>0){
            practice.darkTicks=0;
            return;
        }
        if(practice.darkTicks>=2400)return;
        if(++practice.darkTicks==600)event(p,"dark_30");
        if(practice.darkTicks==2400)event(p,"dark_120");
    }
}
