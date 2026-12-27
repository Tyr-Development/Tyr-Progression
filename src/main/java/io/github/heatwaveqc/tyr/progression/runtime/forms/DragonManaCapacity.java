package io.github.heatwaveqc.tyr.progression.runtime.forms;

import io.github.heatwaveqc.tyr.progression.foundation.Condition;
import io.github.heatwaveqc.tyr.progression.foundation.DragonRates;
import io.github.heatwaveqc.tyr.progression.runtime.ClientPowerSnapshot;
import net.minecraft.world.entity.player.Player;
import io.github.heatwaveqc.tyr.progression.foundation.MagicSkillMath;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect;
import io.github.heatwaveqc.tyr.progression.runtime.MagicSkillRuntime;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import io.github.heatwaveqc.tyr.progression.foundation.NativeProviderVersions;
import net.neoforged.fml.ModList;
import java.util.Map;

/** Dragon Survival's own learned Magic rank supplies the intrinsic mana
 * reference. Project a syncable native attribute bonus, not a second pool. */
public final class DragonManaCapacity {
    private DragonManaCapacity(){}
    public static final String SOURCE="dragonsurvival:personal_mana";
    public static final String ATTRIBUTE="dragonsurvival:mana";
    private static final String MAGIC_DATA="by.dragonsurvivalteam.dragonsurvival.registry.attachments.MagicData";
    private static final double LIMIT=MagicSkillMath.LARGE_PERSONAL_CAPACITY_LIMIT;

    private static final String ABILITY="dragonsurvival:ability";
    private static final class Support {
        static final boolean PRICING=ModList.get().getModContainerById("dragonsurvival")
            .filter(c->"2.0.76".equals(c.getModInfo().getVersion().toString())).isPresent();
    }

    public static DragonRates rates(Player actor) {
        if (!Support.PRICING) return DragonRates.NONE;
        if (!(actor instanceof ServerPlayer player)) return ClientPowerSnapshot.dragonRates(actor);
        if (ProviderFlags.nativeDragon(player)!=Condition.Result.PASS) return DragonRates.NONE;
        return new DragonRates(MagicSkillRuntime.contribution(player,"magic_cost_discount",ABILITY,.95),
                MagicSkillRuntime.contribution(player,"magic_cooldown_reduction",ABILITY,.95));
    }

    public static double bonus(ServerPlayer player){
        double rate=MagicSkillRuntime.contribution(player,"magic_resource_capacity",SOURCE,LIMIT);
        if(rate<=0||player.getServer()==null||!player.getServer().isSameThread()||
            ModList.get().getModContainerById("dragonsurvival")
                .filter(c->NativeProviderVersions.dragon(c.getModInfo().getVersion().toString())).isEmpty())return 0;
        String species=null;
        for(String name:java.util.List.of("cave","sea","forest")){
            var state=ProviderFlags.dragonSpecies(player,"dragonsurvival:"+name+"_dragon");
            if(state==Condition.Result.UNAVAILABLE)return 0;
            if(state==Condition.Result.PASS){
                if(species!=null)return 0;
                species=name;
            }
        }
        if(species==null)return 0;
        Object magic=MxpReflect.staticCall(MAGIC_DATA,"getData",player);
        Object raw=MxpReflect.call(magic,"getAbilities");
        if(!(raw instanceof Map<?,?> abilities))return 0;
        String ability="dragonsurvival:"+species+"_magic";
        for(var entry:abilities.entrySet()){
            if(!(entry.getKey() instanceof ResourceKey<?> key)||!key.location().toString().equals(ability))continue;
            Object level=MxpReflect.call(entry.getValue(),"level");
            return level instanceof Integer rank?bonusForRank(rank,rate):0;
        }
        return 0;
    }

    /** Native base 1 plus the exact species' paid Magic rank (0..10).
     * Body, equipment, other modifiers and temporary vanilla XP mana are
     * not multiplied. Native attribute cap and storage reconciliation remain. */
    static double bonusForRank(int learned,double rate){
        if(learned<0||learned>10)return 0;
        return (1.0+learned)*MagicSkillMath.cap(rate,LIMIT);
    }
}
