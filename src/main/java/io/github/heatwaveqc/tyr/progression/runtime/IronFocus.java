package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.foundation.IntrinsicCasting;
import io.github.heatwaveqc.tyr.progression.runtime.curios.CurioAccess;
import static io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Iron's 3.16.4. Admit only native physical spellbook selections. This avoids the
 * native beginner fallback which equips an offhand book when no selection exists. */
final class IronFocus implements IntrinsicCasting.Adapter<ServerPlayer> {
    private static final String API = "io.redspace.ironsspellbooks.api.";
    @Override public String id() { return IntrinsicFocus.ROOT + "iron_focus"; }
    @Override public boolean supports(IntrinsicCasting.Input input) { return input == IntrinsicCasting.Input.DEDICATED_KEY; }
    @Override public boolean available(ServerPlayer player) { return true; }

    static boolean casting(ServerPlayer player) {
        var magic = staticCall(API + "magic.MagicData", "getPlayerMagicData", player);
        return !Boolean.FALSE.equals(call(magic, "isCasting"));
    }

    @Override public boolean initiate(ServerPlayer player, IntrinsicCasting.Input input) {
        try {
            var manager = Class.forName(API + "magic.SpellSelectionManager").getConstructor(Player.class).newInstance(player);
            var selection = call(manager, "getSelection");
            if (selection == null || !(field(selection, "slot") instanceof String slot)) return false;
            int index = switch (slot) {
                case "spellbook" -> 0;
                case "spellbook_1" -> 1;
                case "spellbook_2" -> 2;
                default -> -1;
            };
            if (index < 0 || !CurioAccess.hasActiveSlot(player,"spellbook",index)
                    || CurioAccess.equipped(player,"spellbook",index).isEmpty()) return false;
            return Boolean.TRUE.equals(staticCall(API + "util.Utils", "serverSideInitiateCast", player));
        } catch (ReflectiveOperationException | LinkageError unavailable) { return false; }
    }
}
