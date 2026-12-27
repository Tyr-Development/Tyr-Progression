package io.github.heatwaveqc.tyr.progression.runtime;

import static io.github.heatwaveqc.tyr.progression.foundation.PsiHardware.*;
import static io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect.call;
import static io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect.staticCall;
import static io.github.heatwaveqc.tyr.progression.runtime.PsiFocus.*;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.HashMap;
import java.util.Set;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Server-only editing. Every installed component, program and sensor comes from an
 * actual sacrifice. Selection addresses only retained slots, never client item data. */
final class PsiProgramming {
    private PsiProgramming() {}
    private static final String INTERVAL="com.moratan251.psitweaks.common.items.curios.ItemAutoCasterCustomTick";
    private static final Set<String> SENSORS=Set.of("psi:exosuit_sensor_heat","psi:exosuit_sensor_light",
        "psi:exosuit_sensor_stress","psi:exosuit_sensor_trigger","psi:exosuit_sensor_water");

    static void commands(RegisterCommandsEvent e) {
        var root=Commands.literal("psifocus")
            .then(Commands.literal("status").executes(c -> status(c.getSource().getPlayerOrException())))
            .then(Commands.literal("stop").executes(c -> stop(c.getSource().getPlayerOrException())))
            .then(Commands.literal("bind").executes(c -> bindLegacy(c.getSource().getPlayerOrException())))
            .then(Commands.literal("component").executes(c -> profile(c.getSource().getPlayerOrException(),null)))
            .then(Commands.literal("profile").then(Commands.argument("item",StringArgumentType.greedyString())
                .executes(c -> profile(c.getSource().getPlayerOrException(),StringArgumentType.getString(c,"item")))))
            .then(Commands.literal("interval").then(Commands.argument("ticks",IntegerArgumentType.integer(1,1200))
                .executes(c -> interval(c.getSource().getPlayerOrException(),IntegerArgumentType.getInteger(c,"ticks")))))
            .then(Commands.literal("sensor").executes(c -> sensor(c.getSource().getPlayerOrException())));
        var load=Commands.literal("load");
        var select=Commands.literal("select");
        var disable=Commands.literal("disable");
        for (String part:PROGRAMMABLE) {
            int max=sockets(part);
            load.then(Commands.literal(part).then(Commands.argument("slot",IntegerArgumentType.integer(1,max))
                .executes(c -> program(c.getSource().getPlayerOrException(),part,IntegerArgumentType.getInteger(c,"slot")-1,true))));
            select.then(Commands.literal(part).then(Commands.argument("slot",IntegerArgumentType.integer(1,max))
                .executes(c -> program(c.getSource().getPlayerOrException(),part,IntegerArgumentType.getInteger(c,"slot")-1,false))));
            if (!part.equals("cad")) disable.then(Commands.literal(part)
                .executes(c -> disable(c.getSource().getPlayerOrException(),part)));
        }
        e.getDispatcher().register(root.then(load).then(select).then(disable));
    }

    private static int result(ServerPlayer p,String message,boolean ok) {
        p.displayClientMessage(Component.literal(message),false);
        return ok ? 1 : 0;
    }

    private static boolean editable(ServerPlayer p) {
        if (p.containerMenu==p.inventoryMenu && !p.isUsingItem() && !resolve(p).isEmpty() && !looping(p)) return true;
        result(p,"Select Inner CAD, empty your main hand, put physical CADs away and stop loopcasting first.",false);
        return false;
    }

    private static int status(ServerPlayer p) {
        if (!selected(p)) return result(p,"Select Inner CAD with an empty main hand.",false);
        var parts=saved(p);
        if (!parts.containsKey(CAD)) return result(p,"Bind a functional CAD from your offhand with /psifocus bind.",false);
        var cad=parts.get(CAD);
        for (var slot:SLOTS) {
            var part=component(cad,slot);
            result(p,slot+" "+(part.isEmpty() ? "empty" : item(part)),true);
        }
        for (String part:PROGRAMMABLE) {
            var piece=parts.get(equipment(p,part));
            if (piece==null || !(call(socket(piece),"getSelectedSlot") instanceof Integer index)) continue;
            String state=part.equals("cad") || enabled(p,part) ? "selected" : "disabled";
            String interval=part.equals(CUSTOM) ? " every "+staticCall(INTERVAL,"getCastInterval",piece)+" ticks" : "";
            result(p,part+" socket "+(index+1)+" "+state+interval,true);
        }
        return result(p,"Known components "+parts.keySet().stream().filter(id -> id.contains(":cad_")).sorted().toList(),true);
    }

