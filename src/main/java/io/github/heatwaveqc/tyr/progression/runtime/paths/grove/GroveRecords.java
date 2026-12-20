package io.github.heatwaveqc.tyr.progression.runtime.paths.grove;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** One dimension-local planting owner per site and durable lit-state receipts for unloaded fires. */
final class GroveRecords extends SavedData {
    private final CompoundTag sites;

    GroveRecords(CompoundTag sites) { this.sites = sites; }

    static GroveRecords of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(() -> new GroveRecords(new CompoundTag()),
            (tag,registry) -> new GroveRecords(tag.getCompound("sites"))),"tyr_progression_grove");
    }

    @Override public CompoundTag save(CompoundTag out,HolderLookup.Provider lookup) {
        out.put("sites",sites.copy());
        return out;
    }

    void plant(BlockPos pos,UUID owner,String species,boolean enrolled) {
        var record = new CompoundTag();
        record.putUUID("owner",owner);
        record.putString("plant",species);
        record.putBoolean("enrolled",enrolled);
        sites.put(Long.toString(pos.asLong()),record);
        setDirty();
    }

    void build(BlockPos pos) {
        sites.putBoolean(Long.toString(pos.asLong()),true);
        setDirty();
    }

    boolean built(BlockPos pos) { return sites.contains(Long.toString(pos.asLong())); }

    CompoundTag remove(BlockPos pos) {
        var key = Long.toString(pos.asLong());
        var record = sites.getCompound(key);
        if (sites.contains(key)) {
            sites.remove(key);
            setDirty();
        }
        return record;
    }

    void storeFire(BlockPos pos,UUID owner) {
        String key = "lit"+pos.asLong();
        if (owner==null) sites.remove(key);
        else sites.putUUID(key,owner);
        setDirty();
    }

    boolean owned(BlockPos pos,UUID owner) {
        String key = "lit"+pos.asLong();
        return sites.hasUUID(key) && sites.getUUID(key).equals(owner);
    }
}
