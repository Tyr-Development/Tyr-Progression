package io.github.heatwaveqc.tyr.progression.runtime;

import static io.github.heatwaveqc.tyr.progression.foundation.DivinationPolicy.*;
import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.model.Definition;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.Tags;

/** Resolve provider rules once per scan. Only the shared, guarded scanner reads the world. */
public final class Divination {
    private Divination(){}
    public static final String REPLACE="tyr_progression:replace_rod_attunement";
    private static final String THEURGY="com.klikli_dev.theurgy.content.item.divinationrod.DivinationRodItem";

    private static boolean supported(String rod){
        var mod=rod.equals(OCCULT)?"occultism":"theurgy";
        return ModList.get().getModContainerById(mod)
            .map(c->(mod.equals("occultism")?"1.227.0":"1.79.0").equals(c.getModInfo().getVersion().toString())).orElse(false);
    }
    private static String key(String rod){return "tyr_progression:rod/"+rod.replace(':','/');}
    private static String stored(ServerPlayer p,String rod){
        return decode(ProgressionApi.mode(p,key(rod),""));
    }
    private static boolean store(ServerPlayer p,String rod,String id){
        return ProgressionApi.setMode(p,key(rod),encode(id));
    }
    private static Object component(ItemStack stack,String name){
        var type=BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.parse("theurgy:divination_"+name));
        return type==null?null:stack.get(type);
    }
    /** Native sulfur recipes resolve their source through the live provider mapping.
     * Persist only the actual crafted link, never a caller-supplied block or an item copy. */
    private static String link(ItemStack stack,String rod){
        if(!fixed(rod)||!supported(rod)||stack.getCount()!=1||!Selectors.item(rod,stack))return null;
        if(component(stack,"linked_block") instanceof Holder<?> holder&&holder.value() instanceof Block block
                &&block!=Blocks.AIR&&(!rod.equals(AMETHYST)||block==Blocks.BUDDING_AMETHYST))
            return BuiltInRegistries.BLOCK.getKey(block).toString();
        if(!rod.equals(AMETHYST)&&component(stack,"linked_tag") instanceof TagKey<?> tag&&tag.registry().equals(Registries.BLOCK)){
            var locations=TagKey.create(Registries.BLOCK,tag.location());
            if(BuiltInRegistries.BLOCK.getTag(locations).filter(s->s.size()>0).isPresent())return "#"+tag.location();
        }
        return null;
    }
    public static String rod(Definition.Skill skill){
        for(var fx:skill.effects())if(fx.type().equals("ore_sense")&&fx.params().containsKey("rod"))return fx.params().get("rod");
        return "";
    }
    public static boolean canReplace(ServerPlayer player,String rod){
        String id=link(player.getMainHandItem(),rod);
        return id!=null&&!id.equals(stored(player,rod));
    }
    public static boolean capture(ServerPlayer player,String rod){
        if(rod.isEmpty())return true;
        if(!supported(rod))return false;
        if(!fixed(rod))return true;
        String id=link(player.getMainHandItem(),rod);
        return id!=null&&store(player,rod,id);
    }
    public static String status(ServerPlayer p,String rod){
        String id=stored(p,rod);
        if(id.isEmpty())return "Sneak and use an eligible block with an empty hand to attune.";
        return "Attuned to "+id;
    }

    static boolean attune(ServerPlayer p,String rod,BlockState state){
        if(rod.isEmpty()||fixed(rod)||state.isAir()||!supported(rod))return false;
        String id=BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        return !resolve(rod,id).isEmpty()&&store(p,rod,id);
    }
    static Predicate<BlockState> targets(ServerPlayer p,Definition.Effect fx){
        String rod=fx.params().get("rod");
        if(rod==null)return state->state.is(Tags.Blocks.ORES)&&Selectors.block(fx.selector(),state);
        if(!supported(rod))return null;
        String id=stored(p,rod);
        if(id.isEmpty())return null;
        Set<?> targets=resolve(rod,id);
        return targets.isEmpty()?null:state->targets.contains(state.getBlock());
    }
    @SuppressWarnings("unchecked")
    private static Set<?> resolve(String rod,String id){
        if(id.startsWith("#")){
            if(!fixed(rod)||rod.equals(AMETHYST))return Set.of();
            var name=ResourceLocation.tryParse(id.substring(1));
            if(name==null)return Set.of();
            return BuiltInRegistries.BLOCK.getTag(TagKey.create(Registries.BLOCK,name))
                .map(tag->tag.stream().map(Holder::value).collect(java.util.stream.Collectors.toUnmodifiableSet()))
                .orElse(Set.of());
        }
        var name=ResourceLocation.tryParse(id);
        if(name==null)return Set.of();
        Block block=BuiltInRegistries.BLOCK.get(name);
        if(block==Blocks.AIR)return Set.of();
        var state=block.defaultBlockState();
        var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(rod));
        var test=item.getDefaultInstance();
        if(rod.equals(OCCULT)){
            // Native method includes Otherworld mappings and the anyOreDivinationRod setting.
            var mapped=MxpReflect.call(item,"getOtherBlock",state,false,test);
            return mapped instanceof Block other&&other!=Blocks.AIR?Set.of(other):Set.of();
        }
        if(!fixed(rod)){
            if(!Boolean.TRUE.equals(component(test,"settings_allow_attuning"))
                    ||!(MxpReflect.call(item,"getMiningTier",test) instanceof Tier tier)
                    ||!(MxpReflect.call(item,"getAllowedBlocksTag",test) instanceof TagKey<?> allowed)
                    ||!(MxpReflect.call(item,"getDisallowedBlocksTag",test) instanceof TagKey<?> denied)
                    ||state.is(tier.getIncorrectBlocksForDrops())||!state.is((TagKey<Block>)allowed)
                    ||state.is((TagKey<Block>)denied))return Set.of();
        }
        var targets=MxpReflect.staticCall(THEURGY,"getScanTargetsForId",name);
        return targets instanceof Set<?> blocks?blocks:Set.of();
    }
}
