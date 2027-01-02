package io.github.heatwaveqc.tyr.progression.runtime;

import static io.github.heatwaveqc.tyr.progression.foundation.BotanicalEquipment.*;
import static io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect.*;

import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import io.github.heatwaveqc.tyr.progression.foundation.BotanicalNutrition;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Native Botania mana inventory and retained, slot-paid baubles. Only the selected
 * set's own event handlers see armor. No ordinary equipment or extra inventory slots. */
public final class BotanicalPowers {
    private static final String BASE="velrondevs.botania.";
    private static final String ROOT=IntrinsicFocus.ROOT+"botanical_";
    private static final Map<ServerPlayer,BlockPos> LAST_BLOCK=new WeakHashMap<>();
    private static final String MANA="botania:personal_mana";
    private static final Map<ItemStack,Double> SCALE=java.util.Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<ServerPlayer,Pulse> PULSES=new WeakHashMap<>();
    private record Pulse(int tick,double income,double allowance){}
    private static Object platform;
    private static boolean extra;
    private BotanicalPowers() {}

    @SuppressWarnings({"rawtypes","unchecked"})
    static void register(boolean addon) {
        try {
            var loader=BotanicalPowers.class.getClassLoader();
            Class<?> event=Class.forName(BASE+"api.mana.ManaItemsEvent",false,loader);
            if (!Event.class.isAssignableFrom(event)) return;
            platform=field(Class.forName(BASE+"xplat.XplatAbstractions",false,loader),"INSTANCE");
            if (platform==null) return;
            extra=addon;
            Consumer<Event> listener=BotanicalPowers::items;
            NeoForge.EVENT_BUS.addListener((Class)event,(Consumer)listener);
            NeoForge.EVENT_BUS.addListener(BotanicalPowers::commands);
            NeoForge.EVENT_BUS.addListener(BotanicalPowers::tick);
        } catch (ReflectiveOperationException | LinkageError absent) {
            ProgressionMod.LOGGER.error("Unable to bind Botania personal mana",absent);
        }
    }

    static boolean enabled(ServerPlayer p,String key) {
        return platform!=null && PathPowers.rank(p,"monk/botanical_"+key)>0;
    }

    private static Map<String,ItemStack> saved(ServerPlayer p) {
        return p.getData(ProgressionAttachments.BOTANICAL_ITEMS.get());
    }

    private static boolean owns(ServerPlayer p,ItemStack stack){
        var relic=call(platform,"findRelic",stack);
        return relic!=null&&Boolean.TRUE.equals(call(relic,"isRightPlayer",p));
    }

    private static String recipe(String key){
        return switch(key){
            case "aura_ring","aura_ring_greater","mana_ring_greater" -> "botania:"+key;
            case "aura_ring_greatest","mana_ring_greatest" -> "masterfulbotany:"+key+"_smithing";
            case "mana_ring_master" -> "extrabotany:"+key;
            default -> "";
        };
    }
    private static boolean unlocked(ServerPlayer p,String id){
        var holder=p.getServer().getAdvancements().get(ResourceLocation.parse(id));
        return holder!=null&&p.getAdvancements().getOrStartProgress(holder).isDone();
    }
    private static String previous(Map<String,ItemStack> items,String key){
        return switch(key){
            case "mana_ring_greater" -> "mana_ring";
            case "mana_ring_greatest" -> "mana_ring_greater";
            case "mana_ring_master" -> items.containsKey("mana_ring_greatest")?"mana_ring_greatest":"mana_ring_greater";
            default -> "";
        };
    }

