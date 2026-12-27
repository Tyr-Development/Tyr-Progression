package io.github.heatwaveqc.tyr.progression.foundation;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Pinned survival hardware. A native component must also resolve to the matching slot. */
public final class PsiHardware {
    public static final String CAD="psi:cad";
    public static final List<String> ARMOR=List.of("boots","leggings","chestplate","helmet");
    public static final List<String> TOOLS=List.of("sword","pickaxe","axe","shovel");
    public static final String CUSTOM="auto_caster_custom_tick";
    public static final List<String> AUTO=List.of("auto_caster_tick",CUSTOM);
    public static final List<String> PROGRAMMABLE=java.util.stream.Stream.of(List.of("cad"),ARMOR,TOOLS,AUTO)
        .flatMap(List::stream).toList();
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

    public static int sockets(String part) {
        if (part.equals("cad")) return 12;
        if (ARMOR.contains(part) || TOOLS.contains(part)) return 3;
        if (AUTO.contains(part)) return 7;
        return 0;
    }

    /** A multiply tagged harvest must never fan out to multiple tools. */
    public static String harvest(boolean pickaxe,boolean axe,boolean shovel) {
        return pickaxe ? "pickaxe" : axe ? "axe" : shovel ? "shovel" : "";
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
