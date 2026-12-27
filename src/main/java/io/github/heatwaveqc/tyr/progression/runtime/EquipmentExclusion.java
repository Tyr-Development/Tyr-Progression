package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import io.github.heatwaveqc.tyr.progression.model.Definition;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.items.IItemHandler;
import java.util.*;

/** Owned-skill equipment replacement. No destruction, inventory ban or global
 * provider suppression. If there is no safe free slot, retain original item
 * and suspend that skill's conflicting intrinsic effects until removed. */
public final class EquipmentExclusion {
    private EquipmentExclusion(){}
    public static final String TYPE="equipment_exclusion";
    private static final EquipmentSlot[] ARMOR={EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET};
    private static final Map<ServerPlayer,Long> LAST_NOTICE=new WeakHashMap<>();
    public static void register(){
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,EquipmentExclusion::tick);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e)->{
            LAST_NOTICE.clear();
        });
    }
    static void forget(ServerPlayer player){LAST_NOTICE.remove(player);}
    private static List<String> selectors(Definition.Skill skill){
        // Most active effects have no exclusions. Allocate only for skills that do.
        List<String> ids=null;
        for(var effect:skill.effects())if(TYPE.equals(effect.type())){
            if(ids==null)ids=new ArrayList<>();
            ids.add(effect.selector());
        }
        return ids==null?List.of():ids;
    }
    private static Set<String> owned(ServerPlayer p){
        Set<String> ids=null;
        var snapshot=PathRegistry.snapshot();
        for(var group:ProgressionApi.ownedEffects(p,snapshot,snapshot.effectIndex().type(TYPE))){
            var track=ProgressionApi.track(p,group.path().id(),snapshot);
            if(!track.joined())continue;
            for(var candidate:group.effects())
                if(track.skillRank(candidate.skill().id())>0){
                    if(ids==null)ids=new HashSet<>();
                    ids.add(candidate.effect().selector());
                }
        }
        return ids==null?Set.of():ids;
    }
    private static boolean matches(Collection<String> ids,ItemStack stack){
        if(stack.isEmpty())return false;
        for(String id:ids)if(Selectors.item(id,stack))return true;
        return false;
    }
    public static boolean blocked(ServerPlayer p,ItemStack stack){
        return !p.isCreative()&&!p.isSpectator()&&matches(owned(p),stack);
    }
    private static Optional<IItemHandler> curios(ServerPlayer p){
        if(!ModList.get().isLoaded("curios"))return Optional.empty();
        Object raw=MxpReflect.staticCall("top.theillusivec4.curios.api.CuriosApi","getCuriosInventory",p);
        if(!(raw instanceof Optional<?> o)||o.isEmpty())return Optional.empty();
        Object equipped=MxpReflect.call(o.get(),"getEquippedCurios");
        return equipped instanceof IItemHandler h?Optional.of(h):Optional.empty();
    }
    /** Used only by a skill carrying its own equipment_exclusion effects. */
    public static boolean conflicts(ServerPlayer p,Definition.Skill skill){
        return wearing(p,selectors(skill));
    }
    public static boolean wearing(ServerPlayer p,List<String> ids){
        if(ids.isEmpty())return false;
        for(var slot:ARMOR)if(matches(ids,p.getItemBySlot(slot)))return true;
        var h=curios(p);
        // Fail closed if the equipped-slot provider is present but unreadable.
        if(h.isEmpty())return ModList.get().isLoaded("curios");
        for(int i=0;i<h.get().getSlots();i++)if(matches(ids,h.get().getStackInSlot(i)))return true;
        return false;
    }
    private static void notice(ServerPlayer p){
        long now=p.server.overworld().getGameTime();
        if(now-LAST_NOTICE.getOrDefault(p,-100L)>=100){
            LAST_NOTICE.put(p,now);
            p.displayClientMessage(Component.literal("Make an inventory slot free to remove excluded equipment."),true);
        }
    }
    private static void tick(PlayerTickEvent.Pre e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!p.isAlive()||p.isCreative()||p.isSpectator())return;
        var ids=owned(p);if(ids.isEmpty())return;
        for(var slot:ARMOR){
            var stack=p.getItemBySlot(slot);
            if(!matches(ids,stack)||!ClothingApi.mayRemoveArmor(p,slot))continue;
            int free=p.getInventory().getFreeSlot();
            if(free<0){notice(p);return;}
            p.setItemSlot(slot,ItemStack.EMPTY);
            if(p.getItemBySlot(slot).isEmpty())relocate(p,free,stack);
        }
        var h=curios(p);if(h.isEmpty())return;
        var handler=h.get();
        for(int i=0;i<handler.getSlots();i++){
            var stack=handler.getStackInSlot(i);
            if(!matches(ids,stack))continue;
            int free=p.getInventory().getFreeSlot();
            if(free<0){notice(p);return;}
            // Curios checks binding, canUnequip and the native unequip event on extraction.
            var moved=handler.extractItem(i,stack.getCount(),false);
            if(!moved.isEmpty())relocate(p,free,moved);
        }
    }
    private static void relocate(ServerPlayer p,int free,ItemStack stack){
        p.getInventory().setItem(free,stack);
        p.getInventory().setChanged();
    }
}
