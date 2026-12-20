package io.github.heatwaveqc.tyr.progression.runtime.paths.night;

import static io.github.heatwaveqc.tyr.progression.runtime.paths.night.NightPaths.*;

import io.github.heatwaveqc.tyr.library.attribute.OwnedAttributeModifiers;
import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.runtime.SkillActivation;
import io.github.heatwaveqc.tyr.progression.runtime.forms.NativeBiteContext;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.runtime.paths.martial.MartialPaths;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;

/** Affliction-wide pack deeds, private tracking and explicitly shape-bound hunting. */
final class WolfPack {
    private WolfPack() {}
    private static final ResourceLocation CHAIN=ResourceLocation.parse(W+"/momentum");
    private static final ResourceLocation CHASE=ResourceLocation.parse(W+"/chase");

    static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,WolfPack::kill);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW,WolfPack::jump);
    }

    private static void jump(LivingEvent.LivingJumpEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !werewolf(p) || !NativeBiteContext.wolf(p)) return;
        int rank=w(p,"pouncing_leap");
        if (rank==0) return;
        Vec3 motion=p.getDeltaMovement();
        p.setDeltaMovement(motion.x,NightRules.leap(motion.y,p.getGravity(),rank),motion.z);
        p.hurtMarked=true;
    }

    static void wound(ServerPlayer p,LivingEntity target) {
        if (!target.isAlive()) return;
        Hunt h=hunt(p);
        if (!target.getUUID().equals(h.quarry)) {
            h.quarry=target.getUUID();
            h.last=p.position();
            h.followed=0;
        }
        if (w(p,"blood_scent")>0) h.scented.put(target.getUUID(),now(p)+120);
        if (NativeBiteContext.wolf(p)) witness(p);
    }

    private static void witness(ServerPlayer p) {
        if (moon(p)) PathPowers.reward(p,W+"/moon_phase",Integer.toString(p.level().getMoonPhase()),1);
    }

    private static void kill(LivingDeathEvent e) {
        if (e.isCanceled()) return;
        var target=e.getEntity();
        var killer=e.getSource().getEntity();
        if (killer instanceof Wolf wolf && wolf.getOwner() instanceof ServerPlayer owner && werewolf(owner)
            && target.getUUID().equals(hunt(owner).quarry) && owner.distanceToSqr(wolf)<=144
            && hostile(owner,target) && !MartialPaths.alliedKill(owner,target)) {
            // The wolf can finish a shared hunt, but it never earns the owner's beast kill.
            ProgressionApi.recordExternal(owner,W+"/grove_howl");
            return;
        }
        if (!(killer instanceof ServerPlayer p) || !werewolf(p) || !hostile(p,target)
            || MartialPaths.alliedKill(p,target) || hunt(p).kills.putIfAbsent(target.getUUID(),now(p)+40)!=null) return;
        if (ProgressionApi.track(p,W).skillRank(W+"/grove_howl")==0 &&
            pack(p,12).stream().anyMatch(wolf -> wolf.getTarget()==target || wolf.getLastHurtMob()==target))
            ProgressionApi.recordExternal(p,W+"/grove_howl");
        if (!NativeBiteContext.wolf(p)) return;
        PathPowers.reward(p,W+"/beast_kill",null,1);
        PathPowers.reward(p,W+"/hunted_species",species(target),1);
        witness(p);
        int recovery=w(p,"bloodlust_recovery");
        if (recovery>0 && p.getHealth()<p.getMaxHealth() && ready(p,W+"/bloodlust",240)) p.heal(2*recovery);
    }

    static void tick(ServerPlayer p,Hunt h) {
        boolean beast=NativeBiteContext.wolf(p);
        if (!beast || !p.getMainHandItem().isEmpty() || h.clawUntil<=now(p)) {
            h.chain=false;
            h.clawUntil=0;
        }
        modifier(p,Attributes.ATTACK_SPEED,CHAIN,h.chain?.20*w(p,"savage_momentum"):0);
        boolean pursuing=follow(p,h);
        double speed=beast && pursuing && moon(p) ? w(p,"lunar_chase")*(p.level().getMoonPhase()==0?.30:.15) : 0;
        modifier(p,Attributes.MOVEMENT_SPEED,CHASE,speed);
        if (beast && p.tickCount%20==0 && p.getFoodData().getFoodLevel()>0 && p.getHealth()<p.getMaxHealth()) {
            int rank=w(p,"regenerative_flesh");
            if (rank>0) p.heal(rank*(h.woundedUntil>now(p)?.15f:.30f));
        }
        if (w(p,"grove_howl")>0) howl(p);
    }

    private static boolean follow(ServerPlayer p,Hunt h) {
        if (h.quarry==null) return false;
        if (!(p.serverLevel().getEntity(h.quarry) instanceof LivingEntity target) || !target.isAlive()
            || !hostile(p,target)) {
            h.quarry=null;
            return false;
        }
        Vec3 step=p.position().subtract(h.last);
        double progress=step.dot(target.position().subtract(h.last).normalize());
        h.last=p.position();
        if (p.isPassenger() || step.lengthSqr()>64 || progress<=0) return false;
        if (w(p,"blood_scent")==0) {
            h.followed=NightRules.pursuit(h.followed,step.length(),progress);
            if (h.followed>=100) ProgressionApi.recordExternal(p,W+"/blood_scent");
        }
        return h.scented.getOrDefault(h.quarry,0L)>now(p);
    }

    private static List<Wolf> pack(ServerPlayer p,int radius) {
        return p.serverLevel().getEntitiesOfClass(Wolf.class,p.getBoundingBox().inflate(radius),
            wolf -> wolf.isAlive() && wolf.isOwnedBy(p) && p.distanceToSqr(wolf)<=radius*radius);
    }

    private static void howl(ServerPlayer p) {
        // Use the activation's saved cooldown boundary as a durable one-call receipt.
        String key=W+"/last_howl";
        String token=Long.toString(now(p)+SkillActivation.remaining(p,W,W+"/grove_howl"));
        if (ProgressionApi.mode(p,key,"0").equals(token) || !ProgressionApi.setMode(p,key,token)) return;
        p.level().playSound(null,p.blockPosition(),SoundEvents.WOLF_HOWL,SoundSource.PLAYERS,1,1);
        int heal=moon(p)?2*w(p,"moonlit_renewal"):0;
        int radius=12+3*w(p,"pack_moon");
        for (Wolf wolf : p.serverLevel().getEntitiesOfClass(Wolf.class,p.getBoundingBox().inflate(radius))) {
            if (!wolf.isAlive() || p.distanceToSqr(wolf)>radius*radius) continue;
            if (wolf.isOwnedBy(p)) {
                wolf.setOrderedToSit(false);
                wolf.getNavigation().moveTo(p,1.2);
            } else if (!(wolf.getOwner() instanceof ServerPlayer ally && p.isAlliedTo(ally))) continue;
            if (heal>0) wolf.heal(heal);
        }
    }

    static void removeModifiers(ServerPlayer p) {
        modifier(p,Attributes.ATTACK_SPEED,CHAIN,0);
        modifier(p,Attributes.MOVEMENT_SPEED,CHASE,0);
    }
    private static void modifier(ServerPlayer p,Holder<Attribute> type,ResourceLocation key,double value) {
        var attribute=p.getAttribute(type);
        if (attribute!=null) OwnedAttributeModifiers.reconcileTransient(attribute,key,value,
            AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    }
}
