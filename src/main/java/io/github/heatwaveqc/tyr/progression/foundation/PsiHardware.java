package io.github.heatwaveqc.tyr.progression.foundation;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Pinned survival hardware. A native component must also resolve to the matching slot. */
public final class PsiHardware {
    public static final String CAD="psi:cad";
    public static final List<String> ARMOR=List.of("boots","leggings","chestplate","helmet");
    public static final List<String> SLOTS=List.of("ASSEMBLY","CORE","SOCKET","BATTERY");
    private static final Map<String,Set<String>> COMPONENTS=Map.of(
        "ASSEMBLY",Set.of("psi:cad_assembly_iron","psi:cad_assembly_gold","psi:cad_assembly_psimetal",
            "psi:cad_assembly_ebony_psimetal","psi:cad_assembly_ivory_psimetal","psitweaks:cad_assembly_alloy_psion",
            "psitweaks:cad_assembly_chaotic_psimetal","psitweaks:cad_assembly_flashmetal",
            "psitweaks:cad_assembly_heavy_psimetal_alpha","psitweaks:cad_assembly_heavy_psimetal_beta",
            "psitweaks:cad_assembly_psycheonic_metal"),
        "CORE",Set.of("psi:cad_core_basic","psi:cad_core_overclocked","psi:cad_core_hyperclocked",
            "psi:cad_core_conductive","psi:cad_core_radiative","psitweaks:cad_core_absorptive","psitweaks:cad_core_ultraclocked"),
        "SOCKET",Set.of("psi:cad_socket_basic","psi:cad_socket_large","psi:cad_socket_huge","psi:cad_socket_signaling",
            "psi:cad_socket_transmissive"),
        "BATTERY",Set.of("psi:cad_battery_basic","psi:cad_battery_extended","psi:cad_battery_ultradense",
            "psitweaks:cad_battery_reactive","psitweaks:cad_battery_quantum"));
    private PsiHardware() {}

    public static boolean allowed(String slot,String item,boolean tweaks) {
        return (tweaks || item.startsWith("psi:")) && COMPONENTS.getOrDefault(slot,Set.of()).contains(item);
    }

    public static String armor(String part,boolean moval) {
        if (!ARMOR.contains(part)) throw new IllegalArgumentException("Unknown exosuit part");
        return (moval ? "psitweaks:moval_suit_" : "psi:psimetal_exosuit_")+part;
    }

    public static boolean functional(Map<String,String> parts,boolean tweaks) {
        for (String slot:SLOTS) {
            if (slot.equals("BATTERY") && !parts.containsKey(slot)) continue;
            if (!allowed(slot,parts.getOrDefault(slot,""),tweaks)) return false;
        }
        return true;
    }
}
