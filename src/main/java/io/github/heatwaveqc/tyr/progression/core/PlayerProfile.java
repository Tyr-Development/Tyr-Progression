package io.github.heatwaveqc.tyr.progression.core;

import io.github.heatwaveqc.tyr.progression.data.ChannelConfig;
import io.github.heatwaveqc.tyr.progression.data.ExperienceEconomyConfig.Catalog;
import io.github.heatwaveqc.tyr.progression.foundation.EffectIndex;
import io.github.heatwaveqc.tyr.progression.foundation.EffectIndex.PathEffects;
import io.github.heatwaveqc.tyr.progression.model.Definition;
import io.github.heatwaveqc.tyr.progression.state.Ledger;
import io.github.heatwaveqc.tyr.progression.state.Track;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Server-thread read model for one player entity. The immutable ledger and definition index
 * are the revision tokens. Only earned state is retained, never a live eligibility decision.
 */
public final class PlayerProfile {
    private Ledger ledger;
    private EffectIndex definitions;
    private ChannelConfig channels;
    private Catalog catalog;
    private ContributionIndex paid;
    private final Map<String,Track> tracks=new HashMap<>();
    private final Map<String,Long> invested=new HashMap<>();
    // Keys are canonical lists from the current definition generation, never arbitrary query strings.
    private final Map<List<PathEffects>,List<PathEffects>> candidates=new IdentityHashMap<>();

    PlayerProfile read(Ledger next,EffectIndex index,ChannelConfig config,Catalog economy){
        if(next==ledger&&definitions==index)return this;
        boolean purchasesChanged=ledger==null||ledger.economy().paidRanks()!=next.economy().paidRanks();
        if(purchasesChanged)paid=new ContributionIndex(next.economy().paidRanks());
        if(definitions!=index||purchasesChanged||ownershipChanged(next)){
            tracks.clear();
            candidates.clear();
            invested.clear();
        }else{
            // Progress counters and sub-level XP are visible immediately without replaying skills.
            if(ledger.payments()!=next.payments())invested.clear();
            tracks.replaceAll((path,view)->refreshProgress(next,path,view));
        }
        ledger=next;
        definitions=index;
        channels=config;
        catalog=economy;
        return this;
    }

    private boolean ownershipChanged(Ledger next){
        if(ledger.economy().achievements()!=next.economy().achievements())return true;
        if(ledger.paths()!=next.paths()){
            if(!ledger.paths().keySet().equals(next.paths().keySet()))return true;
            for(var entry:ledger.paths().entrySet()){
                var before=entry.getValue();
                var after=next.paths().get(entry.getKey());
                if(before!=after&&(before.joined()!=after.joined()||!before.skills().equals(after.skills())
                        ||!before.milestones().equals(after.milestones())))return true;
            }
        }
        if(ledger.wallets()!=next.wallets()||ledger.economy().currentXp()!=next.economy().currentXp()){
            // A skill may level from a currency other than its Path's default.
            for(String id:channels.channels().keySet()){
                if(ledger.wallets().get(id)==next.wallets().get(id)
                    &&ledger.economy().currentXp().get(id)==next.economy().currentXp().get(id))continue;
                var before=ledger.balance(id,catalog,paid);
                var after=next.balance(id,catalog,paid);
                if((before==null?0:before.rank())!=(after==null?0:after.rank()))return true;
            }
        }
        return false;
    }

    private Track refreshProgress(Ledger next,String path,Track view){
        var counters=next.paths().get(path).counters();
        String id=channels.paths().get(path).id();
        var xp=view.xp();
        int points=view.points();
        if(ledger.wallets().get(id)!=next.wallets().get(id)
                ||ledger.economy().currentXp().get(id)!=next.economy().currentXp().get(id)){
            var wallet=next.balance(id,catalog,paid);
            xp=wallet==null?0:wallet.xp();
            points=wallet==null?0:wallet.points();
        }
        return counters==view.counters()&&xp==view.xp()&&points==view.points()?view:
            new Track(true,xp,view.rank(),points,view.skills(),view.milestones(),counters);
    }

    Track track(Definition.Path path){
        if(path==null||!channels.paths().containsKey(path.id()))return Track.empty();
        var existing=tracks.get(path.id());
        if(existing!=null)return existing;
        var raw=ledger.get(path.id());
        if(!raw.joined())return raw;
        var view=ChannelEngine.view(ledger,path,channels,catalog,paid);
        tracks.put(path.id(),view);
        return view;
    }

    /** A signal can update several trees before commit. Share only the unchanged purchase input. */
    ContributionIndex contributions(Ledger pending){
        return ledger.economy().paidRanks()==pending.economy().paidRanks()?paid:
            new ContributionIndex(pending.economy().paidRanks());
    }

    long investedRanks(String path){
        return invested.computeIfAbsent(path,key->ChannelEngine.investedRanks(ledger,key,channels,paid));
    }

    List<PathEffects> owned(List<PathEffects> groups){
        if(groups.isEmpty())return List.of();
        var found=candidates.get(groups);
        if(found!=null)return found;
        var selected=new ArrayList<PathEffects>();
        for(var group:groups){
            var track=track(group.path());
            if(!track.joined())continue;
            var entries=new ArrayList<EffectIndex.Candidate>();
            for(var c:group.effects()){
                // Includes provisional strict trials and hidden grants, even without a purchased rank.
                if(ProgressionMath.effectRank(group.path(),track,c.skill(),c.effect())>0)entries.add(c);
            }
            if(!entries.isEmpty())selected.add(new PathEffects(group.path(),entries));
        }
        var result=List.copyOf(selected);
        candidates.put(groups,result);
        return result;
    }
}
