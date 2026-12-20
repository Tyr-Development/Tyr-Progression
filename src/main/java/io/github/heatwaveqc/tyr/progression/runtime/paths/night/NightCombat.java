package io.github.heatwaveqc.tyr.progression.runtime.paths.night;

import static io.github.heatwaveqc.tyr.progression.runtime.paths.night.NightPaths.*;

import io.github.heatwaveqc.tyr.progression.foundation.StatusPolicy;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect;
import io.github.heatwaveqc.tyr.progression.runtime.StatusRuntime;
import io.github.heatwaveqc.tyr.progression.runtime.forms.NativeBiteContext;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;

/** Resolve a single direct hit and spend marks only after confirmed damage. */
final class NightCombat {
    private NightCombat() {}
    private static final String WOLF_EVENTS="dev.sterner.witchery.feature.affliction.werewolf.WerewolfEvents";

    static void register() {
        NeoForge.EVENT_BUS.addListener(NightCombat::critical);
        NeoForge.EVENT_BUS.addListener(NightCombat::incoming);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,NightCombat::resist);
        NeoForge.EVENT_BUS.addListener(NightCombat::hit);
    }

    private static void critical(CriticalHitEvent e) {
        if (e.isCriticalHit() || e.isVanillaCritical() || !(e.getEntity() instanceof ServerPlayer p)
            || !vampire(p) || !night(p)) return;
        int rank=v(p,"predatory_precision");
        if (rank>0 && p.getRandom().nextDouble()<.06*rank) {
            e.setCriticalHit(true);
            e.setDamageMultiplier(Math.max(1.5f,e.getDamageMultiplier()));
        }
    }

    private static boolean direct(DamageSource source) {
        return source.is(DamageTypes.PLAYER_ATTACK) && source.getEntity()==source.getDirectEntity();
    }
    private static boolean wounded(LivingEntity e) { return e.getHealth()<e.getMaxHealth()*.5; }

    private static void incoming(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || !(e.getAmount()>0)) return;
        DamageSource source=e.getSource();
        LivingEntity target=e.getEntity();
        if (target instanceof ServerPlayer p && source.is(DamageTypeTags.IS_PROJECTILE)
            && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            double chance=vampire(p) && p.isCrouching() && dark(p) ? .05*v(p,"night_veil") : 0;
            if (werewolf(p) && source.getDirectEntity() instanceof Projectile projectile
                && projectile.getDeltaMovement().lengthSqr()>0 && NativeBiteContext.wolf(p))
                chance+=.06*w(p,"arrow_awareness");
            if (chance>0 && p.getRandom().nextDouble()<chance) {
                e.setCanceled(true);
                return;
            }
        }
        if (source.getEntity() instanceof Wolf wolf && source.getDirectEntity()==wolf
            && wolf.getOwner() instanceof ServerPlayer owner && werewolf(owner) && w(owner,"grove_howl")>0) {
            amplify(e,.20*w(owner,"grove_chorus"));
            return;
        }
        if (!direct(source) || !(source.getEntity() instanceof ServerPlayer p)
            || !NativeBiteContext.eligible(p,target,source)) return;
        String bite=NativeBiteContext.kind(p,target,source);
        if (bite!=null) {
            if (NativeBiteContext.VAMPIRE.equals(bite) && vampire(p)) amplify(e,.20*v(p,"sanguine_attunement"));
            return;
        }
        boolean beast=werewolf(p) && NativeBiteContext.wolf(p);
        boolean vamp=vampire(p);
        if (!beast && !vamp) return;
        boolean prey=hostile(p,target) && wounded(target);
        Hunt h=hunt(p);
        UUID id=target.getUUID();
        amplify(e,NightRules.melee(
            vamp && h.fangs.getOrDefault(id,0L)>now(p) ? v(p,"fang_training") : 0,
            vamp && prey ? v(p,"blood_duelist") : 0,
            beast && p.getMainHandItem().isEmpty() ? w(p,"rending_claws") : 0,
            beast && p.getHealth()<p.getMaxHealth()*.35 ? w(p,"primal_fury") : 0,
            beast && prey && h.scented.getOrDefault(id,0L)>now(p) ? w(p,"predators_focus") : 0));
    }

    private static void amplify(LivingIncomingDamageEvent e,double bonus) {
        if (bonus>0) e.setAmount((float)Math.min(Float.MAX_VALUE,e.getAmount()+e.getOriginalAmount()*bonus));
    }

    private static void resist(LivingDamageEvent.Pre e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !werewolf(p)) return;
        var s=e.getSource();
        if (s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        boolean physical=s.is(DamageTypes.PLAYER_ATTACK) || s.is(DamageTypes.MOB_ATTACK)
            || s.is(DamageTypes.MOB_ATTACK_NO_AGGRO) || s.is(DamageTypeTags.IS_PROJECTILE);
        int hide=physical && wounded(p) ? w(p,"unbreakable_beast") : 0;
        int tempered=w(p,"tempered_against_silver");
        if (hide==0 && tempered==0) return;
        // Both audited JAWR versions use this exact predicate to classify the
        // native weakness, including silver projectiles and weapon fallbacks.
        // An unreadable classification must never grant ordinary resistance.
        Boolean silver=silverAttack(s);
        if (silver==null) return;
        double factor=NightRules.resistance(silver,physical,wounded(p),hide,tempered);
        if (factor<1) e.setNewDamage((float)(factor*e.getNewDamage()));
    }

    private static Boolean silverAttack(DamageSource source) {
        try {
            Object owner=Class.forName(WOLF_EVENTS).getField("INSTANCE").get(null);
            Object result=MxpReflect.call(owner,"isSilverAttack",source);
            return result instanceof Boolean silver ? silver : null;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException unavailable) {
            return null;
        }
    }

    private static void hit(LivingDamageEvent.Post e) {
        if (!(e.getNewDamage()>0)) return;
        DamageSource s=e.getSource();
        LivingEntity target=e.getEntity();
        if (target instanceof ServerPlayer defender) {
            if (werewolf(defender) && s.getEntity() instanceof LivingEntity foe && hostile(defender,foe))
                hunt(defender).woundedUntil=now(defender)+100;
            if (vampire(defender) && hunt(defender).sheltered && nativeCall("handleSunDamage"))
                hunt(defender).exposed=true;
        }
        if (!(s.getEntity() instanceof ServerPlayer p) || !NativeBiteContext.eligible(p,target,s)) return;
        boolean wolf=werewolf(p);
        if (wolf && hostile(p,target)) WolfPack.wound(p,target);
        if (!direct(s)) return;
        String bite=NativeBiteContext.kind(p,target,s);
        if (NativeBiteContext.WOLF.equals(bite) && wolf)
            apply(p,target,hunt(p).slowed,"minecraft:slowness",w(p,"bite_techniques"));
        if (bite!=null) return;
        if (vampire(p)) {
            Hunt h=hunt(p);
            h.fangs.remove(target.getUUID());
            if (night(p)) apply(p,target,h.weak,"minecraft:weakness",v(p,"elder_presence"));
        }
        if (wolf && p.getMainHandItem().isEmpty() && NativeBiteContext.wolf(p)) {
            Hunt h=hunt(p);
            h.chain=h.clawUntil>now(p);
            h.clawUntil=now(p)+80;
        }
    }

    private static void apply(ServerPlayer p,LivingEntity target,Map<UUID,Long> cooldown,String effect,int ranks) {
        if (ranks<=0 || !target.isAlive() || cooldown.getOrDefault(target.getUUID(),0L)>now(p)) return;
        cooldown.put(target.getUUID(),now(p)+200);
        StatusRuntime.apply(target,new StatusPolicy(effect,0,ranks*20));
    }
}
