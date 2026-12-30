package io.github.heatwaveqc.tmm.transformations.mixin;

import io.github.heatwaveqc.tyr.progression.foundation.NativeProviderVersions;
import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Reject optional mixins unless the exactly audited target binary is loaded. */
public final class DracolichMixinPlugin implements IMixinConfigPlugin {
    @Override public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        LoadingModList list = LoadingModList.get();
        if (list == null) return false;
        String hook = mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);
        if (hook.startsWith("Dracolich"))
            return reviewed(list,"dragonsurvival",NativeProviderVersions::dragon)
                && reviewed(list,"geckolib",NativeProviderVersions::dracolichGeckoLib);
        return switch (hook) {
            case "GoetyDracolichAcquisitionMixin" ->
                pinned(list, "goety", "3.2.3");
            case "ArchlichTypedDeathMixin", "ArchlichTypedDrainMixin" -> {
                var versions=io.github.heatwaveqc.tyr.library.compat.NeoForgeProviderVersions.early();
                yield io.github.heatwaveqc.tyr.progression.foundation.PhylacteryCapacityPolicy.supported(
                    versions.apply("witchery"),versions.apply("witchery_forbidden_magic"));
            }
            case "ForbiddenMagicDracolichAcquisitionMixin" ->
                NativeProviderVersions.forbiddenPair(io.github.heatwaveqc.tyr.library.compat.NeoForgeProviderVersions.early());
            case "DragonSurvivalDeathRepeatMixin", "NewbieDragonAcquisitionMixin" ->
                reviewed(list,"dragonsurvival",NativeProviderVersions::dragon);
            case "NewbieVampireAcquisitionMixin", "NewbieWerewolfAcquisitionMixin",
                 "JawrVampireFoodPenaltyMixin" ->
                reviewed(list,"witchery",NativeProviderVersions::witchery);
            case "BotaniaThermalilyNoCooldownMixin", "BotaniaThermalilyFiftyEndoflamesMixin" ->
                list.getMods().stream().anyMatch(mod -> mod.getModId().equals("botania")
                    && NativeProviderVersions.botania(mod.getVersion().toString()));
            case "MahouCatalystExchangeMixin", "MahouFaeFoodMixin" ->
                reviewed(list,"mahoutsukai",NativeProviderVersions::mahou);
            default -> false; // Explicitly review every future optional target
        };
    }

    private static boolean reviewed(LoadingModList list,String modId,java.util.function.Predicate<String> version){
        return list.getMods().stream().anyMatch(mod -> mod.getModId().equals(modId)&&version.test(mod.getVersion().toString()));
    }
    private static boolean pinned(LoadingModList list, String modId, String version) {
        return list.getMods().stream().anyMatch(mod ->
            mod.getModId().equals(modId) && mod.getVersion().toString().equals(version));
    }

    @Override public void onLoad(String mixinPackage) { }
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) { }
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) { }
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) { }
}
