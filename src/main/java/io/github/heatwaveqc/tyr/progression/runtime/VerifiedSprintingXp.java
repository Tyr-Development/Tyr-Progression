package io.github.heatwaveqc.tyr.progression.runtime;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import java.util.HashMap;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/** Sprinting and native gliding share one horizontal distance and fractional XP carry. */
public final class VerifiedSprintingXp {
    private VerifiedSprintingXp() {}
    private record Sample(Vec3 at,ResourceKey<Level> dimension,long tick,double fraction,BigDecimal multiplier,BigDecimal fractionMultiplier) {}
    private static final Map<UUID,Sample> LAST=new HashMap<>();
    private static final double MAX_BLOCKS_PER_TICK=4.0;

    public static void tick(ServerPlayer player){
        var dimension=player.level().dimension();
        long now=player.level().getGameTime();
        Vec3 at=player.position();
        Sample old=LAST.get(player.getUUID());
        double fraction=old==null?0:old.fraction();
        var current=TrainingRewards.physicalMultiplier(player);
        var fractionMultiplier=old==null?BigDecimal.ONE:old.fractionMultiplier();
        boolean valid=(player.isSprinting()||player.isFallFlying())
            &&!player.isPassenger()&&!player.getAbilities().flying
            &&player.hurtTime==0&&player.isAlive();
        if(old!=null&&now==old.tick()+1&&old.dimension()==dimension&&valid){
            double distance=Math.hypot(at.x-old.at().x,at.z-old.at().z);
            if(Double.isFinite(distance)&&distance>0&&distance<=MAX_BLOCKS_PER_TICK){
                var intervalMultiplier=old.multiplier().min(current);
                var awardMultiplier=fraction>0?fractionMultiplier.min(intervalMultiplier):intervalMultiplier;
                double accumulated=fraction+distance;
                long whole=(long)Math.floor(accumulated+1e-9);
                fraction=accumulated-whole;
                if(whole>0)TrainingRewards.sprint(player,whole,awardMultiplier);
                fractionMultiplier=whole>0?intervalMultiplier:awardMultiplier;
            }
        }
        LAST.put(player.getUUID(),new Sample(at,dimension,now,fraction,current,fractionMultiplier));
    }
    public static void forget(ServerPlayer player){LAST.remove(player.getUUID());}
}
