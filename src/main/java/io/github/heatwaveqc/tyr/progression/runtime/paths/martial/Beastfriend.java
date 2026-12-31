package io.github.heatwaveqc.tyr.progression.runtime.paths.martial;

import static io.github.heatwaveqc.tyr.progression.runtime.paths.martial.MartialPaths.*;
import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.runtime.Enrollment;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.runtime.taming.TamingRuntime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Live pet projections, personal care receipts and verified breeding and travel. */
final class Beastfriend {
    private Beastfriend() {}
    private static final String SCALED = BEAST + "/scaled", WOUND = BEAST + "/wound", BOND = BEAST + "/owner";
    private record Feeding(ServerPlayer p, Mob pet, ItemStack stack, int count, float health, double chance) {}
    private record Birth(BabyEntitySpawnEvent event, ServerPlayer p, Animal a, Animal b, AgeableMob child) {}
    private static final Map<Mob, Feeding> FEEDS = new HashMap<>();
    private static final Map<AgeableMob, Birth> BIRTHS = new HashMap<>();

    static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(Beastfriend::tick);
        bus.addListener(Beastfriend::commands);
        bus.addListener(Beastfriend::incoming);
        bus.addListener(Beastfriend::damage);
        bus.addListener(EventPriority.LOWEST, Beastfriend::touch);
        bus.addListener(EventPriority.LOWEST, Beastfriend::home);
        bus.addListener(EventPriority.LOWEST, Beastfriend::birth);
        bus.addListener(EventPriority.HIGHEST, true, Beastfriend::attempted);
        bus.addListener(Beastfriend::commit);
    }

    private static int rank(ServerPlayer p, String key) {
        return p == null ? 0 : PathPowers.rank(p, "beastfriend/" + key);
    }

    private static boolean sitting(Mob pet) {
        return pet instanceof TamableAnimal tame && tame.isOrderedToSit() || TamingRuntime.waiting(pet);
    }

    private static boolean near(ServerPlayer p, Mob pet) {
        return p != null && p.distanceToSqr(pet) <= 48 * 48 && eligible(p) && PathPowers.active(p, BEAST);
    }

    private static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("beastfriend")
            .then(Commands.literal("rally").executes(c -> {
                var p = c.getSource().getPlayerOrException();
                if (rank(p, "rally") == 0) return 0;
                int range = 16 + 4 * rank(p, "pack_call");
                int called = 0;
                for (var pet : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(range))) {
                    if (pet.distanceToSqr(p) <= range * range && !sitting(pet) && !pet.isVehicle()
                        && owner(pet) == p && pet.getNavigation().moveTo(p, 1)) called++;
                }
                return called;
            }))
            .then(Commands.literal("stride").executes(c -> {
                var p = c.getSource().getPlayerOrException();
                if (!(p.getVehicle() instanceof Mob pet) || owner(pet) != p || rank(p, "long_stride") == 0) return 0;
                state(p).putBoolean("walk", !state(p).getBoolean("walk"));
                refresh(pet, p);
                return 1;
            })));
    }

    private static void tick(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof Mob pet) || !(pet.level() instanceof ServerLevel level)) return;
        var tag = pet.getPersistentData();
        if (!tag.contains(SCALED) && pet.tickCount % 10 != 0) return;
        var p = owner(pet);
        if (p == null && !tag.contains(SCALED)) {
            if (pet instanceof AgeableMob child && child.isBaby() && tag.hasUUID(BEAST + "/breeder")) {
                var breeder = level.getServer().getPlayerList().getPlayer(tag.getUUID(BEAST + "/breeder"));
                if (breeder != null && breeder.level() == level && pet.distanceToSqr(breeder) <= 64)
                    nursery(child, breeder);
            }
            return;
        }
        if (pet.tickCount % 10 == 0 || !near(p, pet)) refresh(pet, p);
        if (p == null || pet.tickCount % 10 != 0 || !eligible(p) || p.distanceToSqr(pet) > 48 * 48) return;
        if (!tag.hasUUID(BOND) || !p.getUUID().equals(tag.getUUID(BOND))) {
            tag.putUUID(BOND, p.getUUID());
            tag.remove(WOUND);
            tag.remove(BEAST + "/distance");
            tag.remove("bfTime");
            tag.remove("bfBiome");
            boolean permanent = pet instanceof TamableAnimal || pet instanceof net.minecraft.world.entity.animal.horse.AbstractHorse
                || TamingRuntime.hasCompanionReceipt(pet);
            String id = permanent ? pet.getStringUUID() : "summon/" + BuiltInRegistries.ENTITY_TYPE.getKey(pet.getType());
            PathPowers.reward(p, BEAST + "/bond", id, 1);
        }
        travel(p, pet);
        if (!PathPowers.active(p, BEAST)) return;
        if (pet instanceof AgeableMob child && child.isBaby() && p.distanceToSqr(pet) <= 64) nursery(child, p);
        if (!sitting(pet) || pet.tickCount % 100 != 0 || pet.getTarget() != null
            || now(p) < tag.getLong(BEAST + "/combat") || !level.dimension().location().toString().equals(state(p).getString("home_dim"))) return;
        var home = BlockPos.of(state(p).getLong("home"));
        if (pet.blockPosition().distSqr(home) <= 64 && restingPoint(level, home))
            heal(p, pet, rank(p, "safe_haven"));
    }

    private static void nursery(AgeableMob child, ServerPlayer p) {
        int extra = rank(p, "nursery") * 4;
        if (extra > 0) child.setAge(Math.min(0, child.getAge() + extra));
    }

    private static void travel(ServerPlayer p, Mob pet) {
        var tag = pet.getPersistentData();
        var previous = new Vec3(tag.getDouble("bfX"), tag.getDouble("bfY"), tag.getDouble("bfZ"));
        var oldPet = new Vec3(tag.getDouble("bfPetX"), tag.getDouble("bfPetY"), tag.getDouble("bfPetZ"));
        double motion = p.position().distanceTo(previous);
        double petMotion = pet.position().distanceTo(oldPet);
        if (tag.contains("bfTime") && tag.getLong("bfTime") + 10 == now(p) && motion > 0 && motion <= 32 && petMotion > 0 && petMotion <= 32) {
            double total = tag.getDouble(BEAST + "/distance") + motion;
            tag.putDouble(BEAST + "/distance", total);
            if (total >= 500 && (!tag.hasUUID(BEAST+"/qualified") || !p.getUUID().equals(tag.getUUID(BEAST+"/qualified")))) qualify(p,pet);
            var biome = p.level().getBiome(p.blockPosition()).unwrapKey();
            if (biome.isPresent() && pet.level().getBiome(pet.blockPosition()).is(biome.get())) {
                String key = biome.get().location().toString();
                if (!key.equals(tag.getString("bfBiome"))) {
                    tag.putString("bfBiome", key);
                    PathPowers.reward(p, BEAST + "/biome", key, 1);
                }
            }
            if (p.getRespawnPosition() != null && p.getRespawnDimension() == p.level().dimension()
                && pet.blockPosition().distSqr(p.getRespawnPosition()) > 64 && p.blockPosition().distSqr(p.getRespawnPosition()) > 64)
                tag.putBoolean("bfAway", true);
            if (tag.getBoolean("bfAway") && p.getRespawnPosition() != null && p.getRespawnDimension() == p.level().dimension()
                && pet.blockPosition().distSqr(p.getRespawnPosition()) <= 64 && p.blockPosition().distSqr(p.getRespawnPosition()) <= 64
                && rank(p, "sanctuary") == 0 && PathPowers.active(p, BEAST)) {
                tag.remove("bfAway");
                ProgressionApi.recordExternal(p, BEAST + "/sanctuary");
            }
        }
        tag.putDouble("bfX", p.getX()); tag.putDouble("bfY", p.getY()); tag.putDouble("bfZ", p.getZ());
        tag.putDouble("bfPetX", pet.getX()); tag.putDouble("bfPetY", pet.getY()); tag.putDouble("bfPetZ", pet.getZ());
        tag.putLong("bfTime", now(p));
    }

    static void refresh(Mob pet, ServerPlayer p) {
        if (!near(p, pet)) p = null;
        var data = pet.getPersistentData();
        if (p == null && !data.contains(SCALED)) return;
        if (data.getFloat(WOUND) > pet.getMaxHealth() - pet.getHealth())
            data.putFloat(WOUND, pet.getMaxHealth() - pet.getHealth());
        if (p == null) data.remove(SCALED); else data.putBoolean(SCALED, true);
        float hp = pet.getHealth(), max = pet.getMaxHealth();
        modify(pet, Attributes.MAX_HEALTH, "hearts", .5 * rank(p, "stout_hearts"), true);
        if (max != pet.getMaxHealth()) {
            pet.setHealth(MartialRules.scaledHealth(hp, max, pet.getMaxHealth()));
            data.putFloat(WOUND, MartialRules.scaledHealth(data.getFloat(WOUND), max, pet.getMaxHealth()));
        }
        modify(pet, Attributes.ARMOR, "hide", 3 * rank(p, "thick_hide"), false);
        modify(pet, Attributes.KNOCKBACK_RESISTANCE, "stand", .1 * rank(p, "stand_fast"), false);
        boolean walking = p != null && p.getVehicle() == pet && state(p).getBoolean("walk");
        modify(pet, Attributes.MOVEMENT_SPEED, "stride", walking ? 0 : .2 * rank(p, "long_stride"), true);
        modify(pet, NeoForgeMod.SWIM_SPEED, "river", .3 * rank(p, "river_crossing"), true);
        if (pet instanceof PlayerRideableJumping) {
            double jump = pet.getAttributeBaseValue(Attributes.JUMP_STRENGTH);
            double velocity = Math.sqrt(jump * jump + .08 * rank(p, "spring_heels"));
            modify(pet, Attributes.JUMP_STRENGTH, "heels", velocity - jump, false);
        }
        boolean guard = p != null && pet.getTarget() != null && p.getLastHurtByMob() == pet.getTarget()
            && p.tickCount - p.getLastHurtByMobTimestamp() <= 120 && hostile(p, pet.getTarget());
        modify(pet, Attributes.ATTACK_SPEED, "watch", guard ? .3 * rank(p, "watch_my_back") : 0, true);
        if (p == null) modify(pet, Attributes.MAX_ABSORPTION, "guard", 0, false);
        else if (now(p) >= data.getLong("bfGuard")) modify(pet, Attributes.MAX_ABSORPTION, "guard", 0, false);
    }

    private static void incoming(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || e.getEntity().level().isClientSide) return;
        var source = e.getSource();
        if (source.getEntity() instanceof Mob pet && (source.getDirectEntity() == pet
            || source.getDirectEntity() instanceof Projectile && pet.getType().is(net.minecraft.tags.EntityTypeTags.UNDEAD))) {
            var p = owner(pet);
            if (near(p, pet) && !ally(p, e.getEntity()) && (!(e.getEntity() instanceof Mob other) || owner(other) != p))
                e.setAmount(e.getAmount() + e.getOriginalAmount() * .5f * rank(p, "fangs_and_talons"));
        }
        if (!(e.getEntity() instanceof Mob pet)) return;
        var p = owner(pet);
        if (!near(p, pet)) return;
        if (source.is(DamageTypeTags.IS_FALL)) e.setAmount(e.getAmount() * (1 - .15f * rank(p, "sure_footing")));
        if (pet.distanceToSqr(p) <= 64 && (source.is(DamageTypeTags.IS_EXPLOSION)
            || source.getDirectEntity() instanceof AreaEffectCloud))
            e.setAmount(e.getAmount() * (1 - .08f * rank(p, "close_ranks")));
    }

    private static void damage(LivingDamageEvent.Post e) {
        if (e.getNewDamage() <= 0 || !e.getEntity().isAlive() || e.getEntity().level().isClientSide) return;
        if (e.getEntity() instanceof ServerPlayer p && p.getHealth() < p.getMaxHealth() / 4
            && p.getHealth() + e.getNewDamage() >= p.getMaxHealth() / 4 && now(p) >= state(p).getLong("guard")) {
            int hp = 4 * rank(p, "guard_the_fallen");
            if (hp == 0) return;
            state(p).putLong("guard", now(p) + 1200);
            for (var pet : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(48))) {
                if (pet.distanceToSqr(p) > 48 * 48 || owner(pet) != p) continue;
                pet.getPersistentData().putLong("bfGuard", now(p) + 300);
                modify(pet, Attributes.MAX_ABSORPTION, "guard", hp, false);
                pet.setAbsorptionAmount(pet.getAbsorptionAmount() + hp);
            }
        }
        if (!(e.getEntity() instanceof Mob pet)) return;
        var p = owner(pet);
        if (p == null) return;
        var data = pet.getPersistentData();
        data.putLong(BEAST + "/combat", now(p) + 200);
        if (e.getSource().getEntity() instanceof LivingEntity foe && hostile(p, foe))
            data.putFloat(WOUND, Math.min(pet.getMaxHealth() - pet.getHealth(), data.getFloat(WOUND) + e.getNewDamage()));
        else data.remove(WOUND);
        if (near(p, pet) && pet.getHealth() < pet.getMaxHealth() / 4 && pet.getHealth() + e.getNewDamage() >= pet.getMaxHealth() / 4
            && now(p) >= data.getLong("bfWhistle") && rank(p, "last_whistle") > 0) {
            data.putLong("bfWhistle", now(p) + 2400);
            pet.heal(.04f * rank(p, "last_whistle") * pet.getMaxHealth());
            data.putFloat(WOUND, Math.min(data.getFloat(WOUND), pet.getMaxHealth() - pet.getHealth()));
        }
    }

    static void victory(ServerPlayer p, LivingEntity defeated) {
        if (!PathPowers.active(p, BEAST) || rank(p, "rally") > 0) return;
        for (var pet : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(48))) {
            if (pet.distanceToSqr(p) <= 48 * 48 && owner(pet) == p && (pet.getTarget() == defeated
                || pet.getLastHurtByMob() == defeated || pet.getLastHurtMob() == defeated)) {
                ProgressionApi.recordExternal(p, BEAST + "/rally");
                return;
            }
        }
    }

    static void heal(ServerPlayer p, Mob pet, float amount) {
        float before = pet.getHealth();
        if (amount <= 0 || before >= pet.getMaxHealth() || !pet.isAlive() || !eligible(p)) return;
        pet.heal(amount);
        recovered(p, pet, before);
    }

    private static void qualify(ServerPlayer player,Mob pet) {
        var progress=state(player);
        // A pre-rite save recorded only the owner. Keep that receipt valid for an owned companion.
        if (!progress.getBoolean(BEAST)) progress.putBoolean(BEAST+"/tracked",true);
        progress.putBoolean(BEAST,true);
        pet.getPersistentData().putUUID(BEAST+"/qualified",player.getUUID());
    }

    private static void recovered(ServerPlayer p, Mob pet, float before) {
        float gained = pet.getHealth() - before;
        if (gained <= 0) return;
        qualify(p,pet);
        var data = pet.getPersistentData();
        float paid = Math.min(gained, data.getFloat(WOUND));
        data.putFloat(WOUND, Math.max(0, data.getFloat(WOUND) - gained));
        if (!PathPowers.active(p, BEAST)) return;
        if (rank(p, "tend") == 0) ProgressionApi.recordExternal(p, BEAST + "/tend");
        if (paid > 0) PathPowers.reward(p, BEAST + "/care", null, paid);
    }

    private static boolean restingPoint(ServerLevel level, BlockPos pos) {
        var block = level.getBlockState(pos);
        return block.is(BlockTags.BEDS) || block.is(BlockTags.CAMPFIRES);
    }

    private static void home(PlayerInteractEvent.RightClickBlock e) {
        if (e.isCanceled() || !(e.getEntity() instanceof ServerPlayer p) || !e.getItemStack().isEmpty()
            || !p.isShiftKeyDown() || !restingPoint(p.serverLevel(), e.getPos()) || rank(p, "sanctuary") == 0) return;
        state(p).putString("home_dim", p.level().dimension().location().toString());
        state(p).putLong("home", e.getPos().asLong());
        p.displayClientMessage(Component.literal("Sanctuary set."), true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
    }

    private static void touch(PlayerInteractEvent.EntityInteract e) {
        if (e.isCanceled() || !(e.getEntity() instanceof ServerPlayer p) || !eligible(p)
            || !(e.getTarget() instanceof Mob pet) || !p.canInteractWithEntity(pet, 0)) return;
        var food = e.getItemStack();
        if (p.isShiftKeyDown() && food.is(Items.POPPY) && owner(pet)==p) {
            e.setCancellationResult(InteractionResult.SUCCESS);
            e.setCanceled(true);
            if (ProgressionApi.track(p,BEAST).joined()) return;
            var tag=pet.getPersistentData();
            if (!state(p).getBoolean(BEAST) || state(p).getBoolean(BEAST+"/tracked")
                    && (!tag.hasUUID(BEAST+"/qualified") || !p.getUUID().equals(tag.getUUID(BEAST+"/qualified")))) {
                p.displayClientMessage(Component.literal("Heal this companion or travel 500 blocks together first."),false);
                return;
            }
            if (Enrollment.finishRite(p,BEAST)) food.consume(1,p);
            return;
        }
        if (!food.isEmpty()) {
            double base = pet instanceof Wolf wolf && !wolf.isAngry() && food.is(Items.BONE)
                || pet instanceof Cat cat && cat.isFood(food) ? 1d / 3
                : pet instanceof Parrot && food.is(ItemTags.PARROT_FOOD) ? .1 : 0;
            if (owner(pet) == p || base > 0 && pet instanceof TamableAnimal tame && !tame.isTame() && rank(p, "patient_trainer") > 0)
                FEEDS.put(pet, new Feeding(p, pet, food, food.getCount(), pet.getHealth(), base));
            return;
        }
        if (!p.isShiftKeyDown() || owner(pet) != p || rank(p, "tend") == 0 || pet.getHealth() >= pet.getMaxHealth()) return;
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
        if (now(p) < state(p).getLong("tend")) return;
        int amount = 2 + rank(p, "gentle_hands") * 2;
        state(p).putLong("tend", now(p) + 200 - 20L * rank(p, "second_wind"));
        heal(p, pet, amount);
        int limit = rank(p, "shared_remedy");
        if (limit > 0) for (var other : pet.level().getEntitiesOfClass(Mob.class, pet.getBoundingBox().inflate(6))) {
            if (other != pet && other.distanceToSqr(pet) <= 36 && owner(other) == p && other.getHealth() < other.getMaxHealth()) {
                heal(p, other, amount / 2f);
                if (--limit == 0) break;
            }
        }
    }

    private static void birth(BabyEntitySpawnEvent e) {
        if (!e.isCanceled() && e.getCausedByPlayer() instanceof ServerPlayer p && e.getChild() != null
            && e.getParentA() instanceof Animal a && e.getParentB() instanceof Animal b && PathPowers.active(p, BEAST))
            BIRTHS.put(e.getChild(), new Birth(e, p, a, b, e.getChild()));
    }

    private static void attempted(AnimalTameEvent e) {
        // A successful roll vetoed by another mod is never eligible for a second roll.
        if (!e.getAnimal().level().isClientSide) FEEDS.remove(e.getAnimal());
    }

    private static void commit(ServerTickEvent.Post e) {
        if (BIRTHS.isEmpty() && FEEDS.isEmpty()) return;
        for (var b : BIRTHS.values()) {
            if (b.event.isCanceled() || b.event.getChild() != b.child
                || b.child.getPersistentData().hasUUID(BEAST + "/breeder")) continue;
            if (!b.child.isAddedToLevel() || !b.child.isAlive() || !eligible(b.p)) continue;
            b.child.getPersistentData().putUUID(BEAST + "/breeder", b.p.getUUID());
            PathPowers.committed(b.p, BEAST + "/birth", b.child.getUUID(), 1);
            int rank = rank(b.p, "good_stock");
            for (var parent : new Animal[]{b.a, b.b})
                if (parent.getAge() > 0) parent.setAge(Math.round(parent.getAge() * (1 - .1f * rank)));
        }
        BIRTHS.clear();
        if (FEEDS.isEmpty()) return;
        var pending = Map.copyOf(FEEDS);
        FEEDS.clear();
        for (var f : pending.values()) {
            if (!eligible(f.p) || !f.pet.isAlive() || f.stack.getCount() != f.count - 1 || f.pet.level() != f.p.level()) continue;
            if (owner(f.pet) == f.p) {
                float recovery = Math.max(0, f.pet.getHealth() - f.health);
                recovered(f.p, f.pet, f.health);
                if (f.pet instanceof Wolf wolf) io.github.heatwaveqc.tyr.progression.runtime.paths.night.NightPaths.wolfFed(f.p, wolf, recovery);
            }
            else if (f.chance > 0 && f.pet instanceof TamableAnimal tame && !tame.isTame()) {
                double chance = MartialRules.trainedChance(f.chance, rank(f.p, "patient_trainer"));
                if (tame.getRandom().nextDouble() < (chance - f.chance) / (1 - f.chance)
                    && !EventHooks.onAnimalTame(tame, f.p)) {
                    tame.tame(f.p);
                    tame.setOrderedToSit(true);
                    tame.getNavigation().stop();
                    tame.setTarget(null);
                    tame.level().broadcastEntityEvent(tame, (byte)7);
                }
            }
        }
    }
}
