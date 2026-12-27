package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Endermite;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/** Pinned Eidolon 0.5.0.8. These are independent of the Crystal Ritual's soul-harvest grant. */
public final class EidolonTechniques {
    private EidolonTechniques() {}
    private static boolean active(ServerPlayer p,String name) {
        return !p.isCreative() && !p.isSpectator() && !NewbieMode.isNewbie(p)
            && PathPowers.rank(p,"monk/eidolon_"+name)>0
            && SoulHarvestRuntime.supported("eidolon_repraised","0.5.0.8");
    }

    private static ItemStack stack(String path) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("eidolon_repraised",path))
            .map(Item::getDefaultInstance).orElse(ItemStack.EMPTY);
    }

    static ItemStack forage(ServerPlayer p) {
        return p.isShiftKeyDown() && active(p,"athame") ? stack("athame") : ItemStack.EMPTY;
    }

    static double looting(ServerPlayer p,DamageSource source,double rank) {
        return Selectors.directFist(p,source) && active(p,"athame") ? 2*rank+1 : rank;
    }

    static void athame(LivingDamageEvent.Pre event) {
        var victim = event.getEntity();
        if ((victim instanceof EnderMan || victim instanceof Endermite || victim instanceof EnderDragon)
                && event.getSource().getEntity() instanceof ServerPlayer p && Selectors.directFist(p,event.getSource())
                && active(p,"athame"))
            event.setNewDamage(event.getNewDamage()*3.4f);
    }

    static void deathbringer(LivingDamageEvent.Post event) {
        var victim = event.getEntity();
        if (!(event.getNewDamage()>0) || !(event.getSource().getEntity() instanceof ServerPlayer p)
                || !Selectors.directFist(p,event.getSource()) || !active(p,"deathbringer")
                || !victim.isAlive() || victim instanceof Player || victim.getType().is(EntityTypeTags.UNDEAD)
                || Selectors.entity("#tyr_progression:bosses",victim) || !MonkTraining.opponent(p,victim)) return;
        var scythe = stack("deathbringer_scythe");
        if (!scythe.isEmpty() && scythe.getItem().isEnabled(p.level().enabledFeatures()))
            scythe.getItem().hurtEnemy(scythe,victim,p);
    }

    public static Item cleaver(Item actual,LivingDropsEvent event) {
        if (!event.isCanceled() && !(event.getEntity() instanceof Player)
                && event.getSource().getEntity() instanceof ServerPlayer p && Selectors.directFist(p,event.getSource())
                && active(p,"cleaving_axe")) {
            var axe = stack("cleaving_axe");
            if (!axe.isEmpty() && axe.getItem().isEnabled(p.level().enabledFeatures())) return axe.getItem();
        }
        return actual;
    }

    public static int beheadingLoot(int nativeRank,LivingDropsEvent event,LivingEntity attacker) {
        if (!(attacker instanceof ServerPlayer p) || !Selectors.directFist(p,event.getSource())
                || !active(p,"cleaving_axe")) return nativeRank;
        return nativeRank + NativeLootBonuses.configuredLooting(p,event.getEntity(),event.getSource());
    }
}
