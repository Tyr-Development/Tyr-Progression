package io.github.heatwaveqc.tyr.progression.runtime.paths.martial;

import io.github.heatwaveqc.tyr.progression.core.ExperienceEconomy;
import java.math.BigDecimal;
import java.util.HashMap;

/** Arithmetic shared by the live hit, progression and pet reconciliation boundaries. */
final class MartialRules {
    static final String MXP = "tyr_progression:mxp";

    private MartialRules() {}

    // Scale only Haste's contribution. Haste I gives 1.20x and reaches 1.40x at rank five.
    static double miningBonus(int haste,int rank) {
        return .2 * haste * .2 * rank / (1 + .2 * haste);
    }

    static int bloodDuration(int ticks, int rank) {
        return ticks<=0 ? ticks : (int)Math.min(Integer.MAX_VALUE, Math.round(ticks*(1+.3*rank)));
    }

    static double fury(double current, float before, float after) {
        return Math.min(100, current + Math.max(0, before - Math.max(0, after)));
    }

    static boolean rescue(double before) {
        return before > 50;
    }

    static float scaledHealth(float health, float oldMax, float newMax) {
        return oldMax > 0 ? Math.min(newMax, health / oldMax * newMax) : 0;
    }

    static double trainedChance(double chance, int rank) {
        double weighted = chance * (1 + .2 * rank);
        return weighted / (weighted + 1 - chance);
    }

    static boolean redeemed(int before, int after, boolean consumed) {
        return consumed && before >= 0 && after > before && after - before == 1;
    }

    static boolean advance(int count, boolean drank, boolean duplicate) {
        return !duplicate && count < 10 && (count == 0 || drank);
    }

    /** Only the increase in liquid XP repays a penalty. Paid ranks and first receipts survive. */
    record Settlement(ExperienceEconomy.Ledger ledger, BigDecimal outstanding) {}

    static Settlement settle(ExperienceEconomy.Ledger before, ExperienceEconomy.Ledger next, BigDecimal debt) {
        var total = next.currentXp().getOrDefault(MXP, BigDecimal.ZERO);
        var gain = total.subtract(before.currentXp().getOrDefault(MXP, BigDecimal.ZERO));
        if (gain.signum() <= 0 || debt.signum() <= 0) return new Settlement(next, debt);
        var payment = gain.min(debt);
        var adjusted = new HashMap<>(next.currentXp());
        adjusted.put(MXP, total.subtract(payment));
        return new Settlement(new ExperienceEconomy.Ledger(adjusted, next.paidRanks(), next.achievements(),
            next.rewardReceipts(), next.recentTransactions()), debt.subtract(payment));
    }
}
