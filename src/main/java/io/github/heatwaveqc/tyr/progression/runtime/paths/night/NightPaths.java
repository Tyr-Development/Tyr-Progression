package io.github.heatwaveqc.tyr.progression.runtime.paths.night;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.data.Eligibility;
import io.github.heatwaveqc.tyr.progression.foundation.BloodSkillMath;
import io.github.heatwaveqc.tyr.progression.foundation.Condition.Result;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpPlayerPolicy;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect;
import io.github.heatwaveqc.tyr.progression.runtime.NewbieMode;
import io.github.heatwaveqc.tyr.progression.runtime.forms.JawrFormState;
import io.github.heatwaveqc.tyr.progression.runtime.forms.NativeFormConditions;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.runtime.taming.TamingRuntime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Server-side JAWR listeners. No local affliction, transformation, blood or Fury state. */
public final class NightPaths {
    private NightPaths() {}
    static final String V = "tyr_progression:vampire", W = "tyr_progression:werewolf";
    private static final String VAMP = "dev.sterner.witchery.feature.affliction.vampire.";
    private static final Map<ServerPlayer, Hunt> HUNTS = new WeakHashMap<>();

    /** Short-lived cues and per-target cooldowns. Never retain a player or victim object. */
    static final class Hunt {
        final Map<UUID,Long> marked = new HashMap<>(), fangs = new HashMap<>(), weak = new HashMap<>();
        final Map<UUID,Long> scented = new HashMap<>(), slowed = new HashMap<>();
        final Map<UUID,Long> kills = new HashMap<>();
        long clawUntil, woundedUntil;
        boolean observedLevel, duskLearned;
        int sunTicks=-1;
        boolean chain, sheltered, exposed;
        UUID quarry;
        net.minecraft.world.phys.Vec3 last;
        double followed;
    }

    public static void register() {
        Eligibility.registerFlag(V+"/dark", p -> dark(p) ? Result.PASS : Result.FAIL);
        NeoForge.EVENT_BUS.addListener(NightPaths::tick);
        NightCombat.register();
        WolfPack.register();
    }

    static Hunt hunt(ServerPlayer p) { return HUNTS.computeIfAbsent(p, ignored -> new Hunt()); }
    static boolean usable(ServerPlayer p) {
        return MxpPlayerPolicy.eligible(p) && p.isAlive() && !NewbieMode.isNewbie(p);
    }
    static boolean vampire(ServerPlayer p) { return usable(p) && PathPowers.active(p,V); }
    static boolean werewolf(ServerPlayer p) { return usable(p) && PathPowers.active(p,W); }
    static int v(ServerPlayer p, String power) { return PathPowers.rank(p,"vampire/"+power); }
    static int w(ServerPlayer p, String power) { return PathPowers.rank(p,"werewolf/"+power); }
    static long now(ServerPlayer p) { return p.server.overworld().getGameTime(); }
    static boolean dark(ServerPlayer p) { return p.level().getMaxLocalRawBrightness(p.blockPosition()) <= 7; }
    static boolean night(ServerPlayer p) { return p.level().dimensionType().hasSkyLight() && p.level().isNight(); }
    static boolean moon(ServerPlayer p) { return night(p) && p.level().canSeeSky(p.blockPosition()); }
    static boolean hostile(ServerPlayer p, LivingEntity target) {
        return target instanceof Enemy && !target.isAlliedTo(p) && !p.isAlliedTo(target)
            && !(target instanceof OwnableEntity pet && pet.getOwnerUUID()!=null)
            && !(target instanceof Mob mob && TamingRuntime.hasCompanionReceipt(mob));
    }
    static String species(LivingEntity target) { return BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString(); }
    static boolean ready(ServerPlayer p, String key, long cooldown) {
        String saved=ProgressionApi.mode(p,key,"0");
        if (saved.matches("[0-9]{1,18}") && Long.parseLong(saved)>now(p)) return false;
        return ProgressionApi.setMode(p,key,Long.toString(now(p)+cooldown));
    }

    /** Called only at the JAWR native hunger/heal debit. Never discount an extraction. */
    public static int upkeep(ServerPlayer p, int nominal, int quoted) {
        int rank=v(p,"hematic_efficiency");
        return rank>0 && nativeCall("handleBloodHunger") && NativeFormConditions.jawrShape(p,"BAT")==Result.PASS
            ? Math.min(quoted, BloodSkillMath.price(nominal,rank*.08)) : quoted;
    }

    static boolean nativeCall(String method) {
        return StackWalker.getInstance().walk(frames -> frames.anyMatch(f ->
            f.getClassName().equals(VAMP+"VampireEvents") && f.getMethodName().equals(method)));
    }
    public static int measuredHunger(ServerPlayer p) {
        int rank=v(p,"measured_hunger");
        return rank>0 && nativeCall("handleBloodHealing") ? rank : 0;
    }
    public static int feedingBonus(ServerPlayer p, int accepted, int room, double fraction) {
        if (fraction<=0 || !vampire(p)) return BloodSkillMath.feedingBonus(accepted,room,fraction);
        String key=V+"/feed_fraction";
        String prior=ProgressionApi.mode(p,key,"0");
        var gain=NightRules.gain(accepted,room,fraction,prior.matches("[0-9]{1,6}")?Integer.parseInt(prior):0);
        ProgressionApi.setMode(p,key,Integer.toString(gain.remainder()));
        return gain.units();
    }

