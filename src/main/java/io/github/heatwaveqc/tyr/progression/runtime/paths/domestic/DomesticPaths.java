package io.github.heatwaveqc.tyr.progression.runtime.paths.domestic;

import io.github.heatwaveqc.tyr.progression.data.Eligibility;
import io.github.heatwaveqc.tyr.progression.foundation.Condition;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Fieldwork and kitchen actions use the same authoritative server ledger as other Paths. */
public final class DomesticPaths {
    private DomesticPaths() {}
    static final String SCHOLAR = "tyr_progression:scholar";
    static final String HEARTH = "tyr_progression:hearthkeeper";

    public static void register() {
        Eligibility.registerFlag(HEARTH+"/open_hearth", player ->
                data(player).getBoolean("open") ? Condition.Result.PASS : Condition.Result.FAIL);
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(DomesticPaths::tick);
        bus.addListener(EventPriority.LOWEST,Fieldwork::expiry);
        bus.addListener(EventPriority.LOWEST,Fieldwork::cleared);
        bus.addListener(EventPriority.LOWEST,Fieldwork::target);
        bus.addListener(ScholarSites::loaded);
        bus.addListener(EventPriority.LOWEST,Kitchen::placed);
        bus.addListener(Kitchen::crafted);
        bus.addListener(Kitchen::settle);
        bus.addListener(Kitchen::consumed);
        bus.addListener(Kitchen::freeze);
        bus.addListener(EventPriority.LOWEST,Garden::harvest);
        bus.addListener(EventPriority.LOWEST,Garden::use);
    }

    static CompoundTag data(ServerPlayer player) {
        CompoundTag root = player.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG,new CompoundTag());
        CompoundTag persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (!persisted.contains("tyr_progression:domestic"))
            persisted.put("tyr_progression:domestic",new CompoundTag());
        return persisted.getCompound("tyr_progression:domestic");
    }

    public static void placedBook(ServerPlayer player, ItemStack book) {
        if (!book.is(net.minecraft.world.item.Items.WRITTEN_BOOK)) return;
        var content=book.get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
        if (content!=null && DomesticRules.thesis(content.title().raw(),content.author(),
                player.getGameProfile().getName(),content.generation()))
            io.github.heatwaveqc.tyr.progression.runtime.Enrollment.finishRite(player,SCHOLAR);
    }

    public static int scholar(ServerPlayer p, String skill) {
        return PathPowers.rank(p,"scholar/"+skill);
    }

    static int hearth(ServerPlayer p, String skill) {
        return PathPowers.rank(p,"hearthkeeper/"+skill);
    }

    public static boolean mixedMeal(ItemStack stack) {
        return Kitchen.stamp(stack).getBoolean("mixed");
    }

    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
        Fieldwork.tick(p);
        Kitchen.tick(p);
    }
}
