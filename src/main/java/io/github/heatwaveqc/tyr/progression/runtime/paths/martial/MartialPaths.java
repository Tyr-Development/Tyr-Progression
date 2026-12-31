package io.github.heatwaveqc.tyr.progression.runtime.paths.martial;

import io.github.heatwaveqc.tyr.progression.data.Eligibility;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import io.github.heatwaveqc.tyr.progression.foundation.Condition;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpPlayerPolicy;
import io.github.heatwaveqc.tyr.progression.runtime.NewbieMode;
import io.github.heatwaveqc.tyr.progression.runtime.Selectors;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.runtime.paths.aberration.AberrationPaths;
import io.github.heatwaveqc.tyr.progression.runtime.taming.TamingRuntime;
import io.github.heatwaveqc.tyr.progression.state.Ledger;
import java.math.BigDecimal;
import java.util.ArrayList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import io.github.heatwaveqc.tyr.progression.runtime.HunterNativePreyOwnership;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.tags.ItemTags;

/** Shared server entry points for companion ownership, faction vetoes and profession trials. */
public final class MartialPaths {
    static final String NS = "tyr_progression:";
    static final String BEAST = NS + "beastfriend";
    static final String RONIN = NS + "ronin";
    static final String BARE = NS + "bare_zerker";
    private static final String DEBT = "ronin_debt";

    private MartialPaths() {}

