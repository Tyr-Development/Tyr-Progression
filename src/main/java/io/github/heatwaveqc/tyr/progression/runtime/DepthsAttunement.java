package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.foundation.AttributeProjectionPolicy;
import io.github.heatwaveqc.tyr.progression.foundation.AttributeProjectionPolicy.Contribution;
import io.github.heatwaveqc.tyr.progression.foundation.Condition;
import io.github.heatwaveqc.tyr.progression.runtime.forms.ProviderFlags;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.ModList;

/** Aquamirae owns damage scaling, combatant tags, base values, native buffs and caps. */
final class DepthsAttunement {
    private DepthsAttunement(){}
    private static final Set<String> ATTRIBUTES=Set.of("aquamirae:depths_fury","aquamirae:depths_resilience");
    private static final boolean SUPPORTED=ModList.get().getModContainerById("aquamirae")
        .map(c->"7.2.13".equals(c.getModInfo().getVersion().toString())).orElse(false);

    static AttributeProjectionPolicy.Selection selection(ServerPlayer p,Consumer<Contribution> project){
        if(!SUPPORTED||ProviderFlags.dragonSpecies(p,"dragonsurvival:sea_dragon")!=Condition.Result.PASS)
            return new AttributeProjectionPolicy.Selection(project);
        // Native form V supplies the same benefit as a trained Monk, once.
        for(String name:ATTRIBUTES)project.accept(new Contribution(
            "sea_dragon/"+name.substring(name.indexOf(':')+1),name,"add_multiplied_base",.5));
        return new AttributeProjectionPolicy.Selection(row->{
            if(!ATTRIBUTES.contains(row.attribute()))project.accept(row);
        });
    }

    /** Called only after positive actual damage from an independent non-player enemy. */
    static void survived(ServerPlayer defender,LivingEntity attacker){
        if(SUPPORTED&&defender.isAlive()&&defender.getHealth()>0
                &&Selectors.entity("#aquamirae:affected_by_depths_resilience",attacker)
                &&MonkTraining.opponent(defender,attacker))
            ProgressionApi.recordExternal(defender,"tyr_progression:practice/depths_survival");
    }
}
