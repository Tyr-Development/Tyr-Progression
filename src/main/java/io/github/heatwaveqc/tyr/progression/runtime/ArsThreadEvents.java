package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.library.attribute.OwnedAttributeModifiers;
import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.data.ArsThreadSlots;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import static io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect.*;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.fml.ModList;

/** Ars 5.14.0's native spell events consume PerkInstances and query the highest matching tier. */
public final class ArsThreadEvents {
    private static final String PATH = "tyr_progression:monk";
    private static final String ROOT = "tyr_progression:unlimited/ars_thread_";
    private static final String ARS = "com.hollingsworth.arsnouveau.";
    private static final String PERK = ARS + "common.perk.";
    private static final String ELEMENTAL = "alexthw.ars_elemental.common.items.armor.";
    private static final Map<String,String> SPELLS = Map.of("chilling",PERK+"ChillingPerk", "kindling",PERK+"IgnitePerk",
            "immolation",PERK+"ImmolatePerk", "life_drain",PERK+"VampiricPerk",
            "shock",ELEMENTAL+"ShockPerk","spore",ELEMENTAL+"SporePerk");
    private static final Map<String,String> MODIFIERS = Map.of("whirlisprig",PERK+"SaturationPerk",
            "summon",ELEMENTAL+"SummonPerk","reach","com.github.jarva.arsadditions.common.perk.ReachPerk");
    private ArsThreadEvents() {}

    static void register() {
        // Jump strength is predicted locally. Never trust a client-supplied slot or tier.
        for (int level : List.of(1,2,3)) {
            String key = ROOT+"heights/"+level;
            PassivePowers.register(key, player -> enabled(player) && tier(player,"heights")==level
                    ? Set.of(ROOT+"heights") : Set.of());
        }
    }

    private static boolean enabled(ServerPlayer player) {
        return PathRegistry.activation(PATH, ROOT+"chilling") != null && ClothingApi.isUnarmored(player)
            && ModList.get().getModContainerById("ars_nouveau")
                .filter(mod -> mod.getModInfo().getVersion().toString().equals("5.14.0")).isPresent();
    }

    private static int tier(ServerPlayer player, String key) {
        String skill = ROOT + key;
        if (PathRegistry.activation(PATH,skill)==null) return 0;
        int slot = SkillActivation.threadSlot(player, skill);
        if (slot == 0 || !SkillActivation.active(player, PATH, skill)) return 0;
        return ArsThreadSlots.tier(ProgressionApi.track(player, PATH), slot);
    }

    public static int count(LivingEntity wearer, Object perk) {
        if (perk == null) return 0;
        String type = perk.getClass().getName();
        if (!(wearer instanceof ServerPlayer player)) {
            if (type.equals(PERK+"JumpHeightPerk") && wearer instanceof Player local
                    && local.level().isClientSide() && ClothingApi.isUnarmored(local))
                for (int level=3;level>0;level--) if (ClientPowerSnapshot.leased(local,ROOT+"heights/"+level)) return level;
            return 0;
        }
        if (!enabled(player)) return 0;
        if (type.equals(PERK+"JumpHeightPerk")) return tier(player,"heights");
        if (type.equals(PERK+"RepairingPerk")) return tier(player,"repairing");
        for (var entry : SPELLS.entrySet()) if (type.equals(entry.getValue())) return tier(player,entry.getKey());
        return 0;
    }

    /** Do not manufacture armor stacks or append a second copy to a native equipment loadout. */
    public static void append(ServerPlayer player, List<Object> result) {
        if (!result.isEmpty() || !enabled(player)) return;
        for (var entry : SPELLS.entrySet()) {
            int level = tier(player, entry.getKey());
            if (level == 0) continue;
            try {
                Class<?> slot = Class.forName(ARS+"api.perk.PerkSlot");
                Object tier = slot.getField(switch(level) { case 3 -> "THREE"; case 2 -> "TWO"; default -> "ONE"; }).get(null);
                Object perk = Class.forName(entry.getValue()).getField("INSTANCE").get(null);
                var constructor = Class.forName(ARS+"api.perk.PerkInstance").getConstructor(slot,Class.forName(ARS+"api.perk.IPerk"));
                result.add(constructor.newInstance(tier,perk));
            } catch (ReflectiveOperationException | LinkageError incompatible) {
                // An unavailable optional extension must not suppress unrelated threads.
            }
        }
    }

    /** Use the native non-linear slot values, including Summoning's zero attack at tier I. */
    static void attributes(ServerPlayer player, Map<ResourceLocation,String> desired) {
        if (!enabled(player)) return;
        for (var entry : MODIFIERS.entrySet()) {
            int rank = tier(player,entry.getKey());
            if (rank==0) continue;
            try {
                Object perk = Class.forName(entry.getValue()).getField("INSTANCE").get(null);
                if (!(call(perk,"applyAttributeModifiers",ItemAttributeModifiers.EMPTY,ItemStack.EMPTY,rank,
                        EquipmentSlotGroup.ANY) instanceof ItemAttributeModifiers modifiers)) continue;
                int index = 0;
                for (var effect : modifiers.modifiers()) {
                    var instance = player.getAttribute(effect.attribute());
                    var name = BuiltInRegistries.ATTRIBUTE.getKey(effect.attribute().value());
                    if (instance==null || name==null) continue;
                    var id = ResourceLocation.parse(ROOT+entry.getKey()+"/"+index++);
                    var modifier = effect.modifier();
                    OwnedAttributeModifiers.reconcileTransient(instance,id,modifier.amount(),modifier.operation());
                    desired.put(id,name.toString());
                }
            } catch (ReflectiveOperationException | LinkageError unavailable) {
                // Optional add-on absent or incompatible.
            }
        }
    }

    /** The original sacrificed thread holds Ars' native isActive tag across sleep, toggles and death.
     * LivingDeathEvent fires at zero health, so this cannot use the normal alive-only activation filter. */
    @SuppressWarnings("unchecked")
    public static Object undying(ServerPlayer player, Object perk) {
        if (perk==null || !perk.getClass().getName().equals(PERK+"TotemPerk") || !enabled(player)
                || player.isCreative() || player.isSpectator() || NewbieMode.isNewbie(player)
                || ClothingApi.powersSuspended(player,PATH)) return null;
        String id = ROOT+"undying";
        var track = ProgressionApi.track(player,PATH);
        if (!track.joined() || track.skillRank(id)<1 || !PathRegistry.skillEligible(player,PATH,id)
                || ArsThreadSlots.tier(track,SkillActivation.threadSlot(player,id))<3) return null;
        var stack = player.getData(ProgressionAttachments.INNER_UNDYING.get());
        if (stack.isEmpty()) return null;
        try {
            var holder = staticCall(ARS+"api.util.PerkUtil","getPerkHolder",stack);
            if (holder==null) {
                holder = Class.forName(ARS+"common.items.data.ArmorPerkHolder").getConstructor().newInstance();
                holder = call(holder,"setTagForPerk",perk,call(perk,"getInitTag"));
                var key = field(Class.forName(ARS+"setup.registry.DataComponentRegistry"),"ARMOR_PERKS");
                if (holder==null || !(call(key,"get") instanceof DataComponentType<?> component)) return null;
                stack.set((DataComponentType<Object>) component,holder);
            }
            return Class.forName("oshi.util.tuples.Pair").getConstructor(Object.class,Object.class).newInstance(stack,holder);
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            return null;
        }
    }
}
