package io.github.heatwaveqc.tyr.progression.core;

import io.github.heatwaveqc.tyr.progression.data.ChannelConfig;
import io.github.heatwaveqc.tyr.progression.data.ExperienceEconomyConfig;
import io.github.heatwaveqc.tyr.progression.foundation.EffectIndex;
import io.github.heatwaveqc.tyr.progression.foundation.EffectResolution;
import io.github.heatwaveqc.tyr.progression.model.Definition.*;
import io.github.heatwaveqc.tyr.progression.model.XpChannel;
import io.github.heatwaveqc.tyr.progression.state.Ledger;
import io.github.heatwaveqc.tyr.progression.state.Track;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class PlayerProfileTest {
    private static final String MONK="tyr_progression:monk", SKILL="test:discipline", DEED="test:practice";
    private static final String WARD="example:ward", MXP=XpChannel.MXP;
    private static final XpChannel CHANNEL=XpChannel.mxp(1.02);
    private static final ExperienceEconomyConfig.Catalog CATALOG=ExperienceEconomyConfig.tmmDefault();
    private static final ChannelConfig.SkillKey KEY=new ChannelConfig.SkillKey(MONK,SKILL);
    private static final ChannelConfig CONFIG=new ChannelConfig(Map.of(MXP,CHANNEL),Map.of(MONK,CHANNEL),
        Map.of(KEY,new ChannelConfig.Binding(CHANNEL,CHANNEL,false,null,0,true,"")),
        Map.of(KEY,List.of(DEED,"test:second")));
    private static final Milestone TRIAL=new Milestone("test:trial",List.of(new Criterion("kill","*",2)),
        List.of(DEED),0,0,"",false,"",0,true);
    private static Skill skill(String id,List<Integer> levels,Map<String,String> params){
        var buff=new Effect("permanent_buff","","","","","",1,0,true,true,params);
        return new Skill(id,2,1,1,0,List.of(),List.of(),List.of(),"",levels,List.of(buff));
    }
    private static final Path TREE=new Path(MONK,"",List.of(0L,1000L),0,List.of(),List.of(TRIAL),List.of(
        skill(SKILL,List.of(),Map.of("effect",WARD,"requires_sprinting","true")),
        skill("test:provisional",List.of(),Map.of("effect","test:trial_buff","trial_milestone",TRIAL.id())),
        skill("test:level",List.of(2),Map.of("effect","test:level_buff"))));
    private static final EffectIndex INDEX=EffectIndex.build(Map.of(MONK,TREE),type->"passive");
    private final PlayerProfile profile=new PlayerProfile();
    private static Ledger monk(){return ChannelEngine.join(Ledger.empty(),TREE,CHANNEL,CATALOG);}
    private PlayerProfile read(Ledger ledger){return profile.read(ledger,INDEX,CONFIG,CATALOG);}

    @Test void unchangedQueriesKeepOneProjectionWithLargePaidAndRewardHistories(){
        var rows=new ArrayList<ExperienceEconomy.PaidRank>();
        var rewards=new HashSet<String>();
        for(int i=0;i<20000;i++){
            rows.add(new ExperienceEconomy.PaidRank("test:other","test:row",MXP,2));
            rewards.add(MXP+"|test:source|first"+i);
        }
        rows.add(new ExperienceEconomy.PaidRank(MONK,SKILL,MXP,3,true));
        int[] passes={0};
        var index=new ContributionIndex(()->{passes[0]++;return rows.iterator();});
        assertEquals(20000,index.rank("test:other","test:row"));
        assertEquals(40000,index.spent("test:other",MXP));
        assertEquals(0,index.available(MXP,40001));
        assertThrows(IllegalStateException.class,()->index.available(MXP,39999));
        assertEquals(1,passes[0]);
        var state=new ExperienceEconomy.Ledger(Map.of(MXP,new BigDecimal("40001000")),rows,
            Set.of(DEED),rewards,Set.of(MXP+"|test:source|tx"));
        var ledger=monk().withEconomy(state,CATALOG);
        var view=read(ledger).track(TREE);
        var purchases=profile.contributions(ledger);
        var owned=profile.owned(INDEX.permanentBuff(WARD));
        assertEquals(1,view.skillRank(SKILL)); // Paid and earned overlap, never grant twice.
        assertEquals(0,view.points());
        assertEquals(1,owned.size());
        assertEquals(20000,ledger.wallet(MXP,CATALOG).firstCompletions().size());
        for(int i=0;i<10000;i++){
            assertTrue(INDEX.permanentBuff("pastel:calming").isEmpty());
            assertSame(view,read(ledger).track(TREE));
            assertSame(purchases,profile.contributions(ledger));
            assertSame(owned,profile.owned(INDEX.permanentBuff(WARD)));
            assertEquals(1,profile.investedRanks(MONK));
        }
    }

    @Test void counterOnlyChangesKeepOwnedCandidatesAndThresholdsReplaceThem(){
        var initial=monk();
        var earned=initial.withEconomy(initial.economy().withAchievement(DEED),CATALOG);
        var before=read(earned).owned(INDEX.route("passive"));
        assertEquals(1,profile.track(TREE).skillRank(SKILL));
        assertEquals(0,profile.track(TREE).xp());
        var progress=earned.with(MONK,earned.get(MONK).withCounter("test:second/0",9));
        assertSame(before,read(progress).owned(INDEX.route("passive")));
        assertEquals(9,profile.track(TREE).criterionCount("test:second/0"));
        var completed=progress.with(MONK,progress.get(MONK).complete("test:second"));
        assertNotSame(before,read(completed).owned(INDEX.route("passive")));
        assertEquals(2,profile.track(TREE).skillRank(SKILL));
        assertEquals(2,profile.investedRanks(MONK));
        var trial=initial.with(MONK,initial.get(MONK).complete(DEED));
        assertEquals(1,read(trial).owned(INDEX.permanentBuff("test:trial_buff")).size());
        assertTrue(read(trial.with(MONK,trial.get(MONK).complete(TRIAL.id())))
            .owned(INDEX.permanentBuff("test:trial_buff")).isEmpty());
    }

    @Test void fractionalAwardsRefreshDisplayAndOnlyLevelCrossingsChangeAutomaticRanks(){
        var initial=monk().with(MONK,monk().get(MONK).complete(DEED));
        var autoKey=new ChannelConfig.SkillKey(MONK,"test:level");
        var config=new ChannelConfig(CONFIG.channels(),CONFIG.paths(),Map.of(KEY,CONFIG.skills().get(KEY),
            autoKey,new ChannelConfig.Binding(CHANNEL,CHANNEL)),CONFIG.achievements());
        var before=profile.read(initial,INDEX,config,CATALOG).owned(INDEX.all());
        var almost=ChannelEngine.magic(initial,CHANNEL,"test:award","tx:1",null,0,999.5,true,true,CATALOG);
        assertSame(before,profile.read(almost,INDEX,config,CATALOG).owned(INDEX.all()));
        assertEquals(999,profile.track(TREE).xp());
        assertEquals(0,profile.track(TREE).skillRank("test:level"));
        var crossed=ChannelEngine.magic(almost,CHANNEL,"test:award","tx:2",null,0,0.5,true,true,CATALOG);
        assertNotSame(before,profile.read(crossed,INDEX,config,CATALOG).owned(INDEX.all()));
        assertEquals(1,profile.track(TREE).skillRank("test:level"));
        assertEquals(1,profile.track(TREE).points());
    }

    @Test void purchaseRefundDepartureAndReloadPreserveLedgerAuthorityAndPlayerIsolation(){
        var config=new ChannelConfig(CONFIG.channels(),CONFIG.paths(),
            Map.of(KEY,new ChannelConfig.Binding(CHANNEL,CHANNEL)));
        var bare=ChannelEngine.magic(monk(),CHANNEL,"test:award","tx:1",null,0,1000,true,true,CATALOG);
        var purchased=ChannelEngine.buy(bare,TREE,config,SKILL,CATALOG);
        var other=new PlayerProfile().read(bare,INDEX,config,CATALOG);
        var groups=INDEX.permanentBuff(WARD);
        var owned=profile.read(purchased,INDEX,config,CATALOG).owned(groups);
        assertEquals(1,owned.size());
        assertTrue(other.owned(groups).isEmpty());
        var respawned=new PlayerProfile().read(purchased,INDEX,config,CATALOG);
        assertEquals(profile.track(TREE),respawned.track(TREE));
        assertNotSame(profile.track(TREE),respawned.track(TREE));
        var replacement=EffectIndex.build(Map.of(MONK,TREE),type->"changed");
        // Replacing the definition with a challenge-only skill removes its paid projection.
        var challenges=new ChannelConfig(config.channels(),config.paths(),config.skills(),CONFIG.achievements());
        assertTrue(profile.read(purchased,replacement,challenges,CATALOG).owned(replacement.all()).isEmpty());
        assertEquals(owned,profile.read(purchased,INDEX,config,CATALOG).owned(groups));
        var departed=ChannelEngine.depart(purchased,TREE,CATALOG);
        assertFalse(profile.read(departed,INDEX,config,CATALOG).track(TREE).joined());
        assertTrue(profile.owned(groups).isEmpty());
        var refunded=ChannelEngine.refund(purchased,TREE,CATALOG);
        assertTrue(profile.read(refunded,INDEX,config,CATALOG).owned(groups).isEmpty());
        assertEquals(1000,profile.track(TREE).xp());
        assertEquals(1,profile.track(TREE).points());
        assertEquals(owned,profile.read(ChannelEngine.buy(refunded,TREE,config,SKILL,CATALOG),INDEX,config,CATALOG).owned(groups));
    }

    @Test void sameEarnedRankRespondsImmediatelyToFormToggleEquipmentAndActions(){
        var ledger=monk();
        read(ledger.withEconomy(ledger.economy().withAchievement(DEED),CATALOG));
        var groups=profile.owned(INDEX.permanentBuff(WARD));
        class Live implements EffectResolution.Live {
            boolean form=true,enabled=true,gear=true,sprinting=true,empty=true,suspended;
            public Track track(String path){return profile.track(TREE);}
            public boolean pathEligible(String path){return form;}
            public boolean powersSuspended(String path){return suspended;}
            public boolean equipmentAllows(Skill skill,Effect effect){return gear;}
            public boolean hasActivation(String p,String s){return true;}
            public boolean activationActive(String p,String s){return enabled;}
            public boolean effectEligible(String p,String s,int i){return true;}
            public boolean sprinting(){return sprinting;}
            public boolean sneaking(){return false;}
            public boolean emptyHand(){return empty;}
            public boolean unarmored(){return gear;}
            List<Integer> ranks(){return EffectResolution.resolve(groups,this,(id,e,rank)->rank);}
        }
        var live=new Live();
        assertEquals(List.of(1),live.ranks());
        live.form=false;assertTrue(live.ranks().isEmpty());
        live.form=true;live.enabled=false;assertTrue(live.ranks().isEmpty());
        live.enabled=true;live.gear=false;assertTrue(live.ranks().isEmpty());
        live.gear=true;live.sprinting=false;assertTrue(live.ranks().isEmpty());
        live.sprinting=true;live.empty=false;assertTrue(live.ranks().isEmpty());
        live.empty=true;live.suspended=true;assertTrue(live.ranks().isEmpty());
        live.suspended=false;assertEquals(List.of(1),live.ranks());
        assertSame(groups,profile.owned(INDEX.permanentBuff(WARD)));
    }
}
