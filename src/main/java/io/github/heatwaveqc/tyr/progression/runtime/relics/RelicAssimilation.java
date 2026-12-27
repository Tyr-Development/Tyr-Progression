package io.github.heatwaveqc.tyr.progression.runtime.relics;

import io.github.heatwaveqc.tyr.library.compat.NeoForgeProviderVersions;
import io.github.heatwaveqc.tyr.library.compat.ProviderVersions;
import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import io.github.heatwaveqc.tyr.progression.data.RelicDiscipline;
import io.github.heatwaveqc.tyr.progression.foundation.RelicMastery;
import io.github.heatwaveqc.tyr.progression.runtime.ClothingApi;
import io.github.heatwaveqc.tyr.progression.runtime.EquipmentExclusion;
import io.github.heatwaveqc.tyr.progression.runtime.curios.CurioAccess;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import static io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect.call;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import java.util.HashSet;
import java.util.Set;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import com.google.common.collect.Multimap;
import io.github.heatwaveqc.tyr.library.attribute.OwnedAttributeModifiers;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Relics 0.12.9, including the 1.0.9 conversion of Artifacts 13.2.5.
 * Run native passive handlers against the surrendered item only. Never add stacks
 * to Curios inventory, loot, containers, equipment searches or the XP distributor. */
public final class RelicAssimilation {
    private RelicAssimilation() {}
    private static Binding api;
    private static boolean goety, relics, ars;

    private static final class Binding {
        final Class<?> wearable, nativeItem;
        final Constructor<?> slot;
        final Method tick, equip, remove;
        Binding() throws ReflectiveOperationException {
            var loader = RelicAssimilation.class.getClassLoader();
            wearable = Class.forName("top.theillusivec4.curios.api.type.capability.ICurioItem",false,loader);
            nativeItem = relics ? Class.forName("it.hurts.sskirillss.relics.api.relics.IRelicItem",false,loader) : null;
            Class<?> context = Class.forName("top.theillusivec4.curios.api.SlotContext",false,loader);
            slot = context.getConstructor(String.class, LivingEntity.class, int.class, boolean.class, boolean.class);
            tick = wearable.getMethod("curioTick", context, ItemStack.class);
            equip = wearable.getMethod("onEquip", context, ItemStack.class, ItemStack.class);
            remove = wearable.getMethod("onUnequip", context, ItemStack.class, ItemStack.class);
        }
    }

