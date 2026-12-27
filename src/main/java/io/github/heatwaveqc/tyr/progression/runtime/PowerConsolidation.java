package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.foundation.ConsolidationCurve;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import io.github.heatwaveqc.tyr.progression.state.Track;
import java.util.ArrayList;
import java.util.List;
import io.github.heatwaveqc.tyr.progression.foundation.SmitePrice;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** One permanent sword lineage, two independent paid ledgers and one best fist foundation. */
public final class PowerConsolidation {
    private PowerConsolidation(){}
    private static final String ROOT="tyr_progression:unlimited/";
    public static final String STANCE=ROOT+"consolidation_stance", POWER=ROOT+"power_consolidation";
    private static final String KIND=POWER+"/kind", KILLS=POWER+"/paid_kills", BOSSES=POWER+"/bosses";
    private static final String MONK="tyr_progression:monk";
    private static final String MANA="stepsword.mahoutsukai.mana.PlayerManaManager";
    private static final ResourceLocation FOUNDATION=ResourceLocation.parse("tyr_progression:foundation/minecraft/generic.attack_damage");
    private static volatile List<ConsolidationCurve.Step> steps;
    private static int mana;
    private static double nerf;
    public static void invalidate(){steps=null;}

    private static List<ConsolidationCurve.Step> schedule(){
        if(steps!=null)return steps;
        if(ModList.get().getModContainerById("mahoutsukai")
            .filter(m->"1.21.1-v1.36.31".equals(m.getModInfo().getVersion().toString())).isEmpty())return List.of();
        try{
            var config=Class.forName("stepsword.mahoutsukai.config.MTConfig");
            var tiers=new ArrayList<Double>();
            for(var value:(List<?>)config.getField("POWER_CONSOLIDATION_TIERS").get(null))
                tiers.add(((Number)value).doubleValue());
            var curve=new ConsolidationCurve(config.getField("MORGAN_UPGRADE_MANA_COST").getInt(null),
                config.getField("MORGAN_ADULT_INCREASE").getDouble(null),
                config.getField("POWER_CONSOLIDATION_ATTACK_CAP").getInt(null),tiers);
            var entries=new ArrayList<ConsolidationCurve.Step>();
            for(int i=1;i<=ConsolidationCurve.RANKS;i++)entries.add(curve.step(i));
            mana=curve.mana();
            nerf=config.getField("POWER_CONSOLIDATION_NERF_FACTOR").getDouble(null);
            return steps=List.copyOf(entries);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){
            com.mojang.logging.LogUtils.getLogger().warn("Cannot resolve Mahou sword growth",e);
            return steps=List.of();
        }
    }
    public static int lineage(ItemStack sword){
        if(schedule().isEmpty())return 0;
        if(Selectors.item("mahoutsukai:caliburn",sword))return 1;
        return Selectors.item("mahoutsukai:morgan",sword)?2:0;
    }
    public static Track initiate(Track state,int kind){return state.withCounter(KIND,kind);}
    private static SmitePrice.Price price(ServerPlayer player,int rank){
        var ladder=schedule();
        if(rank>=ladder.size())return null;
        double before=rank==0?ConsolidationCurve.FIST:ladder.get(rank-1).damage();
        int cost=player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.SMITE).value().getAnvilCost();
        return SmitePrice.forGain(ladder.get(rank).damage()-before,nerf,cost);
    }
    private static long balance(ServerPlayer player){
        return SmitePrice.points(player.experienceLevel)+Math.round(player.experienceProgress*player.getXpNeededForNextLevel());
    }
    public static boolean canAdvance(ServerPlayer player,Track track){
        int rank=track.skillRank(POWER);
        var price=price(player,rank);
        return price!=null && track.criterionCount(KIND)!=0 && balance(player)>=price.points() &&
            schedule().get(rank).eligible(track.criterionCount(KILLS),track.criterionCount(BOSSES));
    }
    public static boolean pay(ServerPlayer player,Track track){
        if(!canAdvance(player,track))return false;
        int cost=price(player,track.skillRank(POWER)).points();
        long after=balance(player)-cost;
        // Resolve the remainder in integer points. A single large negative float-progress
        // adjustment loses precision at late ranks. Vanilla totalExperience can be stale after anvils.
        int level=SmitePrice.level(after);
        player.setExperienceLevels(level);
        player.setExperiencePoints((int)(after-SmitePrice.points(level)));
        player.totalExperience=Math.max(0,player.totalExperience-cost);
        return true;
    }
    public static boolean started(Track state) {
        return state.criterionCount(KILLS) > 0 || state.criterionCount(BOSSES) > 0;
    }
    public static String objective(ServerPlayer player,Track state){
        int rank=state.skillRank(POWER);
        var ladder=schedule();
        var price=price(player,rank);
        if(price==null)return "No reachable Smite V damage increase in the current configuration";
        if(rank>=ladder.size())return "Mahou growth unavailable";
        var next=ladder.get(rank);
        if(next.bosses()<0)return "Beyond the configured Mahou upgrade ladder";
        return (state.criterionCount(KIND)==2?"Villagers":"Undead")+" "+state.criterionCount(KILLS)+"/"+next.paidKills()
            +" • Withers "+state.criterionCount(BOSSES)+"/"+next.bosses()+" • "+mana+" Mahou per kill • "+price.books()+" × Smite V • "+price.points()+" XP points";
    }

    /** Post-death drop collection only. Read the ledger after the native debit so its callbacks cannot be lost. */
    static void kill(LivingDropsEvent event){
        if(event.isCanceled())return;
        var source=event.getSource();
        ServerPlayer player=OwnedMagicDamage.boundaryOwner(event.getEntity(),source);
        if(player==null) {
            if(!(source.getEntity() instanceof ServerPlayer owner) || source.getDirectEntity()!=owner
                    || !source.is(DamageTypes.PLAYER_ATTACK) || !owner.getMainHandItem().isEmpty())return;
            player=owner;
        }
        if(!SkillActivation.active(player,MONK,STANCE)
                || !TrainingRewards.eligible(player,MONK) || !ClothingApi.isUnarmored(player))return;
        var state=ProgressionApi.track(player,MONK);
        int kind=state.criterionCount(KIND);
        var ladder=schedule();
        int rank=state.skillRank(POWER);
        if(kind==0 || rank>=ladder.size())return;
        var victim=event.getEntity();
        boolean boss=Selectors.entity("#tyr_progression:consolidation_bosses",victim);
        if(!boss && !Selectors.entity(kind==2?"#tyr_progression:morgan_targets":"#tyr_progression:caliburn_targets",victim))return;
        var next=ladder.get(rank);
        String key=boss?BOSSES:KILLS;
        if(next.bosses()<0 || price(player,rank)==null || state.criterionCount(key)>=(boss?next.bosses():next.paidKills()))return;
        if(mana>0 && (!(MxpReflect.staticCall(MANA,"countMana",player) instanceof Integer available) || available<mana
                || !(MxpReflect.staticCall(MANA,"drainMana",player,mana,false,false) instanceof Integer paid) || paid!=mana))return;
        var ledger=player.getData(ProgressionAttachments.LEDGER.get());
        var track=ledger.get(MONK);
        player.setData(ProgressionAttachments.LEDGER.get(),ledger.with(MONK,track.withCounter(key,track.criterionCount(key)+1)));
        if(boss)event.getDrops().clear();
    }
    /** Keep Mahou's high cap out of the vanilla attack attribute and the shared one-million addend cap. */
    static void strike(ServerPlayer player,LivingIncomingDamageEvent event){
        if(event.isCanceled()||!event.getSource().is(DamageTypes.PLAYER_ATTACK)||!player.getMainHandItem().isEmpty())return;
        int rank=PathPowers.rank(player,"power_consolidation");
        if(rank<1)return;
        var ladder=schedule();
        if(rank>ladder.size())return;
        var attribute=player.getAttribute(Attributes.ATTACK_DAMAGE);
        var other=attribute==null?null:attribute.getModifier(FOUNDATION);
        double bonus=ladder.get(rank-1).damage()-ConsolidationCurve.FIST-(other==null?0:other.amount());
        if(bonus>0)event.setAmount((float)(event.getAmount()+bonus));
    }
}
