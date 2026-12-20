package io.github.heatwaveqc.tyr.progression.encounters;

import dev.shadowsoffire.apotheosis.tiers.WorldTier;
import io.github.heatwaveqc.tyr.progression.runtime.NewbieMode;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Read-only access to authoritative Progression lifecycle, no second graduation state. */
public final class ApotheosisEncounterBridge {
    private static final ResourceLocation FRONTIER = ResourceLocation.parse("apotheosis:progression/frontier");
    private ApotheosisEncounterBridge() {}
    public static boolean graduated(ServerPlayer player) {
        return player != null && !NewbieMode.isNewbie(player);
    }
    private static boolean done(ServerPlayer p, ResourceLocation id) {
        var server = p.getServer();
        if (server == null) return false;
        var a = server.getAdvancements().get(id);
        return a != null && p.getAdvancements().getOrStartProgress(a).isDone();
    }
    public static boolean mayActivate(ServerPlayer p, WorldTier t) {
        return EncounterPolicy.canActivate(t.ordinal(), graduated(p), done(p, FRONTIER), done(p, t.getUnlockAdvancement()));
    }
    public static int effectiveTier(ServerPlayer p) {
        WorldTier current = WorldTier.getTier(p);
        return mayActivate(p, current) ? current.ordinal() : 0;
    }
    /** NewbieMode owns graduation. Encounters can only demote a tier that is no longer eligible. */
    public static void reconcile(ServerPlayer p) {
        if (p.getServer() == null) return;
        if (!mayActivate(p, WorldTier.getTier(p))) WorldTier.setTier(p, WorldTier.HAVEN);
    }
}
