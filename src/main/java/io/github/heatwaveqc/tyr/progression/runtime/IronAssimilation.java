package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import io.github.heatwaveqc.tyr.progression.runtime.curios.CurioAccess;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import static io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect.*;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Iron's 3.16.4. Keep the original cooldown, summon, teleport and passive event handlers.
 * The only native equipment predicate we extend is the one used by these six Curios. */
public final class IronAssimilation {
    private IronAssimilation() {}
    private static final String API = "io.redspace.ironsspellbooks.";
    private static final String AFFINITY = "affinity_ring";
    private static final String AFFINITY_SKILL = IntrinsicFocus.ROOT + "iron_" + AFFINITY;
    private static final Set<String> PASSIVES = Set.of("concentration_amulet","teleportation_amulet",
            "betrayer_signet","greater_conjurers_talisman","lurker_ring","expulsion_ring");
    private static final ResourceKey<DamageType> FIRE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.parse("irons_spellbooks:fire_magic"));
    private static Class<?> magicProjectile;
    private static boolean supported;

    @SuppressWarnings({"rawtypes","unchecked"})
    static void register() {
        try {
            Class<?> level = Class.forName(API + "api.events.ModifySpellLevelEvent", false, IronAssimilation.class.getClassLoader());
            magicProjectile = Class.forName(API + "entity.spells.AbstractMagicProjectile", false, IronAssimilation.class.getClassLoader());
            if (!Event.class.isAssignableFrom(level) || !Projectile.class.isAssignableFrom(magicProjectile)) return;
            Consumer<Event> listener = IronAssimilation::spellLevel;
            NeoForge.EVENT_BUS.addListener((Class) level, (Consumer) listener);
            NeoForge.EVENT_BUS.addListener(IronAssimilation::ricochet);
            NeoForge.EVENT_BUS.addListener(IronAssimilation::immolate);
            supported = true;
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            ProgressionMod.LOGGER.error("Unable to bind Iron's Curio powers", unavailable);
        }
    }

    private static boolean active(ServerPlayer player, String item) {
        return supported && PathPowers.rank(player,"monk/iron_" + item) > 0;
    }

    public static boolean equipped(ServerPlayer player, Item item) {
        if (!supported) return false;
        var id = BuiltInRegistries.ITEM.getKey(item);
        if (!id.getNamespace().equals("irons_spellbooks") || !PASSIVES.contains(id.getPath())
                || !active(player,id.getPath())) return false;
        if (!id.getPath().equals("teleportation_amulet")) return true;
        // Match the native curse threshold without manufacturing a throwable amulet.
        var ender = BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.parse("irons_spellbooks:ender_spell_power"));
        return ender.isPresent() && player.getAttributeValue(ender.get()) > 1.25;
    }

    private static void immolate(LivingDamageEvent.Pre event) {
        if (!event.getSource().is(FIRE) || !(event.getSource().getEntity() instanceof ServerPlayer player)
                || !active(player,"infernal_sorcerer_chestplate")) return;
        var chest = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("irons_spellbooks:infernal_sorcerer_chestplate"));
        if (chest.isPresent() && !player.getCooldowns().isOnCooldown(chest.get())
                && !player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(chest.get()))
            staticCall(API + "effect.ImmolateEffect", "addImmolateStack", event.getEntity(), player);
    }

    private static void ricochet(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || !(event.getEntity() instanceof Projectile projectile)
                || !magicProjectile.isInstance(projectile) || !(projectile.getOwner() instanceof ServerPlayer player)
                || !active(player,"wicked_bone_ring")) return;
        if (call(projectile,"getRicochetLevel") instanceof Integer level && level >= 0 && level < Integer.MAX_VALUE)
            call(projectile, "setRicochetLevel", level + 1);
    }

    public static Map<ResourceLocation,Integer> bonuses(ServerPlayer player) {
        if (!supported || !player.hasData(ProgressionAttachments.SPELL_AFFINITIES.get()) || !active(player,AFFINITY))
            return Map.of();
        return player.getData(ProgressionAttachments.SPELL_AFFINITIES.get());
    }

    private static void spellLevel(Event event) {
        if (!(call(event,"getEntity") instanceof Player player)
                || !(call(call(event,"getSpell"),"getSpellResource") instanceof ResourceLocation spell)) return;
        int bonus = player instanceof ServerPlayer server ? bonuses(server).getOrDefault(spell,0)
                : ClientPowerSnapshot.affinity(player,spell);
        if (bonus > 0 && call(event,"getLevel") instanceof Integer level && level <= Integer.MAX_VALUE - bonus)
            call(event,"addLevels",bonus);
    }

    public static boolean affinity(String path, String skill) {
        return IntrinsicFocus.MONK.equals(path) && AFFINITY_SKILL.equals(skill);
    }

    /** A repeated payment must name the observed balance. Since every valid payment
     * increases it, replaying an older menu request cannot consume a second ring. */
    public static String repeat(ServerPlayer player) {
        long total = player.getData(ProgressionAttachments.SPELL_AFFINITIES.get()).values().stream()
                .mapToLong(Integer::longValue).sum();
        return "tyr_progression:repeat_affinity/" + total;
    }

    private static Map<ResourceLocation,Integer> attune(ServerPlayer player, ItemStack ring) {
        if (!Selectors.item("irons_spellbooks:affinity_ring",ring)) return null;
        Object data = staticCall(API + "api.item.curios.AffinityData","getAffinityData",ring);
        if (!(call(data,"affinityData") instanceof Map<?,?> bonuses) || bonuses.size() != 1) return null;
        var entry = bonuses.entrySet().iterator().next();
        if (!(entry.getKey() instanceof ResourceLocation id) || !(entry.getValue() instanceof Integer bonus)
                || bonus < 1 || id.toString().equals("irons_spellbooks:none")) return null;
        Object spell = staticCall(API + "api.registry.SpellRegistry","getSpell",id);
        if (!id.equals(call(spell,"getSpellResource")) || !Boolean.TRUE.equals(call(spell,"isEnabled"))) return null;
        var next = new HashMap<>(player.getData(ProgressionAttachments.SPELL_AFFINITIES.get()));
        try { next.merge(id, bonus, Math::addExact); }
        catch (ArithmeticException overflow) { return null; }
        return Map.copyOf(next);
    }

    public static boolean pay(ServerPlayer player) {
        if (!supported) return false;
        var next = attune(player, player.getMainHandItem());
        if (next == null) {
            player.displayClientMessage(Component.literal("Offer a Ring of Affinity attuned to one enabled spell."), true);
            return false;
        }
        if (!CurioAccess.payOffering(player, "ring")) return false;
        player.setData(ProgressionAttachments.SPELL_AFFINITIES.get(), next);
        return true;
    }
}
