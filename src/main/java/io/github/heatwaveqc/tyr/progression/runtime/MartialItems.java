package io.github.heatwaveqc.tyr.progression.runtime;

import static io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect.*;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import java.math.BigInteger;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Only retained, personally sacrificed implements may enter these native callbacks. */
public final class MartialItems {
    private MartialItems(){}
    private static final String ROOT=IntrinsicFocus.ROOT, PE="exchange_", AURA="angelsteel_", PAIR="kaleidoscopic";
    private static final String LOGIC="pixlepix.auracascade.block.entity.KaleidoscopicEnchanterLogic";
    private static final String COMPONENTS="moze_intel.projecte.gameObjs.registries.PEDataComponentTypes";
    private static final List<String> COLORS=List.of("orange","red","yellow","green","blue","violet");
    private static final List<String> BLADES=List.of("dm_sword","rm_sword","rm_katar");
    private static final List<String> PIECES=List.of("boots","leggings","chestplate","helmet");
    private static final Map<String,String> ARCANA=Map.of("arcana_ring","ZERO","arcana_ignition","IGNITION",
            "arcana_harvest","HARVEST","arcana_swrg","SWRG");
    private static final ThreadLocal<Boolean> STRIKING=new ThreadLocal<>();
    private static boolean projecte,aura;
    static void register(boolean exchange,boolean cascade){
        projecte=exchange;aura=cascade;
        if(exchange||cascade)NeoForge.EVENT_BUS.addListener(MartialItems::strike);
        if(exchange)NeoForge.EVENT_BUS.addListener(MartialItems::tick);
    }

