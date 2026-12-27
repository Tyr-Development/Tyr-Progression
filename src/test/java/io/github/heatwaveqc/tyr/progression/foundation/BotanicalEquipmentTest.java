package io.github.heatwaveqc.tyr.progression.foundation;

import java.util.HashSet;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BotanicalEquipmentTest {
    @Test void selectedArmorUsesOneDiscountFloorWithoutRollingBackMilestones() {
        assertEquals(.32,BotanicalEquipment.discount("terrasteel",.32));
        assertEquals(.32,BotanicalEquipment.discount("pleiades",.32));
        assertEquals(.24,BotanicalEquipment.discount("sanguine",.08));
        assertEquals(.08,BotanicalEquipment.discount("elementium",0));
        assertEquals(.48,BotanicalEquipment.discount("shootingguardian",.32));
        assertEquals(.60,BotanicalEquipment.discount("miku",.60));
    }

    @Test void storageAndEquipmentHooksHaveDistinctIdentities() {
        var accessories=new HashSet<>(BotanicalEquipment.TICKING);
        accessories.addAll(BotanicalEquipment.PASSIVES);
        assertEquals(12,accessories.size());
        assertEquals(6,new HashSet<>(BotanicalEquipment.WILLS).size());
        assertEquals(3,new HashSet<>(BotanicalEquipment.STORAGE).size());
        for (String id:BotanicalEquipment.STORAGE) assertFalse(accessories.contains(id));
    }
}
