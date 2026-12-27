package io.github.heatwaveqc.tyr.progression.runtime.paths.forge;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.data.Eligibility;
import io.github.heatwaveqc.tyr.progression.foundation.Condition;
import io.github.heatwaveqc.tyr.progression.runtime.AttributeRuntime;
import io.github.heatwaveqc.tyr.progression.runtime.NewbieMode;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import java.util.List;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.EventPriority;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import io.github.heatwaveqc.tyr.progression.runtime.Enrollment;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import io.github.heatwaveqc.tyr.progression.runtime.Selectors;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Server-owned petitions. Only successful admission can consume a ritual offering. */
public final class ForgePaths {
    static final String NS="tyr_progression:";
    static final String DWARF=NS+"dwarf", GOLEM=NS+"golem", SMITH=NS+"smith";
    private static ServerPlayer petitioner;
    private static String petition;
    private ForgePaths() {}

    public static void register() {
        for (String path:List.of(DWARF,GOLEM)) {
            Eligibility.registerFlag(path+"_rite",p -> p==petitioner && path.equals(petition)
                ? Condition.Result.PASS : Condition.Result.FAIL);
        }
        Eligibility.registerFlag(SMITH+"_rite",p -> Smithing.qualified(p)
            ? Condition.Result.PASS : Condition.Result.FAIL);
        var bus=NeoForge.EVENT_BUS;
        bus.addListener(ForgePaths::commands);
        bus.addListener(EventPriority.LOWEST,ForgePaths::offering);
        bus.addListener(EventPriority.LOWEST,ForgePaths::core);
        bus.addListener(ForgePaths::tick);
        bus.addListener(Smithing::crafted);
        Dwarf.register();
        Plating.register();
    }

    static CompoundTag data(ServerPlayer p) {
        var root=p.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG,new CompoundTag());
        var saved=root.getCompound(Player.PERSISTED_NBT_TAG);
        if (!saved.contains(NS+"forge")) saved.put(NS+"forge",new CompoundTag());
        return saved.getCompound(NS+"forge");
    }

    static int notice(ServerPlayer p,String text,boolean ok) {
        p.displayClientMessage(Component.literal(text),false);
        return ok ? 1 : 0;
    }

    private static void commands(RegisterCommandsEvent e) {
        var root=Commands.literal("forgepath")
            .then(Commands.literal("repair").executes(ctx -> Plating.repair(ctx.getSource().getPlayerOrException())))
            .then(Commands.literal("install").executes(ctx -> Plating.start(ctx.getSource().getPlayerOrException(),null)));
        var remove=Commands.literal("remove");
        for (var slot:Plating.SLOTS)
            remove.then(Commands.literal(slot.getName()).executes(ctx -> Plating.start(ctx.getSource().getPlayerOrException(),slot)));
        e.getDispatcher().register(root.then(remove));
    }

    private static boolean ready(ServerPlayer p,String path) {
        if (petitioner!=null || ProgressionApi.track(p,path).joined()) return false;
        if (NewbieMode.mayInitiate(p)) return true;
        notice(p,"Graduate and enter survival before performing this rite.",false);
        return false;
    }

    private static void offering(PlayerInteractEvent.RightClickBlock e) {
        if (e.isCanceled() || !e.getEntity().isShiftKeyDown()) return;
        var stack=e.getItemStack();
        var target=e.getLevel().getBlockState(e.getPos());
        boolean dwarf=stack.is(Items.GOLDEN_APPLE) && target.is(Blocks.BEDROCK);
        if (!dwarf && !(stack.is(Items.IRON_INGOT) && target.is(BlockTags.ANVIL))) return;
        // A matching gesture must not fall through to eating, opening the anvil or the other hand.
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
        if (!(e.getEntity() instanceof ServerPlayer p) || !ready(p,dwarf ? DWARF : SMITH)) return;
        if (dwarf && (!e.getPos().equals(p.getOnPos()) || !Dwarf.bottom(p))) {
            notice(p,"Offer the apple to the bottom bedrock directly beneath your feet.",false);
            return;
        }
        if (!dwarf && !Smithing.qualified(p)) {
            notice(p,"Smith still needs " + Smithing.missing(p),false);
            return;
        }
        if (dwarf ? petition(p,DWARF) : Enrollment.finishRite(p,SMITH)) stack.consume(1,p);
    }

    private static void core(PlayerInteractEvent.RightClickItem e) {
        if (e.isCanceled() || !(e.getEntity() instanceof ServerPlayer p)
                || !Selectors.item("embers:ancient_motive_core",e.getItemStack()) || !ready(p,GOLEM)) return;
        if (Plating.SLOTS.stream().anyMatch(slot -> !p.getItemBySlot(slot).isEmpty())) {
            notice(p,"Remove your armor before using the Ancient Motive Core.",false);
            return;
        }
        var offering=e.getItemStack();
        if (!petition(p,GOLEM)) return;
        offering.shrink(1);
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
        AttributeRuntime.reconcile(p);
        p.setHealth(p.getMaxHealth());
    }

    private static boolean petition(ServerPlayer p,String path) {
        try {
            petitioner=p;
            petition=path;
            if (!Enrollment.finishRite(p,path)) return false;
        } finally {
            petition=null;
            petitioner=null;
        }
        gift(p,path);
        return true;
    }

    /** Award the body only after actual admission. */
    public static void afterJoin(ServerPlayer p,String path) {
        if (path.equals(SMITH)) gift(p,path);
    }

    /** A voluntary departure is different from temporary loss of eligibility.
     * End fitting and release the real items before another same-tick interaction. */
    public static void afterLeave(ServerPlayer p,String path) {
        if (path.equals(GOLEM)) Plating.release(p);
        else if (path.equals(DWARF)) Dwarf.walk(p);
        else return;
        AttributeRuntime.reconcile(p);
    }

    private static void gift(ServerPlayer p,String path) {
        String id=path+"/body";
        if (ProgressionApi.track(p,path).skillRank(id)==0) ProgressionApi.recordExternal(p,id);
    }

    private static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive()) return;
        if (p.tickCount%20==0 && NewbieMode.mayInitiate(p)) {
            for (String path:List.of(DWARF,GOLEM,SMITH))
                if (PathPowers.active(p,path)) gift(p,path);
        }
        Dwarf.walk(p);
        Plating.tick(p);
    }
}
