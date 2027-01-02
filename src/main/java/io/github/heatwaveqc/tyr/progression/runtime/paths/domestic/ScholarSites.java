package io.github.heatwaveqc.tyr.progression.runtime.paths.domestic;

import static io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.DomesticPaths.*;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import io.github.heatwaveqc.tyr.progression.network.ScholarWaypoint;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.neoforge.event.level.ChunkEvent;

/** An observation index, not a chunk ticket. No chunk, piece, world or player references in the values. */
final class ScholarSites {
    private ScholarSites(){}
    private static final Map<ServerLevel,LinkedHashMap<Long,List<Site>>> RECENT=new WeakHashMap<>();
    private static final int MAX_START_CHUNKS=8192;

    private record Site(ResourceLocation id, long chunk, BoundingBox bounds) {
        String key(String dim){return DomesticRules.instanceKey(dim+"/"+id,chunk);}
        String legacy(String dim){return DomesticRules.siteKey(dim+"/"+id,bounds.getCenter().asLong());}
        boolean known(CompoundTag state,String dim){return DomesticRules.known(state,key(dim),legacy(dim));}
    }

    static void loaded(ChunkEvent.Load event){
        if(!(event.getLevel() instanceof ServerLevel level)||!(event.getChunk() instanceof LevelChunk chunk))return;
        long key=chunk.getPos().toLong();
        List<Site> starts=new ArrayList<>();
        for(var start:chunk.getAllStarts().values()){
            if(!start.isValid()||start.getChunkPos().toLong()!=key)continue;
            var id=level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(start.getStructure());
            if(id!=null)starts.add(new Site(id,key,start.getBoundingBox()));
        }
        synchronized(RECENT){
            var cache=RECENT.computeIfAbsent(level,unused->new LinkedHashMap<>());
            cache.remove(key);
            if(!starts.isEmpty())cache.put(key,List.copyOf(starts));
            if(cache.size()>MAX_START_CHUNKS)cache.pollFirstEntry();
        }
    }

    static boolean visit(ServerPlayer p,CompoundTag state,StructureStart start,ResourceLocation id){
        var site=new Site(id,start.getChunkPos().toLong(),start.getBoundingBox());
        String dim=p.level().dimension().location().toString();
        boolean known=site.known(state,dim);
        if(!DomesticRules.mark(state,site.key(dim),site.legacy(dim),true))return false;
        if(!known)ScholarWaypoint.send(p,id,site.bounds.getCenter());
        return true;
    }

    private static int setting(Map<String,String> params,String name,int fallback){
        try{return Integer.parseInt(params.get(name));}
        catch(NumberFormatException invalid){return fallback;}
    }

    private static int radius(ServerPlayer p){
        int rank=scholar(p,"cartographer");
        for(var s:PathRegistry.snapshot().paths().get(SCHOLAR).skills())if(s.id().equals(SCHOLAR+"/field_notes")){
            for(var fx:s.effects())if(fx.type().equals("path_power")){
                return DomesticRules.range(setting(fx.params(),"search_radius",512),setting(fx.params(),"radius_per_rank",128),rank);
            }
        }
        return DomesticRules.range(512,128,rank);
    }

    static void lead(ServerPlayer p,BlockPos brush,CompoundTag state,boolean showBearing){
        var level=p.serverLevel();
        String dim=level.dimension().location().toString();
        long tick=level.getGameTime();
        if(state.contains("lastBrushTime")&&state.getLong("lastBrushTime")==tick
                &&state.getLong("lastBrushPos")==brush.asLong()&&dim.equals(state.getString("lastBrushDim")))return;
        state.putLong("lastBrushTime",tick);
        state.putLong("lastBrushPos",brush.asLong());
        state.putString("lastBrushDim",dim);
        int range=radius(p);
        var candidates=new ArrayList<Site>();
        synchronized(RECENT){
            var cache=RECENT.get(level);
            if(cache!=null)for(var group:cache.values())for(var site:group){
                var center=site.bounds.getCenter();
                long dx=center.getX()-brush.getX(),dz=center.getZ()-brush.getZ();
                if(dx*dx+dz*dz<=(long)range*range)candidates.add(site);
            }
        }
        candidates.removeIf(s->s.bounds.isInside(brush)||s.bounds.isInside(p.blockPosition())||s.known(state,dim));
        if(candidates.isEmpty()){
            p.displayClientMessage(Component.literal("Field Notes · No unknown site found in observed terrain within "+range+" blocks."),false);
            return;
        }
        var selected=candidates.get(p.getRandom().nextInt(candidates.size()));
        if(!DomesticRules.mark(state,selected.key(dim),selected.legacy(dim),false))return;
        var center=selected.bounds.getCenter();
        ScholarWaypoint.send(p,selected.id,center);
        if(showBearing){
            var delta=center.subtract(p.blockPosition());
            long angle=Math.floorMod(Math.round(Math.toDegrees(Math.atan2(delta.getX(),-delta.getZ()))),360);
            p.displayClientMessage(Component.literal("Field Notes · "+angle+"° · "+Math.round(Math.hypot(delta.getX(),delta.getZ()))
                    +" m · searched "+range+" blocks"),true);
        }
    }

    // Only while holding a map. Highlight the nearest edges of real loaded pieces, never a fictitious entrance.
    static void survey(ServerPlayer p,CompoundTag state,int radius){
        ServerLevel level=p.serverLevel();
        String dim=level.dimension().location().toString();
        var pos=p.blockPosition();
        Set<BlockPos> edges=new LinkedHashSet<>();
        int budget=128;
        int n=(radius+15)/16;
        for(int r=0;r<=n&&edges.size()<16&&budget>0;r++){
            for(int i=-r;i<=r;i++)for(int j=-r;j<=r;j++){
                if(Math.max(Math.abs(i),Math.abs(j))!=r)continue;
                int x=(pos.getX()>>4)+i,z=(pos.getZ()>>4)+j;
                var chunk=level.getChunkSource().getChunkNow(x,z);
                if(chunk==null)continue;
                for(var start:chunk.getAllStarts().values()){
                    if(!start.isValid())continue;
                    var id=level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(start.getStructure());
                    if(id==null||!new Site(id,chunk.getPos().toLong(),start.getBoundingBox()).known(state,dim))continue;
                    for(var piece:start.getPieces()){
                        if(--budget<0||edges.size()>=16)break;
                        var box=piece.getBoundingBox();
                        int y=Math.clamp(pos.getY(),box.minY(),box.maxY());
                        for(int ex:new int[]{box.minX(),box.maxX()})for(int ez:new int[]{box.minZ(),box.maxZ()}){
                            var edge=new BlockPos(ex,y,ez);
                            if(edges.size()<16&&edge.distSqr(pos)<=radius*radius&&level.hasChunkAt(edge))edges.add(edge);
                        }
                    }
                }
            }
        }
        for(var edge:edges)level.sendParticles(p,ParticleTypes.END_ROD,true,edge.getX()+.5,edge.getY()+.5,
                edge.getZ()+.5,2,.02,.28,.02,0);
    }
}
