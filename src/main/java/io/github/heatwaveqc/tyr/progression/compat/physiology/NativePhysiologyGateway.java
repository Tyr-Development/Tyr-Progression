package io.github.heatwaveqc.tyr.progression.compat.physiology;

import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy.Decision;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy.Form;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy.Rules;
import io.github.heatwaveqc.tyr.progression.core.DedicatedHuman;
import io.github.heatwaveqc.tyr.progression.runtime.NewbieMode;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import io.github.heatwaveqc.tyr.progression.state.Track;
import java.util.Map;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.server.level.ServerPlayer;

/**
 * Server-facing bridge from player Path state to pure native-form compatibility.
 *
 * Shared by the built-in native setter hooks and ordinary Path admission.
 * A suspended profession is still owned and does not veto a native acquisition.
 */
public final class NativePhysiologyGateway {
    private NativePhysiologyGateway() {}

    /** Source of truth is the Progression ledger, not anyJoined or a name tag. */
    public static Set<String> joinedPaths(ServerPlayer player) {
        return player.getData(ProgressionAttachments.LEDGER.get()).paths()
            .entrySet().stream()
            .filter(entry -> entry.getValue() != null && entry.getValue().joined())
            .map(Map.Entry::getKey)
            .collect(Collectors.toUnmodifiableSet());
    }

    public static boolean hasSpecialization(ServerPlayer player, Rules rules) {
        return joinedPaths(player).stream().anyMatch(path -> !rules.isBaseline(path));
    }

    public static Decision mayJoin(ServerPlayer player, String requested, Rules rules) {
        var forms=NativePhysiologyObservations.observe(player);
        var result=NativePhysiologyPolicy.mayJoin(NewbieMode.isNewbie(player),requested,forms,rules);
        if(result!=Decision.ALLOW)return result;
        var access = PathRegistry.snapshot().access();
        var professions = access.compatibility().professions();
        if (professions.contains(requested) && !access.identities().permitsProfession(joinedPaths(player), professions, requested))
            return Decision.DENY_INCOMPATIBLE;
        return access.identities().join(player,requested,forms)
            ? Decision.ALLOW : Decision.DENY_INCOMPATIBLE;
    }

    public static Decision mayAcquire(ServerPlayer player, Form form, Rules rules) {
        return mayAcquire(player, form, rules, NativePhysiologyObservations.observe(player));
    }

    /**
     * Allows the native-transition preflight and Path admission to share one
     * consistent observation. No additional provider read or shadow state.
     */
    public static Decision mayAcquire(ServerPlayer player, Form form, Rules rules,
                                      NativePhysiologyPolicy.Snapshot observations) {
        if (observations.get(form) != NativePhysiologyPolicy.Presence.PRESENT
                && (DedicatedHuman.chosen(player)||!PathRegistry.snapshot().access().identities().acquire(player,observations,form)))
            return Decision.DENY_INCOMPATIBLE;
        var active = joinedPaths(player).stream().filter(path ->
            !DedicatedHuman.suspended(player,path))
            .collect(Collectors.toUnmodifiableSet());
        return NativePhysiologyPolicy.mayAcquire(NewbieMode.isNewbie(player), active, observations, form, rules);
    }

    /** Baseline Newbie/Normie and universal Core are never specialist admission vetoes. */
    public static Rules withApprovedPairData(Map<String, Set<Form>> approvedPairs) {
        return new Rules(Set.of("tyr_progression:newbie", "tyr_progression:normie", "tyr_progression:core"),
            approvedPairs);
    }
}
