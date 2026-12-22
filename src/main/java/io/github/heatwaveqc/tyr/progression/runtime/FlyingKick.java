package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.data.MechanicalSpec;
import io.github.heatwaveqc.tyr.progression.foundation.FlyingKickMath;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import java.util.Comparator;
import java.util.function.BooleanSupplier;

/** Server-owned attack launch. Ordinary punches still supply crit evidence and Elemental Chain. */
public final class FlyingKick {
    private FlyingKick(){}
    private static final ThreadLocal<Attempt> CURRENT=new ThreadLocal<>();
    private static final class Attempt {
        final ServerPlayer player;
        final LivingEntity primary;
        EffectRuntime.Active chain;
        final float charge;
        Vec3 impact;
        boolean critical,killed;
        DamageSource punch;
        boolean hurtSeen, committed;
        Attempt(ServerPlayer player,LivingEntity primary){this.player=player;this.primary=primary;this.charge=player.getAttackStrengthScale(0.5F);}
    }
    private record Strike(LivingEntity victim, DamageSource source) {}
    private static final ThreadLocal<Strike> STRIKE = new ThreadLocal<>();
    public static void register(){
        var bus=NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.LOWEST,FlyingKick::critical);
        bus.addListener(EventPriority.LOWEST,(LeftClickBlock e)->{
            if(!e.isCanceled() && e.getAction()==LeftClickBlock.Action.START
                    && e.getEntity() instanceof ServerPlayer p && launch(p)) e.setCanceled(true);
        });
        bus.addListener(EventPriority.LOWEST,(AttackEntityEvent e)->{
            if(!e.isCanceled() && e.getEntity() instanceof ServerPlayer p && launch(p)) e.setCanceled(true);
        });
    }
    private static boolean actor(ServerPlayer p){
        return p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&!NewbieMode.isNewbie(p)
            &&!(p instanceof FakePlayer)&&p.getMainHandItem().isEmpty();
    }
    /** Scope lasts exactly one native Player.attack invocation, even on exception. */
    public static void attack(Player player,Entity target,Runnable original){
        Attempt outer=CURRENT.get();
        if(outer!=null){
            CURRENT.remove();
            try{original.run();}finally{CURRENT.set(outer);}
            return;
        }
        if(!(player instanceof ServerPlayer p)||!(target instanceof LivingEntity living)||!actor(p)){
            original.run();return;
        }
        Attempt a=new Attempt(p,living);
        a.chain=ElementalChain.select(p,living,a.charge);
        CURRENT.set(a);
        try{
            original.run();
            if(a.committed&&actor(p)&&p.level()==living.level()){
                if(a.critical){
                    MonkTraining.event(p,"aerial_hit");
                    if(a.killed) MonkTraining.event(p,"aerial_kill");
                }
                if(a.chain!=null)ElementalChain.release(p,living,a.impact,a.chain);
            }
        }finally{CURRENT.remove();}
    }
    public static boolean areaAttack(DamageSource source){
        var strike=STRIKE.get();return strike!=null && strike.source()==source;
    }
    private static double radius(EffectRuntime.Active a){
        return FlyingKickMath.radius(MechanicalSpec.number(a.effect().params(),"base_radius",0,0,16),
            a.effect().amountPerRank(),a.rank());
    }
    private static boolean clearBelow(ServerPlayer p,double blocks){
        var b=p.getBoundingBox();
        // Only real collision geometry under the feet; not fall distance, entities or a ray through air.
        var below=new AABB(b.minX,b.minY-blocks+1e-5,b.minZ,b.maxX,b.minY-1e-5,b.maxZ);
        return !p.level().getBlockCollisions(p,below).iterator().hasNext();
    }
    private static void critical(CriticalHitEvent event){
        Attempt a=CURRENT.get();
        if(a!=null && event.getEntity()==a.player && event.getTarget()==a.primary)
            a.critical=event.isVanillaCritical() && event.isCriticalHit()
                && Selectors.entity("#tyr_progression:classic/hostiles",a.primary)
                && MonkTraining.opponent(a.player,a.primary);
    }
    /** Observe only the committed primary punch, excluding sweeps and secondary damage. */
    public static boolean primary(Entity target,DamageSource source,float amount,BooleanSupplier original){
        Attempt a=CURRENT.get();
        if(a==null||(!a.critical&&a.chain==null)||a.hurtSeen||target!=a.primary||source.getEntity()!=a.player
            ||source.getDirectEntity()!=a.player||!source.is(DamageTypes.PLAYER_ATTACK))return original.getAsBoolean();
        a.hurtSeen=true;
        a.punch=source;
        a.impact=a.primary.position();

        float health=a.primary.getHealth(),absorption=a.primary.getAbsorptionAmount();
        boolean accepted=original.getAsBoolean();
        a.committed=accepted&&Float.isFinite(amount)&&amount>0
            &&(a.primary.getHealth()<health||a.primary.getAbsorptionAmount()<absorption);
        return accepted;
    }
    static void killed(ServerPlayer player, LivingEntity victim, DamageSource source){
        Attempt attack=CURRENT.get();
        if(attack!=null && attack.primary==victim && attack.player==player && attack.punch==source)
            attack.killed=true;
        Strike strike=STRIKE.get();
        if(strike!=null && strike.source()==source && strike.victim()==victim){
            MonkTraining.event(player,"kick_kill");
            MonkTraining.event(player,"aerial_kill");
        }
    }

    // Translate the whole player box. Clipping only the eye ray misses narrow gaps and ceilings.
    private static boolean clear(ServerPlayer p,AABB start,Vec3 offset){
        for(var shape:p.level().getBlockCollisions(p,start.expandTowards(offset)))
            for(var piece:shape.toAabbs())
                if(FlyingKickMath.onRoute(piece,start,offset))return false;
        return true;
    }

    public static boolean launch(ServerPlayer p){
        if(!actor(p)||p.onGround()||p.isPassenger()||p.isSleeping()||STRIKE.get()!=null)return false;
        var selected=ActiveEffects.type(p,"flying_kick").stream().filter(a->radius(a)>0)
            .max(Comparator.comparingDouble(FlyingKick::radius)).orElse(null);
        if(selected==null||!clearBelow(p,MechanicalSpec.number(selected.effect().params(),"min_clearance",1,1,4)))return false;
        var level=p.serverLevel();
        var eye=p.getEyePosition();
        // Block clipping excludes the endpoint. Include the five-block face within collision tolerance.
        var end=eye.add(p.getLookAngle().normalize().scale(5.0+1e-7));
        var hit=level.clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        if(hit.getType()!=HitResult.Type.BLOCK)return false;
        var pos=hit.getBlockPos();
        var support=level.getBlockState(pos);
        if(support.isBurning(level,pos)||support.is(net.minecraft.world.level.block.Blocks.CACTUS)
                ||support.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK))return false;
        var shape=support.getCollisionShape(level,pos,CollisionContext.of(p));
        if(shape.isEmpty())return false;
        var to=Vec3.atBottomCenterOf(pos).add(0,shape.max(net.minecraft.core.Direction.Axis.Y),0);
        var delta=to.subtract(p.position());
        var body=p.getBoundingBox();
        var landing=body.move(delta);
        var feet=net.minecraft.core.BlockPos.containing(to);
        if(level.getBlockState(feet).isBurning(level,feet)||level.getBlockState(feet.above()).isBurning(level,feet.above()))return false;
        if(!level.getWorldBorder().isWithinBounds(landing)||landing.maxY>level.getMaxBuildHeight()
                ||!level.noCollision(p,landing)||!level.getBlockCollisions(p,landing.move(0,-0.01,0)).iterator().hasNext())return false;
        // Rise before crossing a ledge, descend after crossing its lip.
        var first=delta.y>0?new Vec3(0,delta.y,0):new Vec3(delta.x,0,delta.z);
        var box=body.deflate(1e-6);
        if(!clear(p,box,first)||!clear(p,box.move(first),delta.subtract(first)))return false;

        double r=radius(selected);
        float charge=p.getAttackStrengthScale(0.5F);
        float damage=(float)p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)
            *(0.2F+charge*charge*0.8F);
        var targets=level.getEntitiesOfClass(LivingEntity.class,body.expandTowards(delta).inflate(r),
            t->t!=p && (FlyingKickMath.inRadius(t.position().distanceToSqr(to),r)
                ||FlyingKickMath.onRoute(t.getBoundingBox(),body,first)
                ||FlyingKickMath.onRoute(t.getBoundingBox(),body.move(first),delta.subtract(first))) && p.hasLineOfSight(t));
        p.teleportTo(to.x,to.y,to.z);
        p.resetFallDistance();
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked=true;
        p.resetAttackStrengthTicker();
        for(var t:targets){
            if(!actor(p)||p.level()!=level)break;
            if(t.level()!=level||!eligible(p,selected,t))continue;
            var source=p.damageSources().playerAttack(p);
            STRIKE.set(new Strike(t,source));
            try{t.hurt(source,damage);}finally{STRIKE.remove();}
        }
        level.playSound(null,to.x,to.y,to.z,SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.PLAYERS,1F,0.85F);
        level.sendParticles(ParticleTypes.POOF,to.x,to.y+0.25,to.z,16,r/2,0.1,r/2,0);
        return true;
    }
    private static boolean eligible(ServerPlayer p,EffectRuntime.Active selected,LivingEntity t){
        if(!t.isAlive())return false;
        // Both bundled kicks use the legacy training tag. Keep custom kick targets scoped.
        String selector=selected.effect().selector();
        boolean matches="#tyr_progression:monk_training_hostiles".equals(selector)
            ? t instanceof Enemy || (t instanceof Mob mob && mob.getTarget()==p)
            : Selectors.entity(selector,t);
        return matches && MonkTraining.opponent(p,t)
            && !io.github.heatwaveqc.tyr.progression.runtime.paths.martial.MartialPaths.alliedKill(p,t)
            && MechanicalEffects.areaAllowed(p,t);
    }
}
