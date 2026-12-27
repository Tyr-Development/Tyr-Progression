package io.github.heatwaveqc.tyr.progression.mxp.mixin;

import io.github.heatwaveqc.tyr.progression.runtime.Ideaspace;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="com.moratan251.psitweaks.common.storage.idea.PlayerIdeaStorage",remap=false)
abstract class PlayerIdeaStorageMixin implements Ideaspace.Owned {
    @Unique private MinecraftServer tyr$server;
    @Unique private UUID tyr$id;
    @Override public void tyr$owner(MinecraftServer server,UUID owner){
        tyr$server=server;
        tyr$id=owner;
    }
    @Inject(method="maxItemTypes()I",at=@At("RETURN"),cancellable=true,require=0)
    private void tyr$capacity(CallbackInfoReturnable<Integer> result){
        if(tyr$server!=null)result.setReturnValue(Ideaspace.limit(tyr$server,tyr$id,result.getReturnValueI(),0));
    }
    @Inject(method="markChanged()V",at=@At("RETURN"),require=0)
    private void tyr$stored(CallbackInfo ci){
        if(tyr$server==null)return;
        Object count=io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect.call(this,"itemTypeCount");
        if(count instanceof Integer types && types>=256)Ideaspace.limit(tyr$server,tyr$id,0,types);
    }
}
