package io.github.heatwaveqc.tyr.progression.network;

import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import io.github.heatwaveqc.tyr.progression.runtime.ActiveActions;
import io.github.heatwaveqc.tyr.progression.runtime.ModeRuntime;
import io.github.heatwaveqc.tyr.progression.runtime.TargetedAbilities;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** No XP, skill, position, rank, or arbitrary effect data is ever accepted from the client. */
public final class AbilityNetwork {
    private AbilityNetwork() {}
    private static final Map<UUID,Long> LAST = new HashMap<>();
    public record Action(String action) implements CustomPacketPayload {
        public static final Type<Action> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ProgressionMod.MOD_ID,"ability_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Action> CODEC =
            StreamCodec.composite(ByteBufCodecs.STRING_UTF8,Action::action,Action::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
    public record DrawBranch() implements CustomPacketPayload {
        public static final Type<DrawBranch> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ProgressionMod.MOD_ID,"draw_branch"));
        public static final StreamCodec<RegistryFriendlyByteBuf,DrawBranch> CODEC = StreamCodec.unit(new DrawBranch());
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(DrawBranch.TYPE,DrawBranch.CODEC,(payload,context) ->
            context.enqueueWork(() -> io.github.heatwaveqc.tyr.progression.runtime.JawrFocus.draw(context.player())));
        event.registrar("1").playToServer(Action.TYPE,Action.CODEC,(payload,context) -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            context.enqueueWork(() -> {
                if (player.isSpectator() || player.isCreative()) return;
                String action = payload.action();
                if (io.github.heatwaveqc.tyr.progression.runtime.NativeWandFocus.control(player,action)) return;
                // A client preference only selects delivery, never grants permission.
                if(action.equals("tame_native_on")||action.equals("tame_native_off")){
                    TargetedAbilities.setNativeTaming(player,action.equals("tame_native_on"));
                    return;
                }
                // A matching held channel can only end once, including a tap inside the start debounce.
                if (io.github.heatwaveqc.tyr.progression.runtime.JawrFocus.RELEASE.equals(action)) {
                    io.github.heatwaveqc.tyr.progression.runtime.JawrFocus.release(player);
                    return;
                }
                long now = player.serverLevel().getGameTime();
                long old = LAST.getOrDefault(player.getUUID(),Long.MIN_VALUE);
                if (old != Long.MIN_VALUE && now >= old && now - old < 2) return;
                LAST.put(player.getUUID(),now);
                if (io.github.heatwaveqc.tyr.progression.runtime.IntrinsicFocus.handle(player,action)) return;
                if (action.equals("hex_staff")) {
                    io.github.heatwaveqc.tyr.progression.runtime.HexStaffFocus.open(player);
                    return;
                }
                if (action.equals("flying_kick")) {
                    io.github.heatwaveqc.tyr.progression.runtime.FlyingKick.launch(player);
                    return;
                }
                if (action.equals("hearth_jump")) {
                    io.github.heatwaveqc.tyr.progression.runtime.paths.grove.GrovePaths.jump(player);
                    return;
                }
                boolean ok = switch (action) {
                    case "charm","tame" -> TargetedAbilities.request(player,action);
                    case "feign_death" -> io.github.heatwaveqc.tyr.progression.runtime.FeignDeath.hotkey(player);
                    case "enhanced_night_vision","lava_vision" -> io.github.heatwaveqc.tyr.progression.runtime.VisionRuntime.toggle(player,action);
                    default -> ActiveActions.known(action)?ActiveActions.invoke(player,action):ModeRuntime.toggle(player,action);
                };
                if(ok&&action.equals("feign_death")){
                    player.displayClientMessage(Component.literal(io.github.heatwaveqc.tyr.progression.runtime.FeignDeath.active(player)?"Feign Death: on":"Feign Death: off"),true);
                    return;
                }
                if (ok && !ActiveActions.known(action) && !action.equals("charm") && !action.equals("tame"))
                    player.displayClientMessage(Component.literal(action + ": " +
                        (action.equals("enhanced_night_vision")||action.equals("lava_vision")?
                        io.github.heatwaveqc.tyr.progression.runtime.VisionRuntime.mode(player,action):ModeRuntime.value(player,action))),true);
            });
        });
    }
    public static void forget(ServerPlayer p) { LAST.remove(p.getUUID()); TargetedAbilities.forget(p); io.github.heatwaveqc.tyr.progression.runtime.SurfaceLeap.forget(p); }
}
