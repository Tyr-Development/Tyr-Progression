package io.github.heatwaveqc.tyr.progression.state;

import com.mojang.serialization.JsonOps;
import io.github.heatwaveqc.tyr.progression.core.ExperienceEconomy;
import io.github.heatwaveqc.tyr.progression.data.UnifiedMxpSource;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LegacyActionReceiptsTest {
    private static final ExperienceEconomy.SystemSpec MXP = ExperienceEconomy.SystemSpec.mxp();
    private static final String KILL = "tyr_progression:bare_zerker/kill";
    private static final List<String> ACTIONS = List.of(KILL, "tyr_progression:bare_zerker/magic_object",
        "tyr_progression:ronin/enemy", "tyr_progression:ronin/contract", "tyr_progression:ronin/quest",
        "tyr_progression:beastfriend/birth");

    private static String legacy(String category, int i) {
        var source = new UnifiedMxpSource(MXP.id(), category, "external", category, BigDecimal.ONE, false);
        return MXP.id()+"|"+category+"|"+source.receipt(new UUID(5L,i).toString());
    }

    private static Ledger reload(Ledger saved) {
        var json = LedgerCodec.CODEC.encodeStart(JsonOps.INSTANCE, saved).getOrThrow();
        return LedgerCodec.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
    }

    @Test void saturatedSaveReclaimsOnlyBundledActionReceipts() {
        String first = "first:11111111-1111-3111-a111-111111111111";
        String milestone = "tyr_progression:monk_advancement";
        var keep = Set.of(MXP.id()+"|"+milestone+"|"+first, legacy("other:kill",1),
            legacy("tyr_progression:beastfriend/bond",1), legacy("tyr_progression:scholar/container",1),
            legacy(KILL,1).replace("tyr_progression:mxp|","other:mxp|"),
            MXP.id()+"|"+KILL+"|first:11111111-1111-4111-a111-111111111111",
            MXP.id()+"|"+KILL+"|unrecognized");
        var mixed = new HashSet<>(keep);
        for(int i=0; mixed.size()<ExperienceEconomy.MAX_FIRST_COMPLETIONS; i++)
            mixed.add(legacy(ACTIONS.get(i%ACTIONS.size()),i));
        var paid = new ExperienceEconomy.PaidRank("test:path","test:skill",MXP.id(),2);
        var previous = new ExperienceEconomy.Ledger(Map.of(MXP.id(),new BigDecimal("130000.25")),
            List.of(paid),Set.of("test:achieved"),mixed,Set.of(MXP.id()+"|"+KILL+"|prior"));
        var original = Ledger.empty().with("test:path",Track.empty().joinedAtRankOne(0)
            .withSkill("test:skill",1,0).complete("test:milestone")).receipt("test:path","test:skill",MXP.id(),2);
        var saved = new Ledger(original.paths(),original.wallets(),original.payments(),previous);
        var migrated = reload(saved);
        var expected = new ExperienceEconomy.Ledger(previous.currentXp(),previous.paidRanks(),
            previous.achievements(),keep,previous.recentTransactions());
        assertEquals(new Ledger(saved.paths(),saved.wallets(),saved.payments(),expected), migrated);
        assertEquals(migrated,reload(new Ledger(migrated.paths(),migrated.wallets(),migrated.payments(),migrated.economy())));
        assertFalse(ExperienceEconomy.earn(migrated.economy(),MXP,milestone,"next",first,BigDecimal.ONE,true,1).accepted());
        assertFalse(ExperienceEconomy.earn(migrated.economy(),MXP,KILL,"prior",null,BigDecimal.ONE,true,1).accepted());
        assertTrue(ExperienceEconomy.earn(migrated.economy(),MXP,milestone,"new","new",BigDecimal.ONE,true,1).accepted());
    }

    @Test void boundedActionsOutliveTheFirstCompletionLimit() {
        var state = ExperienceEconomy.earn(ExperienceEconomy.Ledger.empty(), MXP,
            "test:deed","initial","first",BigDecimal.ONE,true,1).ledger();
        var permanent = state.rewardReceipts();
        for(int i=0;i<=ExperienceEconomy.MAX_FIRST_COMPLETIONS;i++) {
            String category = ACTIONS.get(i % ACTIONS.size());
            String tx = "action:"+new UUID(5L,i);
            var event = ExperienceEconomy.earn(state,MXP,category,tx,null,BigDecimal.ONE,true,1);
            assertTrue(event.accepted());
            state = event.ledger();
            assertSame(permanent,state.rewardReceipts());
            if (i%1024==0)
                assertFalse(ExperienceEconomy.earn(state,MXP,category,tx,null,BigDecimal.ONE,true,1).accepted());
        }
        assertEquals(ExperienceEconomy.MAX_RECENT_TRANSACTIONS,state.recentTransactions().size());
        assertEquals(65538,state.currentXp().get(MXP.id()).intValueExact());
        var first = ExperienceEconomy.earn(state,MXP,"test:deed","fresh","another",BigDecimal.ONE,true,1);
        assertTrue(first.accepted());
        assertFalse(ExperienceEconomy.earn(first.ledger(),MXP,"test:deed","replay","another",BigDecimal.ONE,true,1).accepted());
    }
}
