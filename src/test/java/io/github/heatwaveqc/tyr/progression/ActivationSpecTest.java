package io.github.heatwaveqc.tyr.progression;
import io.github.heatwaveqc.tyr.progression.data.ActivationSpec;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ActivationSpecTest{
 @Test void passivePreferencesStartOnButKeepAnExplicitOff() {
    for (String effect:java.util.List.of("{\"type\":\"purification\"}",
            "{\"type\":\"path_power\",\"params\":{\"power\":\"scholar/field_notes\"}}")) {
        var spec=ActivationSpec.read(com.google.gson.JsonParser.parseString(
            "{\"activation\":{\"mode\":\"toggle\",\"default_on\":true},\"effects\":["+effect+"]}").getAsJsonObject());
        assertTrue(spec.selection(null).active(10));
        var off=spec.selection(null).request(spec,10);
        assertFalse(spec.selection(off.encode()).active(999));
        assertTrue(spec.selection(off.encode()).request(spec,1000).active(1000));
    }
 }
 @Test void timedStateUsesCooldownAfterEnd(){
    var spec=new ActivationSpec("timed",100,200);
    var state=ActivationSpec.State.empty().request(spec,10);
    assertTrue(state.active(109));assertFalse(state.active(110));
    assertEquals(state,state.request(spec,110));assertEquals(state,state.request(spec,309));
    assertTrue(state.request(spec,310).active(310));
    assertEquals(310,state.stop().ready());
    assertEquals(state,ActivationSpec.State.decode(state.encode()));
 }
 @Test void savedToggleSelectionSurvivesDormancyAndRespawn(){
    var spec=new ActivationSpec("toggle",0,20);
    var selected=ActivationSpec.State.empty().request(spec,5);
    assertFalse(spec.shouldStop(selected,6,false,false,false));
    assertFalse(spec.shouldStop(selected,7,false,true,false));
    assertFalse(spec.shouldStop(selected,8,true,true,false));
    assertEquals(Long.MAX_VALUE,selected.until());
    assertEquals(25,selected.ready());
    assertEquals(selected,ActivationSpec.State.decode(selected.encode()));
    assertEquals(25,selected.stop().ready());
 }
 @Test void exclusiveSelectionSurvivesRespawnButManualOffStillWorks(){
    var spec=new ActivationSpec("toggle",0,0,0,0,"test:forms");
    var selected=new ActivationSpec.State(Long.MAX_VALUE,0);
    assertFalse(spec.shouldStop(selected,100,false,true,false));
    assertEquals("off",ActivationSpec.toggleSelection("silk","silk"));
    assertEquals("shovel",ActivationSpec.toggleSelection("silk","shovel"));
 }
 @Test void timedAndSessionBoundTogglesStopWithoutResettingCooldown(){
    var timed=new ActivationSpec("timed",100,200);
    var state=ActivationSpec.State.empty().request(timed,10);
    assertTrue(timed.shouldStop(state,20,true,true,false));
    assertTrue(timed.shouldStop(state,20,false,false,false));
    assertFalse(timed.shouldStop(state,20,true,false,false));
    assertTrue(timed.shouldStop(state,110,true,false,false));
    assertEquals(310,state.stop().ready());
    assertEquals(state.stop(),state.stop().request(timed,309));
    var feign=new ActivationSpec("toggle",0,0);
    var pose=ActivationSpec.State.empty().request(feign,10);
    assertTrue(feign.shouldStop(pose,20,true,true,true));
    assertTrue(feign.shouldStop(pose,20,false,false,true));
    assertFalse(feign.shouldStop(pose,20,true,false,true));
    assertFalse(feign.shouldStop(pose.stop(),20,false,true,true));
 }
 @Test void toggleRetainsCooldownAndOwnershipIsNotStoredHere(){
    var spec=new ActivationSpec("toggle",0,20);
    var state=ActivationSpec.State.empty().request(spec,5);
    assertTrue(state.active(5));var off=state.request(spec,6);
    assertFalse(off.active(6));assertEquals(off,off.request(spec,24));
    assertTrue(off.request(spec,25).active(25));
 }
}
