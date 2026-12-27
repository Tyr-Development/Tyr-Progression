package io.github.heatwaveqc.tyr.progression.runtime;

import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
import io.github.heatwaveqc.tyr.library.compat.NeoForgeProviderVersions;
import io.github.heatwaveqc.tyr.library.compat.ProviderVersions;
import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import io.github.heatwaveqc.tyr.progression.foundation.AttributeProjectionPolicy;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** One virtual item per learned Malum accessory. Only the native responder, tick and modifier
 * callbacks see these stacks. They are never writable Curios inventory. */
public final class MalumAttunement {
    private MalumAttunement() {}
    private static final ResourceLocation STAMINA=ResourceLocation.parse("malum:rune_of_unnatural_stamina");
    private static final Map<ServerPlayer, Map<ResourceLocation,ItemStack>> equipped=new HashMap<>();
    private static Binding api;

    private static final class Binding {
        final Constructor<?> context;
        final Method tick,remove,attributes;
        final Class<?> accessory;
        Binding() throws ReflectiveOperationException {
            var slot=Class.forName("top.theillusivec4.curios.api.SlotContext");
            context=slot.getConstructor(String.class,LivingEntity.class,int.class,boolean.class,boolean.class);
            accessory=Class.forName("com.sammy.malum.common.item.curiosities.curios.MalumCurioItem");
            tick=accessory.getMethod("curioTick",slot,ItemStack.class);
            remove=accessory.getMethod("onUnequip",slot,ItemStack.class,ItemStack.class);
            attributes=accessory.getMethod("addAttributeModifiers",Multimap.class,slot,ItemStack.class);
            var handler=Class.forName("team.lodestar.lodestone.handlers.ItemEventHandler");
            var type=Class.forName(handler.getName()+"$EventResponderSource");
            Function<LivingEntity,Collection<ItemStack>> view=entity -> entity instanceof ServerPlayer p
                    ? equipped.getOrDefault(p, Map.of()).values() : List.of();
            var source=type.getConstructor(ResourceLocation.class,Function.class)
                .newInstance(ResourceLocation.parse("tyr_progression:malum_accessories"),view);
            handler.getMethod("registerLookup",type).invoke(null,source);
        }
    }

    public static void setup(FMLCommonSetupEvent event) {
        var versions=ProviderVersions.from(NeoForgeProviderVersions.runtime());
        if (!versions.exact("malum","1.8.2") || !versions.exact("lodestone","1.8.2")) return;
        event.enqueueWork(() -> {
            try {
                api=new Binding();
                NeoForge.EVENT_BUS.addListener(MalumAttunement::tick);
                NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e)->clear(e.getEntity()));
                NeoForge.EVENT_BUS.addListener((PlayerEvent.Clone e)->clear(e.getOriginal()));
            } catch (ReflectiveOperationException | LinkageError missing) {
                ProgressionMod.LOGGER.error("Cannot bind Malum runes",missing);
            }
        });
    }

    private static void clear(LivingEntity entity) {
        if (entity instanceof ServerPlayer p && equipped.containsKey(p)) update(p,List.of(),false);
    }

    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        var active=ActiveEffects.type(p,"path_power/malum_accessory");
        if (!active.isEmpty() || equipped.containsKey(p)) update(p,active,true);
    }

    private static void update(ServerPlayer p,List<EffectRuntime.Active> active,boolean reconcile) {
        var old=equipped.getOrDefault(p,Map.of());
        var next=new LinkedHashMap<ResourceLocation,ItemStack>();
        for (var effect:active) {
            var id=ResourceLocation.parse(effect.effect().params().get("item"));
            var stack=old.get(id);
            if (stack==null) {
                var item=BuiltInRegistries.ITEM.getOptional(id).orElse(null);
                if (!api.accessory.isInstance(item)) continue;
                stack=new ItemStack(item);
            }
            next.put(id,stack);
        }
        if (next.isEmpty()) equipped.remove(p);
        else equipped.put(p,next);
        try {

            for (var entry:old.entrySet()) if (!next.containsKey(entry.getKey())) {
                var stack=entry.getValue();
                api.remove.invoke(stack.getItem(),context(p,stack),ItemStack.EMPTY,stack);
            }
            for (var stack:next.values()) api.tick.invoke(stack.getItem(),context(p,stack),stack);
        } catch (ReflectiveOperationException failure) {
            ProgressionMod.LOGGER.error("Native accessory callback failed",failure);
        }
        if (reconcile && !next.keySet().equals(old.keySet())) AttributeRuntime.reconcile(p);
    }

    private static Object context(ServerPlayer p,ItemStack stack) throws ReflectiveOperationException {
        String slot=stack.getTags().map(tag->tag.location())
            .filter(id->id.getNamespace().equals("curios") && !id.getPath().equals("curio"))
            .map(ResourceLocation::getPath).findFirst().orElse("curio");
        return api.context.newInstance(slot,p,0,false,false);
    }

    public static boolean owns(LivingEntity entity,ItemStack stack) {
        return entity instanceof ServerPlayer p && !stack.isEmpty()
            && equipped.getOrDefault(p,Map.of()).get(BuiltInRegistries.ITEM.getKey(stack.getItem()))==stack;
    }

    public static boolean stamina(ServerPlayer p) {
        return equipped.getOrDefault(p,Map.of()).containsKey(STAMINA);
    }

    public static boolean has(LivingEntity entity,Item item) {
        if (api==null || !api.accessory.isInstance(item)) return false;
        var key=BuiltInRegistries.ITEM.getKey(item);
        if (entity instanceof ServerPlayer p) return equipped.getOrDefault(p,Map.of()).containsKey(key);
        return entity.level().isClientSide && STAMINA.equals(key)
            && io.github.heatwaveqc.tyr.progression.client.ClientVision.stamina(entity);
    }

    static void attributes(ServerPlayer p,Consumer<AttributeProjectionPolicy.Contribution> project) {
        var runes=equipped.get(p);
        if (runes==null) return;
        try {

            for (var entry:runes.entrySet()) {
                var stack=entry.getValue();
                var values=LinkedHashMultimap.<Holder<Attribute>,AttributeModifier>create();
                api.attributes.invoke(stack.getItem(),values,context(p,stack),stack);
                for (var attr:values.entries()) {
                    var key=BuiltInRegistries.ATTRIBUTE.getKey(attr.getKey().value());
                    var mod=attr.getValue();
                    String id="malum_accessories/"+entry.getKey().toString().replace(':','/')+"/"+mod.id().toString().replace(':','/');
                    project.accept(new AttributeProjectionPolicy.Contribution(id,key.toString(),
                        mod.operation().name(),mod.amount()));
                }
            }
        } catch (ReflectiveOperationException failure) {
            ProgressionMod.LOGGER.error("Cannot read native accessory modifiers",failure);
        }
    }
}
