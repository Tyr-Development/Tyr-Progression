package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.core.RiteGuide;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy.Form;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy.Presence;
import io.github.heatwaveqc.tyr.progression.runtime.forms.ProviderFlags;
import io.github.heatwaveqc.tyr.progression.core.BaselinePaths;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import io.github.heatwaveqc.tyr.progression.data.PotionEnrollmentTrigger;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Configurable manual enrollment or server-verified timed contemplation. */
public final class Enrollment {
    private Enrollment() {}
    private record Contemplation(int window,int ticks){}
    private static final Contemplation IDLE=new Contemplation(0,0);
    private static final Map<UUID,Map<String,Contemplation>> sunsetTicks = new HashMap<>();

    public static boolean enrollManual(ServerPlayer player, String path) {
        if (!NewbieMode.mayInitiate(player) || !"manual".equals(PathRegistry.enrollment(path))) return false;
        return ProgressionApi.join(player,path);
    }

    /** Read the provider again after its setter returns. Never enroll on a cure,
     * a level change inside the same form, or an unverified transition. */
    public static void nativeChange(ServerPlayer player,Form form,boolean entering){
        if(player.getServer()==null||!player.getServer().isSameThread())return;
        ProviderFlags.changed(player);
        if(!entering || !NewbieMode.mayInitiate(player)
                || ProviderFlags.adminSnapshot(player).get(form)!=Presence.PRESENT)return;
        String path=switch(form){
            case JAWR_VAMPIRE -> "vampire";
            case JAWR_WEREWOLF -> "werewolf";
            case GOETY_LICH,FORBIDDEN_MAGIC_LICH -> "lich";
            case CAVE_DRAGON,FOREST_DRAGON,SEA_DRAGON -> "dragon";
        };
        completed(player,"tyr_progression:"+path);
    }

    public static void dragonSpeciesChanged(ServerPlayer player,boolean newBody){
        if(player.getServer()==null||!player.getServer().isSameThread())return;
        ProviderFlags.changed(player);
        if(newBody && ProviderFlags.nativeDragon(player)==io.github.heatwaveqc.tyr.progression.foundation.Condition.Result.PASS)
            completed(player,"tyr_progression:dragon");
    }

    public static void completed(ServerPlayer player,String path){
        if (NewbieMode.mayInitiate(player) && !ProgressionApi.track(player,path).joined()) finishRite(player,path);
    }

    /** Reserve the offering in its event handler. Only a new, successful join can spend it. */
    public static boolean finishRite(ServerPlayer player,String path) {
        if (!NewbieMode.mayInitiate(player) || !"manual".equals(PathRegistry.enrollment(path))) {
            player.displayClientMessage(Component.literal("This rite requires an available Path and a graduated survival player."),false);
            return false;
        }
        if (ProgressionApi.track(player,path).joined()) return false;
        if (!ProgressionApi.join(player,path)) {
            player.displayClientMessage(Component.literal(ProgressionApi.joinBlocker(player,path)),false);
            return false;
        }
        player.sendSystemMessage(Component.literal("Joined "+PathRegistry.presentation(path,"").title()+"."));
        return true;
    }

    /** A final act can prove an entry flag during the join. Preserve prior saves on rejection. */
    public static boolean finishRite(ServerPlayer player,String path,net.minecraft.nbt.CompoundTag state,String flag) {
        return withEntryFlag(state,flag,() -> finishRite(player,path));
    }

    static boolean withEntryFlag(net.minecraft.nbt.CompoundTag state,String flag,java.util.function.BooleanSupplier admission) {
        boolean earned=state.getBoolean(flag);
        if (!earned) state.putBoolean(flag,true);
        boolean joined=false;
        try {
            joined=admission.getAsBoolean();
            return joined;
        } finally {
            if (!joined && !earned) state.remove(flag);
        }
    }

    public static String preview(ServerPlayer player, String path) {
        var timed = PathRegistry.timedEnrollments().get(path);
        if (timed != null) {
            var step = sunsetTicks.getOrDefault(player.getUUID(), Map.of()).getOrDefault(path, IDLE);
            return timed.label() + " " + step.ticks() + "/" + timed.ticks() + " ticks.";
        }
        var food = PathRegistry.foodRites().get(path);
        if (food != null) return food.conditions().test(player)
            ? "Conditions met now. Check your diet before eating." : "Required conditions are not met here.";
        var potion = PathRegistry.potionTriggers().get(path);
        if (potion == null) return "";
        String dimension = player.level().dimension().location().toString();
        return missing(potion, effect(player, potion), advancement(player, potion), dimension);
    }

