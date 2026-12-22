package io.github.heatwaveqc.tyr.progression.core;

import io.github.heatwaveqc.tyr.progression.data.ArsThreadSlots;
import io.github.heatwaveqc.tyr.progression.model.Definition;
import io.github.heatwaveqc.tyr.progression.state.Track;
import java.util.List;
import java.util.Map;

/** Side-effect-free progression math: can be unit-tested without starting a world. */
public final class ProgressionMath {
    private ProgressionMath() {}

    public static Track join(Definition.Path spec, Track old) {
        return old.joined() ? old : applyAutomatic(spec, old.joinedAtRankOne(spec.pointsPerRank()));
    }

    public static Track grantXp(Definition.Path spec, Track old, long award) {
        if (!old.joined() || award <= 0) return old;
        long xp = old.xp() > Long.MAX_VALUE - award ? Long.MAX_VALUE : old.xp() + award;
        int rank = old.rank();
        int points = old.points();
        List<Long> thresholds = spec.rankXp();
        while (rank < thresholds.size() && xp >= thresholds.get(rank)) {
            rank++;
            points = (int) Math.min(Integer.MAX_VALUE, (long) points + spec.pointsPerRank());
        }
        return applyAutomatic(spec, old.progress(xp, rank, points));
    }

    public static Track buy(Definition.Path spec, Track old, String skillId) {
        var skill=spec.skill(skillId);
        return skill==null?old:buy(spec,old,skillId,skill.price(old.skillRank(skillId)));
    }

    /** Same prerequisite/choice evaluation with a currency-configured point price. */
    public static Track buy(Definition.Path spec, Track old, String skillId, int pointCost) {
        return buy(spec,old,skillId,pointCost,0);
    }

    /** Path ranks come from server purchases and explicitly configured mastery receipts. */
    public static Track buy(Definition.Path spec, Track old, String skillId, int pointCost,long investedRanks) {
        Definition.Skill skill = spec.skill(skillId);
        if (!old.joined() || skill == null || pointCost < 0) return old;
        int owned = old.skillRank(skillId);
        if(old.rank()<skill.nextRequiredRank(owned)
            || investedRanks<skill.nextInvestedRequirement(owned))return old;
        if (!skill.autoRanks().isEmpty()) return old; // baseline grants are not purchased
        if (owned >= skill.maxRank() || old.points() < pointCost) return old;
        if (!meetsPrerequisites(spec, old, skill)) return old;
        return old.withSkill(skillId, owned + 1, old.points() - pointCost);
    }

    /** Graph and choice requirements apply to explicit offerings as well as rank purchases. */
    public static boolean meetsPrerequisites(Definition.Path spec, Track old, Definition.Skill skill) {
        if (!ArsThreadSlots.canOffer(spec.id(), skill.id(), old)) return false;
        if (old.skillRank(skill.id()) == 0 && !skill.choiceGroup().isEmpty()) {
            for (Definition.Skill other : spec.skills()) {
                if (!other.id().equals(skill.id()) &&
                    skill.choiceGroup().equals(other.choiceGroup()) && old.skillRank(other.id()) > 0)
                    return false;
            }
        }
        for (String required : skill.requiresSkills()) {
            if (old.skillRank(required) < 1) return false;
        }
        if (!skill.requiresAnySkills().isEmpty() &&
            skill.requiresAnySkills().stream().noneMatch(needed -> old.skillRank(needed) > 0)) return false;
        return old.milestones().containsAll(skill.requiresMilestones());
    }

    public static Track refundAll(Definition.Path spec, Track old) {
        long refund = 0;
        for (Definition.Skill skill : spec.skills()) {
            int owned = skill.autoRanks().isEmpty() ? old.skillRank(skill.id()) : 0;
            for (int n = 0; n < owned; n++) refund += skill.price(n);
        }
        return applyAutomatic(spec, new Track(old.joined(), old.xp(), old.rank(),
            (int) Math.min(Integer.MAX_VALUE, (long) old.points() + refund),
            Map.of(), old.milestones(), old.counters()));
    }

    public static Track applyAutomatic(Definition.Path spec, Track state) {
        if (!state.joined()) return state;
        Track result = state;
        for (Definition.Skill skill : spec.skills()) {
            if (skill.autoRanks().isEmpty()) continue;
            int earned = 0;
            for (int at : skill.autoRanks()) if (state.rank() >= at) earned++;
            if (result.skillRank(skill.id()) != earned)
                result = result.withSkill(skill.id(), earned, result.points());
        }
        return result;
    }

    /** A completed equivalent representative satisfies the current graph node.
     * This is a read-only projection: graph merges must not mint new receipts. */
    public static Track projectCompletionAliases(Definition.Path path,Track raw) {
        Track result=raw;
        for(var milestone:path.milestones())
            if(!milestone.completionAliases().isEmpty()&&!raw.completed(milestone.id())&&milestone.completionAliases().stream().anyMatch(raw::completed))
                result=result.complete(milestone.id());
        return result;
    }

