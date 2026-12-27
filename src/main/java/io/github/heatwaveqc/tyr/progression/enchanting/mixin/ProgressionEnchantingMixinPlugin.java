package io.github.heatwaveqc.tyr.progression.enchanting.mixin;

import io.github.heatwaveqc.tyr.progression.enchanting.foundation.EnchantingProviderPolicy;
import java.util.List;
import java.util.Set;
import io.github.heatwaveqc.tyr.library.compat.NeoForgeProviderVersions;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Feature-local early provider check; never resolve optional target classes here. */
public final class ProgressionEnchantingMixinPlugin implements IMixinConfigPlugin {
    private static final String PREFIX = "io.github.heatwaveqc.tyr.progression.enchanting.mixin.";

    @Override public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (!mixinClassName.startsWith(PREFIX)) return false;
        return switch (mixinClassName.substring(PREFIX.length())) {
            case "CapturingMixin" -> EnchantingProviderPolicy.spawners(NeoForgeProviderVersions.early());
            case "TemptationMixin", "ApothicTechniqueMixin", "ApothicBoonMixin" ->
                EnchantingProviderPolicy.techniques(NeoForgeProviderVersions.early());
            case "EidolonPersonalFilterMixin" -> EnchantingProviderPolicy.eidolon(NeoForgeProviderVersions.early());
            case "PortableAnvilOpenMixin" -> EnchantingProviderPolicy.anvil(NeoForgeProviderVersions.early());
            case "ApothicPersonalFilterMixin", "PortableEnchantingOpenMixin",
                 "PortableEnchantingLegacyMenuMixin", "PortableEnchantingLegacyBooksMixin" ->
                EnchantingProviderPolicy.enchanting(NeoForgeProviderVersions.early());
            default -> false;
        };
    }
    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
