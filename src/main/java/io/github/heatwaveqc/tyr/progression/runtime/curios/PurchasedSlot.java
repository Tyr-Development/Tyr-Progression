package io.github.heatwaveqc.tyr.progression.runtime.curios;

import io.github.heatwaveqc.tyr.progression.foundation.CurioSacrifice;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.neoforged.neoforge.items.IItemHandler;

/** The optional write API is isolated from normal Curio reads and transient capacity grants. */
final class PurchasedSlot implements CurioSacrifice.Slot {
    private final Object slot;
    private final Method size, visible, stacks, cosmetics, modifiers, permanent, remove, restore;

    PurchasedSlot(Object slot) throws ReflectiveOperationException {
        this.slot = slot;
        var type = Class.forName("top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler");
        size = type.getMethod("getSlots");
        visible = type.getMethod("isVisible");
        stacks = type.getMethod("getStacks");
        cosmetics = type.getMethod("getCosmeticStacks");
        modifiers = type.getMethod("getModifiers");
        permanent = type.getMethod("getPermanentModifiers");
        remove = type.getMethod("removeModifier", ResourceLocation.class);
        restore = type.getMethod("addPermanentModifier", AttributeModifier.class);
    }

    private Object invoke(Method method, Object... args) {
        try { return method.invoke(slot, args); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException("Curios call failed", e); }
    }

    @Override public CurioSacrifice.Snapshot read() {
        int count = (int) invoke(size);
        var all = new HashSet<String>();
        var units = new HashSet<String>();
        Map<?,?> current = (Map<?,?>) invoke(modifiers);
        for (var key : current.keySet()) all.add(((ResourceLocation) key).toString());
        for (Object value : (Set<?>) invoke(permanent)) {
            var mod = (AttributeModifier) value;
            if (mod.equals(current.get(mod.id())) && mod.amount() == 1.0
                    && mod.operation() == AttributeModifier.Operation.ADD_VALUE) units.add(mod.id().toString());
        }
        return new CurioSacrifice.Snapshot(count, all, units);
    }

    @Override public boolean canRemoveLast(int index) {
        return (boolean) invoke(visible)
                && ((IItemHandler) invoke(stacks)).getStackInSlot(index).isEmpty()
                && ((IItemHandler) invoke(cosmetics)).getStackInSlot(index).isEmpty();
    }

    @Override public void remove(String receipt) { invoke(remove, ResourceLocation.parse(receipt)); }
    @Override public void restore(String receipt) {
        invoke(restore, new AttributeModifier(ResourceLocation.parse(receipt), 1, AttributeModifier.Operation.ADD_VALUE));
    }

    boolean pay(ServerPlayer player, String id) {
        var fence = ProgressionAttachments.CURIO_INCIDENT.get();
        if (player.getData(fence)) return false;
        player.setData(fence, true);
        var result = CurioSacrifice.pay(id, this);
        if (result == CurioSacrifice.Result.ROLLBACK_FAILED) {
            com.mojang.logging.LogUtils.getLogger().error(
                    "Unconfirmed Curio sacrifice rollback for {} slot {}. Inspect receipts before clearing curio_incident.",
                    player.getUUID(), id);
        } else player.setData(fence, false);
        return result == CurioSacrifice.Result.PAID;
    }
}
