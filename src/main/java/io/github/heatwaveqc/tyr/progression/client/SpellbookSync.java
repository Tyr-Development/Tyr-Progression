package io.github.heatwaveqc.tyr.progression.client;

import com.mojang.logging.LogUtils;
import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Rebuild native client selection once after the local equipment sync burst.
 * The server constructs a fresh manager on every cast. No inventory or cast writes. */
@EventBusSubscriber(modid=ProgressionMod.MOD_ID,value=Dist.CLIENT)
public final class SpellbookSync {
    private SpellbookSync(){}
    private static WeakReference<LocalPlayer> pending;
    private static boolean failed;
    private static final class Supported {
        static final boolean VALUE=version("curios","9.6.1+1.21.1")&&version("irons_spellbooks","1.21.1-3.16.4");
        static boolean version(String id,String expected){
            return ModList.get().getModContainerById(id)
                .map(c->expected.equals(c.getModInfo().getVersion().toString())).orElse(false);
        }
    }
    public static void changed(Object packet,boolean singleSlot){
        var player=Minecraft.getInstance().player;
        if(player==null||failed||!Supported.VALUE)return;
        try{
            var type=packet.getClass();
            int entity=singleSlot?(int)type.getMethod("entityId").invoke(packet):type.getField("entityId").getInt(packet);
            if(entity!=player.getId()||singleSlot&&!"spellbook".equals(type.getMethod("curioId").invoke(packet)))return;
            pending=new WeakReference<>(player);
        }catch(ReflectiveOperationException | LinkageError error){disable(error);}
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        if(pending==null)return;
        var player=pending.get();
        pending=null;
        if(player==null||player!=Minecraft.getInstance().player||failed)return;
        try{
            Class.forName("io.redspace.ironsspellbooks.player.ClientMagicData")
                .getMethod("updateSpellSelectionManager").invoke(null);
        }catch(ReflectiveOperationException | LinkageError error){disable(error);}
    }
    private static void disable(Throwable error){
        failed=true;
        LogUtils.getLogger().warn("Unable to refresh Iron's spell selection after Curios sync",error);
    }
}