    private static boolean effect(ServerPlayer player, PotionEnrollmentTrigger trigger) {
        if (trigger.requiredEffect().isEmpty()) return true;
        var holder = BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse(trigger.requiredEffect()));
        return holder.isPresent() && player.hasEffect(holder.get());
    }

    private static boolean advancement(ServerPlayer player, PotionEnrollmentTrigger trigger) {
        if (trigger.requiredAdvancement().isEmpty()) return true;
        var advancement = player.server.getAdvancements().get(ResourceLocation.parse(trigger.requiredAdvancement()));
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    static String missing(PotionEnrollmentTrigger trigger, boolean active, boolean earned, String dimension) {
        if (!trigger.requiredDimension().isEmpty() && !trigger.requiredDimension().equals(dimension))
            return "Drink in " + RiteGuide.label(trigger.requiredDimension()) + ".";
        if (!trigger.requiredAdvancement().isEmpty() && !earned)
            return "Earn " + (trigger.requiredAdvancement().equals("minecraft:adventure/kill_a_mob")
                ? "Monster Hunter" : RiteGuide.label(trigger.requiredAdvancement())) + " first.";
        if (!trigger.requiredEffect().isEmpty() && !active)
            return "Drink while " + RiteGuide.label(trigger.requiredEffect()) + " is active.";
        return "";
    }

    /**
     * Trusted server callback after a drink has fully finished. The supplied ItemStack is
     * the pre-consumption item from LivingEntityUseItemEvent.Finish, not the empty bottle.
     * Only the configured paths are eligible; custom/splash/lingering effects do not count.
     */
    public static void potionFinished(ServerPlayer player, ItemStack consumed) {
        if (!NewbieMode.mayInitiate(player) || consumed.isEmpty()) return;
        var contents = consumed.get(DataComponents.POTION_CONTENTS);
        if (contents == null) return;
        String itemId = BuiltInRegistries.ITEM.getKey(consumed.getItem()).toString();
        String potionId = contents.potion()
            .flatMap(holder -> holder.unwrapKey())
            .map(key -> key.location().toString()).orElse("");
        String rejection = "";
        for (Map.Entry<String,PotionEnrollmentTrigger> entry : PathRegistry.potionTriggers().entrySet()) {
            String path = entry.getKey();
            if (ProgressionApi.track(player,path).joined()) continue;
            PotionEnrollmentTrigger trigger = entry.getValue();
            if (!trigger.item().equals(itemId) || !trigger.potions().contains(potionId)) continue;
            if (!contents.customEffects().isEmpty()) {
                rejection = RiteGuide.label(path) + " — use a potion without added effects.";
                continue;
            }
            String dimension = player.level().dimension().location().toString();
            boolean effectActive = effect(player, trigger);
            boolean earned = advancement(player, trigger);
            if (!trigger.matches(itemId,potionId,effectActive,earned,dimension)) {
                rejection = RiteGuide.label(path) + " — " + missing(trigger, effectActive, earned, dimension);
                continue;
            }
            if (!ProgressionApi.join(player,path)) {
                rejection = RiteGuide.rejection(player,path);
                continue;
            }
            for (String effectId : trigger.clearEffects()) {
                var effect = BuiltInRegistries.MOB_EFFECT.getHolder(
                    ResourceLocation.parse(effectId)).orElse(null);
                if (effect != null) player.removeEffect(effect);
            }
            ProgressionApi.recordExternal(player,trigger.completionEvent());
            player.displayClientMessage(Component.literal("Trial complete: "
                + path + " unlocked"),false);
            return; // exactly one enrollment per completed drink
        }
        if (!rejection.isEmpty()) player.displayClientMessage(Component.literal(rejection),false);
    }

    /** Invoke only on completed real food consumption, before subsequent food event rewards. */
    public static void foodFinished(ServerPlayer player,ItemStack consumed){
        if(!NewbieMode.mayInitiate(player)||consumed.isEmpty()||consumed.getFoodProperties(player)==null)return;
        String rejection = "";
        for(var entry:PathRegistry.foodRites().entrySet().stream().sorted(Map.Entry.comparingByKey()).toList()){
            String path=entry.getKey();var rite=entry.getValue();
            if(ProgressionApi.track(player,path).joined()||!Selectors.item(rite.spec().target(),consumed)||!rite.conditions().test(player))continue;
            if(!ProgressionApi.join(player,path)){
                rejection = RiteGuide.rejection(player,path);
                continue;
            }
            if(!rite.spec().completionEvent().isEmpty())ProgressionApi.recordExternal(player,rite.spec().completionEvent());
            player.displayClientMessage(Component.literal("Rite complete: "+path+" unlocked"),false);
            return;
        }
        if (!rejection.isEmpty()) player.displayClientMessage(Component.literal(rejection),false);
    }
    /** Before native mobInteract: a recognized offering is reserved for enrollment,
     * not passed through to an NPC's unrelated enchantment/trade handler on rejection. */
    public static boolean entityOffering(ServerPlayer player,
            net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract event) {
        if (event.isCanceled() || event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND
                || PathRegistry.entityOfferings().isEmpty()
                || !event.getTarget().isAlive()) return false;
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty()) return false;
        String entityId = BuiltInRegistries.ENTITY_TYPE.getKey(event.getTarget().getType()).toString();
        String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        var candidates = PathRegistry.entityOfferings().entrySet().stream()
            .filter(e -> e.getValue().entity().equals(entityId) && e.getValue().item().equals(itemId))
            .toList();
        if (candidates.isEmpty()) return false;
        var materials = candidates.stream().anyMatch(e -> !e.getValue().jewelryMaterial().isEmpty())
            ? JewelryOfferingMaterials.read(stack) : java.util.Set.<String>of();
        var matches = candidates.stream().filter(e -> e.getValue().matches(entityId,itemId,materials)).toList();
        if (matches.isEmpty()) return false;
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
        if (matches.size() != 1 || !NewbieMode.mayInitiate(player)) return true;
        var match = matches.getFirst();
        String path = match.getKey();
        if (ProgressionApi.track(player,path).joined() || !ProgressionApi.join(player,path)) {
            player.displayClientMessage(Component.literal("You cannot undertake this initiation."),true);
            return true;
        }
        stack.consume(1,player); // only after authoritative admission, exactly once
        event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        if (!match.getValue().completionEvent().isEmpty())
            ProgressionApi.recordExternal(player,match.getValue().completionEvent());
        player.displayClientMessage(Component.literal("Offering accepted: " + path + " unlocked"),false);
        return true;
    }

    public static void tick(ServerPlayer player) {
        if (!NewbieMode.mayInitiate(player)) { clear(player); return; }
        if (player.tickCount % 20 == 0)
            for (String candidate:PathRegistry.all().keySet())
                if (!BaselinePaths.isBaseline(candidate)
                    && "automatic".equals(PathRegistry.enrollment(candidate))
                    && !ProgressionApi.track(player,candidate).joined())
                    ProgressionApi.join(player,candidate);
        var rituals=PathRegistry.timedEnrollments();
        var timers=sunsetTicks.get(player.getUUID());
        if(timers!=null)timers.keySet().retainAll(rituals.keySet());
        for(var entry:rituals.entrySet()){
            String path=entry.getKey();var ritual=entry.getValue();
            long time=Math.floorMod(player.level().getDayTime(),24000L);
            if(!ritual.inWindow(time)
                ||ProgressionApi.track(player,path).joined()||!PathRegistry.eligible(player,path)){
                if(timers!=null)timers.remove(path);
                continue;
            }
            var pos=player.blockPosition();
            var look=player.getLookAngle();
            int window=ritual.window(time,look.x);
            boolean valid=player.level().dimension().location().toString().equals(ritual.dimension())
                &&window!=0
                &&(!ritual.dry()||!player.level().isRainingAt(pos))
                &&(!ritual.clearSky()||player.level().canSeeSky(pos.above()))
                &&Math.abs(look.y)<ritual.maxAbsLookY()
                &&(!ritual.emptyHand()||player.getMainHandItem().isEmpty());
            if(valid&&ritual.unarmored()&&!ClothingApi.isUnarmored(player))valid=false;
            if(!valid&&timers==null)continue;
            if(timers==null)timers=sunsetTicks.computeIfAbsent(player.getUUID(),ignored->new HashMap<>());
            var prior=timers.getOrDefault(path,IDLE);
            int ticks=io.github.heatwaveqc.tyr.progression.data.TimedEnrollment.nextTicks(prior.window(),prior.ticks(),window,valid);
            if(ticks==0)timers.remove(path);else timers.put(path,new Contemplation(window,ticks));
            if(ticks>0&&ticks%20==0)player.displayClientMessage(Component.literal(ritual.label()+": "+ticks+"/"+ritual.ticks()),true);
            if(ticks>=ritual.ticks()){
                timers.remove(path);
                if(ProgressionApi.join(player,path)){
                    ProgressionApi.recordExternal(player,ritual.completionEvent());
                    player.displayClientMessage(Component.literal(ritual.label()+" complete: "+path+" unlocked"),false);
                } else player.displayClientMessage(Component.literal(RiteGuide.rejection(player,path)),true);
            }
        }
        if(timers!=null&&timers.isEmpty())sunsetTicks.remove(player.getUUID());
    }

    public static void clear(ServerPlayer player) {
        sunsetTicks.remove(player.getUUID());
        MasteryCompletionRuntime.clear(player);
    }
}
