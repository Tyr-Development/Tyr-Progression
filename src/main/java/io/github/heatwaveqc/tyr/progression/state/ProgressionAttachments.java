package io.github.heatwaveqc.tyr.progression.state;

import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import io.github.heatwaveqc.tyr.progression.core.PlayerProfile;
import net.minecraft.world.item.ItemStack;
import io.github.heatwaveqc.tyr.progression.runtime.relics.InnerRelic;
import io.github.heatwaveqc.tyr.progression.runtime.relics.RelicAssimilation;
import net.minecraft.resources.ResourceLocation;
import java.util.Map;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import java.util.function.Supplier;

public final class ProgressionAttachments {
    private ProgressionAttachments() {}

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ProgressionMod.MOD_ID);
    public static final Supplier<AttachmentType<String>> LAST_SKILL_TREE =
        ATTACHMENTS.register("last_skill_tree", () -> AttachmentType.builder(() -> "")
            .serialize(com.mojang.serialization.Codec.STRING).copyOnDeath().build());
    // A navigation preference only. Never used by Path access, activation or settlement.
    public static final Supplier<AttachmentType<String>> LAST_MONK_PAGE =
        ATTACHMENTS.register("last_monk_page", () -> AttachmentType.builder(() -> "")
            .serialize(com.mojang.serialization.Codec.STRING).copyOnDeath().build());
    public static final Supplier<AttachmentType<Modes>> PLAYER_MODES =
        ATTACHMENTS.register("player_modes", () -> AttachmentType.builder(Modes::empty)
            .serialize(Modes.CODEC).copyOnDeath().build());
    public static final Supplier<AttachmentType<Map<ResourceLocation,ItemStack>>> INNER_EIDOLON =
        ATTACHMENTS.register("inner_eidolon", () -> AttachmentType.builder(() -> Map.<ResourceLocation,ItemStack>of())
            .serialize(com.mojang.serialization.Codec.unboundedMap(ResourceLocation.CODEC,ItemStack.CODEC))
            .copyOnDeath().build());
    public static final Supplier<AttachmentType<Map<ResourceLocation,InnerRelic>>> INNER_RELICS =
        ATTACHMENTS.register("inner_relics", () -> AttachmentType.builder(() -> Map.<ResourceLocation,InnerRelic>of())
            .serialize(com.mojang.serialization.Codec.unboundedMap(ResourceLocation.CODEC,InnerRelic.CODEC))
            .copyOnDeath().build());
    public static final Supplier<AttachmentType<RelicAssimilation.Session>> RELIC_SESSION =
        ATTACHMENTS.register("relic_session", () -> AttachmentType.builder(RelicAssimilation.Session::new).build());
    public static final Supplier<AttachmentType<Boolean>> CURIO_INCIDENT =
        ATTACHMENTS.register("curio_incident", () -> AttachmentType.builder(() -> false)
            .serialize(com.mojang.serialization.Codec.BOOL).copyOnDeath().build());
    public static final Supplier<AttachmentType<java.util.Map<net.minecraft.resources.ResourceLocation,Integer>>> SPELL_AFFINITIES =
        ATTACHMENTS.register("spell_affinities", () -> AttachmentType.builder(
            () -> java.util.Map.<net.minecraft.resources.ResourceLocation,Integer>of())
            .serialize(com.mojang.serialization.Codec.unboundedMap(net.minecraft.resources.ResourceLocation.CODEC,
                com.mojang.serialization.Codec.intRange(1, Integer.MAX_VALUE))).copyOnDeath().build());
    public static final Supplier<AttachmentType<Map<String,ItemStack>>> MARTIAL_ITEMS =
        ATTACHMENTS.register("martial_items", () -> AttachmentType.builder(() -> Map.<String,ItemStack>of())
            .serialize(com.mojang.serialization.Codec.unboundedMap(com.mojang.serialization.Codec.STRING,
                ItemStack.CODEC)).copyOnDeath().build());
    public static final Supplier<AttachmentType<java.util.Map<String,ItemStack>>> BOTANICAL_ITEMS =
        ATTACHMENTS.register("botanical_items", () -> AttachmentType.builder(() -> java.util.Map.<String,ItemStack>of())
            .serialize(com.mojang.serialization.Codec.unboundedMap(com.mojang.serialization.Codec.STRING,
                ItemStack.CODEC)).copyOnDeath().build());
    public static final Supplier<AttachmentType<java.util.Map<String,ItemStack>>> ASTRAL_BINDINGS =
        ATTACHMENTS.register("astral_bindings", () -> AttachmentType.builder(() -> java.util.Map.<String,ItemStack>of())
            .serialize(com.mojang.serialization.Codec.unboundedMap(com.mojang.serialization.Codec.STRING,
                ItemStack.CODEC)).copyOnDeath().build());
    public static final Supplier<AttachmentType<java.util.Map<String,ItemStack>>> SENTIENT_OFFERINGS =
        ATTACHMENTS.register("sentient_offerings", () -> AttachmentType.builder(() -> java.util.Map.<String,ItemStack>of())
            .serialize(com.mojang.serialization.Codec.unboundedMap(com.mojang.serialization.Codec.STRING,
                ItemStack.CODEC)).copyOnDeath().build());
    public static final Supplier<AttachmentType<java.util.Map<String,ItemStack>>> INNER_PSI =
        ATTACHMENTS.register("inner_psi", () -> AttachmentType.builder(() -> java.util.Map.<String,ItemStack>of())
            .serialize(com.mojang.serialization.Codec.unboundedMap(com.mojang.serialization.Codec.STRING,
                ItemStack.CODEC)).copyOnDeath().build());
    public static final Supplier<AttachmentType<ItemStack>> INNER_STAFF =
        ATTACHMENTS.register("inner_staff", () -> AttachmentType.builder(() -> ItemStack.EMPTY)
            .serialize(ItemStack.OPTIONAL_CODEC).copyOnDeath().build());
    public static final Supplier<AttachmentType<ItemStack>> VIS_WAND =
        ATTACHMENTS.register("vis_wand", () -> AttachmentType.builder(() -> ItemStack.EMPTY)
            .serialize(ItemStack.OPTIONAL_CODEC).copyOnDeath().build());
    public static final Supplier<AttachmentType<ItemStack>> INNER_WAND =
        ATTACHMENTS.register("inner_wand", () -> AttachmentType.builder(() -> ItemStack.EMPTY)
            .serialize(ItemStack.OPTIONAL_CODEC).copyOnDeath().build());
    public static final Supplier<AttachmentType<ItemStack>> INNER_UNDYING =
        ATTACHMENTS.register("inner_undying", () -> AttachmentType.builder(() -> ItemStack.EMPTY)
            .serialize(ItemStack.OPTIONAL_CODEC).copyOnDeath().build());
    public static final Supplier<AttachmentType<ItemStack>> INNER_SPELLBOOK =
        ATTACHMENTS.register("inner_spellbook", () -> AttachmentType.builder(() -> ItemStack.EMPTY)
            .serialize(ItemStack.OPTIONAL_CODEC).copyOnDeath().build());
    public static final Supplier<AttachmentType<ItemStack>> INNER_PHIAL =
        ATTACHMENTS.register("inner_phial", () -> AttachmentType.builder(() -> ItemStack.EMPTY)
            .serialize(ItemStack.OPTIONAL_CODEC).copyOnDeath().build());
    public static final Supplier<AttachmentType<Discoveries>> FOOD_HISTORY =
        ATTACHMENTS.register("food_history", () -> AttachmentType.builder(Discoveries::empty)
            .serialize(Discoveries.CODEC).copyOnDeath().build());
    public static final Supplier<AttachmentType<MutationLedger>> MUTATIONS =
        ATTACHMENTS.register("mutations", () -> AttachmentType.builder(MutationLedger::empty)
            .serialize(MutationLedger.codec()).copyOnDeath().build());
    public static final Supplier<AttachmentType<TooltipMilestones>> TOOLTIP_MILESTONES =
        ATTACHMENTS.register("tooltip_milestones", () -> AttachmentType.builder(TooltipMilestones::empty)
            .serialize(TooltipMilestonesCodec.CODEC).copyOnDeath().build());
    public static final Supplier<AttachmentType<io.github.heatwaveqc.tyr.progression.runtime.resources.ResourceState>> PATH_RESOURCES =
        ATTACHMENTS.register("path_resources", () -> AttachmentType.builder(
            io.github.heatwaveqc.tyr.progression.runtime.resources.ResourceState::empty)
            .serialize(io.github.heatwaveqc.tyr.progression.runtime.resources.ResourceStateCodec.CODEC)
            .copyOnDeath().build());
    // Entity-only serialized owner/identity/wait receipt; never copied to a new player.
    public static final Supplier<AttachmentType<String>> COMPANION =
        ATTACHMENTS.register("companion", () -> AttachmentType.builder(() -> "")
            .serialize(com.mojang.serialization.Codec.STRING).build());
    public static final Supplier<AttachmentType<Long>> CHARM_UNTIL =
        ATTACHMENTS.register("charm_until", () -> AttachmentType.builder(() -> 0L)
            .serialize(com.mojang.serialization.Codec.LONG).build());
    public static final Supplier<AttachmentType<CombatProof>> COMBAT_PROOF =
        ATTACHMENTS.register("combat_proof", () -> AttachmentType.builder(CombatProof::empty)
            .serialize(CombatProofCodec.CODEC).build());
    public static final Supplier<AttachmentType<PathDiscoveries>> PATH_DISCOVERIES =
        ATTACHMENTS.register("path_discoveries", () -> AttachmentType.builder(PathDiscoveries::empty)
            .serialize(PathDiscoveriesCodec.CODEC).copyOnDeath().build());
    // No serializer or copyOnDeath. Login, replacement and respawn start with a fresh read model.
    public static final Supplier<AttachmentType<PlayerProfile>> PROFILE =
        ATTACHMENTS.register("profile", () -> AttachmentType.builder(PlayerProfile::new).build());
    public static final Supplier<AttachmentType<Ledger>> LEDGER =
        ATTACHMENTS.register("ledger", () -> AttachmentType.builder(Ledger::empty)
            .serialize(LedgerCodec.CODEC).copyOnDeath().build());
}
