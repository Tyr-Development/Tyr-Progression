package io.github.heatwaveqc.tyr.progression.runtime.relics;

import static io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect.*;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;

/** The client sends a single key press. The server chooses an enabled native
 * action on an already active, mastered, paid relic. No client item or mode data. */
public final class RelicActions {
    private RelicActions() {}
    private static final Map<ServerPlayer,String> SELECTED = new WeakHashMap<>();
    private static final ThreadLocal<Action> BOOT = new ThreadLocal<>();
    private enum Type { ACTIVATE, MODE, SYNERGY, FLUID, FILL }
    private record Action(ItemStack stack,String name,Object data,Type type) {
        String value(ServerPlayer player) {
            if (type==Type.FILL) return "Collect a fluid source";
            if (type==Type.FLUID && call(stack.getItem(),"getSelectedFluid",player,stack) instanceof Fluid fluid)
                return fluid.getFluidType().getDescription().getString();
            if (type==Type.ACTIVATE) return "Activate";
            return call(data,"getMode") instanceof String mode ? mode.replace('_',' ') : "";
        }
        boolean run(ServerPlayer player) {
            return switch (type) {
                case ACTIVATE -> Boolean.TRUE.equals(call(data,"canPlayerActivate",player))
                        && Boolean.TRUE.equals(call(data,"activate",player));
                case MODE -> Boolean.TRUE.equals(call(data,"cycleMode",player));
                case SYNERGY -> cycleSynergy(player,this);
                case FLUID -> cycleFluid(player,stack);
                case FILL -> fill(player,this);
            };
        }
    }

    private static void choices(Map<String,Action> actions,ServerPlayer player,ItemStack stack,boolean synergy,Object entries) {
        if (!(entries instanceof Map<?,?> abilities)) return;
        for (var data : abilities.values()) {
            if (!(call(data,"getId") instanceof String name) || !Boolean.TRUE.equals(call(data,"isUnlocked"))) continue;
            String key = BuiltInRegistries.ITEM.getKey(stack.getItem()) + "/" + (synergy ? "synergy/" : "ability/") + name;
            if (!synergy && Boolean.TRUE.equals(call(data,"isActive"))
                    && call(data,"getActivationType") instanceof Enum<?> activation
                    && List.of("INSTANTANEOUS","TOGGLEABLE","CYCLE_MODE").contains(activation.name())) {
                actions.put(key,new Action(stack,name,data,Type.ACTIVATE));
                continue;
            }
            if (call(call(data,"getTemplate"),"getModes") instanceof List<?> modes && modes.size()>1)
                actions.put(key,new Action(stack,name,data,synergy ? Type.SYNERGY : Type.MODE));
        }
    }

    public static void press(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || player.isCreative() || player.isSleeping()
                || player.containerMenu!=player.inventoryMenu || player.isUsingItem()) return;
        var actions = new TreeMap<String,Action>();
        for (var stack : RelicAssimilation.enabledRelics(player)) {
            var abilities = call(call(stack.getItem(),"getRelicData",player,stack),"getAbilitiesData");
            choices(actions,player,stack,false,call(abilities,"getAbilities"));
            choices(actions,player,stack,true,call(abilities,"getSynergies"));
            if (BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(ResourceLocation.parse("relics:cut_glass_boot"))
                    && Boolean.TRUE.equals(call(call(abilities,"getAbilityData","glass"),"canPlayerUse",player))) {
                actions.put("relics:cut_glass_boot/fill",new Action(stack,"fill",null,Type.FILL));
                actions.put("relics:cut_glass_boot/fluid",new Action(stack,"fluid",null,Type.FLUID));
            }
        }
        if (actions.isEmpty()) {
            SELECTED.remove(player);
            player.displayClientMessage(Component.literal("No active inner relic has a selectable action."),true);
            return;
        }
        String selected = SELECTED.get(player);
        boolean select = player.isShiftKeyDown() || selected==null || !actions.containsKey(selected);
        if (select) {
            var next = selected==null ? null : actions.higherKey(selected);
            selected = next==null ? actions.firstKey() : next;
            SELECTED.put(player,selected);
        }
        var action = actions.get(selected);
        boolean success = select || action.run(player);
        var text = action.stack().getHoverName().copy().append(" • ").append(action.name().replace('_',' '));
        if (success) text.append(" • ").append(action.value(player));
        else text.append(" • unavailable");
        if (select) text.append(" • press to use, sneak to select");
        player.displayClientMessage(text,true);
    }

    private static boolean cycleSynergy(ServerPlayer player,Action action) {
        var data = action.data();
        if (!(call(call(data,"getTemplate"),"getModes") instanceof List<?> modes) || modes.size()<2
                || !(call(data,"getMode") instanceof String current)) return false;
        int index = Math.floorMod(modes.indexOf(current)+1,modes.size());
        if (!(modes.get(index) instanceof String next)) return false;
        try {
            var type = Class.forName("it.hurts.sskirillss.relics.api.events.relic.abilities.synergy.SynergyModeSwitchEvent");
            var ctor = type.getConstructor(LivingEntity.class,ItemStack.class,String.class,String.class,String.class);
            if (!(ctor.newInstance(player,action.stack(),action.name(),current,next) instanceof Event event)) return false;
            NeoForge.EVENT_BUS.post(event);
            if (!Boolean.FALSE.equals(call(event,"isCanceled")) || !(call(event,"getToMode") instanceof String to)
                    || !modes.contains(to) || RelicAssimilation.find(player,action.stack().getItem())!=action.stack()) return false;
            call(data,"setMode",to);
            return to.equals(call(data,"getMode"));
        } catch (ReflectiveOperationException | LinkageError unavailable) { return false; }
    }

    private static boolean cycleFluid(ServerPlayer player,ItemStack stack) {
        if (!(call(stack.getItem(),"getFluidEntries",player,stack) instanceof Map<?,?> entries) || entries.isEmpty()
                || !(call(stack.getItem(),"getSelectedFluidIndex",player,stack) instanceof Integer index)) return false;
        int next = Math.floorMod(index+1,entries.size());
        call(stack.getItem(),"setSelectedFluidIndex",player,stack,next);
        return Integer.valueOf(next).equals(call(stack.getItem(),"getSelectedFluidIndex",player,stack));
    }

    private static boolean fill(ServerPlayer player,Action action) {
        if (!player.getMainHandItem().isEmpty() || BOOT.get()!=null || !player.mayBuild()
                || !(player.pick(player.blockInteractionRange(),1,true) instanceof BlockHitResult hit)
                || hit.getType()!=HitResult.Type.BLOCK || !player.level().mayInteract(player,hit.getBlockPos())
                || !player.level().getFluidState(hit.getBlockPos()).isSource()
                || !player.mayUseItemAt(hit.getBlockPos(),hit.getDirection(),action.stack())) return false;
        BOOT.set(action);
        try {
            return action.stack().getItem().use(player.level(),player,InteractionHand.MAIN_HAND).getResult().consumesAction();
        } finally { BOOT.remove(); }
    }

    public static ItemStack boot(Player owner,InteractionHand hand,ItemStack physical) {
        var action = BOOT.get();
        if (action!=null && hand==InteractionHand.MAIN_HAND && physical.isEmpty()
                && RelicAssimilation.find(owner,action.stack().getItem())==action.stack()) return action.stack();
        return physical;
    }
}
