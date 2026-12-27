package io.github.heatwaveqc.tyr.progression.foundation;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PsiHardwareTest {
    @Test void requireFunctionalAssemblyCoreAndSocketAndRejectCreative() {
        var parts=new HashMap<>(Map.of("ASSEMBLY","psi:cad_assembly_iron","CORE","psi:cad_core_basic"));
        assertFalse(PsiHardware.functional(parts,false));
        parts.put("SOCKET","psi:cad_socket_huge");
        assertTrue(PsiHardware.functional(parts,false));
        parts.put("BATTERY","psi:cad_battery_extended");
        assertTrue(PsiHardware.functional(parts,false));
        parts.put("CORE","psi:cad_socket_transmissive");
        assertFalse(PsiHardware.functional(parts,false));
        parts.put("CORE","psi:cad_core_basic");
        parts.put("ASSEMBLY","psi:cad_assembly_creative");
        assertFalse(PsiHardware.functional(parts,true));
    }

    @Test void programmableRolesBoundSocketNumbersAndChooseOnlyOneHarvestTool() {
        assertEquals(11,PsiHardware.PROGRAMMABLE.size());
        assertEquals(11L,PsiHardware.PROGRAMMABLE.stream().distinct().count());
        assertEquals(12,PsiHardware.sockets("cad"));
        for (String part:PsiHardware.ARMOR) assertEquals(3,PsiHardware.sockets(part));
        for (String part:PsiHardware.TOOLS) assertEquals(3,PsiHardware.sockets(part));
        for (String part:PsiHardware.AUTO) assertEquals(7,PsiHardware.sockets(part));
        assertEquals(0,PsiHardware.sockets("sorcery_booster"));
        assertEquals("",PsiHardware.harvest(false,false,false));
        assertEquals("axe",PsiHardware.harvest(false,true,true));
        assertEquals("pickaxe",PsiHardware.harvest(true,true,true));
        assertEquals("shovel",PsiHardware.harvest(false,false,true));
    }

    @Test void addedHardwareUsesOneNativeSlotPerProfile() {
        var parts=Map.of("ASSEMBLY","psitweaks:cad_assembly_psycheonic_metal",
            "CORE","psitweaks:cad_core_absorptive","BATTERY","psitweaks:cad_battery_quantum",
            "SOCKET","psi:cad_socket_transmissive");
        assertTrue(PsiHardware.functional(parts,true));
        assertFalse(PsiHardware.functional(parts,false));
        assertTrue(PsiHardware.allowed("CORE","psitweaks:cad_core_ultraclocked",true));
        assertFalse(PsiHardware.allowed("BATTERY","psitweaks:cad_core_ultraclocked",true));
        assertFalse(PsiHardware.allowed("CORE","unknown:cad_core_absorptive",true));
        assertEquals(4,PsiHardware.ARMOR.size());
        assertEquals("psi:psimetal_exosuit_helmet",PsiHardware.armor("helmet",false));
        assertEquals("psitweaks:moval_suit_boots",PsiHardware.armor("boots",true));
    }
}