    /** Do not persist an alias-derived completion on unrelated transactions.
     * Actual completion records all representatives that were equivalent at that time. */
    public static List<String> persistentMilestones(Definition.Path path,Track raw,Track projected) {
        var receipts=new java.util.ArrayList<>(projected.milestones());
        for(var milestone:path.milestones())
            if(!milestone.completionAliases().isEmpty()&&!raw.completed(milestone.id())&&milestone.completionAliases().stream().anyMatch(raw::completed))
                receipts.remove(milestone.id());
        return List.copyOf(receipts);
    }

    public static Track completeMilestone(Track track,Definition.Milestone milestone) {
        var next=track.complete(milestone.id());
        for(String alias:milestone.completionAliases())next=next.complete(alias);
        return next;
    }

    /** Legacy milestones can pre-count. Strict milestones only collect once prerequisites
     * were completed at the start of this authoritative signal. */
    public static boolean canCollectMilestone(Definition.Milestone milestone,Track initial) {
        return !milestone.strictOrder() || initial.milestones().containsAll(milestone.after());
    }

    public static Track collectMilestoneCriteria(Definition.Path path,Track initial,Signal signal) {
        return collectMilestoneCriteria(path,initial,signal,milestone->true);
    }

    /** Receipt-time eligibility is supplied by the authoritative server host. */
    public static Track collectMilestoneCriteria(Definition.Path path,Track initial,Signal signal,
            java.util.function.Predicate<Definition.Milestone> eligible){
        if(!initial.joined())return initial;
        Track next=initial;
        for(var milestone:path.milestones()){
            if(!eligible.test(milestone)||initial.completed(milestone.id())||!canCollectMilestone(milestone,initial))continue;
            for(int i=0;i<milestone.criteria().size();i++){
                var criterion=milestone.criteria().get(i);
                String key=counterKey(milestone.id(),i);
                if(next.criterionCount(key)>=criterion.count())continue;
                if(!signal.matchesCriterion(path.id(),criterion.event(),criterion.selector())){
                    if(!signal.styleThird(path.id(),criterion.event(),criterion.selector()))continue;
                    // Keep the remainder on this eligible criterion, including across relogs.
                    int thirds=next.criterionCount(key+"/thirds")+1;
                    next=next.withCounter(key+"/thirds",thirds%3);
                    if(thirds<3)continue;
                }
                // Local first tastes reset on respec and rejoin. Match their distinctness
                // to the lifetime of the criterion, just as for individual animals and arrows.
                String subject=null;
                switch(criterion.event()){
                    case "food_discovered" -> subject=signal.target();
                    case "animal_petted_unique","arrow_dodged","animal_bred" -> {
                        if(signal.subject()==null)continue;
                        subject=signal.subject().toString();
                    }
                }
                if(subject!=null){
                    String distinct=key+"/subject/"+subject;
                    if(next.criterionCount(distinct)>0)continue;
                    next=next.withCounter(distinct,1);
                }
                next=recordCriterion(next,key,Math.min(signal.units(),criterion.count()-next.criterionCount(key)));
            }
        }
        return next;
    }

    /** Reset only an unfinished strict criterion and its distinct-subject receipts. */
    public static Track resetCriterion(Track old,Definition.Milestone milestone,int index){
        if(!old.joined()||old.completed(milestone.id())||!milestone.strictOrder()
                ||!canCollectMilestone(milestone,old)||index<0||index>=milestone.criteria().size())return old;
        String key=counterKey(milestone.id(),index);
        if(old.criterionCount(key)==0&&old.criterionCount(key+"/thirds")==0)return old;
        var counters=new java.util.HashMap<>(old.counters());
        counters.keySet().removeIf(k->k.equals(key)||k.equals(key+"/thirds")||k.startsWith(key+"/subject/"));
        return new Track(old.joined(),old.xp(),old.rank(),old.points(),old.skills(),old.milestones(),counters);
    }

    /** Temporary use of the designated effect only; no ownership, points or achievement receipt. */
    public static int effectRank(Definition.Path path,Track track,Definition.Skill skill,Definition.Effect effect) {
        if(!track.joined())return 0;
        int owned=track.skillRank(skill.id());
        if(owned>0)return owned;
        String trial=effect.params().get("trial_milestone");
        if(trial==null)return 0;
        for(var milestone:path.milestones())
            if(milestone.id().equals(trial)&&milestone.strictOrder()
                    &&!track.completed(trial)&&canCollectMilestone(milestone,track))
                return 1;
        return 0;
    }

    /** Persistent, namespaced criterion counters. */
    public static String counterKey(String milestone, int criterion) {
        return milestone + "/" + criterion;
    }

    public static Track recordCriterion(Track old, String key, int amount) {
        if (!old.joined() || amount <= 0) return old;
        int n = old.criterionCount(key);
        return old.withCounter(key, (int) Math.min(Integer.MAX_VALUE, (long) n + amount));
    }
}
