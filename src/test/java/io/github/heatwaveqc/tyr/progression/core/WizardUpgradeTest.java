package io.github.heatwaveqc.tyr.progression.core;

import io.github.heatwaveqc.tyr.progression.core.ExperienceEconomy.PaidRank;
import io.github.heatwaveqc.tyr.progression.model.XpChannel;
import io.github.heatwaveqc.tyr.progression.state.Ledger;
import io.github.heatwaveqc.tyr.progression.state.Track;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WizardUpgradeTest {
    private static final String PATH = BaselinePaths.CORE, XP = XpChannel.MXP;
    private static final String HP = "tyr_progression:core_health_boost", WARD = "tyr_progression:core_warding";
    private static final String POTENCY = "tyr_progression:tmm_magic_potency_1";
    private static final String BOOK = "tyr_progression:expanded_library", IDEAS = "tyr_progression:ideaspace";
    private static final String FORM = "tyr_progression:dragon";

    @Test void mixedCharacterRecoversOnlyRemovedInvestmentOnceAcrossLifecycle() {
        var wizard = new Track(true,0,1,0,Map.of(HP,2,WARD,1,POTENCY,1,BOOK,1,IDEAS,1),
            List.of("tyr_progression:first_spellbook",IDEAS+"/1"), Map.of("tyr_progression:field_archaeology",12));
        var dragon = Track.empty().joinedAtRankOne(0).withSkill(HP,1,0);
        var hp = new PaidRank(PATH,HP,XP,1);
        var spell = new PaidRank(PATH,POTENCY,XP,1);
        var library = new PaidRank(PATH,BOOK,XP,1);
        var unrelated = new PaidRank(FORM,HP,XP,1);
        var economy = new ExperienceEconomy.Ledger(Map.of(XP,new BigDecimal("7123.45")),
            List.of(hp,spell,new PaidRank(PATH,WARD,XP,1),unrelated,hp,library),
            Set.of(IDEAS+"/1"),Set.of(XP+"|first"),Set.of(XP+"|cast"));
        var prior = new Ledger(Map.of(PATH,wizard,FORM,dragon),Map.of(),Map.of(),economy)
            .receipt(PATH,HP,XP,1).receipt(PATH,HP,XP,1).receipt(PATH,WARD,XP,1)
            .receipt(PATH,POTENCY,XP,1).receipt(PATH,BOOK,XP,1).receipt(FORM,HP,XP,1);
        var spec = ExperienceEconomy.SystemSpec.mxp();
        assertEquals(1,ExperienceEconomy.available(prior.economy(),spec));
        var next = BaselinePaths.reconcile(prior,false);
        assertEquals(4,ExperienceEconomy.available(next.economy(),spec));
        assertEquals(new ExperienceEconomy.Ledger(economy.currentXp(),List.of(spell,unrelated,library),
            economy.achievements(),economy.rewardReceipts(),economy.recentTransactions()),next.economy());
        assertEquals(Set.of(PATH+"|"+POTENCY,PATH+"|"+BOOK,FORM+"|"+HP),next.payments().keySet());
        assertEquals(wizard.withSkill(HP,0,0).withSkill(WARD,0,0),next.get(PATH));
        assertEquals(dragon,next.get(FORM));
        assertFalse(next.get(BaselinePaths.NORMIE).joined());
        assertSame(next,BaselinePaths.reconcile(next,false));
        var copy = new Ledger(next.paths(),next.wallets(),next.payments(),next.economy());
        assertSame(copy,BaselinePaths.reconcile(copy,false));
        assertEquals(4,ExperienceEconomy.available(copy.economy(),spec));
    }

    @Test void administrativeDebtAndOrphanedReceiptsCannotMintXpOrCreateMembership() {
        var balance = new ExperienceEconomy.Ledger(Map.of(),List.of(new PaidRank(PATH,WARD,XP,1,true)),
            Set.of(),Set.of(),Set.of());
        var old = new Ledger(Map.of(),Map.of(),Map.of(),balance).receipt(PATH,HP,XP,1);
        var after = BaselinePaths.reconcile(old,true);
        assertTrue(after.get(BaselinePaths.NEWBIE).joined());
        assertFalse(after.paths().containsKey(PATH));
        assertEquals(ExperienceEconomy.Ledger.empty(),after.economy());
        assertTrue(after.payments().isEmpty());
        assertSame(after,BaselinePaths.reconcile(after,true));
    }
}
