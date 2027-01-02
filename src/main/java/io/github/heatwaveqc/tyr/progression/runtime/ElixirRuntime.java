package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.data.ElixirSpec;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import io.github.heatwaveqc.tyr.progression.data.TrainingXpSpec;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import java.lang.ref.WeakReference;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Only verified completed servings can bind or pay. Server-owned state, no client bind command. */
public final class ElixirRuntime {
    private ElixirRuntime(){}
    private static final Map<FoodData,WeakReference<ServerPlayer>> OWNERS=Collections.synchronizedMap(new WeakHashMap<>());
    private static final ThreadLocal<ServerPlayer> GRANTING=new ThreadLocal<>();
    private static String key(String path){return "tyr_progression:elixir/"+UUID.nameUUIDFromBytes(path.getBytes(StandardCharsets.UTF_8));}
    private static String binding(ServerPlayer p,String path){
        return p.getData(ProgressionAttachments.PLAYER_MODES.get()).get(key(path),"");
    }
    private static void store(ServerPlayer p,String path,String id){
        var modes=p.getData(ProgressionAttachments.PLAYER_MODES.get());
        p.setData(ProgressionAttachments.PLAYER_MODES.get(),modes.with(key(path),id));
    }
    private static ElixirSpec spec(ServerPlayer p,String path){
        if(!TrainingRewards.eligible(p,path))return null;
        String prefix=path.replace(':','/')+"/";
        return EffectRuntime.active(p).stream().filter(a->a.id().startsWith(prefix)&&a.effect().type().equals("personal_elixir"))
            .sorted(Comparator.comparing(EffectRuntime.Active::id))
            .map(a->ElixirSpec.read(a.effect())).findFirst().orElse(null);
    }
    private static String id(ItemStack stack){return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();}
    private static boolean candidate(ElixirSpec spec,ItemStack stack){
        return !stack.isEmpty()&&!ElixirSpec.excluded(id(stack))
            &&stack.is(TagKey.create(Registries.ITEM,ResourceLocation.parse(spec.candidates())));
    }
    public static boolean candidateOrBound(ServerPlayer p,String path,ItemStack stack){
        if(stack.isEmpty()||ElixirSpec.excluded(id(stack)))return false;
        var spec=spec(p,path);
        return spec!=null&&(id(stack).equals(binding(p,path))||candidate(spec,stack));
    }
    // Modded players can replace FoodData in place without a login or clone event.
    static void track(ServerPlayer p){
        var food=p.getFoodData();
        var owner=OWNERS.get(food);
        if(owner==null||owner.get()!=p)OWNERS.put(food,new WeakReference<>(p));
    }
    public static void login(PlayerEvent.PlayerLoggedInEvent event){if(event.getEntity() instanceof ServerPlayer p)track(p);}
    private static ElixirSpec locked(ServerPlayer p){
        for(String path:PathRegistry.all().keySet()){
            String bound=binding(p,path);
            if(bound.isEmpty()||ElixirSpec.excluded(bound))continue;
            var spec=spec(p,path);if(spec!=null)return spec;
        }
        return null;
    }
    // Only this exact direct write can pass. Never open the food, potion or brew gates.
    private static final ThreadLocal<FoodData> intrinsic=new ThreadLocal<>();
    static void restoreIntrinsic(FoodData food,float amount){
        if(amount<=0||intrinsic.get()!=null)return;
        float target=Math.min(food.getFoodLevel(),food.getSaturationLevel()+amount);
        if(target<=food.getSaturationLevel())return;
        intrinsic.set(food);
        try{food.setSaturation(target);}finally{intrinsic.remove();}
    }
    public static boolean denyDirectSaturation(FoodData food){
        if(intrinsic.get()!=food)return denySaturation(food);
        intrinsic.remove();
        return false;
    }
    public static boolean denySaturation(FoodData data){
        var ref=OWNERS.get(data);ServerPlayer p=ref==null?null:ref.get();
        return p!=null&&GRANTING.get()!=p&&p.getFoodData()==data&&locked(p)!=null;
    }
    private static boolean restricted(ElixirSpec spec,MobEffectInstance effect){
        if(effect.getEffect().value().getCategory()!=MobEffectCategory.BENEFICIAL)return false;
        var holder=effect.getEffect();
        return holder.is(TagKey.create(Registries.MOB_EFFECT,ResourceLocation.parse(spec.restricted())))
            &&!holder.is(TagKey.create(Registries.MOB_EFFECT,ResourceLocation.parse(spec.protectedEffects())));
    }
    public static void applicable(MobEffectEvent.Applicable event){
        if(!(event.getEntity() instanceof ServerPlayer p)||GRANTING.get()==p)return;
        var spec=locked(p);
        if(spec!=null&&event.getEffectInstance()!=null&&restricted(spec,event.getEffectInstance()))
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }
    /** Returns true when the special repeatable payment replaces ordinary meditative payment. */
    public static boolean finished(ServerPlayer p,String path,TrainingXpSpec rates,ItemStack consumed){
        var awards=new java.util.ArrayList<io.github.heatwaveqc.tyr.progression.data.XpSourceRouting.Candidate>();
        boolean replaces=finished(p,path,rates,consumed,awards);
        io.github.heatwaveqc.tyr.progression.core.ProgressionApi.awardSourceBatch(
                p,"training:"+UUID.randomUUID(),awards);
        return replaces;
    }
    static boolean finished(ServerPlayer p,String path,TrainingXpSpec rates,ItemStack consumed,
            java.util.List<io.github.heatwaveqc.tyr.progression.data.XpSourceRouting.Candidate> awards){
        var spec=spec(p,path);if(spec==null||consumed.isEmpty()||ElixirSpec.excluded(id(consumed)))return false;
        String item=id(consumed),before=binding(p,path);
        String bound=ElixirSpec.nextBinding(before,item,candidate(spec,consumed));
        if(!bound.equals(item))return false;
        track(p);
        if(before.isEmpty()){
            store(p,path,bound);
            // Snapshot before selectively removing known revocable ordinary buffs.
            for(var instance:List.copyOf(p.getActiveEffects()))
                if(restricted(spec,instance))p.removeEffect(instance.getEffect());
            p.displayClientMessage(Component.literal("Elixir of Life bound: ").append(consumed.getHoverName()),false);
        }
        if(GRANTING.get()!=null)return !spec.stackMeditative();
        GRANTING.set(p);
        try{
            var food=p.getFoodData();
            food.setSaturation(Math.min(food.getFoodLevel(),food.getSaturationLevel()+spec.saturation()));
            for(var buff:spec.buffs()){
                BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse(buff.id())).ifPresent(holder->{
                    if(holder.value().getCategory()==MobEffectCategory.BENEFICIAL)
                        p.addEffect(new MobEffectInstance(holder,buff.ticks(),buff.amplifier()));
                });
            }
        }finally{GRANTING.remove();}
        awards.add(TrainingRewards.candidate(rates,"elixir",BigDecimal.valueOf(spec.fixedMxp()),true,null));
        return !spec.stackMeditative();
    }
    /** Explicit operator unbind ignores ordinary reset-on-path-reset policy;
     * it does not grant drinks, effects or XP, or delete existing native effects. */
    public static List<String> adminPaths(){
        return PathRegistry.all().values().stream().filter(tree->tree.skills().stream()
            .flatMap(skill->skill.effects().stream()).anyMatch(effect->effect.type().equals("personal_elixir")))
            .map(tree->tree.id()).sorted().toList();
    }
    public static String adminBinding(ServerPlayer p,String path){
        if(!adminPaths().contains(path))throw new IllegalArgumentException("Unknown personal elixir path");
        return binding(p,path);
    }
    public static boolean adminExclusive(ServerPlayer p,String path){
        return !adminBinding(p,path).isEmpty()&&!ElixirSpec.excluded(binding(p,path))&&spec(p,path)!=null;
    }
    public static void adminUnbind(ServerPlayer p,String path,String expected){
        if(p.getServer()==null||!p.getServer().isSameThread())throw new IllegalStateException("Server thread required");
        if(!adminBinding(p,path).equals(expected))throw new IllegalStateException("Elixir binding changed");
        if(!expected.isEmpty())store(p,path,"");
    }
    /** Explicit skill removal should follow the same configured binding-reset policy
     * only when the last owning skill is actually lost, not on arbitrary edits. */
    public static void adminSkillsChanged(ServerPlayer p,String path,
            io.github.heatwaveqc.tyr.progression.state.Track before,
            io.github.heatwaveqc.tyr.progression.state.Track after){
        var tree=PathRegistry.get(path);
        if(tree==null)return;
        var owners=tree.skills().stream().filter(skill->skill.effects().stream()
            .anyMatch(effect->effect.type().equals("personal_elixir"))).toList();
        if(owners.stream().anyMatch(skill->before.skillRank(skill.id())>0)
                &&owners.stream().noneMatch(skill->after.skillRank(skill.id())>0))
            resetPath(p,path);
    }
    public static void resetPath(ServerPlayer p,String path){
        var tree=PathRegistry.get(path);
        if(tree!=null&&tree.skills().stream().flatMap(s->s.effects().stream())
                .anyMatch(f->f.type().equals("personal_elixir")&&!ElixirSpec.read(f).reset()))return;
        if(!binding(p,path).isEmpty())store(p,path,"");
    }
}
