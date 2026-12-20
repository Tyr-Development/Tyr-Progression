package io.github.heatwaveqc.tyr.progression.runtime.paths.grove;

import static io.github.heatwaveqc.tyr.progression.runtime.paths.grove.GrovePaths.*;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/** Attribute Feywild 5.6.4's five-input altar craft to the player completing the inputs. */
public final class GroveAltar {
    private GroveAltar() {}
    private record Pending(UUID owner,ItemStack[] inputs,long expires) {}
    private static final Map<IItemHandler,Pending> CRAFTS=new WeakHashMap<>();

    public static Runnable observe(AbstractContainerMenu menu,ServerPlayer p) {
        if (!menu.getClass().getName().equals("com.saphienyako.feywild.screen.FeyAltarMenu")
            || menu.slots.size()!=42 || !(menu.getSlot(36) instanceof SlotItemHandler slot)
            || ModList.get().getModContainerById("feywild").filter(m ->
                m.getModInfo().getVersion().toString().equals("5.6.4")).isEmpty()) return null;
        var inventory=slot.getItemHandler();
        if (inventory.getSlots()!=6) return null;
        var before=new ItemStack[5];
        for (int i=0;i<5;i++) before[i]=inventory.getStackInSlot(i).copy();
        return () -> {
            boolean filled=false;
            var inputs=new ItemStack[5];
            for (int i=0;i<5;i++) {
                var stack=inventory.getStackInSlot(i);
                if (stack.isEmpty()) { CRAFTS.remove(inventory); return; }
                if (before[i].isEmpty() || !ItemStack.isSameItemSameComponents(before[i],stack)) filled=true;
                inputs[i]=stack.copy();
            }
            if (!filled) return;
            CRAFTS.remove(inventory);
            if (inventory.getStackInSlot(5).isEmpty() && active(p,HEARTH))
                CRAFTS.put(inventory,new Pending(p.getUUID(),inputs,now(p)+200));
        };
    }

    public static void completed(BlockEntity altar,IItemHandler inventory) {
        if (!(altar.getLevel() instanceof ServerLevel level)) return;
        var pending=CRAFTS.remove(inventory);
        if (pending==null || pending.expires()<level.getGameTime()) return;
        var owner=level.getServer().getPlayerList().getPlayer(pending.owner());
        if (owner==null || !active(owner,HEARTH)) return;
        for (int i=0;i<5;i++) {
            var ingredient=pending.inputs()[i];
            ingredient.shrink(1);
            if (!ItemStack.matches(ingredient,inventory.getStackInSlot(i))) return;
        }
        if (inventory.getStackInSlot(5).is(TagKey.create(Registries.ITEM,ResourceLocation.parse(NS+"upgraded_wing_tiaras"))))
            deed(owner,"hearth_fae/flight_iv");
    }
}
