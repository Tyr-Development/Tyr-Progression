package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MahouPracticePayments;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Only active uses. Staff of Emrys has a separate passive lightning drain. */
@Pseudo
@Mixin(targets={"stepsword.mahoutsukai.item.emrys.StaffEmrys",
    "stepsword.mahoutsukai.item.spells.mystic.MysticStaff.MysticStaff",
    "stepsword.mahoutsukai.item.spells.mystic.SpatialDisorientation.SpatialDisorientationStaff"},remap=false)
public abstract class MahouStaffPriceMixin {
    @WrapOperation(method="onUseTick",
        at=@At(value="INVOKE",target="Lstepsword/mahoutsukai/mana/PlayerManaManager;drainMana(Lnet/minecraft/world/entity/player/Player;IZZ)I"),
        require=0,remap=false)
    private int tyr$staffPayment(Player p,int nominal,boolean a,boolean b,Operation<Integer> original){
        return MahouPracticePayments.cast(p,nominal,true,cost->original.call(p,cost,a,b));
    }
}
