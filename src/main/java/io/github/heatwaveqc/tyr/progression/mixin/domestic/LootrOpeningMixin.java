package io.github.heatwaveqc.tyr.progression.mixin.domestic;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.Fieldwork;
import java.util.OptionalInt;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lootr 1.11.38.127. Pair the provider's first-opener branch with its successful visible menu. */
@Pseudo
@Mixin(targets="noobanidus.mods.lootr.common.impl.DefaultLootrAPIImpl",remap=false)
abstract class LootrOpeningMixin {
    private static final String OPEN="handleProviderOpen(Lnoobanidus/mods/lootr/common/api/data/ILootrInfoProvider;Lnet/minecraft/server/level/ServerPlayer;Lnoobanidus/mods/lootr/common/api/MenuBuilder;Z)V";

    @Inject(method=OPEN,at=@At(value="INVOKE",target="Lnoobanidus/mods/lootr/common/api/registry/LootrRegistry;getStatTrigger()Lnoobanidus/mods/lootr/common/api/advancement/ILootedStatTrigger;"),require=0,remap=false)
    private void tyr$first(@Coerce Object provider,ServerPlayer player,@Coerce Object builder,boolean hide,
            CallbackInfo ci,@Share("tyrContainer") LocalRef<UUID> container) {
        if (!hide) container.set(Fieldwork.containerId(provider));
    }

    @WrapOperation(method=OPEN,at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayer;openMenu(Lnet/minecraft/world/MenuProvider;)Ljava/util/OptionalInt;"),require=0,remap=false)
    private OptionalInt tyr$opened(ServerPlayer player,MenuProvider provider,Operation<OptionalInt> original,
            @Share("tyrContainer") LocalRef<UUID> container) {
        var result=original.call(player,provider);
        if (result.isPresent() && container.get()!=null) Fieldwork.opened(player,container.get());
        return result;
    }
}
