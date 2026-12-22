package io.github.heatwaveqc.tyr.progression.foundation;

import java.util.*;
import java.util.function.*;

/** Independently implemented bounded flood traversal. Only an accepted neighbor expands the frontier. */
public final class BoundedVein {
    private BoundedVein(){}
    public enum Axis { X,Y,Z }
    public record Offset(int x,int y,int z){}
    private static final List<Offset> CONTACTS = contacts();
    private static List<Offset> contacts(){
        var offsets=new ArrayList<Offset>(26);
        // Keep face contact ahead of edges and corners when a vein hits its cap.
        for(int distance=1;distance<=3;distance++)
            for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++)
                if(Math.abs(x)+Math.abs(y)+Math.abs(z)==distance)offsets.add(new Offset(x,y,z));
        return List.copyOf(offsets);
    }
    /** The preview and the native break pass expand the same bounded neighborhood. */
    public static <T> int vein(T origin,int budget,boolean diagonals,BiFunction<T,Offset,T> offset,Predicate<T> accept){
        int count=diagonals?CONTACTS.size():6;
        return walk(origin,budget,1+count*(budget+1),pos->{
            var next=new ArrayList<T>(count);
            for(int i=0;i<count;i++)next.add(offset.apply(pos,CONTACTS.get(i)));
            return next;
        },accept);
    }
    /** Centered, one-layer square perpendicular to the captured face; excludes the origin. */
    public static List<Offset> plane(Axis normal,int radius){
        return plane(normal,radius,false);
    }
    /** Grounded wall mode keeps the struck block one row above the lowest row. */
    public static List<Offset> plane(Axis normal,int radius,boolean groundedWallAnchor){
        if(radius<1||radius>3)throw new IllegalArgumentException("Radial radius outside 1..3");
        var result=new ArrayList<Offset>();
        int bottom=groundedWallAnchor&&normal!=Axis.Y?-1:-radius;
        int top=bottom+2*radius;
        for(int u=normal==Axis.Z?-radius:bottom;u<=(normal==Axis.Z?radius:top);u++)
            for(int v=normal==Axis.Z?bottom:-radius;v<=(normal==Axis.Z?top:radius);v++){
            if(u==0&&v==0)continue;
            result.add(switch(normal){
                case X -> new Offset(0,u,v);
                case Y -> new Offset(u,0,v);
                case Z -> new Offset(u,v,0);
            });
        }
        return List.copyOf(result);
    }
    public static boolean radialHardness(double origin,double target,double ratio){
        return Double.isFinite(origin)&&Double.isFinite(target)&&Double.isFinite(ratio)
            &&origin>0&&target>0&&(ratio==0||ratio>=1&&ratio<=3&&target<=origin*ratio);
    }
    public static <T> int walk(T origin,int budget,int maxVisited,Function<T,Iterable<T>> neighbors,Predicate<T> commit){
        if(budget<1||maxVisited<1)return 0;
        var queue=new ArrayDeque<T>();
        var visited=new HashSet<T>();
        visited.add(origin);
        for(T next:neighbors.apply(origin))if(visited.size()<maxVisited&&visited.add(next))queue.addLast(next);
        int broken=0;
        while(!queue.isEmpty()&&broken<budget){
            T next=queue.removeFirst();
            if(!commit.test(next))continue;
            if(++broken==budget)break;
            for(T neighbor:neighbors.apply(next))if(visited.size()<maxVisited&&visited.add(neighbor))queue.addLast(neighbor);
        }
        return broken;
    }
}
