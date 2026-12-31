package io.github.heatwaveqc.tyr.progression.core;

import io.github.heatwaveqc.tyr.progression.state.Ledger;
import io.github.heatwaveqc.tyr.progression.state.Track;
import java.util.HashMap;
import java.util.Set;

/** Exact former general-purpose purchases on the automatic Wizard track (#256). */
public final class WizardUpgrade {
    private WizardUpgrade() {}

    public static final Set<String> RETIRED = Set.of(
        "tyr_progression:core_health_boost", "tyr_progression:core_block_reach",
        "tyr_progression:core_attack_damage", "tyr_progression:core_sneaking_speed",
        "tyr_progression:core_speed_boost", "tyr_progression:core_swim_speed",
        "tyr_progression:core_excavation", "tyr_progression:core_metabolism",
        "tyr_progression:core_wisdom", "tyr_progression:core_warding",
        "tyr_progression:core_attack_speed", "tyr_progression:core_ranged_damage",
        "tyr_progression:core_projectile_speed", "tyr_progression:core_jump_strength",
        "tyr_progression:core_knockback_resistance", "tyr_progression:core_fall_resistance",
        "tyr_progression:core_breath_holding", "tyr_progression:core_armor_penetration",
        "tyr_progression:core_luck", "tyr_progression:core_critical_strike",
        "tyr_progression:core_critical_damage");

    /**
     * Free points are earned levels minus committed points. Erase only the retired
     * commitments and their matching legacy projections. Never add XP or mint a
     * second credit. An absent contribution already counts as returned.
     */
    static Ledger retire(Ledger source) {
        var previous = source.economy();
        var track = source.get(BaselinePaths.CORE);
        String prefix = BaselinePaths.CORE + "|";
        if (track.skills().keySet().stream().noneMatch(RETIRED::contains)
                && RETIRED.stream().noneMatch(id -> source.payments().containsKey(prefix + id))
                && previous.paidRanks().stream().noneMatch(WizardUpgrade::retired)) return source;

        var remaining = previous.paidRanks().stream().filter(rank -> !retired(rank)).toList();
        var economy = new ExperienceEconomy.Ledger(previous.currentXp(), remaining,
            previous.achievements(), previous.rewardReceipts(), previous.recentTransactions());
        var payments = new HashMap<>(source.payments());
        RETIRED.forEach(id -> payments.remove(prefix + id));
        var paths = new HashMap<>(source.paths());
        var skills = new HashMap<>(track.skills());
        if (skills.keySet().removeAll(RETIRED)) {
            paths.put(BaselinePaths.CORE, new Track(track.joined(), track.xp(), track.rank(),
                track.points(), skills, track.milestones(), track.counters()));
        }
        return new Ledger(paths, source.wallets(), payments, economy);
    }

    private static boolean retired(ExperienceEconomy.PaidRank rank) {
        return BaselinePaths.isCore(rank.path()) && RETIRED.contains(rank.skill());
    }
}
