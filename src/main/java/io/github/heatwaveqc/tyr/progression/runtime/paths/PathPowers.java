package io.github.heatwaveqc.tyr.progression.runtime.paths;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import io.github.heatwaveqc.tyr.progression.runtime.ActiveEffects;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiPredicate;
import net.minecraft.server.level.ServerPlayer;

/** Access to live, server-resolved abilities and shared measured event rewards. */
public final class PathPowers {
    private PathPowers() {}
    private static final List<BiPredicate<ServerPlayer,String>> RESPEC=new ArrayList<>();

    public static void registerRespecVeto(BiPredicate<ServerPlayer,String> allows) {
        RESPEC.add(allows);
    }
    public static boolean canRespec(ServerPlayer player,String path) {
        for(var rule:RESPEC)if(!rule.test(player,path))return false;
        return true;
    }
    public static boolean active(ServerPlayer player,String path) {
        return player.getData(ProgressionAttachments.LEDGER.get()).get(path).joined()
            && PathRegistry.eligible(player,path);
    }
    public static int rank(ServerPlayer player,String power) {
        int rank=0;
        for(var active:ActiveEffects.type(player,"path_power/"+power))
            rank=Math.max(rank,active.rank());
        return rank;
    }

    /** One invocation for one committed action. Null firstId means repeatable.
     * The catalog owns the price. Multiple eligible subscribers still pay once. */
    public static boolean reward(ServerPlayer player,String key,String firstId,double units) {
        return award(player,key,"action:"+UUID.randomUUID(),firstId,units);
    }

    /** Stable committed event, scoped by the recipient ledger, system and source.
     * The provider owns the commit. Duplicate callbacks use the bounded replay window. */
    public static boolean committed(ServerPlayer player,String key,UUID event,double units) {
        return award(player,key,"action:"+java.util.Objects.requireNonNull(event),null,units);
    }

    private static boolean award(ServerPlayer player,String key,String transaction,String firstId,double units) {
        if(!Double.isFinite(units)||units<=0)return false;
        var award=PathRegistry.config().subscribed(key,id->active(player,id));
        if(award==null)return false;
        return ProgressionApi.awardConfiguredXp(player,award.systemId(),award.category(),
            transaction,firstId==null?null:award.receipt(firstId),
            award.nominal().multiply(BigDecimal.valueOf(units)),false);
    }
}
