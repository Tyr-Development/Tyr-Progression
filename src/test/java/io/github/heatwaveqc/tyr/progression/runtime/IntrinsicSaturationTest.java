package io.github.heatwaveqc.tyr.progression.runtime;

import net.minecraft.world.food.FoodData;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IntrinsicSaturationTest {
    @Test void cappedAtHungerWithoutChangingIt(){
        for(int rank:new int[]{1,5,10}){
            var food=new FoodData();
            food.setFoodLevel(8);
            food.setSaturation(4);
            ElixirRuntime.restoreIntrinsic(food,rank*0.1F);
            assertEquals(4+rank*0.1F,food.getSaturationLevel(),0.00001);
            ElixirRuntime.restoreIntrinsic(food,10);
            assertEquals(8,food.getSaturationLevel());
            assertEquals(8,food.getFoodLevel());
        }
    }

    @Test void clearsGrantEvenWhenNativeWriteThrows(){
        var broken=new FoodData(){
            @Override public void setSaturation(float value){throw new IllegalStateException();}
        };
        assertThrows(IllegalStateException.class,()->ElixirRuntime.restoreIntrinsic(broken,1));
        var next=new FoodData();
        float before=next.getSaturationLevel();
        ElixirRuntime.restoreIntrinsic(next,1);
        assertEquals(before+1,next.getSaturationLevel());
    }
}
