package io.github.heatwaveqc.tyr.progression.runtime.curios;

import io.github.heatwaveqc.tyr.library.compat.NeoForgeProviderVersions;
import io.github.heatwaveqc.tyr.library.compat.ProviderVersions;
import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Eidolon 0.5.0.8 callbacks receive the surrendered native stack. No general Curios
 * lookup can discover it. Sanguine charge, projectile cooldown and targeting stay native. */
public final class EidolonAccessories {
    private EidolonAccessories() {}
    private static final String MOD = "eidolon_repraised";
    public static final String ROOT = "tyr_progression:unlimited/eidolon_curio_";
    private static final String POWER = "monk/eidolon_curio_";
    private static final Map<String,String> SLOTS = Map.of(
        "soulbone_amulet","necklace","sanguine_amulet","necklace","void_amulet","necklace",
        "angels_sight","ring","mind_shielding_plate","head","gravity_belt","belt",
        "resolute_belt","belt","glass_hand","necklace","warded_mail","body");
    private static final Set<String> TICKING = Set.of("sanguine_amulet","void_amulet");
    private static Api api;
    private static final class Api {
        final Constructor<?> context, result;
        final Method wearer, tick;
        Api() throws ReflectiveOperationException {
            var loader = EidolonAccessories.class.getClassLoader();
            String base = "top.theillusivec4.curios.api.";
            Class<?> slot = Class.forName(base+"SlotContext",false,loader);
            context = slot.getConstructor(String.class,LivingEntity.class,int.class,boolean.class,boolean.class);
            result = Class.forName(base+"SlotResult",false,loader).getConstructor(slot,ItemStack.class);
            wearer = Class.forName(base+"type.capability.ICuriosItemHandler",false,loader).getMethod("getWearer");
            tick = Class.forName(base+"type.capability.ICurioItem",false,loader).getMethod("curioTick",slot,ItemStack.class);
        }
    }

    public static void register() {
        if (!ProviderVersions.from(NeoForgeProviderVersions.runtime()).exact(MOD,"0.5.0.8")) return;
        try {
            api = new Api();
            NeoForge.EVENT_BUS.addListener(EidolonAccessories::tick);
            NeoForge.EVENT_BUS.addListener(EidolonAccessories::glass);
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            ProgressionMod.LOGGER.error("Eidolon Curios support unavailable",unavailable);
        }
    }

    public static boolean pay(ServerPlayer p,String skill,String slot) {
        var stack = p.getMainHandItem();
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (api == null || !MOD.equals(id.getNamespace()) || !skill.equals(ROOT+id.getPath())
                || !slot.equals(SLOTS.get(id.getPath())) || stack.getCount()!=1) return false;
        var type = ProgressionAttachments.INNER_EIDOLON.get();
        var updated = new HashMap<>(p.getData(type));
        if (updated.putIfAbsent(id,stack.copy()) != null || !CurioAccess.payOffering(p,slot)) return false;
        p.setData(type,Map.copyOf(updated));
        return true;
    }

    private static boolean active(ServerPlayer p,String name) {
        return !p.isCreative() && !p.isSpectator() && PathPowers.rank(p,POWER+name)>0;
    }

    @SuppressWarnings("unchecked")
    private static ItemStack selected(ServerPlayer p,ResourceLocation id,ItemStack saved) {
        if (!id.getPath().equals("angels_sight")) return active(p,id.getPath()) ? saved : ItemStack.EMPTY;
        int mode = active(p,"angels_sight_hostile") ? 2 : active(p,"angels_sight_nonplayer") ? 1
            : active(p,"angels_sight") ? 0 : -1;
        var key = BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.parse("eidolon_repraised:target_mode"));
        if (mode < 0 || key == null) return ItemStack.EMPTY;
        ItemStack copy = saved.copy();
        copy.set((DataComponentType<Integer>)key,mode);
        return copy;
    }

    public static Optional<?> lookup(Object handler,Item item,Optional<?> physical) {
        if (physical.isPresent() || api == null) return physical;
        var id = BuiltInRegistries.ITEM.getKey(item);
        var slot = SLOTS.get(id.getPath());
        if (!MOD.equals(id.getNamespace()) || slot == null) return physical;
        try {
            if (!(api.wearer.invoke(handler) instanceof ServerPlayer p) || !p.hasData(ProgressionAttachments.INNER_EIDOLON.get()))
                return physical;
            var stack = p.getData(ProgressionAttachments.INNER_EIDOLON.get()).get(id);
            if (stack == null || !stack.is(item)) return physical;
            var selected = selected(p,id,stack);
            if (selected.isEmpty()) return physical;
            var context = api.context.newInstance(slot,p,0,false,false);
            return Optional.of(api.result.newInstance(context,selected));
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            return physical;
        }
    }

    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.isAlive()
                || !p.hasData(ProgressionAttachments.INNER_EIDOLON.get())) return;
        for (var row : p.getData(ProgressionAttachments.INNER_EIDOLON.get()).entrySet()) {
            var name = row.getKey().getPath();
            var stack = row.getValue();
            if (!TICKING.contains(name) || !row.getKey().equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))
                    || !active(p,name)) continue;
            try {
                api.tick.invoke(stack.getItem(),api.context.newInstance(SLOTS.get(name),p,0,false,false),stack);
            } catch (ReflectiveOperationException | LinkageError unavailable) {
                ProgressionMod.LOGGER.error("Could not tick surrendered {}",row.getKey(),unavailable);
            }
        }
    }

    // The approved 80% offensive benchmark retains the entire native downside.
    private static void glass(LivingDamageEvent.Pre event) {
        float damage = event.getNewDamage();
        if (event.getEntity() instanceof ServerPlayer defender && active(defender,"glass_hand")) damage *= 5;
        if (event.getSource().getEntity() instanceof ServerPlayer attacker && active(attacker,"glass_hand")) damage *= 1.8f;
        if (Float.isFinite(damage) && damage != event.getNewDamage()) event.setNewDamage(damage);
    }
}
