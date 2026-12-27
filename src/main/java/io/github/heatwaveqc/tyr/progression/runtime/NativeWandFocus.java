package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.foundation.IntrinsicCasting;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import static io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect.*;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Drive native wand use for an empty fist. Only the audited provider methods
 * read this thread-local context. Neither vanilla hand nor inventory is changed. */
public final class NativeWandFocus implements IntrinsicCasting.Adapter<ServerPlayer> {
    static final List<String> STAFFS = List.of("dark_wand","necro_staff","nether_staff","void_staff",
            "wind_staff","frost_staff","storm_staff","geo_staff","wild_staff","abyss_staff","ominous_staff","nameless_staff");
    private static final String GOETY = "com.Polarice3.Goety.";
    private static final String PRIMAL = "primal_focus";
    private static final ThreadLocal<Run> RUN = new ThreadLocal<>();
    private static final Map<ServerPlayer,Run> HELD = new WeakHashMap<>();
    private final String name;
    private final ResourceLocation item;

    private static final class Run {
        final NativeWandFocus adapter;
        final ItemStack wand, focus;
        final java.util.UUID player;
        int remaining, lastInput;
        boolean started, cancelled;
        Run(NativeWandFocus adapter, ServerPlayer player, ItemStack wand) {
            this.adapter = adapter;
            this.wand = wand;
            this.focus = player.getOffhandItem();
            this.player = player.getUUID();
            this.lastInput = player.tickCount;
        }
        boolean same(LivingEntity caster) {
            return caster instanceof ServerPlayer && player.equals(caster.getUUID()) && caster.getMainHandItem().isEmpty();
        }
    }

    private NativeWandFocus(String name, ResourceLocation item) { this.name=name; this.item=item; }
    @Override public String id() { return IntrinsicFocus.ROOT + name; }
    @Override public boolean supports(IntrinsicCasting.Input input) { return input == IntrinsicCasting.Input.DEDICATED_KEY; }
    @Override public boolean available(ServerPlayer p) { return item == null || BuiltInRegistries.ITEM.containsKey(item); }

