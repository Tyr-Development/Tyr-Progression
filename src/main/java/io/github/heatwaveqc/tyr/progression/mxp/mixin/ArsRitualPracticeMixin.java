package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect;
import io.github.heatwaveqc.tyr.progression.runtime.MonkTraining;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only terminal successes verified in Ars 5.14.0. Some other rituals call
 * setFinished on failure too. onEnd is cleanup and may run after cancellation. */
@Pseudo
@Mixin(targets="com.hollingsworth.arsnouveau.api.ritual.AbstractRitual",remap=false)
abstract class ArsRitualPracticeMixin {
    @Inject(method="setFinished()V",at=@At("HEAD"),require=0,remap=false)
    private void tyr$completed(CallbackInfo callback){
        switch(getClass().getName()){
            case "com.hollingsworth.arsnouveau.common.ritual.RitualSunrise",
                 "com.hollingsworth.arsnouveau.common.ritual.RitualMoonfall",
                 "com.hollingsworth.arsnouveau.common.ritual.RitualCloudshaper",
                 "com.hollingsworth.arsnouveau.common.ritual.RitualPillagerRaid" -> {}
            default -> {return;}
        }
        if(ModList.get().getModContainerById("ars_nouveau")
            .filter(mod->"5.14.0".equals(mod.getModInfo().getVersion().toString())).isEmpty()
            || !(MxpReflect.call(this,"getWorld") instanceof ServerLevel level)
            || !Boolean.TRUE.equals(MxpReflect.call(this,"isRunning"))
            || !(MxpReflect.field(this,"playerUUID") instanceof UUID owner))return;
        var player=level.getServer().getPlayerList().getPlayer(owner);
        if(player!=null){
            MonkTraining.event(player,"ritual");
            io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.Fieldwork.ritual(player,"ars_nouveau");
        }
    }
}
