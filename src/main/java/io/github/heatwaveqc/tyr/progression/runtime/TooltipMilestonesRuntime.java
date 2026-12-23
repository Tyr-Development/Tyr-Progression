package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.network.TooltipMilestoneNetwork;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import io.github.heatwaveqc.tyr.progression.state.TooltipMilestones;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Server-only first-acquisition detection through real possessed inventory.
 * Handles normal crafting, gifts, trades and migrated save inventories without
 * trusting recipe unlocks, advancements, client packets, scoreboard tags or Newbie
 * status. Creative acquisition is not a security boundary in this modpack.
 */
public final class TooltipMilestonesRuntime {
    private TooltipMilestonesRuntime() {}

    private static final ResourceLocation STONE =
        ResourceLocation.fromNamespaceAndPath("projecte", "philosophers_stone");
    private static final ResourceLocation REPLICA =
        ResourceLocation.fromNamespaceAndPath("replication", "replica_ingot");
    private static final Map<UUID, TooltipMilestones> LAST = new HashMap<>();

    public static void register() {
        NeoForge.EVENT_BUS.addListener(TooltipMilestonesRuntime::login);
        NeoForge.EVENT_BUS.addListener(TooltipMilestonesRuntime::tick);
        NeoForge.EVENT_BUS.addListener(TooltipMilestonesRuntime::crafted);
        NeoForge.EVENT_BUS.addListener(TooltipMilestonesRuntime::clonePlayer);
        NeoForge.EVENT_BUS.addListener(TooltipMilestonesRuntime::respawn);
        NeoForge.EVENT_BUS.addListener(TooltipMilestonesRuntime::dimension);
        NeoForge.EVENT_BUS.addListener(TooltipMilestonesRuntime::logout);
    }

    private static TooltipMilestones discover(TooltipMilestones state, ItemStack stack) {
        if (stack.isEmpty()) return state;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return state.discover(STONE.equals(id), REPLICA.equals(id));
    }

    private static TooltipMilestones discover(TooltipMilestones state, Container inventory) {
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (state.projecte() && state.replication()) break;
            state = discover(state, inventory.getItem(slot));
        }
        return state;
    }

    /** Called only by server hooks. Unlocked bits can never be unset. */
    public static void reconcile(ServerPlayer player, boolean force) {
        TooltipMilestones prior = player.getData(ProgressionAttachments.TOOLTIP_MILESTONES.get());
        // Include offhand, armor and pre-existing Ender Chest contents in migrated saves.
        TooltipMilestones next = discover(prior, player.getInventory());
        next = discover(next, player.getEnderChestInventory());
        if (next != prior) player.setData(ProgressionAttachments.TOOLTIP_MILESTONES.get(), next);
        // Persist the pending receipt before invoking an optional native API.
        // Retry at most once per second or on login/respawn/dimension changes.
        if (next.covalencePending() && (next != prior || force || player.tickCount % 20 == 0)) {
            next = deliverCovalence(player, next);
        }
        TooltipMilestones published = LAST.put(player.getUUID(), next);
        if (force || !Objects.equals(next, published) || player.tickCount % 20 == 0)
            TooltipMilestoneNetwork.send(player, next.projecte(), next.replication());
    }

    private static TooltipMilestones deliverCovalence(ServerPlayer player, TooltipMilestones state) {
        if (!state.covalencePending() || !CovalenceKnowledgeGrant.deliver(player)) return state;
        TooltipMilestones delivered = state.covalenceDelivered();
        player.setData(ProgressionAttachments.TOOLTIP_MILESTONES.get(), delivered);
        return delivered;
    }

    private static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) reconcile(player, true);
    }

    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        TooltipMilestones state = player.getData(ProgressionAttachments.TOOLTIP_MILESTONES.get());
        // Until both independent milestones are known, scan each tick so a
        // short-lived trade or pickup cannot slip between 20-tick samples.
        if (player.tickCount % 20 == 0 || !state.projecte() || !state.replication())
            reconcile(player, false);
    }

    private static void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        TooltipMilestones prior = player.getData(ProgressionAttachments.TOOLTIP_MILESTONES.get());
        TooltipMilestones next = discover(prior, event.getCrafting());
        if (next == prior) return;
        player.setData(ProgressionAttachments.TOOLTIP_MILESTONES.get(), next);
        next = deliverCovalence(player, next);
        LAST.put(player.getUUID(), next);
        TooltipMilestoneNetwork.send(player, next.projecte(), next.replication());
    }

    private static void clonePlayer(PlayerEvent.Clone event) {
        if (!(event.getEntity() instanceof ServerPlayer current)
                || !(event.getOriginal() instanceof ServerPlayer previous)) return;
        current.setData(ProgressionAttachments.TOOLTIP_MILESTONES.get(),
            previous.getData(ProgressionAttachments.TOOLTIP_MILESTONES.get()));
        LAST.remove(current.getUUID());
    }

    private static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) reconcile(player, true);
    }

    private static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) reconcile(player, true);
    }

    private static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) LAST.remove(player.getUUID());
    }
}
