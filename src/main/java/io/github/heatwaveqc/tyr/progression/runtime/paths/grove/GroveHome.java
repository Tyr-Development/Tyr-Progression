package io.github.heatwaveqc.tyr.progression.runtime.paths.grove;

import static io.github.heatwaveqc.tyr.progression.runtime.paths.grove.GrovePaths.*;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/** FTB Essentials 2101.1.10 Home policy, with a bed destination instead of a named saved home. */
public final class GroveHome {
    private static final String ROOT = "dev.ftb.mods.ftbessentials.";
    private GroveHome() {}

    /** Only newly constructed bed destinations carry this marker. Native saved homes are untouched. */
    public interface BedDestination {
        void tyr$bedReturn(Return request);
    }

    /** The native warmup retains the exact TeleportPos until immediate-event dispatch. */
    public record Return(UUID owner, ResourceKey<Level> dimension, BlockPos bed, BlockPos arrival,
                         Object prevented, Object success) {
        public boolean valid(ServerPlayer p) {
            if (!owner.equals(p.getUUID()) || !p.isAlive() || !active(p,HEARTH)
                || Hearth.rank(p,"hurry_home")==0 || !dimension.equals(p.getRespawnDimension())
                || !bed.equals(p.getRespawnPosition())) return false;
            try {
                return allowed(p) && arrival.equals(Hearth.bedArrival(p));
            } catch (ReflectiveOperationException | LinkageError ex) { return false; }
        }
        public void finish(ServerPlayer p,Object result) {
            if (result==success && dimension.equals(p.level().dimension()) && arrival.equals(p.blockPosition()))
                Hearth.homecoming(p);
        }
    }

    private static boolean allowed(ServerPlayer p) throws ReflectiveOperationException {
        var home = Class.forName(ROOT+"config.FTBEConfig").getField("HOME").get(null);
        var command = p.server.getCommands().getDispatcher().getRoot().getChild("home");
        var context = p.createCommandSourceStack();
        return command!=null && command.canUse(context)
            && Boolean.TRUE.equals(home.getClass().getMethod("test",CommandSourceStack.class).invoke(home,context));
    }

    // This is the same PRE_TELEPORT veto used by SavedTeleportManager.teleportTo.
    // An adapter may deny the transfer, but it may not redirect a bed return.
    private static boolean admitted(ServerPlayer p,BlockPos pos) throws ReflectiveOperationException {
        var destinationClass = Class.forName(ROOT+"api.TeleportDestination");
        var destination = destinationClass.getConstructor(ResourceKey.class,BlockPos.class,Optional.class,
            Optional.class,UUID.class).newInstance(p.getRespawnDimension(),pos,Optional.empty(),Optional.empty(),null);
        var event = Class.forName(ROOT+"api.event.SavedTeleportEvent").getField("PRE_TELEPORT");
        var invoker = event.getType().getMethod("invoker").invoke(event.get(null));
        var callback = Class.forName(ROOT+"api.event.SavedTeleportEvent$PreTeleport")
            .getMethod("onTeleport",String.class,ServerPlayer.class,destinationClass,UUID.class);
        var result = callback.invoke(invoker,"tyr_progression_bed",p,destination,p.getUUID());
        var type = callback.getReturnType();
        if (Boolean.TRUE.equals(type.getMethod("isFalse").invoke(result))) return false;
        if (Boolean.TRUE.equals(type.getMethod("isEmpty").invoke(result))) return true;
        var outcome = type.getMethod("object").invoke(result);
        return outcome!=null && destination.equals(outcome.getClass().getMethod("dest").invoke(outcome));
    }

    static boolean request(ServerPlayer p) {
        if (!ModList.get().getModContainerById("ftbessentials").filter(mod ->
            mod.getModInfo().getVersion().toString().equals("2101.1.10")).isPresent()) return false;
        try {
            if (!allowed(p)) return false;
            var arrival = Hearth.bedArrival(p);
            if (arrival==null || !admitted(p,arrival)) return false;
            var position = Class.forName(ROOT+"util.TeleportPos")
                .getConstructor(ResourceKey.class,BlockPos.class).newInstance(p.getRespawnDimension(),arrival);
            if (!(position instanceof BedDestination destination)) return false;
            var result = Class.forName(ROOT+"api.TeleportResult");
            destination.tyr$bedReturn(new Return(p.getUUID(),p.getRespawnDimension(),p.getRespawnPosition(),arrival,
                result.getField("PREVENTED").get(null),result.getField("SUCCESS").get(null)));
            var dataType = Class.forName(ROOT+"util.FTBEPlayerData");
            var data = (Optional<?>)dataType.getMethod("getOrCreate",Player.class).invoke(null,p);
            if (data.isEmpty()) return false;
            var home = dataType.getField("homeTeleporter").get(data.get());
            Function<ServerPlayer,Object> target = player -> position;
            var response = home.getClass().getMethod("teleport",ServerPlayer.class,Function.class).invoke(home,p,target);
            result.getMethod("runCommand",ServerPlayer.class).invoke(response,p);
            return Boolean.TRUE.equals(result.getMethod("isSuccess").invoke(response));
        } catch (ReflectiveOperationException | LinkageError ex) {
            // The installed provider is authoritative. Never retry through the standalone route.
            return false;
        }
    }
}
