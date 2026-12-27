package io.github.heatwaveqc.tyr.progression.runtime.relics;

import static io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect.call;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

/** Narrow lookup for three Relics 0.12.9 movement callbacks. A virtual identifier
 * is never supplied to the player's physical Curios inventory. */
public final class RelicControls {
    private RelicControls() {}
    private static final String BELT = "kinetic_belt", SKATE = "roller_skate";
    private static final Map<ServerPlayer,Budget> BUDGETS = new WeakHashMap<>();
    private static final class Budget {
        int tick = -1, sparks, arcs, switches;
        void reset(int at) {
            if (tick==at) return;
            tick=at;
            sparks=arcs=switches=0;
        }
    }

    /** Null leaves all physical packets alone. Empty rejects a failed inner action. */
    public static Optional<?> resolve(Object packet,Object inventory,boolean electricity) {
        Object key = call(packet,electricity ? "slotId" : "getIdentifier");
        if (!(key instanceof String id) || !id.startsWith("tyr_inner_")) return null;
        boolean skate = packet.getClass().getSimpleName().equals("C2SCreateSpark");
        String item = skate ? SKATE : BELT;
        if (!id.equals("tyr_inner_relics_"+item) || !Integer.valueOf(0).equals(call(packet,electricity ? "slotIndex" : "getIndex"))
                || !(call(inventory,"getWearer") instanceof ServerPlayer player)
                || !player.server.isSameThread() || !player.isAlive() || player.isSleeping()
                || player.isSpectator() || player.isCreative()) return Optional.empty();
        var source = BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("relics",item));
        if (source.isEmpty()) return Optional.empty();
        ItemStack stack = RelicAssimilation.find(player,source.get());
        if (stack.isEmpty()) return Optional.empty();
        var budget = BUDGETS.computeIfAbsent(player,ignored -> new Budget());
        budget.reset(player.tickCount);
        var data = call(stack.getItem(),"getRelicData",player,stack);
        var abilities = call(data,"getAbilitiesData");
        if (skate) {
            if (!spark(packet,player,data,abilities,budget)) return Optional.empty();
        } else {
            var glide = call(abilities,"getAbilityData","gliding");
            if (!Boolean.TRUE.equals(call(glide,"canPlayerUse",player))
                    || "disabled".equals(call(glide,"getMode"))) return Optional.empty();
            if (electricity) {
                if (++budget.arcs>1 || !Boolean.TRUE.equals(call(stack.getItem(),"isActive",stack))
                        || !arc(packet,player,data,abilities)) return Optional.empty();
            } else if (++budget.switches>2 || Boolean.TRUE.equals(call(packet,"isActive"))
                    && (player.isFallFlying() || player.isSwimming() || player.getAbilities().flying)) return Optional.empty();
        }
        try {
            var context = Class.forName("top.theillusivec4.curios.api.SlotContext");
            var slot = context.getConstructor(String.class,net.minecraft.world.entity.LivingEntity.class,
                    int.class,boolean.class,boolean.class).newInstance(id,player,0,false,false);
            return Optional.of(Class.forName("top.theillusivec4.curios.api.SlotResult")
                    .getConstructor(context,ItemStack.class).newInstance(slot,stack));
        } catch (ReflectiveOperationException | LinkageError unavailable) { return Optional.empty(); }
    }

    private static double stat(Object ability,String name) {
        return call(call(ability,"getStatData",name),"getValue") instanceof Number value
                ? value.doubleValue() : Double.NaN;
    }

    private static boolean arc(Object packet,ServerPlayer player,Object data,Object abilities) {
        var arc = call(abilities,"getSynergyData","electricity");
        return Boolean.TRUE.equals(call(arc,"isUnlocked")) && "enabled".equals(call(arc,"getMode"))
                && call(packet,"x") instanceof Double x && call(packet,"y") instanceof Double y
                && call(packet,"z") instanceof Double z && player.distanceToSqr(x,y,z)<=9
                && call(packet,"damage") instanceof Float damage && Float.isFinite(damage)
                && damage==(float)stat(arc,"damage") && call(packet,"lifetime") instanceof Integer ticks
                && ticks>0 && ticks==(int)stat(arc,"lifetime")
                && call(packet,"flawless") instanceof Boolean flawless && flawless.equals(call(data,"isVisuallyFlawless"));
    }

    private static boolean spark(Object packet,ServerPlayer player,Object data,Object abilities,Budget budget) {
        var skating = call(abilities,"getAbilityData","skating");
        double speed = player.getKnownMovement().horizontalDistance();
        return player.onGround() && Double.isFinite(speed) && speed>.25
                && ++budget.sparks<=Math.clamp((int)(10*speed),1,20)
                && Boolean.TRUE.equals(call(skating,"canPlayerUse",player))
                && Boolean.TRUE.equals(call(call(skating,"getRankModifierData","sparkling"),"isEnabled"))
                && player.getStringUUID().equals(call(packet,"getOwner"))
                && call(packet,"getPos") instanceof Vector3f pos && player.distanceToSqr(pos.x(),pos.y(),pos.z())<=4
                && call(packet,"getMotion") instanceof Vector3f motion && motion.length()<=speed+1
                && call(packet,"getDamage") instanceof Float damage && damage>=0 && damage<=(float)(speed*stat(skating,"damage"))
                && call(packet,"getIgnite") instanceof Float ignite && ignite>=0 && ignite<=(float)(speed*stat(skating,"ignite"))
                && call(packet,"isFlawless") instanceof Boolean flawless && flawless.equals(call(data,"isVisuallyFlawless"));
    }
}
