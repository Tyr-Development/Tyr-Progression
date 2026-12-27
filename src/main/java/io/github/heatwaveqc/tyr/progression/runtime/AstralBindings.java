package io.github.heatwaveqc.tyr.progression.runtime;

import static io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect.*;

import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import io.github.heatwaveqc.tyr.progression.foundation.AstralRoles;
import io.github.heatwaveqc.tyr.progression.foundation.IntrinsicCasting;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Astral 2.0.3.59 declares version 2.0.3. Keep real, mutable native components on
 * role identities accessible only to the source provider and its effect and drain scans. */
public final class AstralBindings implements IntrinsicCasting.Adapter<ServerPlayer> {
    private static final String BASE="hellfirepvp.astralsorcery.common.";
    private static final String TYPE=BASE+"lumen.binding.LumenBindingType";
    private static final String CAPACITY=IntrinsicFocus.ROOT+"lumen_capacity";
    private static final String SWORD=IntrinsicFocus.ROOT+"celestial_strike";
    private static final String PRISM=IntrinsicFocus.ROOT+"resplendent_prism";
    private static final String MARK="tyr_intrinsic_lumen";
    private static final Map<EquipmentSlot,String> SLOTS=Map.of(EquipmentSlot.HEAD,"helmet",
        EquipmentSlot.CHEST,"chestplate",EquipmentSlot.LEGS,"leggings",EquipmentSlot.FEET,"boots",
        EquipmentSlot.MAINHAND,"hand");
    private record Charge(int start,int duration) {}
    private static final Map<ServerPlayer,Charge> CHARGING=new WeakHashMap<>();
    private static final Map<ServerPlayer,List<ItemStack>> ACTIVE=new WeakHashMap<>();
    private static final ThreadLocal<Boolean> READING_PRISM=new ThreadLocal<>();
    private static Supplier<?> source;
    private static Object empty;
    private AstralBindings() {}

    /** Exposes the native provider's protected update without an optional binary dependency. */
    public interface Refresh { void tyr$refreshLumen(ServerPlayer player); }

    static void register(List<IntrinsicCasting.Adapter<ServerPlayer>> adapters) {
        adapters.add(new AstralBindings());
        NeoForge.EVENT_BUS.addListener(AstralBindings::resolve);
        NeoForge.EVENT_BUS.addListener(AstralBindings::commands);
        NeoForge.EVENT_BUS.addListener(AstralBindings::tick);
    }