    static void register(List<IntrinsicCasting.Adapter<ServerPlayer>> adapters, boolean goety, boolean primal) {
        if (goety) for (var staff : STAFFS)
            adapters.add(new NativeWandFocus("goety_" + staff,ResourceLocation.parse("goety:" + staff)));
        if (primal) {
            var primalFocus = new NativeWandFocus(PRIMAL,null);
            adapters.add(primalFocus);
            NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
                if (!(event.getEntity() instanceof ServerPlayer player)
                        || !player.hasData(io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments.INNER_WAND.get())) return;
                var wand = player.getData(io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments.INNER_WAND.get());
                PrimalWards.tick(player,wand);
                if (!wand.isEmpty() && PathPowers.rank(player,"monk/" + PRIMAL) > 0) with(new Run(primalFocus,player,wand),
                        () -> wand.inventoryTick(player.level(),player,player.getInventory().selected,true));
            });
        }
        if (goety || primal) NeoForge.EVENT_BUS.addListener(NativeWandFocus::tick);
    }

    private static boolean arca(ServerPlayer player) {
        return Boolean.TRUE.equals(staticCall(GOETY + "utils.SEHelper","getSEActive",player));
    }

    static boolean busy(ServerPlayer player) { return HELD.containsKey(player) || RUN.get() != null; }
    public static boolean channel(String action) {
        return action.equals(IntrinsicFocus.ROOT + PRIMAL) || action.startsWith(IntrinsicFocus.ROOT + "goety_");
    }

    /** Only stop or refresh an already-admitted native use. Never accept client timers. */
    public static boolean control(ServerPlayer player,String action) {
        if (!action.startsWith("release/") && !action.startsWith("hold/")) return false;
        Run run = HELD.get(player);
        if (run != null && action.substring(action.indexOf('/')+1).equals(run.adapter.id())) {
            if (action.startsWith("hold/")) run.lastInput=player.tickCount;
            else {
                HELD.remove(player);
                if (valid(player,run)) cast(player,run,() -> run.wand.releaseUsing(player.level(),player,run.remaining));
            }
        }
        return true;
    }

    public static ItemStack wand(LivingEntity player, ItemStack real) {
        var run = RUN.get();
        return run != null && run.same(player) ? run.wand : real;
    }
    public static ItemStack primal(LivingEntity player,ItemStack real) {
        var run = RUN.get();
        return run != null && run.adapter.item == null && run.same(player) ? run.wand : real;
    }
    public static ItemStack focus(ItemStack wand) {
        var run = RUN.get();
        return run != null && run.adapter.item != null && run.wand == wand ? run.focus : ItemStack.EMPTY;
    }
    public static boolean start(LivingEntity player) {
        var run = RUN.get();
        if (run == null || !run.same(player)) return false;
        run.started = true;
        return true;
    }
    public static boolean stop(LivingEntity player) {
        var run = RUN.get();
        if (run == null || !run.same(player)) return false;
        run.cancelled = true;
        return true;
    }
    private static void cast(ServerPlayer player, Run run, Runnable action) {
        if (run.adapter.item == null) with(run,() -> PrimalRunes.cast(player,run.wand,action));
        else with(run,action);
    }
    private static void with(Run run, Runnable action) {
        if (RUN.get() != null) return;
        RUN.set(run);
        try { action.run(); } finally { RUN.remove(); }
    }
    private static boolean valid(ServerPlayer player, Run run) {
        return run.same(player) && player.isAlive() && !player.isUsingItem() && !player.isSleeping()
                && player.containerMenu == player.inventoryMenu && player.tickCount - run.lastInput < 15
                && PathPowers.rank(player,"monk/" + run.adapter.name) > 0
                && (run.adapter.item == null || arca(player) && player.getOffhandItem() == run.focus && !run.focus.isEmpty());
    }
    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Run run = HELD.get(player);
        if (run == null) return;
        if (!valid(player,run)) { HELD.remove(player); return; }
        cast(player,run, () -> {
            run.wand.getItem().onUseTick(player.level(),player,run.wand,run.remaining);
            if (run.cancelled || --run.remaining <= 0) {
                HELD.remove(player);
                if (!run.cancelled) run.wand.finishUsingItem(player.level(),player);
            }
        });
    }

    @Override public boolean initiate(ServerPlayer player,IntrinsicCasting.Input input) {
        ItemStack wand;
        if (item == null) {
            wand = PrimalFocus.prepare(player);
            if (wand.isEmpty()) return false;
        } else {
            if (!arca(player) || player.getOffhandItem().isEmpty()) {
                player.displayClientMessage(Component.literal("Use an active Arca and hold a real Focus in your offhand."),true);
                return false;
            }
            wand = BuiltInRegistries.ITEM.get(item).getDefaultInstance();
        }
        if (wand.isEmpty() || player.getCooldowns().isOnCooldown(wand.getItem())) return false;
        var run = new Run(this,player,wand);
        cast(player,run,() -> {
            if (item != null) {
                Object spell = call(wand.getItem(),"getSpell",wand);
                if (spell == null) { run.cancelled=true; return; }
                call(wand.getItem(),"setSpellConditions",spell,wand,player);
            }
            if (player.pick(player.blockInteractionRange(),1,false) instanceof BlockHitResult hit
                    && hit.getType() == HitResult.Type.BLOCK) {
                if (!player.level().mayInteract(player,hit.getBlockPos())) { run.cancelled=true; return; }
                var context = new UseOnContext(player,InteractionHand.MAIN_HAND,hit) {
                    @Override public ItemStack getItemInHand() { return wand; }
                };
                if (item == null) {
                    var result = call(wand.getItem(),"onItemUseFirst",wand,context);
                    if (result != net.minecraft.world.InteractionResult.PASS) {
                        run.started = call(wand.getItem(),"getPositionInUse",wand) != null;
                        return;
                    }
                } else if (wand.getItem().useOn(context).consumesAction()) return;
            }
            wand.getItem().use(player.level(),player,InteractionHand.MAIN_HAND);
        });
        if (run.started && !run.cancelled) {
            run.remaining = wand.getUseDuration(player);
            if (run.remaining > 0) HELD.put(player,run);
        }
        return !run.cancelled;
    }
}