    private static int stop(ServerPlayer p) {
        if (!looping(p) || !selected(p)) return 0;
        call(data(p),"stopLoopcast");
        return looping(p) ? 0 : 1;
    }

    // Saves with an original capacity deed have no recoverable native stack.
    private static int bindLegacy(ServerPlayer p) {
        var hand=p.getOffhandItem();
        if (!selected(p) || saved(p).containsKey(CAD) || p.containerMenu!=p.inventoryMenu || p.isUsingItem()
                || !bind(p,hand)) return result(p,"A fresh binding needs an empty focus and an assembled survival CAD.",false);
        hand.shrink(1);
        return result(p,"Bound your CAD.",true);
    }

    private static int profile(ServerPlayer p,String known) {
        if (!editable(p)) return 0;
        var parts=new HashMap<>(saved(p));
        var cad=parts.get(CAD).copy();
        var part=known==null ? p.getOffhandItem() : parts.getOrDefault(known,ItemStack.EMPTY);
        if (part.isEmpty() || known==null && parts.containsKey(item(part)) || !assemble(p,cad,part.copyWithCount(1)))
            return result(p,"Offer a new component in your offhand or select a known component by item ID.",false);
        parts.put(CAD,cad);
        if (known==null) parts.put(item(part),part.copyWithCount(1));
        String id=item(part);
        save(p,parts);
        if (known==null) part.shrink(1);
        return result(p,"Selected "+id+".",true);
    }

    private static int sensor(ServerPlayer p) {
        if (!editable(p)) return 0;
        var offered=p.getOffhandItem();
        String key=equipment(p,"helmet");
        var parts=new HashMap<>(saved(p));
        if (!SENSORS.contains(item(offered)) || !parts.containsKey(key))
            return result(p,"A complete suit and a sensor in your offhand are required.",false);
        var helmet=parts.get(key).copy();
        call(helmet.getItem(),"attachSensor",helmet,offered.copyWithCount(1));
        if (!(call(helmet.getItem(),"getAttachedSensor",helmet) instanceof ItemStack attached)
                || !attached.is(offered.getItem())) return 0;
        parts.put(key,helmet);
        save(p,parts);
        offered.shrink(1);
        return result(p,"Sensor installed.",true);
    }

    private static int interval(ServerPlayer p,int ticks) {
        if (!editable(p)) return 0;
        String key=equipment(p,CUSTOM);
        var parts=new HashMap<>(saved(p));
        if (!parts.containsKey(key)) return result(p,"Offer a Custom Tick Auto Caster first.",false);
        var caster=parts.get(key).copy();
        staticCall(INTERVAL,"setCastInterval",caster,ticks);
        if (!Integer.valueOf(ticks).equals(staticCall(INTERVAL,"getCastInterval",caster))) return 0;
        parts.put(key,caster);
        save(p,parts);
        return result(p,"Custom interval set to "+ticks+" ticks.",true);
    }

    private static int disable(ServerPlayer p,String part) {
        if (!selected(p)) return 0;
        enable(p,part,false);
        return result(p,"Disabled "+part+" trigger.",true);
    }

    private static int program(ServerPlayer p,String part,int index,boolean install) {
        if (!editable(p)) return 0;
        String key=equipment(p,part);
        var parts=new HashMap<>(saved(p));
        if (!parts.containsKey(key)) return result(p,"Offer the matching equipment first.",false);
        var gear=parts.get(key).copy();
        var sockets=socket(gear);
        if (!Boolean.TRUE.equals(call(sockets,"isSocketSlotAvailable",index)))
            return result(p,"That socket is unavailable on this profile.",false);
        var hand=p.getOffhandItem();
        if (install) {
            var bullet=hand.copyWithCount(1);
            if (!programmed(bullet) || !Boolean.TRUE.equals(call(sockets,"isItemValid",index,bullet)))
                return result(p,"Hold a compatible programmed bullet in your offhand.",false);
            call(sockets,"setBulletInSocket",index,bullet);
            if (!(call(sockets,"getBulletInSocket",index) instanceof ItemStack loaded)
                    || !ItemStack.matches(loaded,bullet)) return 0;
        }
        call(sockets,"setSelectedSlot",index);
        if (!Integer.valueOf(index).equals(call(sockets,"getSelectedSlot"))
                || !(call(sockets,"getSelectedBullet") instanceof ItemStack chosen) || !programmed(chosen))
            return result(p,"Load a programmed bullet first.",false);
        parts.put(key,gear);
        save(p,parts);
        if (install) hand.shrink(1);
        if (!part.equals("cad")) enable(p,part,true);
        return result(p,"Using "+part+" socket "+(index+1)+".",true);
    }
}
