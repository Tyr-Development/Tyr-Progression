package io.github.heatwaveqc.tyr.progression.core;

import io.github.heatwaveqc.tyr.progression.state.Ledger;
import io.github.heatwaveqc.tyr.progression.state.Track;
import java.util.Map;
import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;

/**
 * First-class, mutually exclusive player baseline Paths.
 *
 * Newbie and Normie have no private XP currency or purchased ranks.
 * Wizard is universal for graduates and is never a specialist Path.
 * This is a pure player-ledger reconciliation, not an enrollment shortcut:
 * only the trusted Newbie graduation/admin gateway chooses the stage.
 */
public final class BaselinePaths {
    public static final String NEWBIE = "tyr_progression:newbie";
    public static final String NORMIE = "tyr_progression:normie";
    public static final String CORE = "tyr_progression:core";

    private BaselinePaths() {}

    public static boolean isBaseline(String id) {
        return NEWBIE.equals(id) || NORMIE.equals(id);
    }
    public static boolean isCore(String id) {
        return CORE.equals(id);
    }
    public static boolean isSpecialist(String id) {
        return !isBaseline(id) && !isCore(id);
    }

    /** Menu projection only: baseline stage tracks are not skill trees.
     * Do not change enrollment, eligibility, ownership or purchase policy. */
    public static List<String> visibleSkillTrees(Collection<String> registered,
            Predicate<String> joined, Predicate<String> eligible) {
        return registered.stream().filter(id -> !isBaseline(id))
                .filter(joined).filter(eligible).sorted().toList();
    }

    public static boolean hasSpecialist(Ledger ledger) {
        return ledger.paths().entrySet().stream().anyMatch(row ->
                isSpecialist(row.getKey()) && row.getValue().joined());
    }

    /**
     * Baseline projection preserves XP, live Wizard purchases, milestones, achievements
     * and specialist investment. Normie is the graduated fallback only when no
     * specialist Path is active; it is never concurrently joined with one.
     * Reconciliation is idempotent and does not count as a punitive Path change.
     */
    public static Ledger reconcile(Ledger source, boolean newbie) {
        Ledger next = WizardUpgrade.retire(source);
        boolean normie = !newbie && !hasSpecialist(source);
        if (source.get(NEWBIE).joined() != newbie)
            next = next.with(NEWBIE, baseline(source.get(NEWBIE), newbie));
        if (source.get(NORMIE).joined() != normie)
            next = next.with(NORMIE, baseline(source.get(NORMIE), normie));
        return next;
    }

    private static Track baseline(Track previous, boolean joined) {
        return new Track(joined, 0L, joined ? 1 : 0, 0, Map.of(),
                previous.milestones(), previous.counters());
    }
}
