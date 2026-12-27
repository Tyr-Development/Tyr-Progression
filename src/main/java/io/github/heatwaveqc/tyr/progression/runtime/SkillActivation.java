package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.data.ArsThreadSlots;
import io.github.heatwaveqc.tyr.progression.data.ActivationSpec;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import net.minecraft.server.level.ServerPlayer;
import java.util.UUID;
import java.nio.charset.StandardCharsets;

/** Server-authorized timed/toggle gate over effects of ordinary owned skill nodes. */
public final class SkillActivation {
    private SkillActivation(){}
    private static final ThreadLocal<Boolean> REQUESTING=ThreadLocal.withInitial(()->false);
    private static String key(String path,String skill){
        return "tyr_progression:activation/"+UUID.nameUUIDFromBytes((path+"|"+skill).getBytes(StandardCharsets.UTF_8));
    }
    private static long now(ServerPlayer p){return p.server.overworld().getGameTime();}
    private static String groupKey(String path,String group){
        return "tyr_progression:activation_group/"+UUID.nameUUIDFromBytes((path+"|"+group).getBytes(StandardCharsets.UTF_8));
    }
    /** Build the reverse lookup once for a fixed set of selectable implements.
     * Stored mode values remain identical to the ordinary exclusive toggle. */
    static java.util.function.Function<ServerPlayer,String> groupSelection(String path, String group,
            java.util.Set<String> members, String fallback) {
        var key = groupKey(path,group);
        var byId = members.stream().collect(java.util.stream.Collectors.toUnmodifiableMap(
                SkillActivation::member, java.util.function.Function.identity()));
        return p -> byId.getOrDefault(ProgressionApi.mode(p,key,"off"),fallback);
    }
    private static String member(String skill){
        return UUID.nameUUIDFromBytes(skill.getBytes(StandardCharsets.UTF_8)).toString();
    }
    private static String slotKey(int slot){return "tyr_progression:ars_thread_slot/"+slot;}
    static int threadSlot(ServerPlayer player,String skill){
        return ArsThreadSlots.find(slot -> ProgressionApi.mode(player,slotKey(slot),"off"),member(skill),12);
    }
    private static int freeSlot(ServerPlayer player,String path){
        return ArsThreadSlots.find(slot -> ProgressionApi.mode(player,slotKey(slot),"off"),"off",
            ArsThreadSlots.capacity(ProgressionApi.track(player,path)));
    }
    private static ActivationSpec.State get(ServerPlayer p,String path,String skill){
        return get(p,path,skill,PathRegistry.activation(path,skill));
    }
    private static ActivationSpec.State get(ServerPlayer p,String path,String skill,ActivationSpec spec){
        if(ArsThreadSlots.thread(path,skill))
            return threadSlot(p,skill)>0?new ActivationSpec.State(Long.MAX_VALUE,0):ActivationSpec.State.empty();
        if(spec!=null&&!spec.exclusiveGroup().isEmpty()){
            var selected=ProgressionApi.mode(p,groupKey(path,spec.exclusiveGroup()),"off");
            return selected.equals(member(skill))?new ActivationSpec.State(Long.MAX_VALUE,0):ActivationSpec.State.empty();
        }
        String saved=ProgressionApi.mode(p,key(path,skill),null);
        return spec==null?ActivationSpec.State.decode(saved):spec.selection(saved);
    }
    static boolean owned(ServerPlayer p,String path,String skill){return owned(p,path,skill,PathRegistry.snapshot());}
    private static boolean owned(ServerPlayer p,String path,String skill,PathRegistry.Snapshot snapshot){
        return p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&!NewbieMode.isNewbie(p)
            &&snapshot.access().skillEligible(p,path,skill)&&ProgressionApi.track(p,path,snapshot).skillRank(skill)>0;
    }
    public static boolean active(ServerPlayer p,String path,String skill){
        return !ClothingApi.powersSuspended(p,path)&&active(p,path,skill,PathRegistry.snapshot());
    }
    static boolean active(ServerPlayer p,String path,String skill,PathRegistry.Snapshot snapshot){
        var spec=snapshot.access().activation(path,skill);
        return spec!=null&&owned(p,path,skill,snapshot)&&get(p,path,skill,spec).active(now(p));
    }
    public static boolean canRequest(ServerPlayer p,String path,String skill){
        var spec=PathRegistry.activation(path,skill);
        if(spec==null||ClothingApi.powersSuspended(p,path)||!owned(p,path,skill)||!io.github.heatwaveqc.tyr.progression.runtime.forms.NativeBloodCost.activationUseful(p,spec))return false;
        var before=get(p,path,skill);
        if(IntrinsicFocus.GROUP.equals(spec.exclusiveGroup())&&(!IntrinsicFocus.mayChange(p)
                ||!before.active(now(p))&&!p.getMainHandItem().isEmpty()))return false;
        if(ArsThreadSlots.thread(path,skill)&&!before.active(now(p))){
            int free=freeSlot(p,path);
            if(free==0 || skill.equals("tyr_progression:unlimited/ars_thread_undying")
                    && ArsThreadSlots.tier(ProgressionApi.track(p,path),free)<3)return false;
        }
        if(!before.active(now(p))&&!ActivationHooks.mayStart(p,path,skill))return false;
        if(!before.active(now(p))&&!SentientPowers.mayStart(p,path,skill))return false;
        var next=before.request(spec,now(p));
        return !next.equals(before)&&io.github.heatwaveqc.tyr.progression.runtime.forms.NativeBloodCost.activationAffordable(p,spec,()->before.active(now(p)));
    }
    public static long remaining(ServerPlayer p,String path,String skill){
        var state=get(p,path,skill);return Math.max(0,state.ready()-now(p));
    }
    public static boolean request(ServerPlayer p,String path,String skill){
        if(p.getServer()==null||!p.getServer().isSameThread()||REQUESTING.get()||!canRequest(p,path,skill))return false;
        REQUESTING.set(true);
        try{
            var spec=PathRegistry.activation(path,skill);
            var before=get(p,path,skill);long at=now(p);var next=before.request(spec,at);
            if(next.equals(before))return false;
            if(ArsThreadSlots.thread(path,skill)){
                int current=threadSlot(p,skill);
                int slot=current>0?current:freeSlot(p,path);
                return slot>0&&ProgressionApi.setMode(p,slotKey(slot),current>0?"off":member(skill));
            }
            if(!spec.exclusiveGroup().isEmpty()){
                // Atomic single selection; switching to a different form implicitly disables the old one.
                if(IntrinsicFocus.GROUP.equals(spec.exclusiveGroup())&&IntrinsicFocus.handles(path,skill))
                    return IntrinsicFocus.toggle(p,skill);
                return toggleExclusive(p,path,spec.exclusiveGroup(),skill);
            }
            // Paid timed activation only. No spell credit here: the existing native
            // BloodPoolHandler receipt is the sole source of eligible MXP.
            if(!io.github.heatwaveqc.tyr.progression.runtime.forms.NativeBloodCost.payActivation(p,spec,before.active(at)))return false;
            if(!owned(p,path,skill))return false;
            if(!ProgressionApi.setMode(p,key(path,skill),next.encode()))return false;
            io.github.heatwaveqc.tyr.progression.runtime.forms.NativeBloodCost.afterActivation(p,spec,before.active(at));
            ActivationHooks.changed(p,path,skill);
            return true;
        }finally{REQUESTING.remove();}
    }
    static boolean toggleExclusive(ServerPlayer p,String path,String exclusive,String skill){
        var group=groupKey(path,exclusive);
        return ProgressionApi.setMode(p,group,ActivationSpec.toggleSelection(
            ProgressionApi.mode(p,group,"off"),member(skill)));
    }
    /** Scoped operator recovery through the same state owner; does not activate or pay a skill. */
    public static String adminState(ServerPlayer p,String path,String skill){
        var spec=PathRegistry.activation(path,skill);
        if(spec==null)throw new IllegalArgumentException("Unknown activation");
        if(ArsThreadSlots.thread(path,skill)||!spec.exclusiveGroup().isEmpty())return get(p,path,skill).encode();
        return ProgressionApi.mode(p,key(path,skill),spec.selection(null).encode());
    }
    public static void adminReset(ServerPlayer p,String path,String skill,String expected){
        if(!adminState(p,path,skill).equals(expected))throw new IllegalStateException("Activation changed");
        var spec=PathRegistry.activation(path,skill);
        if(ArsThreadSlots.thread(path,skill)||!spec.exclusiveGroup().isEmpty()){
            stop(p,path,skill);
            return;
        }
        if(!ProgressionApi.setMode(p,key(path,skill),ActivationSpec.State.empty().encode()))
            throw new IllegalStateException("Activation reset rejected");
    }
    public static void stopPath(ServerPlayer p,String path){
        var tree=PathRegistry.get(path);if(tree==null)return;
        for(var skill:tree.skills())if(PathRegistry.activation(path,skill.id())!=null)stop(p,path,skill.id());
    }
    static boolean hasEffect(String path,String skill,String type){
        var def=PathRegistry.get(path);
        return def!=null&&def.skills().stream().anyMatch(s->s.id().equals(skill)
            &&s.effects().stream().anyMatch(e->e.type().equals(type)));
    }
    static void stopEffect(ServerPlayer p,String type){
        for(var path:PathRegistry.all().values())for(var skill:path.skills())
            if(PathRegistry.activation(path.id(),skill.id())!=null
                &&skill.effects().stream().anyMatch(e->e.type().equals(type)))
                stop(p,path.id(),skill.id());
    }
    private static void stop(ServerPlayer p,String path,String skill){
        var spec=PathRegistry.activation(path,skill);
        if(ArsThreadSlots.thread(path,skill)){
            int slot=threadSlot(p,skill);
            if(slot>0)ProgressionApi.setMode(p,slotKey(slot),"off");
            return;
        }
        if(spec!=null&&!spec.exclusiveGroup().isEmpty()){
            if(get(p,path,skill,spec).until()!=0)ProgressionApi.setMode(p,groupKey(path,spec.exclusiveGroup()),"off");
            return;
        }
        // Only stop a saved activation. Never manufacture an opt-out during cleanup.
        var key=key(path,skill);
        var before=ActivationSpec.State.decode(ProgressionApi.mode(p,key,null));
        if(before.until()!=0)ProgressionApi.setMode(p,key,before.stop().encode());
    }
    private static void reconcile(ServerPlayer p,boolean respawning){
        long at=now(p);
        for(var tree:PathRegistry.all().values())for(var skill:tree.skills()){
            var spec=PathRegistry.activation(tree.id(),skill.id());
            // Persistent attribute toggles never expire and need no session cleanup.
            if(spec==null||spec.defaultOn())continue;
            var state=get(p,tree.id(),skill.id());
            if(state.until()==0)continue;
            boolean sessionBound=ActivationHooks.sessionBound(skill);
            // Persistent selections remain stored while eligibility is temporarily
            // false. active() still checks owned() on every actual effect query.
            if(spec.shouldStop(state,at,owned(p,tree.id(),skill.id()),respawning,sessionBound))
                stop(p,tree.id(),skill.id());
        }
    }
    public static void reconcile(ServerPlayer p){reconcile(p,false);}
    public static void onRespawn(ServerPlayer p){reconcile(p,true);}
    /** Explicit destructive/admin cleanup remains distinct from lifecycle dormancy. */
    public static void stopAll(ServerPlayer p){for(var path:PathRegistry.all().keySet())stopPath(p,path);}
}