    public static void register() {
        var version = ProviderVersions.from(NeoForgeProviderVersions.runtime());
        goety = version.exact("goety","3.2.3");
        relics = version.exact("relics","0.12.9");
        ars = version.exact("ars_nouveau","5.14.0");
        if (!goety && !relics && !ars) return;
        try {
            api = new Binding();
            if (ars) ArsAccessories.register();
            NeoForge.EVENT_BUS.addListener(RelicAssimilation::tick);
            NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> clear(event.getEntity()));
            NeoForge.EVENT_BUS.addListener((PlayerEvent.Clone event) -> clear(event.getOriginal()));
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            ProgressionMod.LOGGER.error("Optional Relics wearable callbacks unavailable",unavailable);
        }
    }

    /** Called after SERVER_DATA_LOAD binds the pack's current Curios tags. The
     * provider installs its configured templates on the converted item itself. */
    public static JsonArray catalogue(java.util.function.Function<String,String> version) {
        var entries = new JsonArray();
        if (!relics || api == null) return entries;
        var providers = new HashMap<String,Boolean>();
        for (var item : BuiltInRegistries.ITEM) {
            if (!api.nativeItem.isInstance(item) || !api.wearable.isInstance(item)) continue;
            var id = BuiltInRegistries.ITEM.getKey(item);
            if (!providers.computeIfAbsent(id.getNamespace(),ns -> RelicDiscipline.supported(ns,version))
                    || id.toString().equals("relics:experience_disperser")) continue;
            var stack = item.getDefaultInstance();
            var slot = slot(stack);
            if (slot.isEmpty()) continue;
            if (!(call(call(item,"getDefaultAbilitiesTemplate"),"getAbilities") instanceof Map<?,?> abilities)
                    || abilities.isEmpty()) {
                ProgressionMod.LOGGER.warn("Skipping {} without usable native abilities",id);
                continue;
            }
            var row = new JsonObject();
            row.addProperty("item",id.toString());
            row.addProperty("slot",slot);
            var name = stack.getHoverName().getString();
            row.addProperty("name",name.equals(stack.getDescriptionId()) ? id.getPath().replace('_',' ') : name);
            entries.add(row);
        }
        if (entries.size()<RelicDiscipline.MASTERY)
            ProgressionMod.LOGGER.warn("Only {} eligible relics. Ten are needed for a major discipline.",entries.size());
        return entries;
    }

    private static String slot(ItemStack stack) {
        return RelicDiscipline.slot(stack.getTags().map(tag -> tag.location())
                .filter(id -> id.getNamespace().equals("curios")).map(ResourceLocation::getPath));
    }

    private static boolean present(ResourceLocation id) {
        var path = PathRegistry.get("tyr_progression:monk");
        return path!=null && path.skill(RelicDiscipline.skill(id.toString()))!=null;
    }

    private static boolean mastered(Player player, ItemStack stack) {
        if (!relics || api == null || stack.isEmpty() || !api.nativeItem.isInstance(stack.getItem())) return false;
        Object data = call(stack.getItem(),"getRelicData",player,stack);
        if (!Boolean.TRUE.equals(call(data,"isMaxRank")) || !Boolean.TRUE.equals(call(data,"isMaxLevel"))) return false;
        var levels = call(data,"getLevelingData");
        // Native XP rolls over as each level is gained. Never require a nonexistent
        // level above the cap, fabricate XP, spend unassigned points or auto-research.
        if (!(call(levels,"getExperience") instanceof Number xp) || !Double.isFinite(xp.doubleValue())
                || xp.doubleValue() < 0 || !Boolean.FALSE.equals(call(levels,"isPointsMismatch"))) return false;
        if (!(call(call(data,"getAbilitiesData"),"getAbilities") instanceof Map<?,?> abilities)) return false;
        boolean enabled = false;
        for (var ability : abilities.values()) {
            if (!Boolean.TRUE.equals(call(ability,"isEnabled"))) continue;
            if (!Boolean.TRUE.equals(call(ability,"isUnlocked")) || !Boolean.TRUE.equals(call(ability,"isMaxLevel")))
                return false;
            enabled = true;
        }
        return enabled;
    }

    public static boolean pay(ServerPlayer player, String skill, String slot) {
        ItemStack stack = player.getMainHandItem();
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        var type = ProgressionAttachments.INNER_RELICS.get();
        if (slot.isEmpty() || stack.getCount()!=1 || player.getData(type).containsKey(id)
                || api == null || !ArsAccessories.radial(id) && !api.wearable.isInstance(stack.getItem())) return false;
        if (ArsAccessories.matches(id)) {
            if (!ars || !skill.equals(ArsAccessories.ROOT+ArsAccessories.key(id))) return false;
        } else if (GoetyGarments.matches(id)) {
            if (!goety || !skill.equals(GoetyGarments.ROOT + id.getPath())
                    || !GoetyGarments.eligible(player,id,stack)) return false;
        } else if (!relics || !api.nativeItem.isInstance(stack.getItem()) || !present(id)
                || !skill.equals(RelicDiscipline.skill(id.toString())) || !slot.equals(slot(stack))
                || EquipmentExclusion.wearing(player,java.util.List.of(id.toString()))) {
            player.displayClientMessage(Component.literal("Check the relic, its slot and any equipped duplicate."),true);
            return false;
        }
        var updated = new HashMap<>(player.getData(type));
        updated.put(id,new InnerRelic(slot,stack.copy()));
        var result = Map.copyOf(updated);
        if (!CurioAccess.payOffering(player,slot)) return false;
        player.setData(type,result);
        return true;
    }

    /** Only the current player's enabled native instances are visible to Relics. */
    public static final class Session {
        private final Map<ResourceLocation,InnerRelic> active = new HashMap<>();
        private final Map<ResourceLocation,ItemStack> sent = new HashMap<>();
        private final Map<ResourceLocation,Object> contexts = new HashMap<>();
        private final Set<ResourceLocation> mastered = new HashSet<>();
        private final StudyAddresses<ResourceLocation> study = new StudyAddresses<>();
    }

    public static int address(Player player, String skill) {
        if (!relics || !skill.startsWith(RelicDiscipline.ROOT)
                || !player.hasData(ProgressionAttachments.RELIC_SESSION.get())) return 0;
        var session = player.getData(ProgressionAttachments.RELIC_SESSION.get());
        for (var id : session.active.keySet()) {
            if (skill.equals(RelicDiscipline.skill(id.toString()))) return session.study.address(id);
        }
        return 0;
    }

    /** Relics validates its container id first. Only an active instance on this
     * player's own inventory menu can supply the retained native stack. */
    public static ItemStack study(Player player, int address) {
        if (!relics || player.containerMenu!=player.inventoryMenu || player.isSleeping()
                || !player.hasData(ProgressionAttachments.RELIC_SESSION.get())
                || player instanceof ServerPlayer server && !server.server.isSameThread()) return ItemStack.EMPTY;
        var session = player.getData(ProgressionAttachments.RELIC_SESSION.get());
        var id = session.study.resolve(address);
        if (id==null) return ItemStack.EMPTY;
        var paid = session.active.get(id);
        if (paid==null || !allowed(player,id)) return ItemStack.EMPTY;
        if (player instanceof ServerPlayer server && (server.getData(ProgressionAttachments.INNER_RELICS.get()).get(id)!=paid
                || !present(id))) return ItemStack.EMPTY;
        return paid.stack();
    }

    public static Set<String> masteryReceipts(ServerPlayer player, java.util.Collection<String> paid) {
        if (paid.stream().noneMatch(key -> key.startsWith(RelicDiscipline.ROOT))) return new HashSet<>(paid);
        var complete = new HashSet<String>();
        if (relics && api!=null && player.hasData(ProgressionAttachments.INNER_RELICS.get())) {
            player.getData(ProgressionAttachments.INNER_RELICS.get()).forEach((id,relic) -> {
                var stack = relic.stack();
                if (!stack.isEmpty() && api.nativeItem.isInstance(stack.getItem())
                        && id.equals(BuiltInRegistries.ITEM.getKey(stack.getItem())) && present(id)
                        && mastered(player,stack)) complete.add(RelicDiscipline.skill(id.toString())+"_1");
            });
        }
        return RelicDiscipline.masteryReceipts(paid,complete);
    }

    private static void refreshMastery(Player player, Session state, ResourceLocation id, ItemStack stack) {
        if (mastered(player,stack)) state.mastered.add(id);
        else state.mastered.remove(id);
    }

    private static boolean allowed(Player player, ResourceLocation id) {
        if (!player.isAlive() || player.isSpectator() || player.isCreative()) return false;
        if (ArsAccessories.matches(id)) return ars && (player instanceof ServerPlayer server
                ? ArsAccessories.active(server,id) : player.level().isClientSide() && ClothingApi.isUnarmored(player));
        if (GoetyGarments.matches(id)) {
            if (!goety) return false;
            return player instanceof ServerPlayer server ? PathPowers.rank(server,"monk/goety_gear/" + id.getPath()) > 0
                    && !GoetyGarments.conflicts(server,id.getPath())
                    : player.level().isClientSide() && ClothingApi.isUnarmored(player);
        }
        if (!relics) return false;
        return player instanceof ServerPlayer server ? PathPowers.rank(server,RelicDiscipline.power(id.toString())) > 0
                : player.level().isClientSide() && ClothingApi.isUnarmored(player);
    }

    static java.util.List<InnerRelic> ars(LivingEntity owner) {
        if (!ars || !(owner instanceof Player player) || !player.hasData(ProgressionAttachments.RELIC_SESSION.get()))
            return java.util.List.of();
        var session = player.getData(ProgressionAttachments.RELIC_SESSION.get());
        var result = new java.util.ArrayList<InnerRelic>();
        for (var entry : session.active.entrySet()) {
            if (!ArsAccessories.matches(entry.getKey())) continue;
            // LivingDeathEvent fires at zero health. Only a previously active, paid
            // Undying charm may still be queried by its native resurrection handler.
            if (allowed(player,entry.getKey()) || player.isDeadOrDying()
                    && entry.getKey().getPath().equals("undying_charm") && ClothingApi.isUnarmored(player))
                result.add(entry.getValue());
        }
        return result;
    }

    public static ItemStack goety(LivingEntity owner,java.util.function.Predicate<ItemStack> predicate) {
        if (!goety || !(owner instanceof Player player) || !player.hasData(ProgressionAttachments.RELIC_SESSION.get()))
            return ItemStack.EMPTY;
        var session = player.getData(ProgressionAttachments.RELIC_SESSION.get());
        for (var entry : session.active.entrySet()) {
            var id = entry.getKey();
            var stack = entry.getValue().stack();
            if (GoetyGarments.matches(id) && predicate.test(stack) && allowed(player,id)) return stack;
        }
        return ItemStack.EMPTY;
    }

    static java.util.List<ItemStack> enabledRelics(ServerPlayer player) {
        if (!relics || !player.hasData(ProgressionAttachments.RELIC_SESSION.get())) return java.util.List.of();
        var session = player.getData(ProgressionAttachments.RELIC_SESSION.get());
        return session.active.entrySet().stream().filter(e -> !GoetyGarments.matches(e.getKey())
                && !ArsAccessories.matches(e.getKey()) && allowed(player,e.getKey()))
                .map(e -> e.getValue().stack()).toList();
    }

    public static ItemStack find(Entity owner, Item item) {
        if (api == null || !(owner instanceof Player player) || !player.hasData(ProgressionAttachments.RELIC_SESSION.get()))
            return ItemStack.EMPTY;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        if (GoetyGarments.matches(id) || ArsAccessories.matches(id)) return ItemStack.EMPTY;
        var relic = player.getData(ProgressionAttachments.RELIC_SESSION.get()).active.get(id);
        return relic != null && relic.stack().is(item) && allowed(player,id) ? relic.stack() : ItemStack.EMPTY;
    }

    /** Apply once, to the terminal stat read on an actual owned instance. Template
     * previews, physical duplicates, other players and rank/XP calculations stay native. */
    public static double magnitude(Object stat, double value) {
        if (api == null) return value;
        var ability = call(stat,"getAbilityData");
        boolean synergy = ability==null;
        if (synergy) ability = call(stat,"getSynergyData");
        var data = call(call(ability,"getAbilitiesData"),"getRelicData");
        if (!(call(data,"getEntity") instanceof Player player) || !(call(data,"getStack") instanceof ItemStack stack)
                || stack.isEmpty() || find(player,stack.getItem()) != stack) return value;
        if (!player.getData(ProgressionAttachments.RELIC_SESSION.get()).mastered
                .contains(BuiltInRegistries.ITEM.getKey(stack.getItem()))) return value;
        var template = call(stat,"getTemplate");
        var bounds = call(template,"getThresholdValue");
        if (synergy && call(bounds,"getMinValue") instanceof Number first && call(bounds,"getMaxValue") instanceof Number last) {
            double start = first.doubleValue(), end = last.doubleValue();
            return RelicMastery.scale(value,start,end,Math.min(start,end),Math.max(start,end));
        }
        if (call(bounds,"getMinValue") instanceof Number min && call(bounds,"getMaxValue") instanceof Number max
                && call(call(template,"getInitialValue"),"getMaxValue") instanceof Number initial
                && call(call(template,"getTargetValue"),"getTargetValue") instanceof Number target)
            return RelicMastery.scale(value,initial.doubleValue(),target.doubleValue(),min.doubleValue(),max.doubleValue());
        return value;
    }

    public static int loot(Object handler, LootContext context, String method) {
        if (api == null || !(call(handler,"getWearer") instanceof ServerPlayer player)
                || !player.hasData(ProgressionAttachments.RELIC_SESSION.get())) return 0;
        var session = player.getData(ProgressionAttachments.RELIC_SESSION.get());
        int bonus = 0;
        for (var entry : session.active.entrySet()) {
            var stack = entry.getValue().stack();
            if (!allowed(player,entry.getKey())) continue;
            if (call(stack.getItem(),method,session.contexts.get(entry.getKey()),context,stack) instanceof Integer amount)
                bonus += amount;
        }
        return bonus;
    }

    /** The native belt's capacity remains transient. It can never be sacrificed. */
    public static void slots(ServerPlayer player, Multimap<String,AttributeModifier> desired) {
        if (api == null || !player.hasData(ProgressionAttachments.RELIC_SESSION.get())) return;
        var session = player.getData(ProgressionAttachments.RELIC_SESSION.get());
        for (var entry : session.active.entrySet()) {
            var id = entry.getKey();
            if (!id.getPath().endsWith("_belt") || !allowed(player,id)) continue;
            var stack = entry.getValue().stack();
            var slots = call(stack.getItem(),"getSlotModifiers",player,stack);
            if (!(call(slots,"getModifiers") instanceof Multimap<?,?> modifiers)) continue;
            int index = 0;
            for (var modifier : modifiers.entries()) {
                if (!(modifier.getKey() instanceof String slot) || !(modifier.getValue() instanceof Integer amount)) continue;
                var key = ResourceLocation.fromNamespaceAndPath("tyr_progression",
                        "curio_capacity/relic/" + id.getPath() + "/" + index++);
                desired.put(slot,new AttributeModifier(key,amount,AttributeModifier.Operation.ADD_VALUE));
            }
        }
    }

    /** Drinking hats declare bonuses directly instead of ticking attributes. */
    public static void attributes(ServerPlayer player, Map<ResourceLocation,String> desired) {
        if (api == null || !player.hasData(ProgressionAttachments.RELIC_SESSION.get())) return;
        var session = player.getData(ProgressionAttachments.RELIC_SESSION.get());
        for (var entry : session.active.entrySet()) {
            var id = entry.getKey();
            if (GoetyGarments.matches(id) || ArsAccessories.matches(id)) {
                if (allowed(player,id)) GoetyGarments.attributes(player,id,entry.getValue().stack(),session.contexts.get(id),desired);
                continue;
            }
            if (!id.getPath().endsWith("drinking_hat") || !allowed(player,id)) continue;
            var stack = entry.getValue().stack();
            var attributes = call(stack.getItem(),"getRelicAttributeModifiers",player,stack);
            if (!(call(attributes,"getAttributes") instanceof java.util.List<?> modifiers)) continue;
            int index = 0;
            for (var modifier : modifiers) {
                if (!(call(modifier,"getAttribute") instanceof Holder<?> holder) || !(holder.value() instanceof Attribute attr)
                        || !(call(modifier,"getMultiplier") instanceof Number amount)
                        || !(call(modifier,"getOperation") instanceof AttributeModifier.Operation operation)) continue;
                var name = BuiltInRegistries.ATTRIBUTE.getKey(attr);
                if (name == null) continue;
                var binding = BuiltInRegistries.ATTRIBUTE.getHolder(name);
                if (binding.isEmpty()) continue;
                var instance = player.getAttribute(binding.get());
                if (instance == null) continue;
                var key = ResourceLocation.fromNamespaceAndPath("tyr_progression","relic/" + id.getPath() + "/" + index++);
                OwnedAttributeModifiers.reconcileTransient(instance,key,amount.doubleValue(),operation);
                desired.put(key,name.toString());
            }
        }
    }

    private static void start(Player player, Session state, ResourceLocation id, InnerRelic relic)
            throws ReflectiveOperationException {
        // The provider may address an action packet by slot. A retained relic must
        // never address the unrelated physical Curio now occupying index zero.
        String identifier = GoetyGarments.matches(id) || ArsAccessories.matches(id) ? relic.slot()
                : "tyr_inner_" + id.getNamespace() + "_" + id.getPath();
        Object context = api.slot.newInstance(identifier,player,0,false,false);
        state.contexts.put(id,context);
        state.active.put(id,relic);
        if (player instanceof ServerPlayer && relics && !ArsAccessories.matches(id) && !GoetyGarments.matches(id)
                && api.nativeItem.isInstance(relic.stack().getItem()))
            state.study.allocate(id);
        if (!ArsAccessories.radial(id)) api.equip.invoke(relic.stack().getItem(),context,ItemStack.EMPTY,relic.stack());
    }

    private static void stop(Session state, ResourceLocation id) {
        var relic = state.active.remove(id);
        var context = state.contexts.remove(id);
        state.study.remove(id);
        state.sent.remove(id);
        state.mastered.remove(id);
        if (relic == null || context == null || ArsAccessories.radial(id)) return;
        try {
            api.remove.invoke(relic.stack().getItem(),context,ItemStack.EMPTY,relic.stack());
        } catch (ReflectiveOperationException | RuntimeException error) {
            ProgressionMod.LOGGER.error("Failed to end native relic effects for {}",id,error);
        }
    }

    private static void clear(Player player) {
        if (!player.hasData(ProgressionAttachments.RELIC_SESSION.get())) return;
        var state = player.getData(ProgressionAttachments.RELIC_SESSION.get());
        for (var id : java.util.List.copyOf(state.active.keySet())) stop(state,id);
    }

    static void accept(Player player, ResourceLocation id, InnerRelic relic, int address) {
        if (api == null || !player.level().isClientSide()) return;
        var state = player.getData(ProgressionAttachments.RELIC_SESSION.get());
        if (relic.stack().isEmpty()) { stop(state,id); return; }
        if (!BuiltInRegistries.ITEM.getKey(relic.stack().getItem()).equals(id)
                || !ArsAccessories.radial(id) && !api.wearable.isInstance(relic.stack().getItem())) return;
        state.study.bind(id,address);
        refreshMastery(player,state,id,relic.stack());
        if (state.active.containsKey(id)) state.active.put(id,relic);
        else try { start(player,state,id,relic); }
        catch (ReflectiveOperationException | RuntimeException error) {
            stop(state,id);
            ProgressionMod.LOGGER.error("Failed to project native relic {}",id,error);
        }
    }

    private static void tick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player instanceof ServerPlayer server) {
            if (!player.hasData(ProgressionAttachments.INNER_RELICS.get())) return;
            var state = player.getData(ProgressionAttachments.RELIC_SESSION.get());
            for (var entry : player.getData(ProgressionAttachments.INNER_RELICS.get()).entrySet()) {
                var id = entry.getKey();
                var relic = entry.getValue();
                if (relic.stack().isEmpty() || !ArsAccessories.radial(id) && !api.wearable.isInstance(relic.stack().getItem())
                        || !id.equals(BuiltInRegistries.ITEM.getKey(relic.stack().getItem())) || !allowed(player,id)) {
                    if (state.active.containsKey(id)) {
                        stop(state,id);
                        RelicNetwork.remove(server,id);
                    }
                    continue;
                }
                try {
                    if (!state.active.containsKey(id)) {
                        refreshMastery(player,state,id,relic.stack());
                        start(player,state,id,relic);
                    }
                    if (!ArsAccessories.radial(id)) api.tick.invoke(relic.stack().getItem(),state.contexts.get(id),relic.stack());
                    if (GoetyGarments.matches(id)) relic.stack().inventoryTick(player.level(),player,0,false);
                    ItemStack last = state.sent.get(id);
                    if (last == null || player.tickCount % 10 == 0 && !ItemStack.matches(last,relic.stack())) {
                        if (last != null) refreshMastery(player,state,id,relic.stack());
                        RelicNetwork.send(server,id,relic,state.study.address(id));
                        state.sent.put(id,relic.stack().copy());
                    }
                } catch (ReflectiveOperationException | RuntimeException error) {
                    stop(state,id);
                    RelicNetwork.remove(server,id);
                    ProgressionMod.LOGGER.error("Failed to run native relic {}",id,error);
                }
            }
        } else if (player.level().isClientSide() && player.hasData(ProgressionAttachments.RELIC_SESSION.get())) {
            var state = player.getData(ProgressionAttachments.RELIC_SESSION.get());
            for (var id : java.util.List.copyOf(state.active.keySet())) {
                ItemStack stack = state.active.get(id).stack();
                try {
                    if (allowed(player,id)) {
                        if (!ArsAccessories.radial(id)) api.tick.invoke(stack.getItem(),state.contexts.get(id),stack);
                        if (GoetyGarments.matches(id)) stack.inventoryTick(player.level(),player,0,false);
                    }
                } catch (ReflectiveOperationException | RuntimeException error) {
                    stop(state,id);
                    ProgressionMod.LOGGER.error("Failed to tick projected relic {}",id,error);
                }
            }
        }
    }
}
