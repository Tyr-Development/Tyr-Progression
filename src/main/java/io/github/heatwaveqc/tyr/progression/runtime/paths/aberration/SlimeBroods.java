package io.github.heatwaveqc.tyr.progression.runtime.paths.aberration;

import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.level.saveddata.SavedData;

/** Server-wide living fragment reservations survive unloaded chunks and offline owners. */
final class SlimeBroods extends SavedData {
    static final String OWNER = "tyr_progression:slime_owner";
    private final CompoundTag groups;

    SlimeBroods(CompoundTag groups) {
        this.groups = groups;
    }

    static SlimeBroods get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(
            () -> new SlimeBroods(new CompoundTag()), (tag, lookup) -> new SlimeBroods(tag.getCompound("groups"))),
            "tyr_progression_slime_broods");
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        tag.put("groups", groups.copy());
        return tag;
    }

    boolean any(UUID owner) {
        return groups.contains(owner.toString());
    }

    boolean owns(UUID owner, UUID child) {
        return groups.getCompound(owner.toString()).contains(child.toString());
    }

    boolean occupied(UUID owner, int line) {
        var children = groups.getCompound(owner.toString());
        for (String key : children.getAllKeys()) if (children.getInt(key) == line) return true;
        return false;
    }

    void add(UUID owner, UUID child, int line) {
        String key = owner.toString();
        var children = groups.getCompound(key);
        children.putInt(child.toString(), line);
        groups.put(key, children);
        setDirty();
    }

    void remove(UUID owner, UUID child) {
        String key = owner.toString();
        var children = groups.getCompound(key);
        children.remove(child.toString());
        if (children.isEmpty()) groups.remove(key);
        setDirty();
    }

    void split(ServerPlayer player, int line) {
        UUID owner = player.getUUID();
        if (occupied(owner, line)) return;
        float budget = SlimeBody.boundary(player.getMaxHealth(), line) / SlimeBody.CHILDREN;
        Slime[] brood = new Slime[SlimeBody.CHILDREN];
        for (int i = 0; i < brood.length; i++) {
            var child = new Slime(EntityType.SLIME, player.serverLevel());
            brood[i] = child;
            // Tiny slimes neither split natively on death nor deal automatic player contact damage.
            child.setSize(1, false);
            child.moveTo(player.position());
            child.setPersistenceRequired();
            child.getPersistentData().putUUID(OWNER, owner);
            child.getAttribute(Attributes.MAX_HEALTH).setBaseValue(budget);
            child.setHealth(budget);
            double angle = i * 2 * Math.PI / brood.length;
            child.setDeltaMovement(Math.cos(angle) * .2, .24, Math.sin(angle) * .2);
            add(owner, child.getUUID(), line);
            if (!player.serverLevel().addFreshEntity(child)) {
                // A cancelled spawn must never leave a partial reservation.
                for (int j = 0; j <= i; j++) {
                    remove(owner, brood[j].getUUID());
                    brood[j].discard();
                }
                return;
            }
        }
    }

    void disband(ServerPlayer player) {
        String key = player.getStringUUID();
        var children = groups.getCompound(key);
        groups.remove(key);
        setDirty();
        // Unloaded children fail their ownership check as soon as they return.
        for (var level : player.server.getAllLevels()) {
            for (String child : children.getAllKeys()) {
                Entity entity = level.getEntity(UUID.fromString(child));
                if (entity instanceof Slime slime && player.getUUID().equals(AberrationPaths.splitOwner(slime)))
                    slime.discard();
            }
        }
    }
}