    /** Called once after a positive measured native gain. Only a direct donor pays MXP. */
    public static void acceptedFeed(ServerPlayer p, LivingEntity donor, int accepted) {
        if (accepted<=0 || !vampire(p)) return;
        int renewal=v(p,"crimson_renewal");
        if (renewal>0 && p.getHealth()<p.getMaxHealth() && ready(p,V+"/renewal",400)) p.heal(renewal);
        if (donor==null || donor==p) return;
        // A second vampire can return amplified blood. Preserve native feeding but
        // exclude that circular transfer and all bonus units from practice.
        if (!(donor instanceof Player player && JawrFormState.present(player,"vampire"))) {
            PathPowers.reward(p,V+"/accepted_blood",null,accepted);
            PathPowers.reward(p,V+"/donor_species",species(donor),1);
        }
        if (!hostile(p,donor)) return;
        if (v(p,"blood_trail")==0) ProgressionApi.recordExternal(p,V+"/blood_trail");
        if (v(p,"blood_trail")>0) {
            long end=now(p)+80+40L*v(p,"long_scent");
            hunt(p).marked.put(donor.getUUID(),end);
            hunt(p).fangs.put(donor.getUUID(),end);
        }
    }

    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        boolean vampire=vampire(p), wolf=werewolf(p);
        if (!vampire && !wolf) {
            if (HUNTS.remove(p)!=null) WolfPack.removeModifiers(p);
            return;
        }
        Hunt h=hunt(p);
        if (vampire) {
            if (!h.observedLevel || p.tickCount%20==0) {
                nativeLevel(p);
                h.duskLearned=ProgressionApi.track(p,V).skillRank(V+"/dusk_sense")>0;
                h.observedLevel=true;
            }
            daylight(p,h);
        }
        if (wolf) WolfPack.tick(p,h);
        else if (h.quarry!=null || h.clawUntil!=0 || !h.scented.isEmpty()) {
            WolfPack.removeModifiers(p);
            h.quarry=null;
            h.chain=false;
            h.clawUntil=0;
            h.scented.clear();
        }
        if (!vampire && (!h.marked.isEmpty() || h.sheltered)) {
            h.marked.clear();
            h.fangs.clear();
            h.sheltered=h.exposed=h.observedLevel=false;
            h.sunTicks=-1;
        }
        if (p.tickCount%5==0) {
            long tick=now(p);
            h.kills.values().removeIf(t -> t<=tick);
            h.weak.values().removeIf(t -> t<=tick);
            h.slowed.values().removeIf(t -> t<=tick);
            h.fangs.values().removeIf(t -> t<=tick);
            trail(p,h.marked,tick);
            trail(p,h.scented,tick);
        }
    }
    private static void nativeLevel(ServerPlayer p) {
        Object data=MxpReflect.staticCall(VAMP+"VampirePlayerAttachment","getData",p);
        if (!(MxpReflect.call(data,"getLevel") instanceof Integer level) || level<1 || level>10) return;
        String key=V+"/highest_level", previous=ProgressionApi.mode(p,key,"0");
        int high=previous.matches("[0-9]{1,2}")?Integer.parseInt(previous):0;
        if (level<=high) return;
        // The first observation establishes a baseline. Enrollment is not a level-up.
        if (high>0) for (int n=high+1;n<=level;n++) PathPowers.reward(p,V+"/native_level",Integer.toString(n),1);
        ProgressionApi.setMode(p,key,Integer.toString(level));
    }
    private static void daylight(ServerPlayer p,Hunt h) {
        if (!p.level().isDay() || !p.level().dimensionType().hasSkyLight()) {
            h.sheltered=h.exposed=false;
            h.sunTicks=-1;
            return;
        }
        boolean open=p.level().canSeeSky(p.blockPosition());
        if (h.duskLearned) {
            h.sheltered=false;
            if (open && !p.level().isRainingAt(p.blockPosition()) && p.tickCount%40==0 && v(p,"dusk_sense")>0)
                p.displayClientMessage(Component.literal("Dusk Sense • Exposed to daylight"),true);
            return;
        }
        if (!open) {
            if (h.sheltered && !h.exposed && p.tickCount%20!=0) return;
            if (h.sheltered && h.exposed) ProgressionApi.recordExternal(p,V+"/dusk_sense");
            h.sheltered=true;
            h.exposed=false;
        }
        // The native meter rises before damage and can also saturate. In the
        // latter case the actual native sun hit is independent exposure proof.
        if (!h.sheltered || h.exposed) return;
        Object data=MxpReflect.staticCall(VAMP+"VampirePlayerAttachment","getData",p);
        Object reading=MxpReflect.call(data,"getInSunTick");
        int ticks=reading instanceof Integer value ? value : -1;
        h.exposed=NightRules.exposed(open,h.sunTicks,ticks);
        h.sunTicks=ticks;
    }

    private static void trail(ServerPlayer p, Map<UUID,Long> marks,long tick) {
        marks.entrySet().removeIf(mark -> {
            if (mark.getValue()<=tick || !(p.serverLevel().getEntity(mark.getKey()) instanceof LivingEntity e)
                || !e.isAlive() || !hostile(p,e)) return true;
            p.serverLevel().sendParticles(p,ParticleTypes.CRIMSON_SPORE,true,
                e.getX(),e.getY(.75),e.getZ(),5,.25,.2,.25,0);
            return false;
        });
    }

    /** Only used after food consumption and actual wolf healing have both been observed. */
    public static void wolfFed(ServerPlayer p,Wolf wolf,float actualHealing) {
        if (!werewolf(p) || !wolf.isOwnedBy(p) || !(actualHealing>0)) return;
        int rank=w(p,"rootsong");
        if (rank>0) wolf.heal(actualHealing*.30f*rank);
    }
}
