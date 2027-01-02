package io.github.heatwaveqc.tyr.progression.runtime.paths.domestic;

import static io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.DomesticPaths.*;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.data.ChannelConfig;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.tags.TagKey;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Genuine discoveries, one-shot brush rolls and a bounded personal journal. */
public final class Fieldwork {
    private Fieldwork() {}
    private static final String FIELD = SCHOLAR+"/";
    private static final ResourceLocation EXIT = ResourceLocation.parse(FIELD+"exit_strategy");
    private static final String DROP = FIELD+"brush_owner";
    private static final List<Item> DESERT = List.of(Items.ARCHER_POTTERY_SHERD,Items.MINER_POTTERY_SHERD,
            Items.PRIZE_POTTERY_SHERD,Items.SKULL_POTTERY_SHERD);
    private static final List<Item> SEA = List.of(Items.ANGLER_POTTERY_SHERD,Items.SNORT_POTTERY_SHERD,
            Items.SHELTER_POTTERY_SHERD,Items.PLENTY_POTTERY_SHERD);
    private static final List<Item> TRAIL = List.of(Items.HEART_POTTERY_SHERD,Items.HOWL_POTTERY_SHERD,
            Items.BURN_POTTERY_SHERD,Items.SHEAF_POTTERY_SHERD);
    private static final List<Item> SUPPLIES = List.of(Items.BRICK,Items.CLAY_BALL,Items.PAPER,
            Items.RED_DYE,Items.BLUE_DYE,Items.YELLOW_DYE,Items.MAP);

    public static void darkness(List<ServerPlayer> affected) {
        for (ServerPlayer p : affected) {
            var effect = p.getEffect(MobEffects.DARKNESS);
            if (effect != null && effect.getDuration()==260 && PathPowers.active(p,SCHOLAR))
                data(p).putLong("dark",p.level().getGameTime()+260);
        }
    }

    static void cleared(MobEffectEvent.Remove event) {
        if (!event.isCanceled() && event.getEntity() instanceof ServerPlayer p && event.getEffect().is(MobEffects.DARKNESS))
            data(p).remove("dark");
    }

