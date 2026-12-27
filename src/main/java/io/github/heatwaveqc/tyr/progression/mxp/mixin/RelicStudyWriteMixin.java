package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.relics.StudyAddresses;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** In 0.12.9 all eleven callbacks mutate the gathered stack in place before
 * redundantly setting the same stack on the physical slot. Leave validation,
 * native XP charges, research, and the physical path entirely with Relics. */
@Pseudo
@Mixin(targets={
        "it.hurts.sskirillss.relics.network.packets.description.ability.C2SChangeAbilityMode",
        "it.hurts.sskirillss.relics.network.packets.description.ability.C2SChangeAbilityRankModifier",
        "it.hurts.sskirillss.relics.network.packets.description.ability.C2SPacketAbilityUnlock",
        "it.hurts.sskirillss.relics.network.packets.description.relic.C2SChangeRelicOptionFlawlessVisual",
        "it.hurts.sskirillss.relics.network.packets.description.synergy.C2SChangeSynergyMode",
        "it.hurts.sskirillss.relics.network.packets.description.synergy.C2SChangeSynergyRankModifier",
        "it.hurts.sskirillss.relics.network.packets.leveling.FixLevelingPoints",
        "it.hurts.sskirillss.relics.network.packets.leveling.PacketAbilityTweak",
        "it.hurts.sskirillss.relics.network.packets.leveling.PacketRelicTweak",
        "it.hurts.sskirillss.relics.network.packets.research.PacketManageLink",
        "it.hurts.sskirillss.relics.network.packets.research.PacketResearchHint"
},remap=false)
public abstract class RelicStudyWriteMixin {
    @Inject(method="lambda$handle$0",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/inventory/AbstractContainerMenu;getSlot(I)Lnet/minecraft/world/inventory/Slot;"),
            cancellable=true,require=0,allow=1,remap=false)
    private void tyr$retained(IPayloadContext context, CallbackInfo callback) {
        if (MxpReflect.call(this,"getSlot") instanceof Integer slot && StudyAddresses.internal(slot)) callback.cancel();
    }
}
