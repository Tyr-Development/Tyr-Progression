package io.github.heatwaveqc.tyr.progression.core;

import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy.Presence;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy.Snapshot;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import io.github.heatwaveqc.tyr.progression.runtime.NewbieMode;
import io.github.heatwaveqc.tyr.progression.runtime.forms.ProviderFlags;
import io.github.heatwaveqc.tyr.progression.state.Ledger;
import io.github.heatwaveqc.tyr.progression.state.Modes;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;

/** Wizard choice. Keep the third profession's identity across reloads, independent of map order. */
public final class DedicatedHuman {
    private DedicatedHuman() {}
    private static final String CHOICE = "tyr_progression:dedicated_human";
    // An inactive third profession still owns its slot. Only departure clears the ID.
    private static final String THIRD = "tyr_progression:third_profession";
    private static final String MONK = "tyr_progression:monk";
    public static final String UNLIMITED = "tyr_progression:classic/unlimited_unlocked";

    private static Modes modes(ServerPlayer player) {
        return player.getData(ProgressionAttachments.PLAYER_MODES.get());
    }
    private static Ledger ledger(ServerPlayer player) {
        return player.getData(ProgressionAttachments.LEDGER.get());
    }
    private static Set<String> professions() {
        return PathRegistry.snapshot().access().compatibility().professions();
    }
    static Modes choose(Modes modes, boolean enabled) { return modes.with(CHOICE, enabled ? "on" : "off"); }
    static boolean chosen(Modes modes) { return modes.get(CHOICE, "off").equals("on"); }
    public static boolean chosen(ServerPlayer player) { return chosen(modes(player)); }

    private static boolean transformed(Ledger ledger, Set<String> professions) {
        for (var row : ledger.paths().entrySet()) {
            String id = row.getKey();
            if (row.getValue().joined() && BaselinePaths.isSpecialist(id)
                    && !professions.contains(id)) return true;
        }
        return false;
    }
    private static int count(Ledger ledger, Set<String> professions) {
        int count = 0;
        for (String path : professions) if (ledger.get(path).joined()) count++;
        return count;
    }
    static boolean human(Snapshot forms) {
        return !forms.hasUnknown() && !forms.states().containsValue(Presence.PRESENT);
    }
    static String choiceBlocker(Ledger ledger, Modes modes, Set<String> professions, Snapshot forms) {
        if (!ledger.get(BaselinePaths.CORE).joined()) return "Graduate to Wizard first.";
        if (chosen(modes)) return "";
        if (!human(forms) || transformed(ledger, professions)) return "Requires human form without transformations.";
        return "";
    }
    public static String choiceBlocker(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator() || NewbieMode.isNewbie(player)) return "Requires a graduated survival player.";
        return choiceBlocker(ledger(player), modes(player), professions(), ProviderFlags.adminSnapshot(player));
    }
    public static boolean select(ServerPlayer player, boolean enable) {
        if (enable == chosen(player) || !choiceBlocker(player).isEmpty()) return false;
        player.setData(ProgressionAttachments.PLAYER_MODES.get(), choose(modes(player), enable));
        return true;
    }
    static String joinBlocker(String path, Ledger ledger, Modes modes, Set<String> professions, IdentityRules policy) {
        if (!BaselinePaths.isSpecialist(path) || ledger.get(path).joined()) return "";
        if (chosen(modes) && !professions.contains(path)) return "Dedicated Human blocks transformations";
        if (policy.unlimitedBlocks(ledger,path,chosen(modes)))
            return "Unlimited requires Dedicated Human and a configured compatible companion. Two companions must both precede Unlimited.";
        int capacity = chosen(modes) || !modes.get(THIRD, "").isEmpty() ? 3 : 2;
        if (professions.contains(path) && count(ledger, professions) >= capacity)
            return "No free profession slot";
        return "";
    }
    static String joinBlocker(ServerPlayer player, String path, Ledger ledger) {
        var modes = modes(player);
        var snapshot = PathRegistry.snapshot();
        var professions = snapshot.access().compatibility().professions();
        String reason = joinBlocker(path, ledger, modes, professions, snapshot.access().identities());
        if (reason.isEmpty() && chosen(modes) && professions.contains(path) && count(ledger, professions) == 2
                && (!human(ProviderFlags.adminSnapshot(player)) || transformed(ledger, professions)))
            return "Return to human form before adding a third profession";
        return reason;
    }
    static Modes afterChange(Modes modes, Ledger ledger, Set<String> professions, String joined) {
        if (!ledger.get(BaselinePaths.CORE).joined()) return choose(modes, false).with(THIRD, "");
        String third = modes.get(THIRD, "");
        if (!third.isEmpty()) return ledger.get(third).joined() ? modes : modes.with(THIRD, "");
        if (chosen(modes) && professions.contains(joined) && count(ledger, professions) == 3)
            return modes.with(THIRD, joined);
        return modes;
    }
    static void afterChange(ServerPlayer player, Ledger ledger, String joined) {
        Modes old = modes(player);
        Modes next = afterChange(old, ledger, professions(), joined);
        if (old != next) player.setData(ProgressionAttachments.PLAYER_MODES.get(), next);
    }
    private static String suspensionReason(String path,Ledger ledger,Modes modes,Set<String> professions,
            Snapshot forms,IdentityRules policy) {
        if (IdentityRules.unlimited(ledger)) {
            if (MONK.equals(path)) return "";
            if (BaselinePaths.isSpecialist(path)&&ledger.get(path).joined()) {
                if (!chosen(modes)) return "Profession suspended. Enable Dedicated Human in Wizard.";
                if (!human(forms)||transformed(ledger,professions)) return "Profession suspended. Return to human form.";
                if (!policy.activeUnlimitedCompanions(ledger))
                    return "Profession suspended. Restore a configured compatible companion set; two require the original Classic graduation receipt.";
                return "";
            }
        }
        if (!path.isEmpty()&&path.equals(modes.get(THIRD,""))) {
            if (!chosen(modes)) return "Profession suspended. Enable Dedicated Human in Wizard.";
            if (!human(forms)||transformed(ledger,professions)) return "Profession suspended. Return to human form.";
        }
        return "";
    }
    static boolean suspended(String path, Ledger ledger, Modes modes, Set<String> professions, Snapshot forms,
            IdentityRules policy) {
        return !suspensionReason(path,ledger,modes,professions,forms,policy).isEmpty();
    }
    public static String suspensionReason(ServerPlayer player,String path) {
        if (player==null||!BaselinePaths.isSpecialist(path)) return "";
        var modes=modes(player);
        var ledger=ledger(player);
        if (!path.equals(modes.get(THIRD,""))&&
                !(ledger.get(path).joined()&&!MONK.equals(path)&&IdentityRules.unlimited(ledger)))return "";
        var access=PathRegistry.snapshot().access();
        return suspensionReason(path,ledger,modes,access.compatibility().professions(),
            ProviderFlags.adminSnapshot(player),access.identities());
    }
    public static boolean suspended(ServerPlayer player,String path) {
        return !suspensionReason(player,path).isEmpty();
    }
}
