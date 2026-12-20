package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.data.ArsThreadSlots;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

/** Ars 5.14.0's native spell-event listener consumes PerkInstances and queries the highest matching tier. */
public final class ArsThreadEvents {
    private static final String PATH = "tyr_progression:monk";
    private static final String ROOT = "tyr_progression:unlimited/ars_thread_";
    private static final String ARS = "com.hollingsworth.arsnouveau.";
    private static final Map<String,String> TYPES = Map.of("chilling","ChillingPerk", "kindling","IgnitePerk",
        "immolation","ImmolatePerk", "life_drain","VampiricPerk");
    private ArsThreadEvents() {}

    private static boolean enabled(ServerPlayer player) {
        return PathRegistry.activation(PATH, ROOT+"chilling") != null && ClothingApi.isUnarmored(player)
            && ModList.get().getModContainerById("ars_nouveau")
                .filter(mod -> mod.getModInfo().getVersion().toString().equals("5.14.0")).isPresent();
    }

    private static int tier(ServerPlayer player, String key) {
        String skill = ROOT + key;
        int slot = SkillActivation.threadSlot(player, skill);
        if (slot == 0 || !SkillActivation.active(player, PATH, skill)) return 0;
        return ArsThreadSlots.tier(ProgressionApi.track(player, PATH), slot);
    }

    public static int count(ServerPlayer player, Object perk) {
        if (perk == null || !enabled(player)) return 0;
        for (var entry : TYPES.entrySet())
            if (perk.getClass().getName().equals(ARS+"common.perk."+entry.getValue()))
                return tier(player,entry.getKey());
        return 0;
    }

    /** Do not manufacture armor stacks or append a second copy to a native equipment loadout. */
    public static void append(ServerPlayer player, List<Object> result) {
        if (!result.isEmpty() || !enabled(player)) return;
        for (var entry : TYPES.entrySet()) {
            int level = tier(player, entry.getKey());
            if (level == 0) continue;
            try {
                Class<?> slot = Class.forName(ARS+"api.perk.PerkSlot");
                Object tier = slot.getField(switch(level) { case 3 -> "THREE"; case 2 -> "TWO"; default -> "ONE"; }).get(null);
                Object perk = Class.forName(ARS+"common.perk."+entry.getValue()).getField("INSTANCE").get(null);
                var constructor = Class.forName(ARS+"api.perk.PerkInstance").getConstructor(slot,Class.forName(ARS+"api.perk.IPerk"));
                result.add(constructor.newInstance(tier,perk));
            } catch (ReflectiveOperationException incompatible) {
                return;
            }
        }
    }
}
