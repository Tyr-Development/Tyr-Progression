package io.github.heatwaveqc.tyr.progression.foundation;

import java.util.HashSet;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BotanicalEquipmentTest {
    @Test void nutritionUsesBoundedPaidCoupledBites(){
        for(int rate:new int[]{2,10,50}){
            double saved=0;
            int pulses=(int)Math.ceil(1250/(rate*.4));
            for(int i=1;i<=pulses;i++){
                var bite=BotanicalNutrition.quote(saved,rate*.5,.8,2000,17,5);
                saved=bite.remaining();
                assertEquals(i==pulses?1250:0,bite.cost());
                assertEquals(i==pulses?1:0,bite.food());
                assertEquals(i==pulses?4.8F:0F,bite.saturation());
            }
        }
        assertEquals(0,BotanicalNutrition.quote(1000,25,.8,3000,20,20).remaining());
        assertEquals(0,BotanicalNutrition.quote(1250,0,.8,3000,10,0).cost());
        assertEquals(0,BotanicalNutrition.quote(1250,25,.8,1249,10,0).food());
        assertEquals(2,BotanicalNutrition.quote(0,25,.8,2,20,0).cost());
        assertEquals(1,BotanicalNutrition.quote(0,25,.8,200,20,19.999F).cost());
        assertEquals(Long.MAX_VALUE,BotanicalNutrition.plus(Long.MAX_VALUE-10,500000));
    }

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
        assertEquals(5,new HashSet<>(BotanicalEquipment.STORAGE).size());
        for (String id:BotanicalEquipment.STORAGE) assertFalse(accessories.contains(id));
    }
}
