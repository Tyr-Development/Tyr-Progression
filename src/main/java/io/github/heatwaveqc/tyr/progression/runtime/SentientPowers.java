package io.github.heatwaveqc.tyr.progression.runtime;

import static io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect.*;

import io.github.heatwaveqc.tyr.progression.ProgressionMod;
import io.github.heatwaveqc.tyr.progression.foundation.SentientLoadout;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.apache.logging.log4j.util.TriConsumer;

/** Native Spiritus remains in carried gems. A plate and typed tomes retain the training
 * actually sacrificed. Only approved effects are projected from those components. */
public final class SentientPowers {
    private static final String PREFIX=IntrinsicFocus.ROOT+"vitae_";
    private static final String BASE="com.breakinblocks.neovitae.";
    private static final String HELPER=BASE+"common.sentient.SentientHelper";
    private static final String TOOL=BASE+"common.item.soul.SentientToolHelper";
    private static final String SPIRITUS=BASE+"spiritus.PlayerSpiritusHandler";
    private static final String PLATE="sentient_plate";
    private static final String FISTS="fists";
    private static Object defaultPoints;
    private record Upgrade(Holder<?> holder,int level,int cost) {}
    private record AttributeKey(Holder<Attribute> attribute,ResourceLocation id) {}
    private record Hit(UUID target,int tick,float strength,ItemStack sword) {}
    private static final Map<ServerPlayer,Hit> ATTACKS=new WeakHashMap<>();
    private static final Map<ServerPlayer,Map<AttributeKey,AttributeModifier>> APPLIED=new WeakHashMap<>();
    private SentientPowers() {}

    static void register() {
        var bus=NeoForge.EVENT_BUS;
        bus.addListener(SentientPowers::resolve);
        bus.addListener(SentientPowers::commands);
        bus.addListener(SentientPowers::tick);
        bus.addListener(EventPriority.LOWEST,SentientPowers::attack);
        bus.addListener(SentientPowers::incoming);
        bus.addListener(SentientPowers::after);
    }

    private static void resolve(ServerAboutToStartEvent event) {
        try {
            var config=Class.forName(BASE+"NeoVitae").getField("SERVER_CONFIG").get(null);
            defaultPoints=field(config,"DEFAULT_UPGRADE_POINTS");
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            ProgressionMod.LOGGER.error("Neo Vitae server configuration unavailable",unavailable);
        }
    }

    private static ResourceLocation id(String key) {
        return ResourceLocation.fromNamespaceAndPath("neovitae",key);
    }