    /** Ownership and creative checks must precede any permanent slot debit. */
    public static boolean accepts(ServerPlayer p,String skill,ItemStack hand) {
        if (!skill.startsWith(ROOT)) return true;
        if (platform==null) return false;
        String key=skill.substring(ROOT.length());
        var recipe=recipe(key);
        if(!recipe.isEmpty()&&p.serverLevel().getRecipeManager().byKey(ResourceLocation.parse(recipe)).isEmpty())return false;
        if(key.equals("fruit"))return owns(p,hand)&&unlocked(p,"botania:challenge/infinite_fruit");
        if(key.equals("mana_ring")&&(saved(p).containsKey("mana_ring_greater")||saved(p).containsKey("mana_ring_greatest")
                ||saved(p).containsKey("mana_ring_master")))return false;
        var source=previous(saved(p),key);
        if(!source.isEmpty()){
            var from=saved(p).get(source);
            if(from==null||from.isEmpty()||!enabled(p,source))return false;
            var relic=call(platform,"findRelic",hand);
            return relic==null||owns(p,hand);
        }
        if (STORAGE.contains(key)) {
            var holder=call(platform,"findManaItem",hand);
            return Boolean.FALSE.equals(staticCall(BASE+"common.item.ManaTabletItem","isStackCreative",hand))
                && number(call(holder,"getMaxMana"))>0 && number(call(holder,"getMana"))>=0;
        }
        if (key.equals("silent_eternity") || key.equals("core_of_the_void")) {
            Object relic=call(platform,"findRelic",hand);
            if (relic!=null && !Boolean.TRUE.equals(call(relic,"isRightPlayer",p))) return false;
            if (key.equals("silent_eternity") && relic==null) return false;
        }
        return true;
    }

    public static boolean remember(ServerPlayer p,String skill,String deed,ItemStack hand) {
        if (!skill.startsWith(ROOT)) return true;
        String key=skill.substring(ROOT.length());
        if (!STORAGE.contains(key) && !TICKING.contains(key) && !PASSIVES.contains(key) && !key.equals("fruit")) return true;
        var items=new HashMap<>(saved(p));
        String source=previous(items,key);
        if(source.isEmpty())items.put(key,hand.copyWithCount(1));
        else {
            boolean master=key.equals("mana_ring_master");
            if(!deed.equals(skill+(master?"_5":key.equals("mana_ring_greatest")?"_2":"_1")))return true;
            var from=items.remove(source);
            if(from==null)return false;
            var result=identity((master?"extrabotany:":key.endsWith("_greatest")?"masterfulbotany:":"botania:")+key);
            if(result.isEmpty())return false;
            long amount=balance(call(platform,"findManaItem",from),false);
            if(amount<0||amount>Integer.MAX_VALUE)return false;
            scale(p,result);
            var holder=call(platform,"findManaItem",result);
            if(balance(holder,false)!=0||balance(holder,true)<amount)return false;
            call(holder,"addMana",(int)amount);
            if(balance(holder,false)!=amount)return false;
            if(master){
                // Binding is the provider's own acquisition trigger for this relic.
                var relic=call(platform,"findRelic",result);
                if(relic==null||call(relic,"getSoulbindUUID")!=null)return false;
                call(relic,"tickBinding",p);
                if(!owns(p,result))return false;
            }
            items.put(key,result);
        }
        p.setData(ProgressionAttachments.BOTANICAL_ITEMS.get(),Map.copyOf(items));
        return true;
    }

    private static long balance(Object holder,boolean max){
        if(holder==null)return -1;
        Object amount=call(holder,max?"getRealMaxMana":"getRealMana");
        if(!(amount instanceof Number))amount=call(holder,max?"getMaxMana":"getMana");
        return amount instanceof Number n?n.longValue():-1;
    }
    private static void scale(ServerPlayer p,ItemStack stack){
        SCALE.put(stack,MagicSkillRuntime.capacity(p,MANA,1,12));
    }
    public static int capacity(ItemStack stack,int original){
        if(stack==null)return original;
        var factor=SCALE.get(stack);
        return factor==null?original:(int)Math.min(Integer.MAX_VALUE,Math.round(original*factor));
    }

    public static void storage(ServerPlayer p,Consumer<ItemStack> accept) {
        if (platform==null || !p.hasData(ProgressionAttachments.BOTANICAL_ITEMS.get())) return;
        var items=saved(p);
        for (String key:STORAGE) {
            var stack=items.get(key);
            if (stack==null || stack.isEmpty() || !enabled(p,key))continue;
            if(key.equals("mana_ring_master")&&(!owns(p,stack)||!unlocked(p,"extrabotany:main/panda_do_not_wear_rings")))continue;
            scale(p,stack);
            accept.accept(stack);
        }
    }

    @SuppressWarnings("unchecked")
    private static void items(Event e) {
        if (call(e,"getPlayer") instanceof ServerPlayer p && call(e,"getItems") instanceof List<?> nativeItems)
            storage(p,stack -> {
                if (nativeItems.stream().noneMatch(item -> item==stack)) ((List<ItemStack>)nativeItems).add(stack);
            });
    }

