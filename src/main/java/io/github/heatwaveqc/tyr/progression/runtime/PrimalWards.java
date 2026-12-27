package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import static io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect.*;

/** Primal 6.0.7 owns the actual shield, damage handling, pause timer and HUD.
 * With armor empty, a paid set can draw its regeneration cost from the inner wand. */
final class PrimalWards {
    private PrimalWards() {}
    private static final String PROVIDER = "com.verdantartifice.primalmagick.";
    private static final int COST = 500;
    private static final java.util.Map<ServerPlayer,Integer> LAST_RANK = new java.util.WeakHashMap<>();
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST,
        EquipmentSlot.LEGS, EquipmentSlot.FEET};

    static void tick(ServerPlayer player, ItemStack wand) {
        // On equipment change the native handler recalculates the physical maximum.
        for (var slot : ARMOR) if (!player.getItemBySlot(slot).isEmpty()) {
            LAST_RANK.remove(player);
            return;
        }
        int rank = PathPowers.rank(player,"monk/primal_ward");
        if (player.tickCount % 20 != 0 && LAST_RANK.getOrDefault(player,-1) == rank) return;
        try {
            var capabilities = field(Class.forName(PROVIDER + "platform.Services"),"CAPABILITIES");
            if (!(call(capabilities,"ward",player) instanceof Optional<?> holder) || holder.isEmpty()) return;
            var ward = holder.get();
            // EntityEvents sums one point plus the attached module level per paid piece.
            float max = rank > 0 && rank <= 3 ? ARMOR.length * (1 + rank) : 0;
            if (!(call(ward,"getMaxWard") instanceof Float current)) return;
            boolean changed = current != max;
            if (changed) call(ward,"setMaxWard",max);
            if (max > 0 && player.tickCount % 20 == 0 && Boolean.TRUE.equals(call(ward,"isRegenerating"))
                    && pay(wand,field(Class.forName(PROVIDER + "common.sources.Sources"),"EARTH"))) {
                call(ward,"incrementCurrentWard");
                changed = true;
            }
            if (changed) call(ward,"sync",player);
            LAST_RANK.put(player,rank);
        } catch (ClassNotFoundException unavailable) {
            // No alternate shield or mana path when the native service is unavailable.
        }
    }

    private static boolean pay(ItemStack wand,Object earth) {
        if (earth == null || wand.isEmpty()
                || !(call(wand.getItem(),"getMana",wand,earth) instanceof Integer stored) || stored < COST) return false;
        call(wand.getItem(),"setMana",wand,earth,stored-COST);
        return Integer.valueOf(stored-COST).equals(call(wand.getItem(),"getMana",wand,earth));
    }
}
