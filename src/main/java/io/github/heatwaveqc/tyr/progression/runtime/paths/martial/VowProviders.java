package io.github.heatwaveqc.tyr.progression.runtime.paths.martial;

import static io.github.heatwaveqc.tyr.progression.runtime.paths.martial.MartialPaths.*;
import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import io.github.heatwaveqc.tyr.progression.runtime.Selectors;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Native receipts only. Neither an item preview nor a quest notification completes a vow. */
final class VowProviders {
    private VowProviders() {}
    private static final ResourceLocation DONE = ResourceLocation.parse("bountiful:bounties_done");
    private static final ResourceLocation INFO = ResourceLocation.parse("bountiful:bounty_info");
    private record Claim(ItemStack original, int count, long pickedUp) {}
    private static final Map<ServerPlayer, Claim> CLAIMS = new HashMap<>();
    private static boolean listening;

    static boolean supportsTrial() {
        return installed("bountiful", "8.0.0-beta.2");
    }
    static void register() {
        if (supportsTrial()) {
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, VowProviders::board);
            NeoForge.EVENT_BUS.addListener(VowProviders::finish);
        }
        if (installed("ftbquests", "2101.1.39") && installed("architectury", "13.0.12"))
            NeoForge.EVENT_BUS.addListener(VowProviders::start);
    }

    private static boolean installed(String id, String version) {
        return ModList.get().getModContainerById(id).map(m -> m.getModInfo().getVersion().toString().equals(version)).orElse(false);
    }

    private static UUID receipt(String value) {
        return UUID.nameUUIDFromBytes(value.getBytes(StandardCharsets.UTF_8));
    }

    // BoardBlock.useItemOn and BoardBlockEntity.updateUponBountyCompletion, 4d8d3c5d.
    private static void board(PlayerInteractEvent.RightClickBlock e) {
        if (e.isCanceled() || !(e.getEntity() instanceof ServerPlayer p) || !eligible(p) || p.isShiftKeyDown()
            || !Selectors.block("bountiful:bountyboard", p.level().getBlockState(e.getPos()))) return;
        commit(p);
        if (!PathPowers.active(p, RONIN) && Ronin.trialGear(p)) {
            if (state(p).getBoolean(RONIN))
                io.github.heatwaveqc.tyr.progression.runtime.Enrollment.completed(p,RONIN);
            else state(p).putBoolean("attempt", true);
        }
        var stack = e.getItemStack();
        if (!Selectors.item("bountiful:bounty", stack) || !BuiltInRegistries.CUSTOM_STAT.containsKey(DONE)) return;
        var type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(INFO);
        var info = type == null ? null : stack.get(type);
        if (info == null) return;
        long pickup = -1;
        try {
            // Kotlin @JvmRecord. Only the pickup time qualifies a no-hit challenge.
            pickup = (long)info.getClass().getMethod("timePickedUp").invoke(info);
        } catch (ReflectiveOperationException | RuntimeException ignored) { /* No Stillness proof. */ }
        CLAIMS.put(p, new Claim(stack, p.getStats().getValue(Stats.CUSTOM.get(BuiltInRegistries.CUSTOM_STAT.get(DONE))), pickup));
    }

    private static void finish(ServerTickEvent.Post e) {
        if (CLAIMS.isEmpty()) return;
        for (var p : java.util.List.copyOf(CLAIMS.keySet())) commit(p);
    }

    private static void commit(ServerPlayer p) {
        var claim = CLAIMS.remove(p);
        if (claim == null || !eligible(p)) return;
        int count = p.getStats().getValue(Stats.CUSTOM.get(BuiltInRegistries.CUSTOM_STAT.get(DONE)));
        if (!MartialRules.redeemed(claim.count, count, claim.original.isEmpty())) return;
        var s = state(p);
        boolean unharmed = claim.pickedUp > 0 && claim.pickedUp <= now(p) && claim.pickedUp > s.getLong("lastHit")
            && s.contains("roninSince") && claim.pickedUp >= s.getLong("roninSince");
        Ronin.redeemed(p, receipt(p.getUUID() + "/bounty/" + count), unharmed);
    }

    // FTB Quests v2101.1.39, c4e3bac4. Quest.onCompleted emits only after TeamData.setCompleted.
    private static void start(ServerStartedEvent ignored) {
        if (listening) return;
        try {
            var event = Class.forName("dev.ftb.mods.ftbquests.events.ObjectCompletedEvent").getField("QUEST").get(null);
            var actor = Class.forName("dev.architectury.event.EventActor");
            var pass = Class.forName("dev.architectury.event.EventResult").getMethod("pass").invoke(null);
            var hook = Proxy.newProxyInstance(actor.getClassLoader(), new Class<?>[]{actor}, (self, method, args) -> {
                return switch (method.getName()) {
                    case "act" -> { quest(args[0]); yield pass; }
                    case "equals" -> self == args[0];
                    case "hashCode" -> System.identityHashCode(self);
                    case "toString" -> "Tyr Progression quest observer";
                    default -> throw new UnsupportedOperationException(method.toString());
                };
            });
            Class.forName("dev.architectury.event.Event").getMethod("register", Object.class).invoke(event, hook);
            listening = true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            ProgressionMod.LOGGER.warn("Quest completion observer unavailable", ex);
        }
    }

    private static void quest(Object event) {
        try {
            Object team = event.getClass().getMethod("getData").invoke(event);
            Object quest = event.getClass().getMethod("getQuest").invoke(event);
            long id = (long)quest.getClass().getMethod("getId").invoke(quest);
            Date time = (Date)event.getClass().getMethod("getTime").invoke(event);
            Object stored = team.getClass().getMethod("getCompletedTime", long.class).invoke(team, id);
            if (!Optional.of(time).equals(stored)) return;
            var key = receipt(team.getClass().getMethod("getTeamId").invoke(team) + "/" + id + "/" + time.getTime());
            var players = (Iterable<?>)event.getClass().getMethod("getOnlineMembers").invoke(event);
            for (var player : players) if (player instanceof ServerPlayer p && eligible(p)) Ronin.questCompleted(p, key, false);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            ProgressionMod.LOGGER.warn("Rejected incomplete quest receipt", ex);
        }
    }
}