    private static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("botanical").then(Commands.literal("mana").executes(ctx -> {
            var p=ctx.getSource().getPlayerOrException();
            long[] amount={0,0};
            storage(p,stack -> {
                Object mana=call(platform,"findManaItem",stack);
                amount[0]=BotanicalNutrition.plus(amount[0],Math.max(0,balance(mana,false)));
                amount[1]=BotanicalNutrition.plus(amount[1],Math.max(0,balance(mana,true)));
            });
            p.displayClientMessage(Component.literal("Personal mana "+amount[0]+" / "+amount[1]),false);
            return 1;
        })));
    }

    public static ItemStack accessory(LivingEntity entity,String key) {
        if (!extra || !(entity instanceof ServerPlayer p) || !PASSIVES.contains(key) || !enabled(p,key))
            return ItemStack.EMPTY;
        return saved(p).getOrDefault(key,ItemStack.EMPTY);
    }

    public static ItemStack accessory(LivingEntity entity,Item item) {
        if (!extra) return ItemStack.EMPTY;
        var id=BuiltInRegistries.ITEM.getKey(item);
        return id.getNamespace().equals("extrabotany") ? accessory(entity,id.getPath()) : ItemStack.EMPTY;
    }

    public static void swing(ServerPlayer p) {
        if (!accessory(p,"feather_of_jingwei").isEmpty())
            staticCall("velrondevs.extrabotany.common.item.equipment.bauble.FeatherOfJingweiItem","trySpawnAuraFire",p);
    }

    public static boolean selected(Player player,Object item) {
        if (platform==null || !(player instanceof ServerPlayer p) || !(item instanceof Item armor)) return false;
        var id=BuiltInRegistries.ITEM.getKey(armor).toString();
        for (var entry:TRIGGERS.entrySet())
            if (entry.getValue().equals(id)) return enabled(p,entry.getKey());
        return false;
    }

    public static boolean proficiency(Player p) {
        return p instanceof ServerPlayer actor && enabled(actor,"manaweave");
    }

    public static double rate(ServerPlayer p,double current) {
        if (platform==null || current>=.48) return current;
        for (String name:HIGH_EFFICIENCY) if (enabled(p,name)) return discount(name,current);
        for (String name:List.of("pleiades","sanguine","elementium")) if (enabled(p,name)) return discount(name,current);
        return current;
    }

    // Generate only a native identity for the provider's own set checks. Never expose
    // the user's old helmet components or grant unearned Wills from a donated helmet.
    private static ItemStack identity(String id) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id))
            .map(Item::getDefaultInstance).orElse(ItemStack.EMPTY);
    }

    public static ItemStack armor(LivingEntity entity,EquipmentSlot slot,ItemStack real) {
        if (platform==null || !real.isEmpty() || !(entity instanceof ServerPlayer p)) return real;
        if (slot==EquipmentSlot.CHEST && extra) {
            for (String key:List.of("pleiades","sanguine"))
                if (enabled(p,key)) return identity(TRIGGERS.get(key));
        }
        if (slot!=EquipmentSlot.HEAD) return real;
        if (extra) for (String key:List.of("shadow_warrior","goblin_slayer"))
            if (enabled(p,key)) return identity(TRIGGERS.get(key));
        if (!enabled(p,"terrasteel")) return real;
        var helmet=identity(TRIGGERS.get("terrasteel"));
        for (String will:WILLS) if (enabled(p,"will_"+will)) {
            var token=identity("botania:ancient_will_"+will);
            var type=field(token.getItem(),"type");
            if (type!=null) call(helmet.getItem(),"addAncientWill",helmet,type);
        }
        return helmet;
    }

    private record Source(Object holder,long amount,long maximum){}
    private static boolean transfer(List<Source> sources,int delta){
        int left=Math.abs(delta);
        var paid=new ArrayList<Source>();
        for(var s:sources){
            long space=delta<0?s.amount():Math.max(0,s.maximum()-s.amount());
            int part=(int)Math.min(left,space);
            if(part==0)continue;
            int change=delta<0?-part:part;
            call(s.holder(),"addMana",change);
            paid.add(s);
            if(balance(s.holder(),false)!=s.amount()+change)break;
            left-=part;
            if(left==0)return true;
        }
        // Restore an unsuccessful debit before any nutrition is granted.
        if(delta<0)for(var s:paid){
            long current=balance(s.holder(),false);
            if(current>=0&&current<s.amount())call(s.holder(),"addMana",(int)(s.amount()-current));
        }
        return false;
    }
    private static List<Source> sources(ServerPlayer p){
        var sources=new ArrayList<Source>();
        storage(p,stack->{
            var holder=call(platform,"findManaItem",stack);
            long amount=balance(holder,false),max=balance(holder,true);
            if(amount>=0&&max>0)sources.add(new Source(holder,amount,max));
        });
        return sources;
    }
    private static void pulse(ServerPlayer p){
        int rate=enabled(p,"aura_ring_greatest")?50:enabled(p,"aura_ring_greater")?10:enabled(p,"aura_ring")?2:0;
        var prior=PULSES.remove(p);
        if(rate==0)return;
        if(prior==null||prior.tick()+10!=p.tickCount)prior=new Pulse(0,0,0);
        double ratePerPulse=MagicSkillRuntime.recovery(p,MANA,rate*.5,9);
        double income=prior.income()+ratePerPulse;
        int whole=(int)Math.floor(income+1e-9);
        var available=sources(p);
        if(available.isEmpty())return;
        if(whole>0)transfer(available,whole);
        double allowance=0;
        var fruit=saved(p).get("fruit");
        if(fruit!=null&&owns(p,fruit)&&!FeignDeath.active(p)&&p.isAlive()){
            var powers=ActiveEffects.type(p,"path_power/monk/botanical_fruit");
            if(!powers.isEmpty()){
                var food=p.getFoodData();
                var current=sources(p);
                long mana=0;
                for(var s:current)mana=BotanicalNutrition.plus(mana,s.amount());
                var bite=BotanicalNutrition.quote(prior.allowance(),ratePerPulse,
                    io.github.heatwaveqc.tyr.progression.data.MechanicalSpec.number(
                        powers.getFirst().effect().params(),"aura_budget",.8,0,.999999),mana,food.getFoodLevel(),food.getSaturationLevel());
                allowance=bite.remaining();
                if(bite.cost()>0&&transfer(current,-bite.cost())){
                    if(bite.food()>0)food.setFoodLevel(food.getFoodLevel()+bite.food());
                    ElixirRuntime.restoreIntrinsic(food,bite.saturation());
                }
            }
        }
        PULSES.put(p,new Pulse(p.tickCount,income-whole,allowance));
    }
    private static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NewbieMode.mayInitiate(p)
                || !PathPowers.active(p,IntrinsicFocus.MONK)) return;
        if(p.tickCount%10==0&&p.hasData(ProgressionAttachments.BOTANICAL_ITEMS.get()))pulse(p);
        if (p.tickCount%10==0 && enabled(p,"terrasteel")) {
            int food=p.getFoodData().getFoodLevel();
            if (food>0 && food<18 && p.isHurt() && p.tickCount%80==0) p.heal(1);
            call(staticCall(BASE+"api.mana.ManaItemHandler","instance"),"dispatchManaExact",
                identity(TRIGGERS.get("terrasteel")),p,10,true);
        }
        if (!extra) return;
        if (p.tickCount%100==0 && enabled(p,"shadow_warrior")) buff(p,"shadow_warrior","shadowiumTick");
        if (p.tickCount%60==0 && enabled(p,"goblin_slayer")) buff(p,"goblin_slayer","photoniumTick");
        if (!p.hasData(ProgressionAttachments.BOTANICAL_ITEMS.get())) return;
        for (var entry:saved(p).entrySet()) {
            String name=entry.getKey();
            var stack=entry.getValue();
            if (!TICKING.contains(name) || stack.isEmpty() || !enabled(p,name)) continue;
            call(stack.getItem(),"onWornTick",stack,p);
            if (name.equals("frost_star") && !p.blockPosition().equals(LAST_BLOCK.put(p,p.blockPosition())))
                call(stack.getItem(),"onChangedBlock",stack,p,p.serverLevel(),p.blockPosition());
        }
    }

    private static void buff(ServerPlayer p,String name,String method) {
        var helmet=identity(TRIGGERS.get(name));
        call(helmet.getItem(),method,helmet,p.level(),p,EquipmentSlot.HEAD.getIndex(),false);
    }
}
