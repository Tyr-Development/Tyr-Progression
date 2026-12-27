package io.github.heatwaveqc.tyr.progression.mixin.domestic;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.DomesticPaths;
import java.util.LinkedHashMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Read actual native offers, and award only after the menu actually charges a player. */
@Mixin(EnchantmentMenu.class)
abstract class StudyMixin {
    @Unique private ServerPlayer tyr$reader;
    @Unique private final LinkedHashMap<Item,Component> tyr$offers=new LinkedHashMap<>();

    @Inject(method="<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V",at=@At("RETURN"))
    private void tyr$open(int id, Inventory inventory, ContainerLevelAccess access, CallbackInfo ci) {
        if (inventory.player instanceof ServerPlayer p) tyr$reader=p;
    }

    @ModifyArg(method="lambda$slotsChanged$0",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getEnchantmentCost(Lnet/minecraft/util/RandomSource;IILnet/minecraft/world/item/ItemStack;)I"),index=2)
    private int tyr$power(int power) {
        return tyr$reader==null ? power : (int)(power*(1+.2*DomesticPaths.scholar(tyr$reader,"marginalia")));
    }

    @Inject(method="slotsChanged",at=@At("RETURN"))
    private void tyr$read(Container slots, CallbackInfo ci) {
        var p=tyr$reader;
        if (p==null || slots.getItem(0).isEmpty()) return;
        int count=DomesticPaths.scholar(p,"close_reading");
        if (count<=0) return;
        var menu=(EnchantmentMenu)(Object)this;
        if (p.getEnchantmentSeed()!=menu.getEnchantmentSeed()) {
            tyr$offers.clear();
            return;
        }
        var item=slots.getItem(0).getItem();
        if (tyr$offers.containsKey(item)) return;
        var summary=Component.empty().append(slots.getItem(0).getHoverName());
        var ids=p.registryAccess().registryOrThrow(Registries.ENCHANTMENT).asHolderIdMap();
        boolean hasClue=false;
        for (int i=0;i<3;i++) {
            if (menu.enchantClue[i]<0) continue;
            var clue=ids.byId(menu.enchantClue[i]);
            if (clue==null) continue;
            summary.append(" · ").append(Enchantment.getFullname(clue,menu.levelClue[i]))
                    .append(" ("+menu.costs[i]+", pay "+(i+1)+")");
            hasClue=true;
        }
        if (!hasClue) return;
        while (tyr$offers.size()>count) tyr$offers.pollFirstEntry();
        tyr$offers.values().forEach(p::sendSystemMessage);
        tyr$offers.put(item,summary);
    }

    @WrapMethod(method="clickMenuButton")
    private boolean tyr$paid(Player player,int button,Operation<Boolean> original) {
        if(!(player instanceof ServerPlayer p)||p!=tyr$reader||p.isCreative()||p.isSpectator()
                ||p instanceof net.neoforged.neoforge.common.util.FakePlayer)return original.call(player,button);
        var input=((EnchantmentMenu)(Object)this).getSlot(0);
        var prior=EnchantmentHelper.getEnchantmentsForCrafting(input.getItem());
        int before=player.experienceLevel;
        boolean accepted=original.call(player,button);
        int levels=before-player.experienceLevel;
        var applied=EnchantmentHelper.getEnchantmentsForCrafting(input.getItem());
        if (accepted && levels>0 && !applied.isEmpty() && !applied.equals(prior)) {
            tyr$offers.clear();
            PathPowers.reward(p,"tyr_progression:scholar/enchantment",null,levels);
            int bonus=levels*DomesticPaths.scholar(p,"provenance");
            if (bonus>0) p.giveExperiencePoints(bonus);
        }
        return accepted;
    }
}
