package io.github.heatwaveqc.tyr.progression.runtime.paths.grove;

import static io.github.heatwaveqc.tyr.progression.runtime.paths.grove.GrovePaths.*;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;

/** Extend only an observed Hexerei 0.5.0.3 lit bundle. Its own tile still consumes all durability. */
public final class GroveSage {
    private static final String OWNER=NS+"sage_lighter", REMAINDER=NS+"sage_remainder";
    private static final Map<BlockEntity,Integer> PLATES=new WeakHashMap<>();
    private GroveSage() {}

    static void register() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(GroveSage::spawn);
    }

    private static boolean burning(BlockEntity tile) {
        return tile instanceof Container inventory && !tile.isRemoved()
            && tile.getBlockState().getOptionalValue(BlockStateProperties.LIT).orElse(false)
            && BuiltInRegistries.ITEM.getKey(inventory.getItem(0).getItem()).toString().equals("hexerei:dried_sage_bundle");
    }

    public static void light(ServerPlayer p,BlockPos pos) {
        var tile=p.level().getBlockEntity(pos);
        if (tile==null || !burning(tile) || ModList.get().getModContainerById("hexerei")
            .filter(m -> m.getModInfo().getVersion().toString().equals("0.5")).isEmpty()) return;
        var state=tile.getPersistentData();
        if (active(p,HEARTH)) state.putUUID(OWNER,p.getUUID());
        else state.remove(OWNER);
        state.remove(REMAINDER);
        tile.setChanged();
    }

    static int denominator(int rank) { return 5+2*rank; }

    public static boolean skipBurn(BlockEntity tile) {
        if (!(tile.getLevel() instanceof ServerLevel level)) return false;
        var state=tile.getPersistentData();
        if (!state.hasUUID(OWNER)) return false;
        if (!burning(tile)) {
            state.remove(OWNER);
            state.remove(REMAINDER);
            PLATES.remove(tile);
            tile.setChanged();
            return false;
        }
        var lighter=level.getServer().getPlayerList().getPlayer(state.getUUID(OWNER));
        if (lighter==null || !active(lighter,HEARTH)) {
            PLATES.remove(tile);
            return false;
        }
        if (!PLATES.containsKey(tile) || level.getGameTime()%20==0)
            PLATES.put(tile,2*Hearth.rank(lighter,"sacred_ground"));
        int rank=Hearth.rank(lighter,"everlasting_hearth");
        if (rank<=0) return false;
        int limit=denominator(rank);
        int sum=state.getInt(REMAINDER)+5;
        state.putInt(REMAINDER,sum%limit);
        return sum<limit;
    }

    private static final class Native {
        static final Supplier<?> RANGE=range();
        static Supplier<?> range() {
            try {
                var field=Class.forName("net.joefoxe.hexerei.config.HexConfig").getField("SAGE_BURNING_PLATE_RANGE");
                return (Supplier<?>)field.get(null);
            } catch (ReflectiveOperationException | ClassCastException | LinkageError ex) { return () -> 0; }
        }
    }

    private static void spawn(MobSpawnEvent.SpawnPlacementCheck e) {
        if (PLATES.isEmpty() || e.getSpawnType()!=MobSpawnType.NATURAL || !(e.getLevel() instanceof ServerLevel level)
            || e.getEntityType().getCategory()!=MobCategory.MONSTER || !(Native.RANGE.get() instanceof Integer base)
            || base<=0) return;
        for (var entry : PLATES.entrySet()) {
            var tile=entry.getKey();
            if (entry.getValue()<=0 || tile.getLevel()!=level || !burning(tile)) continue;
            double radius=base+entry.getValue()+1.0;
            if (e.getPos().distToCenterSqr(tile.getBlockPos().getCenter())<radius*radius) {
                e.setResult(MobSpawnEvent.SpawnPlacementCheck.Result.FAIL);
                return;
            }
        }
    }
}
