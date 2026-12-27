package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.core.Signal;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import io.github.heatwaveqc.tyr.progression.foundation.NativeAttackScope;
import io.github.heatwaveqc.tyr.progression.foundation.SoulHarvestPolicy;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.fml.ModList;
import java.util.HashMap;
import java.util.function.Supplier;

/** Authorize existing native soul-harvest mechanics without changing the attacker's equipment. */
public final class SoulHarvestRuntime {
    private SoulHarvestRuntime(){}
    private static final NativeAttackScope ATTACK=new NativeAttackScope();
    public static final String COLLECTION="tyr_progression:malum_spirit_collection", CRYSTAL="tyr_progression:eidolon_crystal_five";
    public static boolean supported(String mod,String version){
        return ModList.get().getModContainerById(mod).filter(c->version.equals(c.getModInfo().getVersion().toString())).isPresent();
    }
    static boolean actor(ServerPlayer p){
        return p!=null&&p.isAlive()&&p.getServer()!=null&&p.getServer().isSameThread()&&
            !(p instanceof FakePlayer)&&!p.isCreative()&&!p.isSpectator()&&!NewbieMode.isNewbie(p)&&
            p.getServer().getPlayerList().getPlayer(p.getUUID())==p;
    }
    static boolean victim(ServerPlayer p,LivingEntity v){
        return v!=p&&!(v instanceof Player)&&v.level()==p.level()&&!p.isAlliedTo(v)&&
            !(v instanceof OwnableEntity owned&&owned.getOwnerUUID()!=null);
    }
    public static boolean knife(LivingEntity victim,DamageSource source){
        if(!(source.getEntity() instanceof ServerPlayer p)||!Selectors.directFist(p,source)
                ||!actor(p)||!victim(p,victim)||!supported("occultism","1.227.0"))return false;
        var weapon=source.getWeaponItem();
        return (weapon==null||weapon.isEmpty())&&ActiveEffects.has(p,"iesnium_butcher");
    }

    public static ItemStack lostSoulWeapon(ItemStack original,LivingEntity victim,DamageSource source){
        if(original!=null&&!original.isEmpty()||!(source.getEntity() instanceof ServerPlayer p)
                ||!actor(p)||!victim(p,victim)||!Selectors.directFist(p,source)||!supported("forbidden_arcanus","2.6.1"))return original;
        int level=ActiveEffects.type(p,"soul_looting").stream().mapToInt(EffectRuntime.Active::rank).max().orElse(0);
        if(level<1)return original;
        var holder=p.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
            .getHolder(ResourceLocation.parse("forbidden_arcanus:soul_looting"));
        if(holder.isEmpty())return original;
        var context=new ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD);
        context.enchant(holder.get(),Math.min(3,level));
        return context;
    }

    public static boolean allowed(String type,LivingEntity victim,DamageSource source){
        // Existing native hooks each reach their admission predicate exactly once.
        // They independently roll only if the original native predicate failed.
        if(source.getEntity() instanceof net.minecraft.world.entity.Mob servant){
            if(!SoulHarvestPolicy.MALUM.equals(type)&&!SoulHarvestPolicy.EIDOLON.equals(type))return false;
            double chance=io.github.heatwaveqc.tyr.progression.runtime.forms.LichServantEffects.harvestChance(servant,victim);
            return chance>0&&SoulHarvestPolicy.servantRoll(chance,servant.getRandom().nextDouble());
        }
        if(!(source.getEntity() instanceof ServerPlayer p)||!actor(p)||!victim(p,victim))return false;
        boolean fist=Selectors.directFist(p,source);
        String spell=ATTACK.kind(p,victim,source);
        return ActiveEffects.type(p,type).stream().anyMatch(a->a.rank()>0&&SoulHarvestPolicy.matches(a.effect().params(),fist,spell));
    }
    /** Once per death, outside loot-table rerolls. The native item owns the roll and drop.
     * Never invoke its separate chicken attack or its equipped-weapon head modifiers. */
    static void arthana(LivingDropsEvent event){
        var victim=event.getEntity();
        if(event.isCanceled()||!(event.getSource().getEntity() instanceof ServerPlayer player)
            ||!victim.isDeadOrDying()||!victim.getType().is(EntityTypeTags.UNDEAD)
            ||victim instanceof net.minecraft.world.entity.animal.Chicken
            ||!allowed(SoulHarvestPolicy.ARTHANA,victim,event.getSource()))return;
        if(ModList.get().getModContainerById("witchery")
            .filter(mod->SoulHarvestPolicy.arthanaSupported(mod.getModInfo().getVersion().toString())).isEmpty())return;
        BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("witchery:arthana"))
            .ifPresent(item->item.hurtEnemy(new ItemStack(item),victim,player));
    }
    public static boolean goetyHurt(Object spell,LivingEntity caster,ServerLevel level,ItemStack wand,
                                    LivingEntity victim,DamageSource source,Supplier<Boolean> original){
        String id=spell==null?null:SoulHarvestPolicy.nativeSpell(spell.getClass().getName());
        boolean valid=id!=null&&caster instanceof ServerPlayer p&&actor(p)&&victim(p,victim)&&
            level==p.level()&&source.getEntity()==p&&source.getDirectEntity()==p&&!wand.isEmpty()&&
            supported("goety","3.2.3")&&MxpReflect.call(wand.getItem(),"getSpell",wand)==spell;
        // Unverified nested calls shadow the outer scope rather than borrowing it.
        return ATTACK.around(valid?id:"",valid?caster:null,victim,source,original);
    }
    private static boolean pending(ServerPlayer p,String path,String signal){
        if(!TrainingRewards.eligible(p,path))return false;
        var def=PathRegistry.get(path);
        if(def==null)return false;
        var track=ProgressionApi.track(p,path);
        return def.milestones().stream().anyMatch(m->!track.completed(m.id())&&
            m.criteria().stream().anyMatch(c->"external".equals(c.event())&&signal.equals(c.selector())));
    }
    private static void deed(ServerPlayer p,String signal){
        if(actor(p))ProgressionApi.recordFiltered(p,Signal.external(signal),path->pending(p,path.id(),signal));
    }
    // Lich retains its separate inventory proof. Monk uses confirmed deliveries only.
    public static void playerTick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer p)||p.tickCount%20!=0||!actor(p)||
            !supported("malum","1.8.2")||PathRegistry.all().keySet().stream()
                .noneMatch(path->!MonkTraining.PATH.equals(path)&&pending(p,path,COLLECTION)))return;
        var counts=new HashMap<String,Integer>();
        var inv=p.getInventory();
        for(int i=0;i<inv.getContainerSize();i++){
            ItemStack stack=inv.getItem(i);
            if(stack.isEmpty())continue;
            String id=BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            if(SoulHarvestPolicy.SPIRITS.contains(id))counts.merge(id,Math.min(5,stack.getCount()),(a,b)->Math.min(5,a+b));
        }
        if(SoulHarvestPolicy.collection(counts))ProgressionApi.recordFiltered(p,Signal.external(COLLECTION),
            path->!MonkTraining.PATH.equals(path.id())&&pending(p,path.id(),COLLECTION));
    }
    public static void crystalDeed(ServerPlayer p){if(supported("eidolon_repraised","0.5.0.8"))deed(p,CRYSTAL);}
}
