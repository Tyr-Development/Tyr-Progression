package io.github.heatwaveqc.tyr.progression.runtime;

import static io.github.heatwaveqc.tyr.progression.foundation.PsiHardware.*;
import static io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect.*;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.foundation.IntrinsicCasting;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;

/** Psi 110. Keep the sacrificed native CAD, its sockets, memory and battery together.
 * No fabricated inventory slot, alternate compiler, synthetic spell or second payment. */
public final class PsiFocus implements IntrinsicCasting.Adapter<ServerPlayer> {
    private static final String API="vazkii.psi.api.";
    private static final String COMMON="vazkii.psi.common.";
    private static final String ROOT=IntrinsicFocus.ROOT+"psi_";
    private static final String FOCUS=ROOT+"focus";
    private static final String MODE="tyr_progression:psi/";
    private static Class<?> cadType;
    private static Field castFrom;
    private static boolean tweaks;

    static void register(List<IntrinsicCasting.Adapter<ServerPlayer>> adapters,boolean compatibleTweaks) {
        try {
            var loader=PsiFocus.class.getClassLoader();
            castFrom=Class.forName(API+"spell.SpellContext",false,loader).getField("castFrom");
            cadType=Class.forName(API+"cad.ICAD",false,loader);
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            return;
        }
        tweaks=compatibleTweaks;
        adapters.add(new PsiFocus());
        NeoForge.EVENT_BUS.addListener(PsiProgramming::commands);
        PsiTriggers.register();
    }

    @Override public String id() { return FOCUS; }
    @Override public boolean supports(IntrinsicCasting.Input input) { return input==IntrinsicCasting.Input.DEDICATED_KEY; }
    @Override public boolean available(ServerPlayer player) { return cadType!=null; }

