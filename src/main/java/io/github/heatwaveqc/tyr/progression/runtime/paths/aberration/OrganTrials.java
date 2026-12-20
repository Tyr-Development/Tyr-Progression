package io.github.heatwaveqc.tyr.progression.runtime.paths.aberration;

import static io.github.heatwaveqc.tyr.progression.runtime.paths.aberration.AberrationPaths.*;
import static io.github.heatwaveqc.tyr.progression.runtime.paths.aberration.Anatomy.*;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import io.github.heatwaveqc.tyr.progression.runtime.ActiveEffects;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.runtime.paths.martial.MartialPaths;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.animal.Squid;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SculkShriekerBlock;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Authoritative event receipts for the Spawn rite, explorations and sixteen organ trials. */
final class OrganTrials {
    private OrganTrials() {}
    private static final String PLACED = SPAWN + "/placed";
    private static final String INK = SPAWN + "/squid_drop";

    static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.LOWEST, OrganTrials::shriek);
        bus.addListener(EventPriority.LOWEST, OrganTrials::mine);
        bus.addListener(EventPriority.LOWEST, OrganTrials::placed);
        bus.addListener(EventPriority.LOWEST, OrganTrials::drops);
        bus.addListener(OrganTrials::pickup);
        bus.addListener(EventPriority.LOWEST, OrganTrials::death);
        bus.addListener(EventPriority.LOWEST, OrganTrials::fall);
        bus.addListener(EventPriority.LOWEST, OrganTrials::mushroom);
        bus.addListener(EventPriority.LOWEST, OrganTrials::fish);
        bus.addListener(OrganTrials::tick);
    }

    private static void shriek(VanillaGameEvent e) {
        if (!e.getVanillaEvent().equals(GameEvent.SHRIEK) || !(e.getCause() instanceof ServerPlayer p)
            || !actor(p) || PathRegistry.get(SPAWN) == null) return;
        var pos = BlockPos.containing(e.getEventPosition());
        if (!p.level().getBlockState(pos).is(Blocks.SCULK_SHRIEKER)) return;
        state(p).putLong("shriek_pos", pos.asLong());
        state(p).putLong("shriek_until", now(p) + 200);
        state(p).putString("shriek_world", p.level().dimension().location().toString());
        if (active(p, SPAWN)) state(p).putLong("survive", now(p) + 90);
    }

    private static boolean immuneRite(ServerPlayer p) {
        var data = state(p);
        var pos = BlockPos.of(data.getLong("shriek_pos"));
        return data.getLong("shriek_until") > now(p)
            && p.level().dimension().location().toString().equals(data.getString("shriek_world"))
            && pos.closerToCenterThan(p.position(), 2.5) && p.level().getBlockState(pos).is(Blocks.SCULK_SHRIEKER)
            && ActiveEffects.type(p, "status_immunity").stream()
                .anyMatch(a -> "minecraft:darkness".equals(a.effect().params().get("effect")));
    }

    static boolean enter(ServerPlayer p, BlockPos pos) {
        if (!p.isShiftKeyDown() || !p.getMainHandItem().is(Items.ECHO_SHARD)
            || !p.level().getBlockState(pos).is(Blocks.SCULK_CATALYST)
            || !p.level().getBiome(p.blockPosition()).is(Biomes.DEEP_DARK)) return false;
        if (ProgressionApi.track(p, "tyr_progression:hunter").joined()) {
            p.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "Surrender Hunter powers with /tyrprogress leave tyr_progression:hunter before accepting Spawn."));
            return true;
        }
        if (!p.hasEffect(MobEffects.DARKNESS) && !immuneRite(p)) {
            fail(p, "You need Darkness. If immune, stand beside a shrieker you just triggered.");
            return true;
        }
        var block = p.level().getBlockEntity(pos);
        if (block == null || !join(p, SPAWN)) return false;
        p.getMainHandItem().shrink(1);
        if (state(p).hasUUID("anchor")) return true;
        String key = "tyr_progression:catalyst";
        if (!block.getPersistentData().hasUUID(key)) {
            block.getPersistentData().putUUID(key, UUID.randomUUID());
            block.setChanged();
        }
        state(p).putUUID("anchor", block.getPersistentData().getUUID(key));
        state(p).putLong("catalyst", pos.asLong());
        state(p).putString("origin", p.level().dimension().location().toString());
        return true;
    }

    private static void placed(BlockEvent.EntityPlaceEvent e) {
        if (!e.getPlacedBlock().is(Blocks.SCULK_CATALYST) || e.getLevel().isClientSide()) return;
        var block = e.getLevel().getBlockEntity(e.getPos());
        if (block != null) {
            block.getPersistentData().putBoolean(PLACED, true);
            block.setChanged();
        }
    }

    private static void mine(BlockDropsEvent e) {
        if (!(e.getBreaker() instanceof ServerPlayer p) || !active(p, SPAWN)
            || e.getLevel().getBlockState(e.getPos()).equals(e.getState())) return;
        var block = e.getState();
        if (block.is(Blocks.OBSIDIAN)) trial(p, "piston_limb");
        boolean natural = block.is(Blocks.SCULK_SHRIEKER) && block.getValue(SculkShriekerBlock.CAN_SUMMON)
            || block.is(Blocks.SCULK_CATALYST) && e.getBlockEntity() != null
                && !e.getBlockEntity().getPersistentData().getBoolean(PLACED)
                && e.getLevel().getBiome(e.getPos()).is(Biomes.DEEP_DARK);
        if (natural) PathPowers.reward(p, SPAWN + "/sculk", null, 1);
    }

    private static void drops(LivingDropsEvent e) {
        if (e.getEntity() instanceof Squid && PathRegistry.get(SPAWN) != null)
            for (var item : e.getDrops()) if (item.getItem().is(Items.INK_SAC) || item.getItem().is(Items.GLOW_INK_SAC))
                item.getPersistentData().putBoolean(INK, true);
    }

    private static void pickup(ItemEntityPickupEvent.Post e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !active(p, SPAWN)) return;
        if (e.getItemEntity().getPersistentData().getBoolean(INK)) trial(p, "mantle");
        if (e.getOriginalStack().is(Items.GLOW_INK_SAC)) trial(p, "ink_sac");
    }

    private static void death(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer player && !read(player).isEmpty()) {
            state(player).remove("shriek_until");
            if (PathPowers.active(player, SPAWN)) afterLeave(player, SPAWN);
        }
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || !active(p, SPAWN)
            || MartialPaths.alliedKill(p, e.getEntity())) return;
        if (e.getEntity() instanceof Drowned && p.isUnderWater() && e.getEntity().isUnderWater()) trial(p, "jaw_hinge");
        if (e.getEntity() instanceof Spider && (p.hasEffect(MobEffects.DARKNESS) ||
            p.level().getMaxLocalRawBrightness(e.getEntity().blockPosition()) <= 4)) trial(p, "chitin_quills");
    }

    private static void fall(LivingFallEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !active(p, SPAWN)) return;
        if (e.getDistance() >= 12) state(p).putBoolean("fall", true);
        if (p.level().getBlockState(p.getOnPos()).is(Blocks.SLIME_BLOCK)) trial(p, "sole_pads");
    }

    private static void fish(ItemFishedEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && active(p, SPAWN)
            && e.getDrops().stream().anyMatch(item -> item.is(ItemTags.FISHES))) trial(p, "tendrils");
    }

    private static void mushroom(BonemealEvent e) {
        if (e.getPlayer() instanceof ServerPlayer p && active(p, SPAWN)
            && (e.getState().is(Blocks.BROWN_MUSHROOM) || e.getState().is(Blocks.RED_MUSHROOM))) {
            state(p).putLong("mushroom", e.getPos().asLong());
            state(p).putLong("mushroom_tick", now(p));
        }
    }

    private static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !active(p, SPAWN)) return;
        var data = state(p);
        if (data.getBoolean("fall")) {
            trial(p, "gel_bladder");
            data.remove("fall");
        }
        if (data.contains("survive") && data.getLong("survive") <= now(p)) {
            trial(p, "resonant_ganglion");
            data.remove("survive");
        }
        if (data.contains("mushroom")) {
            var site = BlockPos.of(data.getLong("mushroom"));
            if (now(p) - data.getLong("mushroom_tick") <= 1 && site.closerToCenterThan(p.position(), 10)
                && p.level().getBlockState(site).is(Blocks.MUSHROOM_STEM)) trial(p, "spore_gland");
            data.remove("mushroom");
        }
        var pos = p.blockPosition();
        double distance = p.position().distanceTo(new net.minecraft.world.phys.Vec3(data.getDouble("x"), data.getDouble("y"), data.getDouble("z")));
        if (data.getLong("last_step") != now(p) - 1 || distance > 3 || p.isPassenger()) distance = 0;
        data.putLong("last_step", now(p));
        data.putDouble("x", p.getX());
        data.putDouble("y", p.getY());
        data.putDouble("z", p.getZ());
        if (p.isUnderWater()) {
            data.putInt("submerged", Math.min(240, data.getInt("submerged") + 1));
            if (p.isSwimming() && distance > 0) {
                double swim = Math.min(500, data.getDouble("swim") + distance);
                data.putDouble("swim", swim);
                data.putDouble("bite", Math.min(5, data.getDouble("bite") + distance));
                if (swim >= 500) trial(p, "jet_sacs");
            }
        } else if (data.contains("submerged")) {
            if (data.getInt("submerged") >= 240 && p.isInWater()) trial(p, "gill_fans");
            data.remove("submerged");
        }
        if (p.isVisuallyCrawling() && !p.level().noCollision(p, p.getBoundingBox().expandTowards(0, .75, 0))) {
            double crawl = data.getDouble("crawl") + distance;
            if (crawl >= 10) trial(p, "elastic_neck");
            data.putDouble("crawl", Math.min(10, crawl));
        } else data.remove("crawl");
        if (p.tickCount % 20 != 0) return;
        var biome = p.level().getBiome(pos);
        if (p.onGround() && p.getY() > 180 && p.level().canSeeSky(pos)
            && (biome.is(Biomes.JAGGED_PEAKS) || biome.is(Biomes.FROZEN_PEAKS) || biome.is(Biomes.STONY_PEAKS)))
            trial(p, "sail_wings");
        if (p.getY() < 35 && biome.is(BiomeTags.IS_OCEAN) && p.isUnderWater() && p.onGround()) trial(p, "pressure_ear");
        if (biome.is(Biomes.MUSHROOM_FIELDS) || biome.is(Biomes.WARPED_FOREST)) trial(p, "spore_eyes");
        if (biome.is(Biomes.DEEP_DARK) && !data.getBoolean("deep_dark")
            && PathPowers.reward(p, SPAWN + "/discovery", "deep_dark", 1)) data.putBoolean("deep_dark", true);
        if (p.getY() >= 0) return;
        var city = p.serverLevel().structureManager().getStructureWithPieceAt(pos, holder -> holder.is(BuiltinStructures.ANCIENT_CITY));
        if (city.isValid()) {
            String site = p.level().dimension().location() + "/" + city.getChunkPos().toLong();
            if (!data.getString("last_city").equals(site)) {
                PathPowers.reward(p, SPAWN + "/discovery", site, 1);
                data.putString("last_city", site);
            }
        }
    }
}
