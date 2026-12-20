package io.github.heatwaveqc.tyr.progression.runtime.paths.aberration;

import static io.github.heatwaveqc.tyr.progression.runtime.paths.aberration.AberrationPaths.*;
import static net.minecraft.commands.Commands.literal;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.data.Eligibility;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Persisted earned trials and explicit zero-cost organ choices are independent of the paid rank ledger. */
final class Anatomy {
    static final List<String> MAJOR = List.of("mantle", "resonant_ganglion", "jet_sacs", "jaw_hinge",
        "piston_limb", "gel_bladder", "sail_wings", "spore_gland");
    static final List<String> MINOR = List.of("tendrils", "ink_sac", "gill_fans", "pressure_ear", "sole_pads",
        "elastic_neck", "spore_eyes", "chitin_quills");
    private static final List<String> TRUNK = List.of("dense_flesh", "carapace", "repair_tissue", "redundant_hearts",
        "anchor_muscles", "cartilage", "long_stride", "spinal_spring", "filtering_liver", "nerve_sheath");
    private Anatomy() {}

    static void register() {
        for (var organs : List.of(MAJOR, MINOR)) for (String organ : organs) {
            Eligibility.registerFlag(SPAWN + "/" + organ, p -> result(has(p, organ)));
            Eligibility.registerFlag(SPAWN + "/train/" + organ,
                p -> result(trainable(organs == MAJOR, read(p).getInt("organ/" + organ), trunk(p))));
        }
        NeoForge.EVENT_BUS.addListener(Anatomy::commands);
    }

    static int slots(boolean major, int trunk) {
        if (major) return trunk >= 35 ? 2 : trunk >= 15 ? 1 : 0;
        return trunk >= 25 ? 3 : trunk >= 10 ? 2 : 1;
    }

    // Preserve slot order when the trunk is refunded or an organ remolts.
    static boolean trainable(boolean major, int slot, int trunk) {
        return slot > 0 && slot <= slots(major, trunk);
    }

    static int trunk(ServerPlayer p) {
        var track = ProgressionApi.track(p, SPAWN);
        return TRUNK.stream().mapToInt(id -> track.skillRank(SPAWN + "/" + id)).sum();
    }

    static int trained(ServerPlayer p, String organ) {
        return PathPowers.rank(p, "spawn/" + organ);
    }

    static boolean has(ServerPlayer p, String organ) {
        return read(p).getInt("organ/" + organ) > 0;
    }

    static void trial(ServerPlayer p, String organ) {
        if (state(p).getBoolean("deed/" + organ)) return;
        state(p).putBoolean("deed/" + organ, true);
        PathPowers.reward(p, SPAWN + "/trial", organ, 1);
        p.sendSystemMessage(Component.literal("Organ trial complete. Select with /tyr_anatomy choose " + organ));
    }

    private static boolean catalyst(ServerPlayer p) {
        if (!p.getMainHandItem().is(Items.ECHO_SHARD)
            || !(p.pick(p.blockInteractionRange(), 1, false) instanceof BlockHitResult hit)) return false;
        var pos = hit.getBlockPos();
        var data = state(p);
        var block = p.level().getBlockEntity(pos);
        return pos.asLong() == data.getLong("catalyst") && p.mayInteract(p.level(), pos)
            && p.level().dimension().location().toString().equals(data.getString("origin"))
            && p.level().getBlockState(pos).is(Blocks.SCULK_CATALYST) && block != null
            && block.getPersistentData().hasUUID("tyr_progression:catalyst") && data.hasUUID("anchor")
            && block.getPersistentData().getUUID("tyr_progression:catalyst").equals(data.getUUID("anchor"));
    }

    private static int choose(ServerPlayer p, String organ, String old) {
        if (!active(p, SPAWN)) return 0;
        var organs = MAJOR.contains(organ) ? MAJOR : MINOR;
        if (!state(p).getBoolean("deed/" + organ)) return fail(p, "Complete the new organ trial first.");
        if (has(p, organ)) return fail(p, "Already chosen.");
        int slot;
        if (old == null) {
            slot = 1 + (int) organs.stream().filter(id -> has(p, id)).count();
            if (!trainable(organs == MAJOR, slot, trunk(p)))
                return fail(p, "No open slot. Train the trunk or remolt.");
        } else {
            if (!organs.contains(old) || !has(p, old) || ProgressionApi.track(p, SPAWN).skillRank(SPAWN + "/" + old) != 0)
                return fail(p, "Remolt a chosen organ of the same size after refunding all its ranks.");
            if (state(p).getLong("combat") > now(p) || !catalyst(p))
                return fail(p, "Outside combat, aim at your original catalyst holding another echo shard.");
            slot = state(p).getInt("organ/" + old);
            p.getMainHandItem().shrink(1);
            state(p).remove("organ/" + old);
            SpawnPowers.shed(p, old);
        }
        state(p).putInt("organ/" + organ, slot);
        p.sendSystemMessage(Component.literal("Developed " + organ + ". Use active organs with /tyr_anatomy use."));
        return 1;
    }

    static int fail(ServerPlayer p, String message) {
        p.displayClientMessage(Component.literal(message), true);
        return 0;
    }

    private static int list(ServerPlayer p) {
        if (!active(p, SPAWN)) return 0;
        for (var organs : List.of(MAJOR, MINOR)) {
            String name = organs == MAJOR ? "Major" : "Minor";
            var selected = organs.stream().filter(id -> has(p, id)).toList();
            var ready = organs.stream().filter(id -> !has(p, id) && state(p).getBoolean("deed/" + id)).toList();
            p.sendSystemMessage(Component.literal(name + " slots " + slots(organs == MAJOR, trunk(p)) +
                " · Chosen " + selected + " · Eligible " + ready));
        }
        return 1;
    }

    private static void commands(RegisterCommandsEvent event) {
        var choose = literal("choose");
        var remolt = literal("remolt");
        var use = literal("use");
        for (var organs : List.of(MAJOR, MINOR)) for (String organ : organs) {
            choose.then(literal(organ).executes(c -> choose(c.getSource().getPlayerOrException(), organ, null)));
            var old = literal(organ);
            for (String replacement : organs) if (!replacement.equals(organ))
                old.then(literal(replacement).executes(c -> choose(c.getSource().getPlayerOrException(), replacement, organ)));
            remolt.then(old);
            if (organs == MAJOR) use.then(literal(organ).executes(c -> SpawnPowers.use(c.getSource().getPlayerOrException(), organ)));
        }
        event.getDispatcher().register(literal("tyr_anatomy").executes(c -> list(c.getSource().getPlayerOrException()))
            .then(choose).then(remolt).then(use)
            .then(literal("reset_family").executes(c -> {
                var p = c.getSource().getPlayerOrException();
                if (!SlimePowers.resetFamily(p)) return fail(p, "Refund family ranks, rejoin all children and leave combat. Preserve hybrid requirements.");
                p.sendSystemMessage(Component.literal("Slime family reset. Absorb a wild green slime to choose again."));
                return 1;
            })));
    }
}
