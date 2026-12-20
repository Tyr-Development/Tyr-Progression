package io.github.heatwaveqc.tyr.progression.runtime.paths.domestic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Dimension-scoped provenance for placed cakes and personally tended crops. */
final class Household extends SavedData {
    private final CompoundTag records;
    private Household(CompoundTag records) { this.records=records; }

    static Household of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(() -> new Household(new CompoundTag()),
                (tag,registry) -> new Household(tag)),"tyr_progression_household");
    }

    CompoundTag at(BlockPos pos) {
        return records.getCompound(Long.toString(pos.asLong()));
    }

    void store(BlockPos pos, CompoundTag value) {
        var key=Long.toString(pos.asLong());
        if (value.isEmpty()) records.remove(key);
        else records.put(key,value);
        setDirty();
    }

    @Override public CompoundTag save(CompoundTag out, HolderLookup.Provider registry) {
        return out.merge(records);
    }
}