    // Defer native registry lookups until every optional provider has initialized.
    private static void resolve(ServerAboutToStartEvent event) {
        try {
            var loader=AstralBindings.class.getClassLoader();
            var sources=Class.forName(BASE+"lib.PerksAS$Sources",false,loader);
            var stored=Class.forName(BASE+"component.StoredLumenComponent",false,loader);
            empty=stored.getField("EMPTY").get(null);
            source=(Supplier<?>)sources.getField("LUMEN_BINDING").get(null);
        } catch (ReflectiveOperationException | LinkageError failure) {
            ProgressionMod.LOGGER.error("Astral Lumen binding API unavailable",failure);
        }
    }

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath("astralsorcery",name);
    }

    private static Object component(ItemStack stack,String name) {
        var type=BuiltInRegistries.DATA_COMPONENT_TYPE.getOptional(id(name));
        return type.isEmpty() ? null : stack.get(type.get());
    }

    private static Object progress(ServerPlayer p) {
        return staticCall(BASE+"research.ResearchManager","getProgress",p,LogicalSide.SERVER);
    }

    private static int tier(Object progress) {
        if (!Boolean.TRUE.equals(call(progress,"isValid")) || !(call(progress,"getTierReached") instanceof Enum<?> tier)) return 0;
        return switch (tier.name()) {
            case "RESONANCE" -> 1;
            case "LUMINANCE" -> 2;
            case "RADIANCE" -> 3;
            default -> 0;
        };
    }

    public static boolean accepts(ServerPlayer p,String skill,ItemStack hand) {
        if (!CAPACITY.equals(skill) && !SWORD.equals(skill) && !PRISM.equals(skill)) return true;
        if (source==null || !(source.get() instanceof Refresh) || tier(progress(p))<(CAPACITY.equals(skill)?1:2)) {
            p.displayClientMessage(Component.literal("Advance your Astral research before offering this."),true);
            return false;
        }
        if (!PRISM.equals(skill) || Boolean.FALSE.equals(call(component(hand,"enchantment_modifiers"),"isEmpty"))) return true;
        p.displayClientMessage(Component.literal("This prism has no enchantment modifiers."),true);
        return false;
    }

    private static Map<String,ItemStack> saved(ServerPlayer p) {
        return p.getData(ProgressionAttachments.ASTRAL_BINDINGS.get());
    }

    private static boolean hasData(ServerPlayer p) {
        return source!=null && p.hasData(ProgressionAttachments.ASTRAL_BINDINGS.get());
    }

    private static void save(ServerPlayer p,String key,ItemStack item) {
        var map=new HashMap<>(saved(p));
        if (item.isEmpty()) map.remove(key); else map.put(key,item);
        p.setData(ProgressionAttachments.ASTRAL_BINDINGS.get(),Map.copyOf(map));
    }

    public static void remember(ServerPlayer p,String skill,ItemStack hand) {
        if (PRISM.equals(skill) || SWORD.equals(skill)) save(p,skill,hand.copyWithCount(1));
    }

    public static ItemStack prism(Player player,List<ItemStack> physical) {
        if (!(player instanceof ServerPlayer p) || !hasData(p) || READING_PRISM.get()!=null) return ItemStack.EMPTY;
        var prism=saved(p).getOrDefault(PRISM,ItemStack.EMPTY);
        if (prism.isEmpty() || physical.stream().anyMatch(s -> s.is(prism.getItem()))) return ItemStack.EMPTY;
        READING_PRISM.set(true);
        try {
            return PathPowers.rank(p,"monk/resplendent_prism")>0 ? prism : ItemStack.EMPTY;
        } finally {
            READING_PRISM.remove();
        }
    }

    private static void commands(RegisterCommandsEvent event) {
        var root=Commands.literal("lumen");
        root.then(Commands.literal("status").executes(ctx -> status(ctx.getSource().getPlayerOrException())));
        for (String action:List.of("bind","recharge","enhance","clear")) {
            var branch=Commands.literal(action);
            for (String role:List.of("helmet","chestplate","leggings","boots","melee","tool"))
                branch.then(Commands.literal(role).executes(ctx -> change(ctx.getSource().getPlayerOrException(),action,role)));
            root.then(branch);
        }
        event.getDispatcher().register(root);
    }

    private static int status(ServerPlayer p) {
        p.displayClientMessage(Component.literal("Active Lumen capacity "+capacity(p)+" / 5"),false);
        for (var entry:saved(p).entrySet()) {
            var stack=entry.getValue();
            if (!intrinsic(stack)) continue;
            var component=component(stack,"stored_lumen");
            if (call(component,"boundLumen") instanceof Map<?,?> bindings)
                bindings.forEach((lumen,id) -> p.displayClientMessage(Component.literal(entry.getKey()+" "+
                    stack.getHoverName().getString()+" • "+id+" • "+amount(component,lumen)),false));
        }
        return 1;
    }

    private static Object unwrap(Object value) {
        return value instanceof Optional<?> option && option.isPresent() ? option.get() : null;
    }

    private static int amount(Object component,Object lumen) {
        var stored=unwrap(call(component,"getStoredLumen",lumen));
        return stored==null ? 0 : (int)number(call(stored,"amount"));
    }

    private static ItemStack identity(String role) {
        var stack=new ItemStack(switch (role) {
            case "helmet" -> Items.IRON_HELMET;
            case "chestplate" -> Items.IRON_CHESTPLATE;
            case "leggings" -> Items.IRON_LEGGINGS;
            case "boots" -> Items.IRON_BOOTS;
            case "melee" -> Items.IRON_SWORD;
            case "tool" -> Items.IRON_PICKAXE;
            default -> throw new IllegalArgumentException(role);
        });
        CustomData.update(DataComponents.CUSTOM_DATA,stack,tag -> tag.putBoolean(MARK,true));
        return stack;
    }

    public static boolean intrinsic(ItemStack stack) {
        var custom=stack.get(DataComponents.CUSTOM_DATA);
        return source!=null && custom!=null && custom.copyTag().getBoolean(MARK);
    }

    private static int capacity(ServerPlayer p) {
        return PathPowers.rank(p,"monk/lumen_capacity");
    }

    private static int reject(ServerPlayer p,String reason) {
        p.displayClientMessage(Component.literal(reason),false);
        return 0;
    }

    private static int change(ServerPlayer p,String action,String role) {
        if (!NewbieMode.mayInitiate(p) || p.isUsingItem() || p.containerMenu!=p.inventoryMenu || charging(p)
                || capacity(p)==0) return reject(p,"Unlock Lumen Binding and remove your armor first.");
        var slot=AstralRoles.slot(role);
        var old=saved(p).getOrDefault(slot,ItemStack.EMPTY);
        boolean bind=action.equals("bind");
        if (!bind && !old.is(identity(role).getItem())) return reject(p,"That role is not bound.");
        if (action.equals("clear")) {
            save(p,slot,ItemStack.EMPTY);
            return status(p);
        }
        if (!AstralRoles.canBind(capacity(p),saved(p).keySet(),role)) return reject(p,"All unlocked roles are occupied.");
        var crystal=p.getOffhandItem();
        var dust=p.getMainHandItem();
        if (!BuiltInRegistries.ITEM.getKey(crystal.getItem()).equals(id("lumen_crystal"))
                || !(call(component(crystal,"lumen"),"lumen") instanceof Holder<?> holder) || holder.unwrapKey().isEmpty())
            return reject(p,"Hold a typed Lumen Crystal in the offhand.");
        if (bind && !BuiltInRegistries.ITEM.getKey(dust.getItem()).equals(id("stardust")))
            return reject(p,"Hold Stardust in the main hand to bind or replace a role.");

        var lumen=holder.value();
        var key=holder.unwrapKey().get();
        boolean prismatic=key.location().equals(id("prismatic"));
        var progress=progress(p);
        if (tier(progress)<(prismatic?3:1) || !(call(progress,"getDiscoveredLumen") instanceof Set<?> discovered)
                || !discovered.contains(lumen)) return reject(p,"Discover this Lumen in Astral research first. Prismatic requires Radiance.");
        if (action.equals("enhance")!=prismatic) return reject(p,"Use /lumen enhance with Prismatic Lumen on a bound role.");
        Object loader=staticCall(BASE+"lumen.binding.data.LumenBindingTypeLoader","getInstance");
        var mapping=unwrap(call(loader,"getLumenBindingType",LogicalSide.SERVER,key));
        var next=bind ? identity(role) : old.copy();
        if (!(mapping instanceof ResourceLocation binding) || unwrap(call(unwrap(call(loader,"getBindingType",
                LogicalSide.SERVER,binding)),"getBinding",next))==null) return reject(p,"No loaded binding for that role.");
        if (!charge(next,bind,prismatic,lumen,binding)) return reject(p,"Use a matching crystal on a depleted role or bind a replacement.");
        save(p,slot,next);
        crystal.shrink(1);
        if (bind) dust.shrink(1);
        p.getInventory().setChanged();
        return status(p);
    }

    @SuppressWarnings("unchecked")
    private static boolean charge(ItemStack next,boolean bind,boolean enhance,Object lumen,ResourceLocation binding) {
        var type=(DataComponentType<Object>)BuiltInRegistries.DATA_COMPONENT_TYPE.getOptional(id("stored_lumen")).orElse(null);
        if (type==null) return false;
        Object current=next.getOrDefault(type,empty);
        boolean known=Boolean.TRUE.equals(call(current,"hasBinding",lumen));
        if (!bind && (enhance ? known : !known)) return false;
        var properties=call(current,"properties");
        int max=(int)number(call(properties,"capacity"));
        int filled=AstralRoles.fill(amount(current,lumen),max);
        if (filled<=0) return false;
        var updated=call(current,"updateLumenStack",lumen,filled,max);
        var drainable=call(properties,"allowDrain");
        if (updated==null || drainable==null) return false;
        updated=call(updated,"updateProperties",drainable);
        if (updated==null) return false;
        next.set(type,updated);
        if (!known) staticCall(TYPE,"applyBinding",lumen,binding,next);
        Object result=next.get(type);
        return Boolean.TRUE.equals(call(result,"hasBinding",lumen)) && amount(result,lumen)==filled;
    }

    public static ItemStack role(ServerPlayer p,EquipmentSlot slot,ItemStack physical) {
        if (!physical.isEmpty() || !hasData(p) || !SLOTS.containsKey(slot)) return physical;
        if (!AstralRoles.hasCapacity(capacity(p),saved(p).keySet())) return physical;
        return charged(saved(p).get(SLOTS.get(slot)));
    }

    private static ItemStack charged(ItemStack stack) {
        if (stack==null || !intrinsic(stack)) return ItemStack.EMPTY;
        if (!(call(component(stack,"stored_lumen"),"getActiveBindings") instanceof List<?> active) || active.isEmpty()
                || active.size()==1 && unwrap(call(active.getFirst(),"getRegistryKey")) instanceof net.minecraft.resources.ResourceKey<?> key
                    && key.location().equals(id("prismatic")))
            return ItemStack.EMPTY;
        return stack;
    }

    private static List<ItemStack> roles(ServerPlayer p) {
        var items=new ArrayList<ItemStack>();
        if (!hasData(p) || !AstralRoles.hasCapacity(capacity(p),saved(p).keySet())) return items;
        for (var slot:SLOTS.keySet()) {
            var real=p.getItemBySlot(slot);
            if (real.isEmpty()) {
                var stack=charged(saved(p).get(SLOTS.get(slot)));
                if (!stack.isEmpty()) items.add(stack);
            }
        }
        return items;
    }

    public static Iterable<ItemStack> include(LivingEntity entity,Iterable<ItemStack> original) {
        if (!(entity instanceof ServerPlayer p) || !hasData(p)) return original;
        var items=roles(p);
        if (items.isEmpty()) return original;
        original.forEach(items::add);
        return items;
    }

    public static boolean equipped(LivingEntity entity,ItemStack stack) {
        return entity instanceof ServerPlayer p && intrinsic(stack) && roles(p).stream().anyMatch(s -> ItemStack.matches(s,stack));
    }

    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        if (charging(p)) advance(p);
        if (!hasData(p) && !ACTIVE.containsKey(p)) return;
        var active=roles(p);
        var last=active.isEmpty() ? ACTIVE.remove(p) : ACTIVE.put(p,active);
        if ((last!=null && !last.equals(active) || last==null && !active.isEmpty()) && source.get() instanceof Refresh provider)
            provider.tyr$refreshLumen(p);
    }

    static boolean charging(ServerPlayer p) { return CHARGING.containsKey(p); }
    @Override public String id() { return SWORD; }
    @Override public boolean supports(IntrinsicCasting.Input input) { return input==IntrinsicCasting.Input.DEDICATED_KEY; }
    @Override public boolean available(ServerPlayer p) { return hasData(p) && saved(p).containsKey(SWORD); }
    @Override public boolean initiate(ServerPlayer p,IntrinsicCasting.Input input) {
        if (!NewbieMode.mayInitiate(p) || p.getCooldowns().isOnCooldown(saved(p).get(SWORD).getItem())) return false;
        CHARGING.put(p,new Charge(p.tickCount,p.isShiftKeyDown()?12:30));
        return true;
    }

    private static void advance(ServerPlayer p) {
        var cast=CHARGING.get(p);
        var sword=saved(p).get(SWORD);
        if (!NewbieMode.mayInitiate(p) || !p.getMainHandItem().isEmpty() || p.isUsingItem() || p.isSleeping()
                || p.containerMenu!=p.inventoryMenu || sword==null || PathPowers.rank(p,"monk/celestial_strike")==0
                || p.getCooldowns().isOnCooldown(sword.getItem())) {
            CHARGING.remove(p);
            return;
        }
        int held=p.tickCount-cast.start();
        int left=sword.getUseDuration(p)-held;
        sword.getItem().onUseTick(p.level(),p,sword,left);
        if (held>=cast.duration()) {
            CHARGING.remove(p);
            sword.getItem().releaseUsing(sword,p.level(),p,left);
        }
    }
}
