package io.github.heatwaveqc.tyr.progression.mxp.hooks;

import io.github.heatwaveqc.tyr.progression.mxp.MxpMod;
import io.github.heatwaveqc.tyr.progression.mxp.MxpService;
import io.github.heatwaveqc.tyr.progression.mxp.core.RitualRewards;
import net.minecraft.server.level.ServerPlayer;

/** Shared native-only success settlement. Does not start, tick, or modify any ritual. */
public final class RitualSettlement {
    private RitualSettlement(){}
    public static boolean settle(ServerPlayer player,RitualRewards.Receipt receipt){
        if(receipt==null||!receipt.practiced()||!MxpPlayerPolicy.eligible(player)||!player.getUUID().equals(receipt.actor()))return false;
        io.github.heatwaveqc.tyr.progression.runtime.MonkTraining.event(player,"ritual");
        // Only practiced receipts have a pinned recipe. Goety add-on recipes use the same altar.
        String provider=receipt.recipeId().split(":",2)[0];
        io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.Fieldwork.ritual(player,
            provider.equals("goety_cataclysm") ? "goety" : provider);
        var rule=receipt.rule();
        if(rule==null||!MxpMod.active())return false;
        if(rule.band().repeat()==0&&MxpService.inspect(player).firstCompletions().contains("ritual:"+rule.family()))return false;
        try {
            var status=MxpService.ritual(player,rule.family(),receipt.transaction(),rule.band().first(),rule.band().repeat());
            MagicAffinityReceipts.publish(player,"tyr_progression:ritual",receipt.transaction(),status,NativeMagicIdentity.ritual(receipt.recipeId()));
            return status.accepted();
        } catch(RuntimeException e){
            MxpMod.LOGGER.error("MXP ritual settlement failed ({})",receipt.recipeId(),e);
            return false;
        }
    }
}