    private static Object constant(String type,String key){
        try{return field(Class.forName(type),key);}
        catch(ClassNotFoundException|LinkageError absent){return null;}
    }
    @SuppressWarnings("unchecked")
    private static DataComponentType<Object> component(String id){
        Object value=constant(COMPONENTS,id);
        return value instanceof Supplier<?> s && s.get() instanceof DataComponentType<?> type
                ?(DataComponentType<Object>)type:null;
    }
    private static Object read(ItemStack stack,String key){
        var type=component(key);
        return type==null?null:stack.get(type);
    }
    private static boolean set(ItemStack stack,String key,Object value){
        var type=component(key);
        if(type==null||value==null)return false;
        stack.set(type,value);return true;
    }
    private static boolean earned(ServerPlayer p,String key){
        var a=p.getServer().getAdvancements().get(ResourceLocation.parse("projecte:"+key));
        return a!=null&&p.getAdvancements().getOrStartProgress(a).isDone();
    }
    private static boolean exchange(ServerPlayer p){
        return projecte&&p.getData(ProgressionAttachments.LEDGER.get()).get(IntrinsicFocus.MONK)
            .completed(ROOT+"grand_master_of_flowers")&&earned(p,"philosophers_stone");
    }
    private static Object account(ServerPlayer p){
        if(!exchange(p)||!(earned(p,"transmutation_table")||earned(p,"transmutation_tablet")))return null;
        var cap=constant("moze_intel.projecte.api.capabilities.PECapabilities","KNOWLEDGE_CAPABILITY");
        return cap==null?null:call(p,"getCapability",cap);
    }
    private static boolean filtered(ItemStack stack){
        var filter=read(stack,"GEM_DATA");
        return filter!=null&&Boolean.TRUE.equals(call(filter,"isWhitelist"))&&call(filter,"whitelist") instanceof Set<?> set&&!set.isEmpty();
    }
    private static boolean color(String key){
        return key.startsWith(AURA)&&COLORS.contains(key.substring(AURA.length()));
    }
    private static boolean active(ServerPlayer p,String key){return PathPowers.rank(p,"monk/"+key)>0;}
    private static Map<String,ItemStack> items(ServerPlayer p){return p.getData(ProgressionAttachments.MARTIAL_ITEMS.get());}
    public static boolean accepts(ServerPlayer p,String id,ItemStack hand){
        if(!id.startsWith(ROOT))return true;
        var key=id.substring(ROOT.length());
        if(key.startsWith(PE)){
            if(!exchange(p))return false;
            if(key.equals(PE+"void_ring"))return filtered(hand);
            if(key.equals(PE+"life_stone"))return account(p)!=null;
            if(BLADES.contains(key.substring(PE.length())))return read(hand,"CHARGE") instanceof Number n&&n.intValue()>0;
        }
        if(color(key)){
            if(!aura||!BuiltInRegistries.ITEM.getKey(hand.getItem()).toString().matches("aura:angelsteel_sword_([1-9]|1[012])"))return false;
            var selected=call(hand.getItem(),"swordAura",hand);
            return selected instanceof Optional<?> opt&&opt.isPresent()&&key.equals(AURA+call(opt.get(),"id"));
        }
        if(key.equals(PAIR)){
            if(!aura||!Boolean.TRUE.equals(staticCall(LOGIC,"isValidTarget",hand)))return false;
            var levels=staticCall(LOGIC,"levels",hand,p.level().registryAccess());
            return levels instanceof Map<?,?> map&&map.values().stream()
                .filter(v->v instanceof Number n&&n.intValue()>0&&n.intValue()<=8).count()>=2
                &&map.values().stream().noneMatch(v->v instanceof Number n&&n.intValue()>8);
        }
        return true;
    }
    public static void remember(ServerPlayer p,String id,ItemStack hand){
        if(!id.startsWith(ROOT))return;
        var key=id.substring(ROOT.length());
        if(!key.startsWith(PE)&&!color(key)&&!key.equals(PAIR))return;
        var retained=new HashMap<>(items(p));
        var stack=hand.copyWithCount(1);
        if(key.equals(PAIR)){
            stack=hand.getItem().getDefaultInstance();
            for(var e:hand.getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY).entrySet()){
                var location=e.getKey().unwrapKey().orElseThrow().location();
                if(location.getNamespace().equals("aura")&&location.getPath().startsWith("kaleidoscopic_"))
                    stack.enchant(e.getKey(),Math.round(e.getIntValue()*.8F));
            }
        }
        retained.put(BuiltInRegistries.ITEM.getKey(hand.getItem()).getNamespace().equals("projecte")
            ?PE+BuiltInRegistries.ITEM.getKey(hand.getItem()).getPath():key,stack);
        p.setData(ProgressionAttachments.MARTIAL_ITEMS.get(),Map.copyOf(retained));
    }

    /** Only the provider's damage reducer sees this set, with its own damage-type checks. */
    public static Iterable<ItemStack> armor(LivingEntity owner,Iterable<ItemStack> equipped){
        if(!(owner instanceof ServerPlayer p)||!projecte||!p.hasData(ProgressionAttachments.MARTIAL_ITEMS.get()))return equipped;
        for(var item:equipped)if(!item.isEmpty())return equipped;
        for(String tier:List.of("gem","rm","dm"))if(active(p,PE+tier)&&exchange(p)){
            var set=new ArrayList<ItemStack>();
            for(var part:PIECES){
                var item=items(p).get(PE+tier+"_"+part);
                if(item==null||item.isEmpty())return equipped;
                set.add(item);
            }
            return set;
        }
        return equipped;
    }
    public static ItemStack paired(LivingEntity owner,ItemStack physical){
        return aura&&physical.isEmpty()&&owner instanceof ServerPlayer p&&active(p,PAIR)
            ?items(p).getOrDefault(PAIR,physical).copy():physical;
    }
    private static void strike(LivingDamageEvent.Post event){
        var source=event.getSource();
        if(STRIKING.get()!=null||event.getNewDamage()<=0||!source.is(DamageTypes.PLAYER_ATTACK)
                ||!(source.getEntity() instanceof ServerPlayer p)||source.getDirectEntity()!=p
                ||!p.getMainHandItem().isEmpty()||!p.hasData(ProgressionAttachments.MARTIAL_ITEMS.get()))return;
        for(var e:items(p).entrySet()){
            var key=e.getKey();
            boolean blade=key.startsWith(PE)&&BLADES.contains(key.substring(PE.length()));
            if(!(blade||color(key))||!active(p,key)||blade&&!exchange(p))continue;
            STRIKING.set(true);
            try{e.getValue().getItem().hurtEnemy(e.getValue(),event.getEntity(),p);}
            finally{STRIKING.remove();}
            return;
        }
    }
    private static void tick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer p)||!p.hasData(ProgressionAttachments.MARTIAL_ITEMS.get())
                ||!p.isAlive()||p.isCreative()||p.isSpectator()||!exchange(p)||FeignDeath.active(p))return;
        var saved=items(p);
        var repair=saved.get(PE+"repair_talisman");
        if(repair!=null&&active(p,PE+"repair_talisman"))repair.inventoryTick(p.level(),p,0,false);
        var voidRing=saved.get(PE+"void_ring");
        if(voidRing!=null&&active(p,PE+"void_ring")&&filtered(voidRing)&&!ActiveEffects.has(p,"magnet")
                &&set(voidRing,"ACTIVE",true))voidRing.inventoryTick(p.level(),p,0,false);
        var ring=saved.get(PE+"arcana_ring");
        if(ring!=null)for(var mode:ARCANA.entrySet())if(active(p,PE+mode.getKey())){
            Object color=constant("moze_intel.projecte.gameObjs.items.rings.Arcana$ArcanaMode",mode.getValue());
            if(set(ring,"ARCANA_MODE",color)&&set(ring,"ACTIVE",true))ring.inventoryTick(p.level(),p,0,false);
            break;
        }
        if(saved.containsKey(PE+"life_stone")&&active(p,PE+"life_stone")&&(p.isHurt()||p.getFoodData().needsFood()))
            life(p);
    }
    // Native Life Stone admits with 128 EMC, then charges 64 separately for each due recovery.
    private static void life(ServerPlayer p){
        var account=account(p);
        if(account==null||!(call(account,"getEmc") instanceof BigInteger before)
                ||before.compareTo(BigInteger.valueOf(128))<0)return;
        String helper="moze_intel.projecte.utils.PlayerHelper";
        boolean feed=Boolean.TRUE.equals(staticCall(helper,"checkFeedCooldown",p));
        boolean heal=Boolean.TRUE.equals(staticCall(helper,"checkHealCooldown",p));
        if(!feed&&!heal)return;
        var next=before.subtract(BigInteger.valueOf(feed&&heal?128:64));
        call(account,"setEmc",next);
        if(!next.equals(call(account,"getEmc")))return;
        call(account,"syncEmc",p);
        if(feed)p.getFoodData().eat(2,10F);
        if(heal)p.heal(2);
    }
}
