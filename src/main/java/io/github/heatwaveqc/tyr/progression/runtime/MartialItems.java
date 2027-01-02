package io.github.heatwaveqc.tyr.progression.runtime;

import static io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect.*;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import io.github.heatwaveqc.tyr.progression.core.ExchangeCosts;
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
    private static final String PICK="angelsteel_pick", STAR="rm_morning_star";
    private static final List<String> BLADES=List.of("dm_sword","rm_sword","rm_katar",STAR);
    private static final List<String> ELEMENTS=List.of("zero_ring","ignition_ring","harvest_goddess_band","swiftwolf_rending_gale");
    private static final List<String> PIECES=List.of("boots","leggings","chestplate","helmet");
    private static final Map<String,String> ARCANA=Map.of("arcana_ring","ZERO","arcana_ignition","IGNITION",
            "arcana_harvest","HARVEST","arcana_swrg","SWRG");
    private static final ThreadLocal<Boolean> STRIKING=new ThreadLocal<>();
    private static final String NIGHTFALL="nightfalls_blade";
    private static final String AUGMENT="com.leclowndu93150.thaumaturge.content.infusion.InfusionRunicAugmentRecipe";
    private static final List<String> RUNES=List.of("runic_head","runic_chest","runic_legs","runic_feet");
    private static boolean projecte,aura,pastel;
    static void register(boolean exchange,boolean cascade,boolean ink){
        projecte=exchange;aura=cascade;pastel=ink;
        if(exchange||cascade||ink)NeoForge.EVENT_BUS.addListener(MartialItems::strike);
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
    public static boolean prepaid(ServerPlayer p,String skill,String slot){
        if(!skill.startsWith(ROOT+PE)||!p.hasData(ProgressionAttachments.MARTIAL_ITEMS.get()))return false;
        var track=p.getData(ProgressionAttachments.LEDGER.get()).get(IntrinsicFocus.MONK);
        return ExchangeCosts.prepaid(skill.substring((ROOT+PE).length()),slot,
            item->items(p).containsKey(PE+item)&&track.completed(ROOT+PE+item+"_1"));
    }
    private static boolean researched(ServerPlayer p){
        var research=staticCall("com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess","of",p);
        return research!=null&&Boolean.TRUE.equals(call(research,"hasCompleted",ResourceLocation.parse("thaumaturge:runic_shielding")));
    }
    private static int charge(ItemStack item){
        if(item==null||item.isEmpty())return 0;
        return staticCall(AUGMENT,"charge",item) instanceof Integer n&&n>0&&n<=120?n:0;
    }
    public static int runicBonus(ServerPlayer p){
        if(!p.hasData(ProgressionAttachments.MARTIAL_ITEMS.get()))return 0;
        int total=0;
        var saved=items(p);
        for(String key:RUNES)if(saved.containsKey(key)&&active(p,key))total+=charge(saved.get(key));
        if(total==0||!researched(p))return 0;
        for(var worn:p.getArmorSlots())if(!worn.isEmpty())return 0;
        // A projected Matter set occupies the same armor slots.
        if(projecte&&(active(p,PE+"dm")||active(p,PE+"rm")||active(p,PE+"gem")))return 0;
        return Math.round(.8F*total);
    }
    public static boolean fruit(net.minecraft.world.entity.player.Player owner){
        return aura&&owner instanceof ServerPlayer p&&active(p,"forbidden_fruit");
    }
    public static boolean accepts(ServerPlayer p,String id,ItemStack hand){
        if(!id.startsWith(ROOT))return true;
        var key=id.substring(ROOT.length());
        if(key.startsWith(PE)){
            if(!exchange(p))return false;
            var kind=key.substring(PE.length());
            if(kind.equals("void_ring")||kind.equals("gem_of_eternal_density"))return filtered(hand);
            if(kind.endsWith("_stone")||ELEMENTS.contains(kind)&&!kind.equals("zero_ring"))return account(p)!=null;
            if(BLADES.contains(key.substring(PE.length())))return read(hand,"CHARGE") instanceof Number n&&n.intValue()>0;
        }
        if(RUNES.contains(key)){
            return hand.getItem() instanceof net.minecraft.world.item.ArmorItem armor
                &&key.equals("runic_"+armor.getEquipmentSlot().getName())
                &&charge(hand)>0&&researched(p);
        }
        if(key.equals(NIGHTFALL)){
            if(!pastel||!PastelPowers.accepts(p,id))return false;
            var effects=staticCall("earth.terrarium.pastel.api.energy.InkPoweredStatusEffectInstance","getEffects",hand);
            return effects instanceof List<?> loaded&&!loaded.isEmpty();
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
        if(!key.startsWith(PE)&&!color(key)&&!key.equals(PAIR)&&!key.equals(PICK)&&!key.equals(NIGHTFALL)&&!RUNES.contains(key))return;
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
        retained.put(key.startsWith(PE)
            ?PE+BuiltInRegistries.ITEM.getKey(hand.getItem()).getPath():key,stack);
        p.setData(ProgressionAttachments.MARTIAL_ITEMS.get(),Map.copyOf(retained));
    }

    // Project only the offered distinct mining gifts. Efficiency and Fortune already have their own routes.
    static int miningGift(ServerPlayer player,String tool){
        if(!player.hasData(ProgressionAttachments.MARTIAL_ITEMS.get()))return 0;
        if(tool.equals("aura:angelsteel_pickaxe_12")&&aura){
            var pick=items(player).get(PICK);
            if(pick!=null&&staticCall("pixlepix.auracascade.item.AngelsteelToolHelper","getBuffs",pick) instanceof int[] buffs
                    &&buffs.length==4&&Arrays.stream(buffs).allMatch(b->b>=0&&b<=22)&&Arrays.stream(buffs).sum()<=22)
                return buffs[2]*23+buffs[3];
        }else if(tool.equals("projecte:rm_morning_star")&&exchange(player)){
            var star=items(player).get(PE+STAR);
            if(star!=null&&read(star,"CHARGE") instanceof Integer charge&&charge>=1&&charge<=4)return charge;
        }
        return 0;
    }
    static float giftedSpeed(ItemStack tool,net.minecraft.world.level.block.state.BlockState state,int gift){
        if(tool.isEmpty()||!tool.isCorrectToolForDrops(state))return 0;
        if(tool.is(BuiltInRegistries.ITEM.get(ResourceLocation.parse("aura:angelsteel_pickaxe_12")))){
            int[] buffs={0,0,gift/23,gift%23};
            float base=tool.getDestroySpeed(state);
            net.minecraft.world.item.component.CustomData.update(DataComponents.CUSTOM_DATA,tool,t->t.putIntArray("angelbuffs",buffs));
            return base+.8F*(tool.getDestroySpeed(state)-base);
        }
        if(!set(tool,"CHARGE",gift))return 0;
        float nativeSpeed=tool.getDestroySpeed(state);
        // The exceptional matter-block floor belongs exclusively to the five-removal family.
        return nativeSpeed>=1200000?0:nativeSpeed;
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
    public static Map<?,?> pairLevels(LivingEntity owner,Map<?,?> physical){
        var tool=paired(owner,owner.getMainHandItem());
        if(tool.isEmpty())return physical;
        var levels=staticCall(LOGIC,"levels",tool,owner.level().registryAccess());
        return levels instanceof Map<?,?> map?map:physical;
    }
    private static void strike(LivingDamageEvent.Post event){
        var source=event.getSource();
        if(STRIKING.get()!=null||event.getNewDamage()<=0||!source.is(DamageTypes.PLAYER_ATTACK)
                ||!(source.getEntity() instanceof ServerPlayer p)||source.getDirectEntity()!=p
                ||!p.getMainHandItem().isEmpty()||!p.hasData(ProgressionAttachments.MARTIAL_ITEMS.get()))return;
        for(var e:items(p).entrySet()){
            var key=e.getKey();
            boolean blade=key.startsWith(PE)&&BLADES.contains(key.substring(PE.length()));
            boolean ink=pastel&&key.equals(NIGHTFALL);
            if(!(blade||color(key)||ink)||!active(p,key)||blade&&!exchange(p))continue;
            if(ink&&!PastelPowers.accepts(p,ROOT+key))continue;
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
        for(String kind:List.of("void_ring","gem_of_eternal_density","black_hole_band")){
            var item=saved.get(PE+kind);
            if(item==null||!active(p,PE+kind))continue;
            if(!kind.equals("black_hole_band")&&!filtered(item))break;
            if(!kind.equals("gem_of_eternal_density")&&ActiveEffects.has(p,"magnet"))break;
            if(set(item,"ACTIVE",true))item.inventoryTick(p.level(),p,40,false);
            break;
        }
        for(String kind:ELEMENTS){
            var item=saved.get(PE+kind);
            if(item==null||!active(p,PE+kind))continue;
            if(!kind.equals("zero_ring")&&!fuel(p,item))break;
            if(kind.equals("swiftwolf_rending_gale")){
                var shield=constant("moze_intel.projecte.gameObjs.items.rings.SWRG$SWRGMode","SHIELD");
                if(!set(item,"SWRG_MODE",shield))break;
            }else if(!set(item,"ACTIVE",true))break;
            item.inventoryTick(p.level(),p,40,false);
            break;
        }
        var ring=saved.get(PE+"arcana_ring");
        if(ring!=null)for(var mode:ARCANA.entrySet())if(active(p,PE+mode.getKey())){
            Object color=constant("moze_intel.projecte.gameObjs.items.rings.Arcana$ArcanaMode",mode.getValue());
            if(set(ring,"ARCANA_MODE",color)&&set(ring,"ACTIVE",true))ring.inventoryTick(p.level(),p,0,false);
            break;
        }
        if(active(p,PE+"gem")&&exchange(p)){
            for(var worn:p.getArmorSlots())if(!worn.isEmpty())return;
            for(String piece:PIECES)if(!saved.containsKey(PE+"gem_"+piece))return;
            saved.get(PE+"gem_chestplate").inventoryTick(p.level(),p,38,false);
            if(!active(p,PE+"arcana_swrg")&&!active(p,PE+"swiftwolf_rending_gale"))saved.get(PE+"gem_leggings").inventoryTick(p.level(),p,37,false);
            // An inactive physical helmet clears night vision. Never remove a separate effect.
            var helmet=saved.get(PE+"gem_helmet");
            if(Boolean.TRUE.equals(read(helmet,"NIGHT_VISION")))helmet.inventoryTick(p.level(),p,39,false);
            else if(p.isHurt()&&Boolean.TRUE.equals(staticCall("moze_intel.projecte.utils.PlayerHelper","checkHealCooldown",p)))p.heal(2);
            return;
        }
        if(!p.isHurt()&&!p.getFoodData().needsFood())return;
        boolean life=saved.containsKey(PE+"life_stone")&&active(p,PE+"life_stone");
        boolean body=life||saved.containsKey(PE+"body_stone")&&active(p,PE+"body_stone");
        boolean soul=life||saved.containsKey(PE+"soul_stone")&&active(p,PE+"soul_stone");
        if(body||soul)recover(p,body,soul);
    }
    // Native hasEmc accepts a positive stored balance or refills 64. Only fund the real
    // item from its owner's account. Native code still removes fractional costs.
    private static boolean fuel(ServerPlayer p,ItemStack item){
        var account=account(p);
        if(account==null||component("STORED_EMC")==null)return false;
        if(read(item,"STORED_EMC") instanceof Long stored&&stored>0)return true;
        if(!(call(account,"getEmc") instanceof BigInteger before)||before.compareTo(BigInteger.valueOf(64))<0)return false;
        return debit(p,account,before.subtract(BigInteger.valueOf(64)))&&set(item,"STORED_EMC",64L);
    }
    private static boolean debit(ServerPlayer p,Object account,BigInteger next){
        call(account,"setEmc",next);
        if(!next.equals(call(account,"getEmc")))return false;
        call(account,"syncEmc",p);
        return true;
    }
    private static void recover(ServerPlayer p,boolean body,boolean soul){
        var account=account(p);
        if(account==null||!(call(account,"getEmc") instanceof BigInteger before)
                ||before.compareTo(BigInteger.valueOf(body&&soul?128:64))<0)return;
        String helper="moze_intel.projecte.utils.PlayerHelper";
        boolean feed=body&&Boolean.TRUE.equals(staticCall(helper,"checkFeedCooldown",p));
        boolean heal=soul&&Boolean.TRUE.equals(staticCall(helper,"checkHealCooldown",p));
        var next=ExchangeCosts.remaining(before,feed,heal,body&&soul);
        if(next.equals(before)||!debit(p,account,next))return;
        if(feed){
            p.getFoodData().eat(2,10F);
            p.gameEvent(net.minecraft.world.level.gameevent.GameEvent.EAT);
        }
        if(heal)p.heal(2);
    }
}
