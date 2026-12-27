package io.github.heatwaveqc.tyr.progression.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import io.github.heatwaveqc.tyr.progression.network.AbilityNetwork;
import io.github.heatwaveqc.tyr.progression.network.ProgressionMenuNetwork;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Optional keybinds can be freely rebound in Controls; all gameplay is validated on server. */
@EventBusSubscriber(modid = ProgressionMod.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ClientKeys {
    private ClientKeys() {}
    private static final String GENERAL = "key.categories.tyr_progression";
    private static final String MONK = NativeSkillKeys.categoryForPath("tyr_progression:monk");
    private static final String DEMON = NativeSkillKeys.categoryForPath("tyr_progression:sexy_demon");
    public static final KeyMapping SKILLS = key("skills",GLFW.GLFW_KEY_K,GENERAL);
    public static final KeyMapping WHEEL = key("focus_wheel",GLFW.GLFW_KEY_UNKNOWN,MONK);
    public static final KeyMapping INNER_RELIC = key("inner_relic",GLFW.GLFW_KEY_UNKNOWN,MONK);
    public static final KeyMapping FOCUS = key("focus_cast",GLFW.GLFW_KEY_UNKNOWN,MONK);
    public static final KeyMapping BLINK = key("blink",GLFW.GLFW_KEY_V,MONK);
    public static final KeyMapping ARMOR = key("armor",GLFW.GLFW_KEY_UNKNOWN,MONK);
    public static final KeyMapping TREASURE = key("treasure",GLFW.GLFW_KEY_UNKNOWN,MONK);
    public static final KeyMapping GLIDE = key("glide",GLFW.GLFW_KEY_UNKNOWN,MONK);
    public static final KeyMapping ORDEAL = key("ordeal",GLFW.GLFW_KEY_UNKNOWN,MONK);
    public static final KeyMapping FEIGN_DEATH = key("feign_death",GLFW.GLFW_KEY_UNKNOWN,MONK);
    public static final KeyMapping NIGHT_VISION=key("enhanced_night_vision",GLFW.GLFW_KEY_UNKNOWN,GENERAL);
    public static final KeyMapping LAVA_VISION=key("lava_vision",GLFW.GLFW_KEY_UNKNOWN,DEMON);
    public static final KeyMapping CHARM=key("charm",GLFW.GLFW_KEY_C,DEMON);
    public static final KeyMapping TAME=new KeyMapping("key.tyr_progression.tame",
            InputConstants.Type.MOUSE,GLFW.GLFW_MOUSE_BUTTON_RIGHT,DEMON);
    private static KeyMapping key(String name,int code,String category) {
        return new KeyMapping("key.tyr_progression."+name,
            InputConstants.Type.KEYSYM,code,category);
    }
    @SubscribeEvent public static void register(RegisterKeyMappingsEvent event) {
        event.register(SKILLS);
        event.register(BLINK);
        event.register(FOCUS);
        event.register(WHEEL);
        event.register(INNER_RELIC);
        event.register(ARMOR);
        event.register(TREASURE);
        event.register(GLIDE);
        event.register(ORDEAL);
        event.register(FEIGN_DEATH);
        event.register(NIGHT_VISION);
        event.register(LAVA_VISION);
        event.register(CHARM);
        event.register(TAME);
        NativeSkillKeys.register(event,FEIGN_DEATH);
    }
    @EventBusSubscriber(modid = ProgressionMod.MOD_ID,value = Dist.CLIENT)
    public static final class Game {
        private Game() {}
        private static net.minecraft.client.player.LocalPlayer lastPlayer;
        private static boolean nativeTaming;
        private static String channel = "";
        private static KeyMapping held;
        private static void cast(String action,KeyMapping key) {
            if (action.isEmpty() || !channel.isEmpty()) return;
            if (io.github.heatwaveqc.tyr.progression.runtime.NativeWandFocus.channel(action) || io.github.heatwaveqc.tyr.progression.runtime.JawrFocus.HAND.equals(action)) {
                channel = action;
                held = key;
            }
            PacketDistributor.sendToServer(new AbilityNetwork.Action(action));
        }
        @SubscribeEvent public static void drawHex(net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered event) {
            if (!event.isUseItem() || event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
            var mc = Minecraft.getInstance();
            if (mc.screen != null || mc.hitResult == null || mc.hitResult.getType() != net.minecraft.world.phys.HitResult.Type.MISS
                    || mc.player == null) return;
            String action = io.github.heatwaveqc.tyr.progression.runtime.HexStaffFocus.selected(mc.player)
                    ? "hex_staff" : io.github.heatwaveqc.tyr.progression.runtime.IntrinsicFocus.clientAction(mc.player);
            if (action.isEmpty()) return;
            event.setCanceled(true);
            event.setSwingHand(false);
            cast(action,mc.options.keyUse);
        }
        @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != lastPlayer) channel = "";
            if (!channel.isEmpty()) {
                if (minecraft.screen != null || !held.isDown()) {
                    PacketDistributor.sendToServer(new AbilityNetwork.Action(
                        io.github.heatwaveqc.tyr.progression.runtime.JawrFocus.HAND.equals(channel)
                            ? io.github.heatwaveqc.tyr.progression.runtime.JawrFocus.RELEASE : "release/" + channel));
                    channel = "";
                } else if (!io.github.heatwaveqc.tyr.progression.runtime.JawrFocus.HAND.equals(channel) && minecraft.player.tickCount % 5 == 0)
                    PacketDistributor.sendToServer(new AbilityNetwork.Action("hold/" + channel));
            }
            if (minecraft.player == null) { lastPlayer=null; NativeSkillKeys.tick(false); return; }
            // When the bindings coincide, keep the actual vanilla interaction pipeline.
            boolean nativeUse=!TAME.isUnbound() && TAME.getKey().equals(minecraft.options.keyUse.getKey())
                    && TAME.getKeyModifier()==minecraft.options.keyUse.getKeyModifier();
            if(lastPlayer!=minecraft.player || nativeTaming!=nativeUse){
                lastPlayer=minecraft.player; nativeTaming=nativeUse;
                PacketDistributor.sendToServer(new AbilityNetwork.Action(nativeUse?"tame_native_on":"tame_native_off"));
            }
            if (minecraft.screen == null) {
                while (SKILLS.consumeClick()) {
                    minecraft.setScreen(new ProgressionScreen(""));
                }
            }
            if (minecraft.screen != null) {
                while(FOCUS.consumeClick()){}
                while(WHEEL.consumeClick()){}
                while(INNER_RELIC.consumeClick()){}
                while(CHARM.consumeClick()){}
                while(TAME.consumeClick()){}
                while(FEIGN_DEATH.consumeClick()){}
                NativeSkillKeys.tick(false);
                return;
            }
            if (WHEEL.consumeClick()) {
                PacketDistributor.sendToServer(new AbilityNetwork.Action("focus_list"));
                while(FOCUS.consumeClick()){}
                return;
            }
            while (FOCUS.consumeClick()) {
                var action = io.github.heatwaveqc.tyr.progression.runtime.IntrinsicFocus.clientAction(minecraft.player);
                cast(action,FOCUS);
            }
            send(INNER_RELIC,"inner_relic");
            send(CHARM,"charm");
            while(TAME.consumeClick()) {
                if(!nativeUse && minecraft.player.getMainHandItem().isEmpty())
                    PacketDistributor.sendToServer(new AbilityNetwork.Action("tame"));
            }
            send(BLINK,"blink");
            send(ARMOR,"armor");
            send(TREASURE,"treasure");
            send(GLIDE,"glide");
            send(ORDEAL,"ordeal");
            send(FEIGN_DEATH,"feign_death");
            send(NIGHT_VISION,"enhanced_night_vision");
            send(LAVA_VISION,"lava_vision");
            NativeSkillKeys.tick(minecraft.getConnection()!=null);
        }
        @SubscribeEvent public static void skillKey(net.neoforged.neoforge.client.event.InputEvent.Key event){
            Minecraft mc=Minecraft.getInstance();
            if(mc.player==null||mc.getConnection()==null||mc.screen!=null||event.getAction()!=GLFW.GLFW_PRESS)return;
            SkillKeybindings.activate(event.getKey(),event.getModifiers());
        }
        private static void send(KeyMapping key,String action) {
            while (key.consumeClick()) PacketDistributor.sendToServer(new AbilityNetwork.Action(action));
        }
    }
}
