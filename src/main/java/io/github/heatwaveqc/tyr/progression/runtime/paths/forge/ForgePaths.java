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
            .then(Commands.literal("dwarf").executes(ctx -> join(ctx.getSource().getPlayerOrException(),DWARF)))
            .then(Commands.literal("golem").executes(ctx -> join(ctx.getSource().getPlayerOrException(),GOLEM)))
            .then(Commands.literal("smith").executes(ctx -> join(ctx.getSource().getPlayerOrException(),SMITH)))
            .then(Commands.literal("repair").executes(ctx -> Plating.repair(ctx.getSource().getPlayerOrException())))
            .then(Commands.literal("install").executes(ctx -> Plating.start(ctx.getSource().getPlayerOrException(),null)));
        var remove=Commands.literal("remove");
        for (var slot:Plating.SLOTS)
            remove.then(Commands.literal(slot.getName()).executes(ctx -> Plating.start(ctx.getSource().getPlayerOrException(),slot)));
        e.getDispatcher().register(root.then(remove));
    }

    private static int join(ServerPlayer p,String path) {
        if (!NewbieMode.mayInitiate(p) || petitioner!=null || ProgressionApi.track(p,path).joined())
            return notice(p,"You cannot begin this rite now.",false);
        var hand=p.getMainHandItem();
        var offhand=p.getOffhandItem();
        if (path.equals(DWARF) && (!hand.is(Items.GOLDEN_APPLE) || !Dwarf.bottom(p)))
            return notice(p,"Stand on bottom bedrock holding a golden apple.",false);
        if (path.equals(GOLEM) && (!hand.is(Items.CARVED_PUMPKIN) || !offhand.is(Items.IRON_BLOCK)
                || offhand.getCount()<4 || Plating.SLOTS.stream().anyMatch(slot -> !p.getItemBySlot(slot).isEmpty())))
            return notice(p,"Remove your armor. Hold a carved pumpkin and four iron blocks in your offhand.",false);
        if (path.equals(SMITH) && !Smithing.qualified(p))
            return notice(p,"Still to craft: "+Smithing.missing(p),false);
        try {
            petitioner=p;
            petition=path;
            if (!ProgressionApi.join(p,path)) return notice(p,"This Path is unavailable or incompatible.",false);
        } finally {
            petition=null;
            petitioner=null;
        }
        if (!path.equals(SMITH)) hand.shrink(1);
        if (path.equals(GOLEM)) offhand.shrink(4);
        if (!path.equals(SMITH)) gift(p,path);
        if (path.equals(GOLEM)) {
            AttributeRuntime.reconcile(p);
            p.setHealth(p.getMaxHealth());
        }
        return notice(p,"Joined "+path.substring(NS.length())+".",true);
    }

    /** Smith also admits qualified players through the ordinary Path enrollment command. */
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
