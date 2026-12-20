package io.github.heatwaveqc.tyr.progression.runtime.paths.domestic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Dimension-scoped provenance for placed cakes and personally tended crops. */
final class Household extends SavedData {
    private final CompoundTag records;
    Household(CompoundTag records) { this.records=records; }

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

    // Store pending receipts once in the overworld, even when food travels
    // across dimensions. No separate MXP balance or online maker is needed.
    void remember(java.util.UUID maker,String first) {
        String key="diner/"+maker;
        var receipts=records.getCompound(key);
        if(receipts.contains(first))return;
        receipts.putBoolean(first,true);
        records.put(key,receipts);
        setDirty();
    }

    java.util.Set<String> take(java.util.UUID maker) {
        String key="diner/"+maker;
        if(!records.contains(key))return java.util.Set.of();
        var receipts=records.getCompound(key);
        records.remove(key);
        setDirty();
        return receipts.getAllKeys();
    }

    @Override public CompoundTag save(CompoundTag out, HolderLookup.Provider registry) {
        return out.merge(records);
    }
}