    public static void register() {
        for (var path : new String[]{BEAST, RONIN, BARE}) {
            Eligibility.registerFlag(path + "/entry", p -> p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG)
                .getCompound(NS + "martial").getBoolean(path)
                ? Condition.Result.PASS : Condition.Result.FAIL);
        }
        NeoForge.EVENT_BUS.addListener(MartialPaths::finishKills);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> KILLS.clear());
        Beastfriend.register();
        Ronin.register();
        BareZerker.register();
    }

    // LOWEST listeners can still be followed by a cancellation or a rescue.
    // Capture eligibility/weight at the hit, then verify the actual death at tick end.
    private record Kill(LivingDeathEvent event, ServerPlayer actor, String source, double units) {}
    private static final ArrayList<Kill> KILLS = new ArrayList<>();

    static void rewardKill(LivingDeathEvent event, ServerPlayer actor, String source, double units) {
        KILLS.add(new Kill(event, actor, source, units));
    }

    private static void finishKills(ServerTickEvent.Post tick) {
        if (KILLS.isEmpty()) return;
        var pending = java.util.List.copyOf(KILLS);
        KILLS.clear();
        for (var kill : pending) {
            var victim = kill.event.getEntity();
            if (kill.event.isCanceled() || !victim.isDeadOrDying()) continue;
            PathPowers.committed(kill.actor, kill.source, victim.getUUID(), kill.units);
        }
    }

    static boolean eligible(ServerPlayer p) {
        return MxpPlayerPolicy.eligible(p) && !NewbieMode.isNewbie(p);
    }

    public static void spellCast(ServerPlayer p) {
        if (eligible(p)) state(p).remove("nightKills");
    }

    static long now(ServerPlayer p) {
        return p.server.overworld().getGameTime();
    }

    static CompoundTag state(ServerPlayer p) {
        var data = p.getPersistentData();
        if (!data.contains(Player.PERSISTED_NBT_TAG)) data.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        var saved = data.getCompound(Player.PERSISTED_NBT_TAG);
        String key = NS + "martial";
        if (!saved.contains(key)) saved.put(key, new CompoundTag());
        return saved.getCompound(key);
    }

    /** Challenge comparison only. Never changes worn equipment attributes. */
    public static int challengeArmorDefense(ServerPlayer p, ItemStack stack) {
        if (!(stack.getItem() instanceof ArmorItem armor)) return 0;
        var material = armor.getMaterial();
        if (material.equals(ArmorMaterials.GOLD) && PathPowers.active(p, NS + "gilded"))
            return ArmorMaterials.DIAMOND.value().getDefense(armor.getType());
        return armor.getDefense();
    }

    static boolean sword(ItemStack stack) {
        return stack.is(ItemTags.SWORDS);
    }

    static boolean melee(ServerPlayer p, DamageSource source) {
        return source.is(DamageTypes.PLAYER_ATTACK) && source.getDirectEntity() == p && source.getEntity() == p;
    }

    static boolean factionAlly(ServerPlayer p, LivingEntity target) {
        return p != target && (p.getTeam() != null && p.getTeam().isAlliedTo(target.getTeam())
            || RoninFactions.matches(p,target,"allies"));
    }

    static boolean ally(ServerPlayer p, LivingEntity target) {
        return p == target || p.isAlliedTo(target) || target.isAlliedTo(p) || factionAlly(p, target)
            || target instanceof OwnableEntity o && p.getUUID().equals(o.getOwnerUUID())
            || target instanceof Mob mob && (p.getUUID().equals(AberrationPaths.splitOwner(mob)) || TamingRuntime.belongsTo(mob, p));
    }

    static boolean hostile(ServerPlayer p, LivingEntity target) {
        return (target instanceof Enemy || RoninFactions.matches(p,target,"enemies"))
            && !ally(p, target) && !(target instanceof OwnableEntity o && o.getOwnerUUID() != null)
            && !(target instanceof Mob mob && (TamingRuntime.hasCompanionReceipt(mob) || AberrationPaths.isFragment(mob)))
            && !HunterNativePreyOwnership.excluded(target);
    }

    /** Only veto positive kill credit, never cancel the death or suppress ordinary loot. */
    public static boolean alliedKill(ServerPlayer p, LivingEntity target) {
        return p != null && PathPowers.active(p, RONIN) && factionAlly(p, target);
    }

    static BigDecimal debt(ServerPlayer p) {
        String amount = state(p).getString(DEBT);
        return amount.isEmpty() ? BigDecimal.ZERO : new BigDecimal(amount);
    }

    static void penalty(ServerPlayer p) {
        state(p).putString(DEBT, debt(p).add(BigDecimal.valueOf(250)).toPlainString());
    }

    public static Ledger applyDebt(ServerPlayer p, Ledger prior, Ledger next) {
        if (!p.getPersistentData().contains(Player.PERSISTED_NBT_TAG)) return next;
        var balance = debt(p);
        if (balance.signum() == 0) return next;
        var result = MartialRules.settle(prior.economy(), next.economy(), balance);
        if (result.ledger() == next.economy()) return next;
        var settled = next.withEconomy(result.ledger(), PathRegistry.economyCatalog());
        state(p).putString(DEBT, result.outstanding().toPlainString());
        return settled;
    }

    public static ServerPlayer owner(Mob mob) {
        if (mob.level().isClientSide || !mob.isAlive()) return null;
        var split = AberrationPaths.splitOwner(mob);
        var nativeOwner = TamingRuntime.companionOwner(mob);
        if (split == null) return nativeOwner;
        if (nativeOwner != null && !nativeOwner.getUUID().equals(split)) return null;
        var p = mob.getServer().getPlayerList().getPlayer(split);
        return p != null && p.level() == mob.level() && p.isAlive() && eligible(p) ? p : null;
    }

    public static void refresh(Mob mob) {
        Beastfriend.refresh(mob, owner(mob));
    }

    public static void care(ServerPlayer p, Mob mob, float amount) {
        if (amount > 0 && Float.isFinite(amount) && owner(mob) == p) Beastfriend.heal(p, mob, amount);
    }

    static void modify(LivingEntity e, Holder<Attribute> type, String key, double amount, boolean percent) {
        var attr = e.getAttribute(type);
        if (attr == null) return;
        var id = ResourceLocation.fromNamespaceAndPath("tyr_progression", "martial/" + key);
        var old = attr.getModifier(id);
        if (old == null ? amount == 0 : old.amount() == amount) return;
        if (old != null) attr.removeModifier(id);
        if (amount == 0) return;
        var op = percent ? AttributeModifier.Operation.ADD_MULTIPLIED_BASE : AttributeModifier.Operation.ADD_VALUE;
        var mod = new AttributeModifier(id, amount, op);
        if (type.equals(Attributes.MAX_HEALTH)) attr.addPermanentModifier(mod);
        else attr.addTransientModifier(mod);
    }
}
