package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.foundation.IntrinsicCasting;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import static io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect.*;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** Ars 5.14.0. Retain the native sacrificed book's ten editable slots. A parchment or
 * book supplies a recipe only, never knowledge, materials, creative status or mana. */
public final class ArsFocus implements IntrinsicCasting.Adapter<ServerPlayer> {
    private static final String ARS = "com.hollingsworth.arsnouveau.";
    private static final List<String> BOOKS = List.of("novice_spell_book","apprentice_spell_book","archmage_spell_book");
    private static final Set<String> SOURCES = Set.of("spell_parchment","novice_spell_book","apprentice_spell_book","archmage_spell_book");

    public static void remember(ServerPlayer player, String deed, ItemStack hand) {
        if (deed.equals(IntrinsicFocus.ROOT + "ars_thread_undying_1")
                && BuiltInRegistries.ITEM.getKey(hand.getItem()).toString().equals("ars_nouveau:thread_undying"))
            player.setData(ProgressionAttachments.INNER_UNDYING.get(),hand.copyWithCount(1));
        if (deed.equals(IntrinsicFocus.ROOT + "ars_reservoir_1")
                && BuiltInRegistries.ITEM.getKey(hand.getItem()).toString().equals("ars_nouveau:novice_spell_book"))
            player.setData(ProgressionAttachments.INNER_SPELLBOOK.get(), hand.copyWithCount(1));
    }

    @Override public String id() { return IntrinsicFocus.ROOT + "ars_focus"; }
    @Override public boolean supports(IntrinsicCasting.Input input) { return input == IntrinsicCasting.Input.DEDICATED_KEY; }
    @Override public boolean available(ServerPlayer player) { return true; }

    private static Object caster(ItemStack stack) {
        return staticCall(ARS + "api.registry.SpellCasterRegistry","from",stack);
    }

    private static boolean known(ServerPlayer player, Object spell, int tier) {
        if (spell == null || !Boolean.TRUE.equals(call(spell, "isValid"))
                || !(call(spell, "recipe") instanceof Iterable<?> parts)) return false;
        var cap = staticCall(ARS + "setup.registry.CapabilityRegistry","getPlayerDataCap",player);
        for (var part : parts) {
            if (!Boolean.TRUE.equals(call(cap,"knowsGlyph",part)) || !Boolean.TRUE.equals(call(part,"isEnabled"))
                    || !(field(call(part,"getConfigTier"),"value") instanceof Integer level)
                    || level < 1 || level > tier) return false;
        }
        var api = staticCall(ARS + "api.ArsNouveauAPI","getInstance");
        var validator = call(api,"getSpellCraftingSpellValidator");
        return call(validator,"validate",call(spell,"unsafeList")) instanceof List<?> errors && errors.isEmpty();
    }

    private static boolean edit(ServerPlayer player, ItemStack book, Object caster, int tier) {
        ItemStack source = player.getOffhandItem();
        Object next;
        if (source.isEmpty()) next = call(caster, "setNextSlot");
        else {
            var id = BuiltInRegistries.ITEM.getKey(source.getItem());
            if (!id.getNamespace().equals("ars_nouveau") || !SOURCES.contains(id.getPath())) return false;
            var spell = call(caster(source), "getSpell");
            if (!known(player, spell, tier)) return invalid(player);
            next = call(caster, "setSpell", spell);
        }
        if (next == null || !(call(next,"getCurrentSlot") instanceof Integer slot)) return false;
        call(next,"saveToStack",book);
        if (!next.equals(caster(book))) return false;
        player.setData(ProgressionAttachments.INNER_SPELLBOOK.get(), book);
        player.displayClientMessage(Component.literal("Ars " + (slot + 1) + " • " + call(next,"getSpellName")), true);
        return true;
    }

    private static boolean invalid(ServerPlayer player) {
        player.displayClientMessage(Component.literal("Choose a valid spell with known glyphs within your book tier."),true);
        return false;
    }

    @Override public boolean initiate(ServerPlayer player, IntrinsicCasting.Input input) {
        int tier = PathPowers.rank(player,"monk/ars_archmage") > 0 ? 3
                : PathPowers.rank(player,"monk/ars_apprentice") > 0 ? 2 : 1;
        var item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("ars_nouveau:" + BOOKS.get(tier-1))).orElse(null);
        if (item == null || !item.isEnabled(player.level().enabledFeatures()) || player.getCooldowns().isOnCooldown(item)) return false;
        ItemStack saved = player.getData(ProgressionAttachments.INNER_SPELLBOOK.get());
        // Existing novice offerings predate retention. Recover an empty native book only.
        ItemStack book = saved.isEmpty() ? item.getDefaultInstance() : saved.copy();
        var caster = caster(book);
        if (caster == null || !(call(caster, "getMaxSlots") instanceof Integer count) || count != 10) return false;
        if (player.isShiftKeyDown()) return edit(player,book,caster,tier);
        var spell = call(caster,"getSpell");
        if (!known(player,spell,tier)) return invalid(player);
        // Native server use updates the player's real mana-tier and glyph bonuses.
        // The cast then follows PacketCastSpell's native resolver, with the real empty hand.
        item.use(player.level(),player,InteractionHand.MAIN_HAND);
        return SpellTraining.intrinsicBook(player,()->call(caster,"castSpell",player.level(),player,InteractionHand.MAIN_HAND,
                Component.translatable("ars_nouveau.invalid_spell"),spell) != null);
    }
}
