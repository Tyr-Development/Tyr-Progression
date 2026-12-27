package io.github.heatwaveqc.tyr.progression.runtime;

import static io.github.heatwaveqc.tyr.progression.foundation.BotanicalEquipment.*;
import static io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect.*;

import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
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

    /** Ownership and creative checks must precede any permanent slot debit. */
    public static boolean accepts(ServerPlayer p,String skill,ItemStack hand) {
        if (!skill.startsWith(ROOT)) return true;
        if (platform==null) return false;
        String key=skill.substring(ROOT.length());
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

    public static void remember(ServerPlayer p,String skill,ItemStack hand) {
        if (!skill.startsWith(ROOT)) return;
        String key=skill.substring(ROOT.length());
        if (!STORAGE.contains(key) && !TICKING.contains(key) && !PASSIVES.contains(key)) return;
        var items=new HashMap<>(saved(p));
        items.put(key,hand.copyWithCount(1));
        p.setData(ProgressionAttachments.BOTANICAL_ITEMS.get(),Map.copyOf(items));
    }

    public static void storage(ServerPlayer p,Consumer<ItemStack> accept) {
        if (platform==null || !p.hasData(ProgressionAttachments.BOTANICAL_ITEMS.get())) return;
        var items=saved(p);
        for (String key:STORAGE) {
            var stack=items.get(key);
            if (stack!=null && !stack.isEmpty() && enabled(p,key)) accept.accept(stack);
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
                amount[0]+=(long)number(call(mana,"getMana"));
                amount[1]+=(long)number(call(mana,"getMaxMana"));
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

    private static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NewbieMode.mayInitiate(p)
                || !PathPowers.active(p,IntrinsicFocus.MONK)) return;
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
