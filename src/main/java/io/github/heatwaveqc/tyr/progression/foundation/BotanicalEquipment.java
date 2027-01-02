package io.github.heatwaveqc.tyr.progression.foundation;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Exclusive armor choices share the existing graduated tool discount, never a sum of set maxima. */
public final class BotanicalEquipment {
    private BotanicalEquipment() {}
    public static final List<String> STORAGE=List.of("mana_tablet","mana_ring","mana_ring_greater","mana_ring_greatest","mana_ring_master");
    public static final List<String> WILLS=List.of("ahrim","dharok","guthan","karil","torag","verac");
    public static final Set<String> TICKING=Set.of("frost_ring","frost_star","curse_ring","death_ring",
        "bottled_flame","dispersive_ring","mana_driver_ring","silent_eternity","core_of_the_void");
    public static final Set<String> PASSIVES=Set.of("potato_chips","pure_daisy_pendant","feather_of_jingwei",
        "silent_eternity","core_of_the_void");
    public static final Map<String,String> TRIGGERS=Map.of(
        "terrasteel","botania:terrasteel_helmet",
        "elementium","botania:elementium_helmet",
        "shootingguardian","extrabotany:shootingguardian_helm",
        "shadow_warrior","extrabotany:shadow_warrior_helmet",
        "goblin_slayer","extrabotany:goblin_slayer_helmet",
        "pleiades","extrabotany:pleiades_combat_maid_suit",
        "sanguine","extrabotany:sanguine_pleiades_combat_maid_suit");
    public static final Set<String> HIGH_EFFICIENCY=Set.of("starry_idol","miku","silentsages","shootingguardian");

    public static double discount(String selected,double current) {
        if (HIGH_EFFICIENCY.contains(selected)) return Math.max(current,.48);
        if (selected.equals("pleiades") || selected.equals("sanguine")) return Math.max(current,.24);
        if (selected.equals("elementium")) return Math.max(current,.08);
        return current;
    }
}