    static void expiry(MobEffectEvent.Expired event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer p) || !p.isAlive()
                || event.getEffectInstance()==null || !event.getEffectInstance().is(MobEffects.DARKNESS)) return;
        var state = data(p);
        if (DomesticRules.naturalExpiry(state.getLong("dark"),p.level().getGameTime()))
            ProgressionApi.recordExternal(p,FIELD+"survived_darkness");
        state.remove("dark");
    }

    public static boolean supportedLootr() {
        return ModList.get().getModContainerById("lootr").map(mod ->
                mod.getModInfo().getVersion().toString().equals("1.21.1-1.11.38.127")).orElse(false);
    }

    public static boolean suspicious(BlockState state) {
        return state.is(Blocks.SUSPICIOUS_SAND) || state.is(Blocks.SUSPICIOUS_GRAVEL)
                || state.is(TagKey.create(Registries.BLOCK,ResourceLocation.parse("lootr:sands")))
                || state.is(TagKey.create(Registries.BLOCK,ResourceLocation.parse("lootr:gravels")));
    }

    /** Identify the shared physical container. Custom reference inventories have no generated table. */
    public static UUID containerId(Object provider) {
        if (!supportedLootr() || provider==null) return null;
        try {
            var api=Class.forName("noobanidus.mods.lootr.common.api.data.ILootrInfo");
            if (!api.isInstance(provider) || api.getMethod("getInfoLootTable").invoke(provider)==null
                    || !Boolean.FALSE.equals(api.getMethod("isInfoReferenceInventory").invoke(provider))) return null;
            return api.getMethod("getInfoUUID").invoke(provider) instanceof UUID id ? id : null;
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return null;
        }
    }

    public static void opened(ServerPlayer p,UUID id) {
        if (Kitchen.personal(p)) PathPowers.reward(p,FIELD+"container",id.toString(),1);
    }

    // Primal's scan valuation can complete asynchronously. Mutable player state remains server-owned.
    public static void knowledge(ServerPlayer p,String provider,String kind,int delta) {
        var key=DomesticRules.knowledge(kind,delta);
        if (key==null || !ModList.get().getModContainerById(provider).map(mod ->
                DomesticRules.supportedResearch(provider,mod.getModInfo().getVersion().toString())).orElse(false)) return;
        p.server.execute(() -> {
            if (p.server.getPlayerList().getPlayer(p.getUUID())==p && Kitchen.personal(p))
                PathPowers.reward(p,FIELD+key,null,delta);
        });
    }

    /** Called only by native success receipts. A failed or gated award cannot burn a provider. */
    public static void ritual(ServerPlayer p,String provider) {
        if (!Kitchen.personal(p) || !PathPowers.active(p,SCHOLAR)) return;
        var track=ProgressionApi.track(p,SCHOLAR);
        var journal=data(p);
        String key="comparison/"+provider;
        var skill=new ChannelConfig.SkillKey(SCHOLAR,FIELD+"comparative_magic");
        var deeds=PathRegistry.config().achievements().getOrDefault(skill,List.of());
        int next=DomesticRules.comparison(track,journal.getBoolean(key),deeds);
        if (next==0) return;
        ProgressionApi.recordExternal(p,FIELD+"comparison_"+next);
        if (ProgressionApi.track(p,SCHOLAR).completed(deeds.get(next-1)))
            journal.putBoolean(key,true);
    }

    public static void drop(ServerPlayer p, ItemEntity item) {
        if (Kitchen.personal(p) && PathPowers.active(p,SCHOLAR)) {
            item.getPersistentData().putUUID(DROP,p.getUUID());
            if (item.getItem().is(ItemTags.DECORATED_POT_SHERDS))
                ProgressionApi.recordExternal(p,FIELD+"sherd");
        }
    }

    public static void completed(ServerPlayer p, BlockPos pos) {
        if (!Kitchen.personal(p) || !PathPowers.active(p,SCHOLAR)) return;
        var level = p.serverLevel();
        for (StructureStart start : sites(level,pos)) {
            var name = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(start.getStructure());
            if (name!=null && (name.getPath().contains("ruin") || name.getPath().contains("desert_"))) {
                ProgressionApi.recordExternal(p,FIELD+"ruin");
                break;
            }
        }
        int treasure = scholar(p,"treasure_in_the_sands");
        var random = p.getRandom();
        if (treasure>0 && random.nextDouble()<DomesticRules.treasureChance(.1,treasure))
            extra(p,pos,random.nextBoolean()?Items.EMERALD:Items.GOLD_INGOT);
        if (scholar(p,"expanded_finds")>0 && random.nextDouble()<.10*scholar(p,"expanded_catalogue")) {
            var biome = level.getBiome(pos);
            var pool = biome.is(net.minecraft.tags.BiomeTags.IS_OCEAN) ? SEA :
                    biome.is(net.minecraft.world.level.biome.Biomes.DESERT) ? DESERT : TRAIL;
            var available = random.nextDouble()<DomesticRules.sherdChance(scholar(p,"fine_sieve")) ? pool : SUPPLIES;
            extra(p,pos,available.get(random.nextInt(available.size())));
        }
    }

    private static void extra(ServerPlayer p,BlockPos pos,Item item) {
        var drop = new ItemEntity(p.level(),pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,new ItemStack(item));
        drop.getPersistentData().putUUID(DROP,p.getUUID());
        p.level().addFreshEntity(drop);
    }

    private static List<StructureStart> sites(ServerLevel level,BlockPos pos) {
        // Never ask StructureManager to load every referenced start chunk for a journal tick.
        var found=new java.util.ArrayList<StructureStart>();
        level.structureManager().getAllStructuresAt(pos).forEach((structure,chunks) -> {
            for (long packed:chunks) {
                var chunk=level.getChunkSource().getChunkNow(ChunkPos.getX(packed),ChunkPos.getZ(packed));
                if (chunk==null) continue;
                var start=chunk.getStartForStructure(structure);
                if (start!=null && start.isValid() && start.getBoundingBox().isInside(pos)) found.add(start);
            }
        });
        return found;
    }

    private static void discover(ServerPlayer p) {
        var level = p.serverLevel();
        String dim = level.dimension().location().toString();
        var state=data(p);
        var visited=DomesticRules.visited(state);
        var active=new CompoundTag();
        for (var site : sites(level,p.blockPosition())) {
            var id = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(site.getStructure());
            if (id==null) continue;
            long center = site.getBoundingBox().getCenter().asLong();
            String key = dim+"/"+id;
            if (level.isNight() && !state.getBoolean("charted")) {
                ProgressionApi.recordExternal(p,FIELD+"night_survey");
                state.putBoolean("charted",true);
            }
            String identity=DomesticRules.siteKey(key,center);
            if (!visited.contains(identity)) visited.putBoolean(identity,true);
            active.putLong(key,center);
            var previous=state.getCompound("inside");
            if (previous.contains(key) && previous.getLong(key)==center) continue;
            var journal = state.getList("sites",Tag.TAG_COMPOUND);
            if (journal.stream().anyMatch(t -> ((CompoundTag)t).getLong("pos")==center
                    && ((CompoundTag)t).getString("key").equals(key))) continue;
            PathPowers.reward(p,FIELD+"structure",key,1+.2*scholar(p,"archivist"));
            var entry = new CompoundTag();
            entry.putLong("pos",center);
            entry.putString("key",key);
            entry.putString("dim",dim);
            journal.add(0,entry);
            while (journal.size()>1+scholar(p,"cartographer")) journal.removeLast();
            state.put("sites",journal);

        }
        if (!active.isEmpty() || state.contains("inside")) state.put("inside",active);
    }

    private static boolean learned(ServerPlayer p) {
        return PathPowers.active(p,SCHOLAR) && ProgressionApi.track(p,SCHOLAR).skillRank(FIELD+"field_notes")>0;
    }

    private record Clue(String key,BlockPos center,double distance) {}

    // Deliberate search only. Inspect existing starts, never ask the generator to locate a structure.
    static void cycle(PlayerInteractEvent.RightClickBlock e) {
        if (e.isCanceled() || e.getHand()!=InteractionHand.MAIN_HAND || !e.getItemStack().isEmpty()
                || !(e.getEntity() instanceof ServerPlayer p) || !p.isShiftKeyDown()
                || !Kitchen.personal(p) || !learned(p)) return;
        var state=data(p);
        var level=p.serverLevel();
        long now=level.getGameTime();
        if(state.contains("lastScout") && now>=state.getLong("lastScout") && now-state.getLong("lastScout")<10) return;
        state.putLong("lastScout",now);
        var known=DomesticRules.visited(state);
        var dim=level.dimension().location().toString();
        var registry=level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var candidates=new java.util.ArrayList<Clue>();
        int x=p.getBlockX()>>4, z=p.getBlockZ()>>4;
        for (int cx=x-8;cx<=x+8;cx++) for(int cz=z-8;cz<=z+8;cz++) {
            var chunk=level.getChunkSource().getChunkNow(cx,cz);
            if (chunk==null) continue;
            for(var start:chunk.getAllStarts().values()) {
                if (!start.isValid() || start.getBoundingBox().isInside(p.blockPosition())) continue;
                var id=registry.getKey(start.getStructure());
                if (id==null) continue;
                var center=start.getBoundingBox().getCenter();
                var key=DomesticRules.siteKey(dim+"/"+id,center.asLong());
                if(!known.contains(key)) candidates.add(new Clue(key,center,center.distSqr(p.blockPosition())));
            }
        }
        candidates.sort(java.util.Comparator.comparingDouble(Clue::distance).thenComparing(Clue::key));
        int count=Math.min(candidates.size(),1+scholar(p,"cartographer"));
        boolean shown=scholar(p,"field_notes")>0;
        if(count==0) {
            state.remove("clue");
            if(shown)p.displayClientMessage(Component.literal("Field Notes · No new sites nearby. Try again farther afield."),true);
            return;
        }
        int next=0;
        for(int i=0;i<count;i++) if(candidates.get(i).key().equals(state.getString("clue"))) next=(i+1)%count;
        var selected=candidates.get(next);
        state.putString("clue",selected.key());
        state.putString("clueDim",dim);
        state.putLong("cluePos",selected.center().asLong());
        if(shown)bearing(p,state);
    }

    private static void bearing(ServerPlayer p,CompoundTag state) {
        if(!state.contains("clue") || !p.level().dimension().location().toString().equals(state.getString("clueDim")))return;
        if(DomesticRules.visited(state).contains(state.getString("clue"))) {
            state.remove("clue");
            return;
        }
        var delta=Vec3.atCenterOf(BlockPos.of(state.getLong("cluePos"))).subtract(p.position());
        p.displayClientMessage(Component.literal("Field Notes · "+
            Math.floorMod(Math.round(Math.toDegrees(Math.atan2(delta.x,-delta.z))),360)+"° · "+
            Math.round(delta.length())+" m"),true);
    }

    private static void bearings(ServerPlayer p) {
        var state = data(p);
        int survey = scholar(p,"surveyor");
        boolean map = survey>0 && (p.isHolding(Items.FILLED_MAP) || p.isHolding(Items.MAP));
        if ((map || p.getMainHandItem().isEmpty()) && scholar(p,"field_notes")>0) bearing(p,state);
        if(!map)return;
        var journal = state.getList("sites",Tag.TAG_COMPOUND);
        int visible = Math.min(journal.size(),1+scholar(p,"cartographer"));
        for (int i=0;i<visible;i++) {
            var entry = journal.getCompound(i);
            if (!p.level().dimension().location().toString().equals(entry.getString("dim"))) continue;
            var center = BlockPos.of(entry.getLong("pos"));
            if (center.closerToCenterThan(p.position(),48+24*survey)) highlight(p,center);
        }
    }

    private static void highlight(ServerPlayer p,BlockPos pos) {
        p.serverLevel().sendParticles(p,ParticleTypes.END_ROD,true,pos.getX()+.5,pos.getY()+1.1,
                pos.getZ()+.5,6,.25,.45,.25,.005);
    }

    private static void prospect(ServerPlayer p,int range) {
        var level=p.serverLevel();
        // Scan only loaded block entity positions in the nearby chunks, never a full cube.
        int x=p.getBlockX(), z=p.getBlockZ();
        for (int cx=(x-range)>>4;cx<=(x+range)>>4;cx++) {
            for (int cz=(z-range)>>4;cz<=(z+range)>>4;cz++) {
                var chunk=level.getChunkSource().getChunkNow(cx,cz);
                if (chunk==null) continue;
                for (BlockPos pos:chunk.getBlockEntitiesPos()) {
                    if (!pos.closerToCenterThan(p.position(),range)) continue;
                    var block=chunk.getBlockState(pos);
                    if (!suspicious(block)) continue;
                    for (var d:Direction.values()) {
                        var face=pos.relative(d);
                        if (level.hasChunkAt(face) && level.getBlockState(face).isAir()) {
                            highlight(p,pos);
                            break;
                        }
                    }
                }
            }
        }
    }

    static void target(LivingChangeTargetEvent e) {
        if (e.isCanceled() || !(e.getEntity() instanceof Enemy) || !(e.getNewAboutToBeSetTarget() instanceof ServerPlayer p)
                || !(e.getEntity() instanceof net.minecraft.world.entity.Mob mob) || mob.getTarget()==p || scholar(p,"exit_strategy")==0) return;
        long now=p.level().getGameTime();
        if (data(p).getLong("next_exit")<=now) {
            data(p).putLong("next_exit",now+600);
            speed(p,true);
        }
    }

    private static void speed(ServerPlayer p,boolean on) {
        var speed=p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed==null) return;
        int rank=on?scholar(p,"exit_strategy"):0;
        double bonus=.3*rank;
        var current=speed.getModifier(EXIT);
        if (current!=null && current.amount()==bonus) return;
        if (current!=null) speed.removeModifier(EXIT);
        if (rank>0) speed.addTransientModifier(new AttributeModifier(EXIT,bonus,AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    static void tick(ServerPlayer p) {
        boolean active=Kitchen.personal(p) && PathPowers.active(p,SCHOLAR);
        speed(p,active && data(p).getLong("next_exit")>p.level().getGameTime()+480);
        if (!active) return;
        discover(p);
        if (learned(p)) bearings(p);
        if (p.isHolding(Items.BRUSH)) {
            int rank=scholar(p,"prospectors_eye");
            if (rank>0) prospect(p,4+2*rank);
        }
        int radius=scholar(p,"deep_pockets");
        if (radius>0) {
            for (var item:p.level().getEntitiesOfClass(ItemEntity.class,p.getBoundingBox().inflate(radius+1,radius+.5,radius+1),
                    i -> i.getPersistentData().hasUUID(DROP) && i.getPersistentData().getUUID(DROP).equals(p.getUUID())))
                item.playerTouch(p);
        }
    }
}
