package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.runtime.paths.martial.MartialPaths;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import io.github.heatwaveqc.tyr.progression.foundation.PhysicalCombatWeight;
import java.math.BigDecimal;
import io.github.heatwaveqc.tyr.progression.state.CombatProof;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Strict fist evidence is tied to actual health loss on the logical server.
 * No potion flags or client packets can create, clear or refresh a challenge.
 * The Wither deed listener may later consume a successful strict result.
 */
public final class VerifiedCombatXp {
    private VerifiedCombatXp() {}
    private record Before(float health,double max,boolean fist,String attacker,
                          DamageSource source,long tick,String physicalActor,BigDecimal weightMultiplier) {}
    private static final Map<UUID,Before> PENDING=new HashMap<>();
    private record PhysicalReceipt(PhysicalCombatWeight proof,DamageSource lastSource,long tick){}
    private static final Map<UUID,PhysicalReceipt> WEIGHT_PROOFS=new HashMap<>();
    private static final int MAX_WEIGHT_PROOFS=20000;
    private static void recordWeight(LivingEntity victim,Before first,boolean full){
        var id=victim.getUUID();
        var previous=WEIGHT_PROOFS.get(id);
        if(previous==null&&WEIGHT_PROOFS.size()>=MAX_WEIGHT_PROOFS)return;
        var next=PhysicalCombatWeight.hit(previous==null?null:previous.proof(),full,
                first.physicalActor(),first.weightMultiplier());
        WEIGHT_PROOFS.put(id,new PhysicalReceipt(next,first.source(),first.tick()));
    }
    private static void invalidateWeight(LivingEntity victim){
        var id=victim.getUUID();
        if(!WEIGHT_PROOFS.containsKey(id)&&WEIGHT_PROOFS.size()>=MAX_WEIGHT_PROOFS)return;
        WEIGHT_PROOFS.put(id,new PhysicalReceipt(PhysicalCombatWeight.invalid(),null,victim.level().getGameTime()));
    }
    @FunctionalInterface public interface StrictVictory {
        void completed(ServerPlayer owner,LivingEntity victim,String verifiedPath);
    }
    private static final java.util.List<StrictVictory> VICTORY_LISTENERS=
        new java.util.concurrent.CopyOnWriteArrayList<>();
    /** Trusted server-only observers: boss-specific deeds and gliding stay external. */
    public static void registerStrictVictory(StrictVictory listener){
        VICTORY_LISTENERS.add(java.util.Objects.requireNonNull(listener));
    }

