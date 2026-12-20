package io.github.heatwaveqc.tyr.progression.runtime.paths.grove;

import static io.github.heatwaveqc.tyr.progression.runtime.paths.grove.GrovePaths.*;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.runtime.paths.martial.MartialPaths;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.enchanting.EnchantedBlockLootEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Hand pollination, bonded mounts and paid server-resolved glowstone casts. */
public final class Pixie {
    private Pixie() {}
    private static final TagKey<Item> ROBES = TagKey.create(Registries.ITEM,ResourceLocation.parse(NS+"magical_robes"));
    private static final ResourceLocation RIDE = ResourceLocation.parse(NS+"riding_wind");
    private record Harvest(ServerPlayer player,BlockPos pos) {}
    private static Harvest current;

    static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(Pixie::check);
        bus.addListener(Pixie::fortune);
        bus.addListener(Pixie::breakBlock);
        bus.addListener(Pixie::use);
        bus.addListener(Pixie::useBlock);
        bus.addListener(Pixie::attack);
        bus.addListener(Pixie::interact);
        bus.addListener(Pixie::smelt);
        bus.addListener(Pixie::target);
        bus.addListener(Pixie::damage);
        bus.addListener(EventPriority.LOWEST,Pixie::dismount);
        bus.addListener(EventPriority.LOWEST,Pixie::kill);
    }

    static int rank(ServerPlayer p,String key) { return PathPowers.rank(p,"pixie/"+key); }

    private static ItemStack item(ServerPlayer p,Item item) {
        for (var stack : p.getInventory().items) if (stack.is(item)) return stack;
        return p.getOffhandItem().is(item) ? p.getOffhandItem() : ItemStack.EMPTY;
    }

    static boolean offer(ServerPlayer p,BlockPos pos,ItemStack held) {
        if (held.is(Items.HONEY_BOTTLE) && p.level().isNight() && p.level().getBlockState(pos).is(Blocks.FLOWERING_AZALEA)) {
            var feather = item(p,Items.FEATHER);
            var dust = item(p,Items.GLOWSTONE_DUST);
            if (feather.isEmpty() || dust.isEmpty() || !join(p,PIXIE)) return false;
            held.shrink(1);
            feather.shrink(1);
            dust.shrink(1);
            p.getInventory().placeItemBackInInventory(new ItemStack(Items.GLASS_BOTTLE));
            return true;
        }
        if (!held.isEmpty() || !active(p,PIXIE) || !flower(p,pos)) return false;
        var state = data(p);
        String dimension = p.level().dimension().location().toString();
        if (!dimension.equals(state.getString("pollenWorld"))) {
            state.putString("pollenWorld",dimension);
            state.putLong("pollen",pos.asLong());
            return true;
        }
        var source = BlockPos.of(state.getLong("pollen"));
        if (source.distSqr(pos)<64 || !flower(p,source)) return false;
        state.remove("pollenWorld");
        String variety = BuiltInRegistries.BLOCK.getKey(p.level().getBlockState(pos).getBlock()).toString();
        var varieties = state.getCompound("varieties");
        long today = Math.floorDiv(p.server.overworld().getDayTime(),24000L);
        if (!varieties.contains(variety) || varieties.getLong(variety)<today) {
            varieties.putLong(variety,today);
            state.put("varieties",varieties);
            reward(p,"pollinate",null);
        }
        if (varieties.size()>=5 && rank(p,"stone_tier")==0) deed(p,"pixie/stone_tier");
        Dryad.grow(p,pos,rank(p,"pollen_basket"));
        p.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER,pos.getX()+.5,pos.getY()+.7,pos.getZ()+.5,8,.2,.2,.2,0);
        return true;
    }

    // Called before finishUsingItem. A preserved serving never enters container, rite or production hooks.
    public static boolean preserve(ServerPlayer p,ItemStack stack) {
        if (!active(p,PIXIE) || stack.isEmpty()) return false;
        var food = stack.getFoodProperties(p);
        if (food==null && !stack.is(Items.POTION)) return false;
        if (p.getRandom().nextDouble()>=.1*(1+rank(p,"small_bites"))) return false;
        if (food!=null) {
            p.getFoodData().eat(food);
            for (var effect : food.effects()) if (p.getRandom().nextFloat()<effect.probability())
                p.addEffect(new MobEffectInstance(effect.effect()));
            if (stack.is(Items.HONEY_BOTTLE)) p.removeEffect(MobEffects.POISON);
        } else {
            stack.getOrDefault(DataComponents.POTION_CONTENTS,PotionContents.EMPTY).forEachEffect(effect -> {
                var type = effect.getEffect().value();
                if (type.isInstantenous()) type.applyInstantenousEffect(p,p,p,effect.getAmplifier(),1);
                else p.addEffect(new MobEffectInstance(effect));
            });
        }
        return true;
    }

    public static boolean forbiddenArmor(ServerPlayer p,ItemStack stack) {
        return !stack.isEmpty() && active(p,PIXIE) && !stack.is(ROBES)
            && !(stack.getItem() instanceof ArmorItem armor && armor.getMaterial().equals(ArmorMaterials.GOLD));
    }

    private static boolean forbidden(ServerPlayer p,ItemStack stack) {
        if (!active(p,PIXIE)) return false;
        if (stack.is(Items.GOLDEN_SWORD) && active(p,NS+"gilded") && active(p,NS+"bare_zerker")) return false;
        return stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.HOES) || stack.is(ItemTags.SHOVELS)
            || stack.is(ItemTags.SWORDS) || stack.getItem() instanceof PickaxeItem
            || stack.getItem() instanceof HoeItem || stack.getItem() instanceof ShovelItem || stack.getItem() instanceof SwordItem;
    }

    private static void breakBlock(BlockEvent.BreakEvent e) {
        if (e.getPlayer() instanceof ServerPlayer p && forbidden(p,p.getMainHandItem())) e.setCanceled(true);
    }
    private static void attack(AttackEntityEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && forbidden(p,p.getMainHandItem())) e.setCanceled(true);
    }
    private static void useBlock(PlayerInteractEvent.RightClickBlock e) {
        if (e.getEntity() instanceof ServerPlayer p && forbidden(p,e.getItemStack())) e.setCanceled(true);
    }
    private static void use(PlayerInteractEvent.RightClickItem e) {
        if (e.getEntity() instanceof ServerPlayer p && (forbidden(p,e.getItemStack())
            || (p.getEquipmentSlotForItem(e.getItemStack()).isArmor() && forbiddenArmor(p,e.getItemStack())))) e.setCanceled(true);
    }

    private static boolean bonded(ServerPlayer p,TamableAnimal animal) {
        return (animal instanceof Wolf || animal instanceof Cat) && animal.isOwnedBy(p);
    }

    private static void interact(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !active(p,PIXIE)) return;
        if (forbidden(p,e.getItemStack())) { e.setCanceled(true); return; }
        if (e.getHand()==InteractionHand.MAIN_HAND && e.getTarget() instanceof TamableAnimal animal
            && !p.isShiftKeyDown() && e.getItemStack().isEmpty() && bonded(p,animal)
            && !animal.isVehicle() && p.startRiding(animal,true)) {
            animal.setOrderedToSit(false);
            data(p).putUUID("mount",animal.getUUID());
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    private static void dismount(EntityMountEvent e) {
        if (!e.isDismounting() || !(e.getEntityMounting() instanceof ServerPlayer p)
            || !(e.getEntityBeingMounted() instanceof TamableAnimal animal) || !bonded(p,animal)) return;
        speed(animal,RIDE,0);
        if (active(p,PIXIE) && rank(p,"dust_trail")>0)
            data(p).putLong("trail",now(p)+600+240L*rank(p,"guiding_star"));
    }

    static void flight(ServerPlayer p,boolean pixie,boolean hearth) {
        if (p.tickCount%5!=0 || (!pixie && !hearth && !p.getPersistentData().contains(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG))) return;
        var state = data(p);
        var ability = p.getAbilities();
        float currentSpeed = ability.getFlyingSpeed();
        boolean owned = state.contains("speed") && currentSpeed==state.getFloat("speed");
        float base = owned ? state.getFloat("baseFlight") : currentSpeed;
        int rank = state.getBoolean("dart") ? Math.max(pixie?rank(p,"dart"):0,
            hearth && Hearth.rank(p,"flight_iv")>0?5:0) : 0;
        float next = base*(1+.2f*rank);
        if (rank>0) {
            state.putFloat("speed",next);
            state.putFloat("baseFlight",base);
        } else state.remove("speed");
        if (currentSpeed!=next) {
            ability.setFlyingSpeed(next);
            p.onUpdateAbilities();
        }
        if (pixie && ability.flying) {
            p.serverLevel().sendParticles(ParticleTypes.END_ROD,p.getX(),p.getY()+.3,p.getZ(),2,.18,.08,.1,0);
            int braking = rank(p,"needle_turn");
            if (braking>0 && p.isShiftKeyDown()) {
                p.setDeltaMovement(p.getKnownMovement().multiply(1/(1+.3*braking),1,1/(1+.3*braking)));
                p.hurtMarked=true;
            }
        }
    }

    static void tick(ServerPlayer p) {
        var state = data(p);
        if (p.getVehicle() instanceof TamableAnimal animal && bonded(p,animal)) {
            if (p.tickCount%10==0) speed(animal,RIDE,.2*rank(p,"riding_wind"));
            double step = animal.position().distanceTo(new net.minecraft.world.phys.Vec3(animal.xo,animal.yo,animal.zo));
            if (step<=2) state.putDouble("ridden",state.getDouble("ridden")+step);
            if (state.getDouble("ridden")>=200 && rank(p,"dust_trail")==0) deed(p,"pixie/dust_trail");
        } else if (p.tickCount%10==0 && state.getLong("trail")>now(p) && state.hasUUID("mount")
            && p.serverLevel().getEntity(state.getUUID("mount")) instanceof TamableAnimal mount && bonded(p,mount)) {
            var delta = mount.position().subtract(p.position());
            for (int i=1;i<=Math.min(delta.length(),24);i++) {
                var spot = p.position().add(delta.normalize().scale(i));
                p.serverLevel().sendParticles(p,ParticleTypes.END_ROD,false,spot.x,spot.y+.4,spot.z,1,0,0,0,0);
            }
        }
        if (p.tickCount%10!=0) return;
        if (rank(p,"iron_tier")>0 && rank(p,"diamond_tier")==0 && p.getInventory().contains(i -> i.is(Items.DIAMOND)))
            deed(p,"pixie/diamond_tier");
        for (var slot : List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET)) {
            var stack = p.getItemBySlot(slot);
            if (!forbiddenArmor(p,stack) || Absorption.bound(p,stack,false)
                || EnchantmentHelper.has(stack,EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)) continue;
            p.setItemSlot(slot,ItemStack.EMPTY);
            p.getInventory().placeItemBackInInventory(stack);
        }
    }

    private static void smelt(PlayerEvent.ItemSmeltedEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && active(p,PIXIE) && e.getSmelting().is(Items.IRON_INGOT))
            deed(p,"pixie/iron_tier");
    }

    private static void target(LivingChangeTargetEvent e) {
        if (!(e.getNewAboutToBeSetTarget() instanceof ServerPlayer p) || !active(p,PIXIE)
            || !(e.getEntity() instanceof net.minecraft.world.entity.Mob mob) || mob.getTarget()==p || mob.getLastHurtByMob()==p
            || !p.getAbilities().flying || p.getKnownMovement().lengthSqr()>.0001) return;
        double distance = mob.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE);
        if (mob.distanceTo(p)>distance*(1-.1*rank(p,"slip_away"))) e.setCanceled(true);
    }

    private static void damage(LivingIncomingDamageEvent e) {
        var source = e.getSource();
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (source.getEntity() instanceof ServerPlayer caster
            && (source.is(Tags.DamageTypes.IS_MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC))
            && active(caster,PIXIE) && caster!=e.getEntity()) {
            int giant = e.getEntity().getBbHeight()>2 ? rank(caster,"giant_killer") : 0;
            e.setAmount(e.getAmount()*(1+.3f*rank(caster,"starfire")+.4f*giant));
        }
        if (e.getEntity() instanceof TamableAnimal pet && pet.getFirstPassenger() instanceof ServerPlayer rider
            && bonded(rider,pet) && active(rider,PIXIE)) e.setAmount(e.getAmount()*(1-.1f*rank(rider,"safe_passenger")));
        if (!(e.getEntity() instanceof ServerPlayer p) || !active(p,PIXIE)) return;
        if (source.is(DamageTypeTags.IS_PROJECTILE) && p.getAbilities().flying && p.getKnownMovement().lengthSqr()>.0001
            && p.getRandom().nextDouble()<.06*rank(p,"blink_of_light")) {
            e.setCanceled(true);
            return;
        }
        int n = rank(p,"thistledown");
        if (n>0 && e.getAmount()>.5*p.getMaxHealth() && now(p)>=data(p).getLong("featherReady")) {
            e.setAmount(e.getAmount()*(1-.1f*n));
            data(p).putLong("featherReady",now(p)+200);
        }
    }

    private static void kill(LivingDeathEvent e) {
        if (e.getEntity() instanceof Enemy && e.getSource().getEntity() instanceof ServerPlayer p && active(p,PIXIE)
            && (e.getSource().is(Tags.DamageTypes.IS_MAGIC) || e.getSource().is(DamageTypes.INDIRECT_MAGIC))
            && !MartialPaths.alliedKill(p,e.getEntity())) reward(p,"magic_kill",null);
    }

    static boolean action(ServerPlayer p,String name) {
        if (name.equals("dart")) return rank(p,name)>0 && toggle(p,name);
        var dust = item(p,Items.GLOWSTONE_DUST);
        if (dust.isEmpty() || data(p).getLong(name+"Ready")>now(p)) return false;
        int cooldown;
        switch (name) {
            case "spark" -> {
                var target = aim(p,12+3*rank(p,"glittering_reach"));
                if (target==null || !target.hurt(p.damageSources().indirectMagic(p,p),3)) return false;
                cooldown = (int)Math.ceil(20/(1+.4*rank(p,"quick_spark")));
            }
            case "dust" -> {
                var target = aim(p,6+2*rank(p,"guiding_star"));
                if (target==null) return false;
                float health = target.getHealth();
                target.heal(2+2*rank(p,"mending_dust"));
                if (target.getHealth()<=health) return false;
                int blessing = rank(p,"blessing");
                if (blessing>0) target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,100,0),p);
                cooldown = 100;
            }
            case "glimmer" -> {
                cooldown = glimmer(p);
                if (cooldown<1) return false;
                reward(p,"glimmer",null);
            }
            default -> { return false; }
        }
        if (p.getRandom().nextDouble()>=.12*rank(p,"tiny_spells")) dust.shrink(1);
        data(p).putLong(name+"Ready",now(p)+cooldown);
        return true;
    }

    private static int glimmer(ServerPlayer p) {
        if (current!=null || !p.getMainHandItem().isEmpty() || !p.mayBuild()
            || !(p.pick(4+rank(p,"long_fingers"),1,false) instanceof BlockHitResult hit)
            || hit.getType()!=HitResult.Type.BLOCK) return 0;
        var pos = hit.getBlockPos();
        var level = p.serverLevel();
        var block = level.getBlockState(pos);
        float hardness = block.getDestroySpeed(level,pos);
        if (!level.mayInteract(p,pos) || block.isAir() || hardness<0 || block.hasBlockEntity()) return 0;
        var tier = rank(p,"diamond_tier")>0 ? Items.DIAMOND_PICKAXE : rank(p,"iron_tier")>0 ? Items.IRON_PICKAXE
            : rank(p,"stone_tier")>0 ? Items.STONE_PICKAXE : Items.WOODEN_PICKAXE;
        var tool = new ItemStack(tier);
        if (block.requiresCorrectToolForDrops() && !tool.isCorrectToolForDrops(block)) return 0;
        current = new Harvest(p,pos);
        try {
            if (!p.gameMode.destroyBlock(pos) || level.getBlockState(pos).is(block.getBlock())) return 0;
            return Math.max(1,(int)Math.ceil(30*hardness/tool.getDestroySpeed(block)/(1+.4*rank(p,"glimmercraft"))));
        } finally { current=null; }
    }

    static boolean harvesting(BlockPos pos) { return current!=null && current.pos().equals(pos); }

    private static void check(PlayerEvent.HarvestCheck e) {
        if (current!=null && e.getEntity()==current.player() && current.pos().equals(e.getPos())) e.setCanHarvest(true);
    }

    private static void fortune(EnchantedBlockLootEvent e) {
        if (current==null || e.getEntity()!=current.player() || !current.pos().equals(e.getPos())
            || !e.getEnchantment().is(Enchantments.FORTUNE)) return;
        var silk = current.player().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.SILK_TOUCH);
        if (e.getTool().getEnchantmentLevel(silk)==0)
            e.setEnchantmentLevel(e.getEnchantmentLevel()+rank(current.player(),"gem_dust"));
    }
}