    static String item(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    static Map<String,ItemStack> saved(ServerPlayer p) {
        return p.getData(ProgressionAttachments.INNER_PSI.get());
    }

    static void save(ServerPlayer p,Map<String,ItemStack> parts) {
        p.setData(ProgressionAttachments.INNER_PSI.get(),Map.copyOf(parts));
    }

    static Object socket(ItemStack stack) {
        return staticCall(API+"cad.ISocketable","socketable",stack);
    }

    static boolean programmed(ItemStack bullet) {
        return !bullet.isEmpty() && Boolean.TRUE.equals(staticCall(API+"spell.ISpellAcceptor","hasSpell",bullet));
    }

    static String type(ServerPlayer p,ItemStack part) {
        Object result=staticCall(API+"cad.CADComponentLookup","componentType",p.registryAccess(),part);
        if (result instanceof Optional<?> value && value.orElse(null) instanceof Enum<?> slot
                && allowed(slot.name(),item(part),tweaks)) return slot.name();
        return "";
    }

    static ItemStack component(ItemStack cad,String slot) {
        Object type=staticCall(API+"cad.EnumCADComponent","valueOf",slot);
        return type!=null && call(cad.getItem(),"getComponentInSlot",cad,type) instanceof ItemStack part
            ? part : ItemStack.EMPTY;
    }

    static boolean assemble(ServerPlayer p,ItemStack cad,ItemStack part) {
        String slot=type(p,part);
        if (slot.isEmpty()) return false;
        staticCall(COMMON+"item.ItemCAD","setComponent",p.registryAccess(),cad,part);
        if (!component(cad,slot).is(part.getItem())) return false;
        var sockets=socket(cad);
        if (!(call(sockets,"getSelectedSlot") instanceof Integer selected)) return false;
        if (!Boolean.TRUE.equals(call(sockets,"isSocketSlotAvailable",selected))) call(sockets,"setSelectedSlot",0);
        return Boolean.TRUE.equals(call(sockets,"isSocketSlotAvailable",0));
    }

    // The first real CAD supplies the focus. Capture all installed survival components as
    // alternative profiles, including components later paid for by the existing discipline.
    static boolean bind(ServerPlayer p,ItemStack stack) {
        if (!item(stack).equals(CAD) || !Boolean.TRUE.equals(call(socket(stack),"isSocketSlotAvailable",0))) return false;
        var parts=new HashMap<>(saved(p));
        var ids=new HashMap<String,String>();
        for (String slot:SLOTS) {
            var part=component(stack,slot);
            if (part.isEmpty()) continue;
            if (!slot.equals(type(p,part))) return false;
            ids.put(slot,item(part));
            parts.put(item(part),part.copyWithCount(1));
        }
        if (!functional(ids,tweaks)) return false;
        parts.put(CAD,stack.copyWithCount(1));
        save(p,parts);
        return true;
    }

    /** Called only at the verified sacrifice boundary, immediately before consumption. */
    public static boolean remember(ServerPlayer p,String deed,ItemStack hand) {
        if (cadType==null || !deed.startsWith(ROOT)) return true;
        if (deed.equals(ROOT+"reservoir_1")) {
            if (bind(p,hand)) return true;
            p.displayClientMessage(Component.literal("Offer an assembled survival CAD with a core and socket."),true);
            return false;
        }
        if (deed.startsWith(ROOT+"exosuit_") || deed.startsWith(ROOT+"moval_")
                || deed.startsWith(ROOT+"tool_") || deed.startsWith(ROOT+"auto_caster_")
                || deed.startsWith(ROOT+"reservoir_") || deed.startsWith(ROOT+"recovery_")) {
            var parts=new HashMap<>(saved(p));
            parts.put(item(hand),hand.copyWithCount(1));
            save(p,parts);
        }
        return true;
    }

    static boolean selected(ServerPlayer p) {
        return cadType!=null && p.getServer()!=null && p.getServer().isSameThread()
            && p.getMainHandItem().isEmpty() && NewbieMode.mayInitiate(p) && !p.isSleeping()
            && PathPowers.rank(p,"monk/psi_focus")>0;
    }

    /** An empty native answer can also mean conflicting physical CADs. Never bypass that veto. */
    public static ItemStack resolve(Player player) {
        if (!(player instanceof ServerPlayer p) || !selected(p)) return ItemStack.EMPTY;
        var cad=saved(p).get(CAD);
        if (cad==null || !cadType.isInstance(cad.getItem())) return ItemStack.EMPTY;
        for (int i=0;i<p.getInventory().getContainerSize();i++)
            if (cadType.isInstance(p.getInventory().getItem(i).getItem())) return ItemStack.EMPTY;
        return cad;
    }

    static Object data(ServerPlayer p) {
        return staticCall(COMMON+"core.handler.PsiPlayerData","get",p);
    }

    static boolean looping(ServerPlayer p) {
        return cadType!=null && Boolean.TRUE.equals(field(data(p),"loopcasting"));
    }

    @Override public boolean initiate(ServerPlayer p,IntrinsicCasting.Input input) {
        var cad=resolve(p);
        var data=data(p);
        if (cad.isEmpty() || call(data,"getCAD")!=cad || p.getCooldowns().isOnCooldown(cad.getItem())) return false;
        var socket=socket(cad);
        if (!(call(socket,"getSelectedBullet") instanceof ItemStack bullet) || !programmed(bullet)) {
            p.displayClientMessage(Component.literal("Use /psifocus load cad 1 with a programmed bullet in your offhand."),true);
            return false;
        }
        Consumer<Object> context=spell -> {
            try { castFrom.set(spell,InteractionHand.MAIN_HAND); SpellTraining.psiCast(p,spell); }
            catch (IllegalAccessException unavailable) { throw new IllegalStateException(unavailable); }
        };
        // Same overload and defaults as ItemCAD.use. SpellCache validates research, then
        // ItemCAD checks the selected hardware and handles payment, overflow and events.
        return staticCall(COMMON+"item.ItemCAD","cast",p.level(),p,data,bullet,cad,40,25,.5f,context)
            instanceof Optional<?> cast && cast.isPresent();
    }

    static String equipment(ServerPlayer p,String part) {
        if (part.equals("cad")) return CAD;
        if (TOOLS.contains(part)) return PathPowers.rank(p,"monk/psi_tool_"+part)>0 ? "psi:psimetal_"+part : "";
        if (AUTO.contains(part)) return tweaks && PathPowers.rank(p,"monk/psi_"+part)>0 ? "psitweaks:"+part : "";
        if (!ARMOR.contains(part)) return "";
        boolean moval=tweaks && PathPowers.rank(p,"monk/psi_moval")>0;
        if (!moval && PathPowers.rank(p,"monk/psi_exosuit")==0) return "";
        return io.github.heatwaveqc.tyr.progression.foundation.PsiHardware.armor(part,moval);
    }

    static void enable(ServerPlayer p,String part,boolean enabled) {
        ProgressionApi.setMode(p,MODE+part,enabled ? "enabled" : "disabled");
    }

    static boolean enabled(ServerPlayer p,String part) {
        return ProgressionApi.mode(p,MODE+part,"disabled").equals("enabled");
    }

    static ItemStack trigger(ServerPlayer p,String part) {
        if (!enabled(p,part)) return ItemStack.EMPTY;
        var piece=saved(p).get(equipment(p,part));
        if (piece==null || p.getCooldowns().isOnCooldown(piece.getItem())) return ItemStack.EMPTY;
        return call(socket(piece),"getSelectedBullet") instanceof ItemStack bullet && programmed(bullet)
            ? piece : ItemStack.EMPTY;
    }

    /** Supply only the native range checks. Preserve all other spell constraints. */
    public static boolean accessory(Player actor,Class<?> type) {
        if (!tweaks || type==null || !(actor instanceof ServerPlayer p) || p.getServer()==null
                || !p.getServer().isSameThread() || !NewbieMode.mayInitiate(p)) return false;
        return switch (type.getName()) {
            case "com.moratan251.psitweaks.common.items.curios.ItemInterferenceRangeExtender" ->
                PathPowers.rank(p,"monk/psi_interference_range_extender")>0;
            case "com.moratan251.psitweaks.common.items.curios.ItemThirdEyeDevice" ->
                PathPowers.rank(p,"monk/psi_third_eye_device")>0;
            default -> false;
        };
    }

    public static void armor(Object event) {
        if (cadType==null || !(call(event,"getPlayer") instanceof ServerPlayer p) || resolve(p).isEmpty()) return;
        PsiTriggers.armor(p,event,tweaks);
    }
}
