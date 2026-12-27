package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.Ideaspace;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="com.moratan251.psitweaks.common.storage.idea.IdeaStorageService",remap=false)
abstract class IdeaStorageServiceMixin {
    @Inject(method="get(Lnet/minecraft/server/MinecraftServer;Ljava/util/UUID;)Lcom/moratan251/psitweaks/common/storage/idea/PlayerIdeaStorage;",at=@At("RETURN"),require=0)
    private static void tyr$resolve(MinecraftServer server,UUID owner,CallbackInfoReturnable<?> result){
        if(result.getReturnValue() instanceof Ideaspace.Owned storage &&
                ModList.get().getModContainerById("psitweaks")
                    .filter(m->Ideaspace.VERSION.equals(m.getModInfo().getVersion().toString())).isPresent())
            storage.tyr$owner(server,owner);
    }
}