    static boolean independent(LivingEntity victim){
        return !(victim instanceof Player)
            && !(victim instanceof TamableAnimal tame && tame.isTame())
            && !(victim instanceof OwnableEntity owned && owned.getOwnerUUID()!=null);
    }
    private static boolean validVictim(LivingEntity victim){
        return independent(victim) && victim.level() instanceof ServerLevel
            && Double.isFinite(victim.getMaxHealth()) && victim.getMaxHealth()>0;
    }
    private static boolean trainingActor(ServerPlayer p){
        return PathRegistry.trainingXp().keySet().stream().anyMatch(path->TrainingRewards.eligible(p,path));
    }
    private static ServerPlayer attacker(LivingEntity victim,DamageSource source){
        if(source.getEntity() instanceof ServerPlayer player
                && source.getDirectEntity()!=null && trainingActor(player))
            return player;
        // Explicit native magic provenance only; no owner-chain guessing.
        var owner=OwnedMagicDamage.hunterOwner(victim,source);
        return owner!=null&&trainingActor(owner)?owner:null;
    }
    private static String barehandOwner(LivingEntity victim,DamageSource source){
        if(!source.is(DamageTypes.PLAYER_ATTACK)
                ||!(source.getEntity() instanceof ServerPlayer player)
                ||source.getDirectEntity()!=player
                ||!player.getMainHandItem().isEmpty()
                ||!trainingActor(player))return "";
        return player.getUUID().toString();
    }
    private static ServerPlayer physicalAttacker(DamageSource source){
        if(source.is(DamageTypes.PLAYER_ATTACK)&&source.getEntity() instanceof ServerPlayer player
                &&source.getDirectEntity()==player&&trainingActor(player))return player;
        return null;
    }
    public static void beforeDamage(LivingDamageEvent.Pre event){
        LivingEntity victim=event.getEntity();
        if(!validVictim(victim))return;
        String owner=barehandOwner(victim,event.getSource());
        var physical=physicalAttacker(event.getSource());
        PENDING.put(victim.getUUID(),new Before(victim.getHealth(),
            victim.getMaxHealth(),!owner.isEmpty(),owner,event.getSource(),
            victim.level().getGameTime(),physical==null?"":physical.getUUID().toString(),
            physical==null?BigDecimal.ONE:TrainingRewards.physicalMultiplier(physical)));
        if(PENDING.size()>20000)PENDING.clear();
    }
    private static int window(){
        return PathRegistry.trainingXp().values().stream()
            .mapToInt(x->x.strictWindow()).max().orElse(6000);
    }
    private static void apply(LivingEntity victim,Before first,DamageSource damage){
        CombatProof current=victim.getData(ProgressionAttachments.COMBAT_PROOF.get());
        String owner=barehandOwner(victim,damage);
        boolean full=first.health()>=first.max()-0.0001d;
        if(damage.getEntity() instanceof ServerPlayer p && MonkTraining.magic(damage,p,victim))
            MonkTraining.units(p,"magic_damage",first.health()-Math.max(0,victim.getHealth()));
        recordWeight(victim,first,full);
        var next=current.hit(full,!owner.isEmpty()&&owner.equals(first.attacker()),
            owner,first.tick(),first.max(),window());
        if(!current.equals(next))victim.setData(ProgressionAttachments.COMBAT_PROOF.get(),next);
    }
    public static void afterDamage(LivingDamageEvent.Post event){
        LivingEntity victim=event.getEntity();
        Before previous=PENDING.remove(victim.getUUID());
        if(!validVictim(victim)||event.getNewDamage()<=0)return;
        if(previous!=null&&previous.source()==event.getSource()
                &&victim.getHealth()<previous.health()){
            apply(victim,previous,event.getSource());
        }else{
            // Damage lacking its matching pre-state may count toward an
            // ordinary kill, but can NEVER initiate a strict fist ordeal.
            invalidateWeight(victim);
            CombatProof before=victim.getData(ProgressionAttachments.COMBAT_PROOF.get());
            var after=before.hit(false,false,"",victim.level().getGameTime(),
                victim.getMaxHealth(),window());
            victim.setData(ProgressionAttachments.COMBAT_PROOF.get(),after);
        }
    }
    /** Reuse first committed-damage evidence for Hunter. Lethal first hits can
     * be delivered before the post-damage callback; use the matching observed pre-state.
     */
    public static double baselineHealth(LivingEntity victim){
        var proof=victim.getData(ProgressionAttachments.COMBAT_PROOF.get());
        if(proof.baselineMaxHp()>0)return proof.baselineMaxHp();
        var pending=PENDING.get(victim.getUUID());
        if(pending!=null&&victim.getHealth()<pending.health())return pending.max();
        return victim.getMaxHealth();
    }
    public static void forget(LivingEntity victim){PENDING.remove(victim.getUUID());WEIGHT_PROOFS.remove(victim.getUUID());}
    public static void death(LivingDeathEvent event){
        if(event.isCanceled()||!validVictim(event.getEntity()))return;
        LivingEntity victim=event.getEntity();
        // Some vanilla/modded death paths notify death before post-damage.
        // A lethal observed pre-state may be completed only on real death.
        Before pending=PENDING.remove(victim.getUUID());
        if(pending!=null&&pending.source()==event.getSource()
                &&victim.getHealth()<pending.health())apply(victim,pending,event.getSource());

        var weightReceipt=WEIGHT_PROOFS.remove(victim.getUUID());
        CombatProof proof=victim.getData(ProgressionAttachments.COMBAT_PROOF.get());
        if(proof.settled())return;
        victim.setData(ProgressionAttachments.COMBAT_PROOF.get(),proof.finish());
        ServerPlayer credited=attacker(victim,event.getSource());
        if(credited==null||MartialPaths.alliedKill(credited,victim))return;
        double baseline=proof.baselineMaxHp()>0?proof.baselineMaxHp():victim.getMaxHealth();
        boolean directFistFinisher=credited.getUUID().toString()
            .equals(barehandOwner(victim,event.getSource()));
        boolean monkFinish=directFistFinisher && MonkTraining.opponent(credited,victim);
        if(monkFinish)FlyingKick.killed(credited,victim,event.getSource());
        if(MonkTraining.magic(event.getSource(),credited,victim))MonkTraining.event(credited,"magic_kill");
        long now=victim.level().getGameTime();
        // A finishing punch after magical/indirect damage must not multiply the
        // full kill payout. Use observed committed hits and their actual gear.
        var multiplier=weightReceipt!=null&&weightReceipt.lastSource()==event.getSource()
                &&now>=weightReceipt.tick()&&now-weightReceipt.tick()<=1
                &&physicalAttacker(event.getSource())==credited
                ?weightReceipt.proof().rewardMultiplier(credited.getUUID().toString()):BigDecimal.ONE;
        TrainingRewards.kill(credited,baseline,proof,directFistFinisher,now,multiplier);
        if(directFistFinisher)for(var entry:PathRegistry.trainingXp().entrySet()){
            if(MonkTraining.PATH.equals(entry.getKey())&&!monkFinish)continue;
            if(TrainingRewards.eligible(credited,entry.getKey())
                    &&proof.strict(credited.getUUID().toString(),
                        now,entry.getValue().strictWindow())){
                // This only emits a verified generic completion. It does not
                // automatically grant Wither deeds, gliding, or extra boss MXP.
                var target=Selectors.entityAction("strict_fist_victory",victim);
                io.github.heatwaveqc.tyr.progression.core.ProgressionApi.recordFiltered(credited,target,
                    path->path.id().equals(entry.getKey()));
                for(StrictVictory observer:VICTORY_LISTENERS) {
                    try{observer.completed(credited,victim,entry.getKey());}
                    catch(RuntimeException failure){
                        io.github.heatwaveqc.tyr.progression.ProgressionMod.LOGGER.error(
                            "Strict-victory observer failed for {}",victim.getUUID(),failure);
                    }
                }
            }
        }
    }
}
