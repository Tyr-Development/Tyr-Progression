package io.github.heatwaveqc.tyr.progression;
import io.github.heatwaveqc.tyr.progression.foundation.BoundedVein;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class BoundedVeinTest {
 @Test void neverWalksThroughDeniedNodes(){
    List<Integer> broken=new ArrayList<>();
    int count=BoundedVein.walk(0,8,64,i->List.of(i-1,i+1),i->{if(i<0||i==2)return false;broken.add(i);return true;});
    assertEquals(1,count);assertEquals(List.of(1),broken);
 }
 @Test void radialPlanesAreBoundedCenteredAndExcludeOrigin(){
    for(var axis:BoundedVein.Axis.values())for(int radius=1;radius<=3;radius++){
        var plane=BoundedVein.plane(axis,radius);
        assertEquals((2*radius+1)*(2*radius+1)-1,plane.size());
        assertEquals(plane.size(),new HashSet<>(plane).size());
        assertFalse(plane.contains(new BoundedVein.Offset(0,0,0)));
        for(var o:plane){
            assertTrue(Math.abs(o.x())<=radius&&Math.abs(o.y())<=radius&&Math.abs(o.z())<=radius);
            assertEquals(0,switch(axis){case X->o.x();case Y->o.y();case Z->o.z();});
        }
    }
    assertThrows(IllegalArgumentException.class,()->BoundedVein.plane(BoundedVein.Axis.X,4));
 }
 @Test void groundedWallAnchorKeepsOneRowBelowStrike(){
    for(var axis:List.of(BoundedVein.Axis.X,BoundedVein.Axis.Z))for(int radius=1;radius<=3;radius++){
        var plane=BoundedVein.plane(axis,radius,true);
        assertEquals((2*radius+1)*(2*radius+1)-1,plane.size());
        assertEquals(plane.size(),new HashSet<>(plane).size());
        assertFalse(plane.contains(new BoundedVein.Offset(0,0,0)));
        assertEquals(-1,plane.stream().mapToInt(BoundedVein.Offset::y).min().orElseThrow());
        assertEquals(2*radius-1,plane.stream().mapToInt(BoundedVein.Offset::y).max().orElseThrow());
        for(var o:plane){
            assertEquals(0,axis==BoundedVein.Axis.X?o.x():o.z());
            assertTrue(Math.abs(axis==BoundedVein.Axis.X?o.z():o.x())<=radius);
        }
        assertTrue(plane.contains(new BoundedVein.Offset(0,-1,0)));
        assertTrue(plane.contains(new BoundedVein.Offset(0,2*radius-1,0)));
        assertEquals(BoundedVein.plane(axis,radius),BoundedVein.plane(axis,radius,false));
    }
 }
 @Test void floorAndCeilingStayCenteredRegardlessOfGroundState(){
    for(int radius=1;radius<=3;radius++)
        assertEquals(BoundedVein.plane(BoundedVein.Axis.Y,radius),BoundedVein.plane(BoundedVein.Axis.Y,radius,true));
 }
 @Test void radialHardnessRejectsUnbreakableAndTooHardBlocks(){
    assertTrue(BoundedVein.radialHardness(1.5,4.5,3));
    assertFalse(BoundedVein.radialHardness(.5,50,3));
    assertFalse(BoundedVein.radialHardness(0,1,3));
    assertFalse(BoundedVein.radialHardness(2,-1,3));
    assertFalse(BoundedVein.radialHardness(2,0,3));
    assertFalse(BoundedVein.radialHardness(2,Double.NaN,3));
 }
 private static BoundedVein.Offset move(BoundedVein.Offset pos,BoundedVein.Offset delta){
    return new BoundedVein.Offset(pos.x()+delta.x(),pos.y()+delta.y(),pos.z()+delta.z());
 }
 @Test void everyContactWorksEvenAsTheOnlyRankOneNeighbor(){
    var origin=new BoundedVein.Offset(0,0,0);
    for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++){
        var only=new BoundedVein.Offset(x,y,z);
        if(only.equals(origin))continue;
        assertEquals(1,BoundedVein.vein(origin,3,true,BoundedVeinTest::move,only::equals));
        assertEquals(Math.abs(x)+Math.abs(y)+Math.abs(z)==1?1:0,
            BoundedVein.vein(origin,3,false,BoundedVeinTest::move,only::equals));
    }
 }
 @Test void cornerChainNeedsAnAcceptedBridgeInBothDirections(){
    var a=new BoundedVein.Offset(0,0,0);
    var b=new BoundedVein.Offset(1,1,1);
    var c=new BoundedVein.Offset(2,2,2);
    var gap=new BoundedVein.Offset(4,4,4);
    for(var start:List.of(a,c)){
        var vein=Set.of(a,b,c,gap);
        var preview=new LinkedHashSet<BoundedVein.Offset>();
        assertEquals(2,BoundedVein.vein(start,3,true,BoundedVeinTest::move,p->vein.contains(p)&&preview.add(p)));
        assertEquals(List.of(b,start==a?c:a),List.copyOf(preview));
        assertEquals(0,BoundedVein.vein(start,3,true,BoundedVeinTest::move,p->!p.equals(b)&&preview.contains(p)));
        assertEquals(1,BoundedVein.vein(start,1,true,BoundedVeinTest::move,preview::contains));
    }
 }
 @Test void uncappedPlaneChargesBothBlocksFromEitherSide(){
    for(double center:List.of(1.5,50.0)){
        double neighbor=51.5-center;
        assertTrue(BoundedVein.radialHardness(center,neighbor,0));
        assertFalse(BoundedVein.radialHardness(center,-1,0));
        assertFalse(BoundedVein.radialHardness(center,Double.NaN,0));
        var included=List.of(center,neighbor,-1d,Double.NaN).stream()
            .filter(h->BoundedVein.radialHardness(center,h,0)).mapToDouble(Double::doubleValue);
        assertEquals(51.5,included.sum());
    }
 }
 @Test void capsAndDeduplicates(){
    List<Integer> broken=new ArrayList<>();
    assertEquals(3,BoundedVein.walk(0,3,64,i->List.of(i-1,i+1,i),i->{broken.add(i);return true;}));
    assertEquals(3,new HashSet<>(broken).size());assertFalse(broken.contains(0));
 }
}