    private static boolean item(ItemStack stack,String name) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(id(name));
    }

    private static Object component(ItemStack stack,String key) {
        var type=BuiltInRegistries.DATA_COMPONENT_TYPE.getOptional(id(key));
        return type.isEmpty() ? null : stack.get(type.get());
    }

    private static boolean retained(ServerPlayer p) {
        return defaultPoints!=null && p.hasData(ProgressionAttachments.SENTIENT_OFFERINGS.get());
    }

    private static Map<String,ItemStack> saved(ServerPlayer p) {
        return p.getData(ProgressionAttachments.SENTIENT_OFFERINGS.get());
    }

    private static boolean power(ServerPlayer p,String key) {
        return PathPowers.rank(p,"monk/vitae_"+key)>0;
    }

    private static int capacity(ItemStack plate) {
        if (!item(plate,PLATE) || plate.isDamageableItem() && plate.getDamageValue()>=plate.getMaxDamage()-1) return 0;
        var points=component(plate,"max_upgrade_points");
        return (int)number(points==null ? call(defaultPoints,"get") : points);
    }

    private static String tomeKey(ItemStack tome) {
        if (!item(tome,"upgrade_tome")) return "";
        Object data=component(tome,"upgrade_tome_data");
        if (!(call(data,"upgrade") instanceof Holder<?> holder) || holder.unwrapKey().isEmpty()) return "";
        var key=holder.unwrapKey().get().location();
        return "neovitae".equals(key.getNamespace()) && SentientLoadout.TOMES.contains(key.getPath()) ? key.getPath() : "";
    }

    private static Upgrade resolveUpgrade(ItemStack plate,ItemStack tome) {
        String key=tomeKey(tome);
        if (key.isEmpty() || capacity(plate)==0
                || !(call(component(tome,"upgrade_tome_data"),"upgrade") instanceof Holder<?> holder)
                || !Boolean.TRUE.equals(staticCall(HELPER,"meetsEvolutionRequirement",plate,holder))) return null;
        if (key.equals("deus_sanguinis") && !Boolean.TRUE.equals(staticCall(BASE+"common.item.soul.HellforgedHelper","isHellforged",plate)))
            return null;
        int level=(int)number(staticCall(HELPER,"getLevelFromXp",tome));
        if (staticCall(HELPER,"getUpgrades",plate) instanceof List<?> trained) for (Object entry:trained)
            if (holder.equals(call(entry,"upgrade"))) level=Math.max(level,(int)number(call(entry,"level")));
        if (level<1 || !(call(call(holder.value(),"levels"),"levelToCost") instanceof Map<?,?> costs)
                || !(costs.get(level) instanceof Integer cost) || cost<0) return null;
        return new Upgrade(holder,level,cost);
    }

    /** Non-activation callers must also recheck affordability after a reload or equipment change. */
    private static Map<String,Upgrade> loadout(ServerPlayer p,Map<String,ItemStack> items,String starting) {
        var plate=items.getOrDefault(PLATE,ItemStack.EMPTY);
        if (capacity(plate)<=0) return null;
        var active=new HashMap<String,Upgrade>();
        for (String key:SentientLoadout.TOMES) {
            if (!key.equals(starting) && (!items.containsKey(key) || !SkillActivation.active(p,IntrinsicFocus.MONK,PREFIX+key))) continue;
            var tome=items.getOrDefault(key,ItemStack.EMPTY);
            if (!key.equals(tomeKey(tome))) return null;
            var upgrade=resolveUpgrade(plate,tome);
            if (upgrade==null) return null;
            active.put(key,upgrade);
        }
        return SentientLoadout.fits(capacity(plate),active.values().stream().map(Upgrade::cost).toList()) ? active : null;
    }

    static boolean mayStart(ServerPlayer p,String path,String skill) {
        if (!IntrinsicFocus.MONK.equals(path) || !skill.startsWith(PREFIX)) return true;
        var key=skill.substring(PREFIX.length());
        return !SentientLoadout.TOMES.contains(key) || retained(p) && loadout(p,saved(p),key)!=null;
    }

    private static Map<String,Upgrade> active(Player player) {
        if (!(player instanceof ServerPlayer p) || !retained(p) || !saved(p).containsKey(PLATE) || !power(p,"vessel"))
            return Map.of();
        var result=loadout(p,saved(p),"");
        if (result==null) return Map.of();
        result.keySet().removeIf(key -> !power(p,key));
        return result;
    }

    private static boolean reject(ServerPlayer p,String text) {
        p.displayClientMessage(Component.literal(text),true);
        return false;
    }

    public static boolean accepts(ServerPlayer p,String skill,ItemStack hand) {
        if (!skill.startsWith(PREFIX) || skill.equals(PREFIX+"thrift")) return true;
        if (defaultPoints==null) return false;
        var key=skill.substring(PREFIX.length());
        if (key.equals("damned"))
            return p.getUUID().equals(call(call(hand.getItem(),"getBinding",hand),"uuid"))
                || reject(p,"The Sigil of the Damned must be bound to you.");
        if (key.equals("vessel")) return !item(hand,PLATE) || capacity(hand)>0 || reject(p,"Offer a living Sentient Plate.");
        if (!SentientLoadout.TOMES.contains(key)) return true;
        if (!key.equals(tomeKey(hand))) return reject(p,"Wrong Upgrade Tome. This discipline requires "+id(key)+".");
        var plate=saved(p).getOrDefault(PLATE,ItemStack.EMPTY);
        var upgrade=resolveUpgrade(plate,hand);
        return upgrade!=null && upgrade.cost()<=capacity(plate)
            || reject(p,"Check the plate's evolution, capacity and the training level on the tome.");
    }

    public static void remember(ServerPlayer p,String skill,ItemStack hand) {
        if (!skill.startsWith(PREFIX)) return;
        String key=skill.substring(PREFIX.length());
        if (key.equals("vessel") && item(hand,PLATE)) key=PLATE;
        if (!key.equals(PLATE) && !key.equals(FISTS) && !SentientLoadout.TOMES.contains(key)) return;
        var items=new HashMap<>(saved(p));
        var copy=hand.copyWithCount(1);
        // Paying with enchanted equipment must never duplicate its ordinary enchantments.
        copy.remove(DataComponents.ENCHANTMENTS);
        items.put(key,copy);
        p.setData(ProgressionAttachments.SENTIENT_OFFERINGS.get(),Map.copyOf(items));
    }

    private static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("vitae")
            .then(Commands.literal("status").executes(ctx -> status(ctx.getSource().getPlayerOrException())))
            .then(Commands.literal("replace").executes(ctx -> replace(ctx.getSource().getPlayerOrException()))));
    }

    private static int status(ServerPlayer p) {
        if (!retained(p)) return 0;
        var plate=saved(p).getOrDefault(PLATE,ItemStack.EMPTY);
        var selected=loadout(p,saved(p),"");
        int cost=selected==null ? 0 : selected.values().stream().mapToInt(Upgrade::cost).sum();
        p.displayClientMessage(Component.literal("Sentient capacity "+cost+" / "+capacity(plate)),false);
        for (String key:SentientLoadout.TOMES) if (saved(p).containsKey(key)) {
            var u=resolveUpgrade(plate,saved(p).get(key));
            var info=u==null ? "unavailable" : "level "+u.level()+", "+u.cost()+" points";
            p.displayClientMessage(Component.literal((selected!=null && selected.containsKey(key)?"✓ ":"")+key+" • "+info),false);
        }
        return 1;
    }

    private static int replace(ServerPlayer p) {
        if (!NewbieMode.mayInitiate(p) || !retained(p) || !power(p,"vessel") || p.containerMenu!=p.inventoryMenu
                || p.isUsingItem()) return 0;
        var hand=p.getOffhandItem();
        var items=new HashMap<>(saved(p));
        var plate=items.getOrDefault(PLATE,ItemStack.EMPTY);
        String key=item(hand,PLATE) ? PLATE : tomeKey(hand);
        if (key.isEmpty() || !items.containsKey(key)) return 0;
        if (key.equals(PLATE)) {
            if (capacity(hand)<capacity(plate) || capacity(hand)<=0) return 0;
            for (String owned:SentientLoadout.TOMES) if (items.containsKey(owned)) {
                var before=resolveUpgrade(plate,items.get(owned));
                var after=resolveUpgrade(hand,items.get(owned));
                if (after==null || before!=null && after.level()<before.level()) return 0;
            }
        } else {
            var before=resolveUpgrade(plate,items.get(key));
            var after=resolveUpgrade(plate,hand);
            if (after==null || after.cost()>capacity(plate) || before!=null && after.level()<=before.level()) return 0;
        }
        items.put(key,hand.copyWithCount(1));
        if (loadout(p,items,"")==null) return 0;
        remember(p,PREFIX+key,hand);
        hand.shrink(1);
        p.getInventory().setChanged();
        return status(p);
    }

    public static boolean damned(Player actor) {
        return defaultPoints!=null && actor instanceof ServerPlayer p && power(p,"damned");
    }

    public static boolean armor(Player actor) { return !active(actor).isEmpty(); }

    public static float adjust(Player player,String method,LivingEntity target,DamageSource source,float value) {
        String key=switch (method) {
            case "modifyExperience" -> "experienced";
            case "modifyDamageTaken" -> "physical_protect";
            case "modifyKnockback","modifyDamageDealt" -> "sprint_attack";
            default -> "";
        };
        var upgrade=active(player).get(key);
        if (upgrade==null) return value;
        Object result=method.equals("modifyExperience")
            ? call(upgrade.holder().value(),method,upgrade.level(),player,value)
            : call(upgrade.holder().value(),method,upgrade.level(),target,source,value);
        return result instanceof Number nativeValue ? SentientLoadout.scaled(value,nativeValue.floatValue()) : value;
    }

    private static void attributes(ServerPlayer p,Map<AttributeKey,AttributeModifier> next) {
        for (var entry:active(p).entrySet()) {
            var upgrade=entry.getValue();
            TriConsumer<Holder<Attribute>,AttributeModifier,EquipmentSlotGroup> collect=(attribute,modifier,group) ->
                add(next,attribute,entry.getKey(),.8*modifier.amount(),modifier.operation());
            call(upgrade.holder().value(),"collectAttributes",upgrade.level(),collect);
        }
        if (!fists(p)) return;
        Object type=staticCall(SPIRITUS,"getLargestSpiritusType",p);
        if (type==null) return;
        var amount=staticCall(SPIRITUS,"getTotalSpiritus",type,p);
        if (!(amount instanceof Double total) || !(staticCall(TOOL,"getLevel",total) instanceof Integer level) || level<0) return;
        if (staticCall(TOOL,"getWeaponAttackSpeed",type,level) instanceof Double speed)
            add(next,Attributes.ATTACK_SPEED,"spiritus",SentientLoadout.attackSpeed(speed),AttributeModifier.Operation.ADD_VALUE);
        if (staticCall(TOOL,"getWeaponMovementSpeed",type,level) instanceof Double movement)
            add(next,Attributes.MOVEMENT_SPEED,"spiritus",.8*movement,AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    }

    private static void add(Map<AttributeKey,AttributeModifier> next,Holder<Attribute> type,String key,
            double amount,AttributeModifier.Operation op) {
        if (!Double.isFinite(amount) || amount==0) return;
        var id=ResourceLocation.fromNamespaceAndPath("tyr_progression","vitae/"+key);
        next.put(new AttributeKey(type,id),new AttributeModifier(id,amount,op));
    }

    private static void tick(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        ATTACKS.remove(p);
        if (!retained(p) && !APPLIED.containsKey(p)) return;
        var next=new HashMap<AttributeKey,AttributeModifier>();
        if (NewbieMode.mayInitiate(p)) attributes(p,next);
        var before=APPLIED.getOrDefault(p,Map.of());
        for (var key:before.keySet()) if (!next.containsKey(key)) {
            var instance=p.getAttribute(key.attribute());
            if (instance!=null) instance.removeModifier(key.id());
        }
        next.forEach((key,value) -> {
            var instance=p.getAttribute(key.attribute());
            if (instance==null || value.equals(instance.getModifier(key.id()))) return;
            instance.removeModifier(key.id());
            instance.addTransientModifier(value);
        });
        if (next.isEmpty()) APPLIED.remove(p); else APPLIED.put(p,next);
    }

    private static boolean fists(ServerPlayer p) {
        return retained(p) && saved(p).containsKey(FISTS) && p.getMainHandItem().isEmpty() && power(p,FISTS);
    }

    private static void attack(AttackEntityEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer p) || !(event.getTarget() instanceof LivingEntity target)
                || !fists(p) || !NewbieMode.mayInitiate(p)) return;
        ATTACKS.remove(p);
        var sword=saved(p).get(FISTS).copy();
        call(sword.getItem(),"recalculatePowers",sword,p.level(),p);
        if (!Boolean.FALSE.equals(staticCall(TOOL,"handleSpiritusDrain",sword,p))) return;
        ATTACKS.put(p,new Hit(target.getUUID(),p.tickCount,p.getAttackStrengthScale(.5f),sword));
    }

    private static Hit hit(DamageSource source,LivingEntity target) {
        if (!source.is(DamageTypes.PLAYER_ATTACK) || !(source.getDirectEntity() instanceof ServerPlayer p)
                || source.getEntity()!=p || !fists(p)) return null;
        var attack=ATTACKS.get(p);
        return attack!=null && attack.tick()==p.tickCount && attack.target().equals(target.getUUID()) ? attack : null;
    }

    private static void incoming(LivingIncomingDamageEvent event) {
        var attack=hit(event.getSource(),event.getEntity());
        if (attack==null || event.isCanceled() || event.getAmount()<=0) return;
        double weapon=number(staticCall(TOOL,"getDamageBonus",attack.sword()));
        event.setAmount(event.getAmount()+(float)SentientLoadout.damage(weapon,attack.strength()));
    }

    private static void after(LivingDamageEvent.Post event) {
        if (event.getNewDamage()<=0) return;
        var attack=hit(event.getSource(),event.getEntity());
        if (attack!=null && event.getSource().getDirectEntity() instanceof ServerPlayer p)
            attack.sword().getItem().hurtEnemy(attack.sword(),event.getEntity(),p);
    }

    /** Scoped to the native death handler. Projectiles and unrelated deaths cannot harvest. */
    public static ItemStack harvest(LivingDeathEvent event,ItemStack real) {
        if (!real.isEmpty()) return real;
        var attack=hit(event.getSource(),event.getEntity());
        return attack==null ? real : attack.sword();
    }
}
