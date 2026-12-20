package io.github.heatwaveqc.tyr.progression.runtime.paths.martial;

import static io.github.heatwaveqc.tyr.progression.runtime.paths.martial.MartialRules.*;
import static org.junit.jupiter.api.Assertions.*;
import io.github.heatwaveqc.tyr.progression.core.ExperienceEconomy.Ledger;
import io.github.heatwaveqc.tyr.progression.core.ExperienceEconomy.PaidRank;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Boundary cases for the three professions and the shared ledger. */
class MartialRulesTest {
    @Test void paidBloodOnlyScalesTheFiniteBenefit() {
        assertEquals(0,miningBonus(0,5));
        assertEquals(0,miningBonus(1,0));
        assertEquals(1.24,1.2*(1+miningBonus(1,1)),1e-9);
        assertEquals(1.4,1.2*(1+miningBonus(1,5)),1e-9);
        assertEquals(270,bloodDuration(270,0));
        assertEquals(675,bloodDuration(270,5));
        assertEquals(-1,bloodDuration(-1,5));
        assertEquals(Integer.MAX_VALUE,bloodDuration(Integer.MAX_VALUE,5));
    }

    @Test void onlyLostHealthFuelsFuryAndLethalityIsStrict() {
        assertEquals(51.25, fury(50, 1.25f, -100));
        assertEquals(99, fury(99, 12, 20));
        assertEquals(100, fury(98, 20, 0));
        assertFalse(rescue(50));
        assertTrue(rescue(50.01));
        assertTrue(rescue(51));
    }

    @Test void rangeChangesKeepFractionButRealHealingImprovesReturnedHealth() {
        float enlarged = scaledHealth(4, 10, 35);
        assertEquals(14, enlarged);
        assertEquals(4, scaledHealth(enlarged, 35, 10));
        assertEquals(6, scaledHealth(enlarged + 7, 35, 10));
        assertEquals(0, scaledHealth(0, 10, 35));
    }

    @Test void trainerWeightsSuccessAgainstFailure() {
        assertEquals(1d / 3, trainedChance(1d / 3, 0), 1e-10);
        assertEquals(.5, trainedChance(1d / 3, 5), 1e-10);
        assertEquals(0, trainedChance(0, 5));
        assertEquals(1, trainedChance(1, 5));
    }

    @Test void oneConsumedBountyNeedsOneStatIncrement() {
        assertFalse(redeemed(4, 4, true));
        assertFalse(redeemed(4, 5, false));
        assertFalse(redeemed(4, 6, true));
        assertTrue(redeemed(4, 5, true));
    }

    @Test void attemptsRequireNineSeparateIntervalsAndDistinctContracts() {
        assertTrue(advance(0, false, false));
        for (int i = 1; i < 10; i++) {
            assertFalse(advance(i, false, false));
            assertFalse(advance(i, true, true));
            assertTrue(advance(i, true, false));
        }
        assertFalse(advance(10, true, false));
    }

    @Test void alliesSuspendOnlyNewMxpWithoutInvalidatingReceipts() {
        var ranks = List.of(new PaidRank("tyr_progression:ronin", "tyr_progression:ronin/answer", MXP, 1));
        var prior = new Ledger(Map.of(MXP, new BigDecimal("1500")), ranks, Set.of(), Set.of(), Set.of());
        var next = new Ledger(Map.of(MXP, new BigDecimal("1700.5"), "other:system", BigDecimal.ONE),
            ranks, Set.of("test:quest"), Set.of("first"), Set.of("paid"));
        var settlement = settle(prior, next, BigDecimal.valueOf(250));
        var held = settlement.ledger();
        assertEquals(new BigDecimal("49.5"), settlement.outstanding());
        assertEquals(0, new BigDecimal("1500").compareTo(held.currentXp().get(MXP)));
        assertEquals(BigDecimal.ONE, held.currentXp().get("other:system"));
        assertEquals(ranks, held.paidRanks());
        assertEquals(next.rewardReceipts(), held.rewardReceipts());
        assertEquals(next.achievements(), held.achievements());
        assertEquals(next.recentTransactions(), held.recentTransactions());
        assertSame(held, settle(held, held, settlement.outstanding()).ledger());
        var recovered = settle(held, next, settlement.outstanding());
        assertEquals(0, recovered.outstanding().signum());
        assertEquals(0, new BigDecimal("1651").compareTo(recovered.ledger().currentXp().get(MXP)));
    }
}
