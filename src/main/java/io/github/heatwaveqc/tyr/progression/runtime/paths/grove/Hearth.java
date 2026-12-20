package io.github.heatwaveqc.tyr.progression.runtime.paths.grove;

import static io.github.heatwaveqc.tyr.progression.runtime.paths.grove.GrovePaths.*;
import io.github.heatwaveqc.tyr.progression.data.FoodPolicyRegistry;
import io.github.heatwaveqc.tyr.progression.runtime.forms.DietPermissions;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.DomesticPaths;
import io.github.heatwaveqc.tyr.progression.runtime.paths.martial.MartialPaths;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.EffectCures;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** A single dedicated, fuel-backed sanctuary per Fae and a stationary return to a valid personal bed. */
final class Hearth {
    private Hearth() {}
    private static final String OWNER = NS+"hearth_owner";
    private record Fire(ServerLevel level,BlockPos pos) {}
    private record Journey(long end,Vec3 start,ResourceKey<net.minecraft.world.level.Level> dimension) {}
    private static final Map<ServerPlayer,Journey> TRAVEL = new WeakHashMap<>();

    static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(Hearth::unload);
        bus.addListener(Hearth::diet);
        bus.addListener(Hearth::consume);
        bus.addListener(Hearth::spawn);
        bus.addListener(Hearth::fall);
        bus.addListener(Hearth::combat);
        bus.addListener(Hearth::craft);
        bus.addListener(EventPriority.LOWEST,Hearth::kill);
        bus.addListener(EventPriority.LOWEST,Hearth::fish);
        bus.addListener(EventPriority.LOWEST,Hearth::breed);
        bus.addListener(EventPriority.LOWEST,Hearth::plant);
    }

    static int rank(ServerPlayer p,String key) { return PathPowers.rank(p,"hearth_fae/"+key); }

    private static Fire fire(ServerPlayer p) {
        var state = data(p);
        var id = ResourceLocation.tryParse(state.getString("hearthLevel"));
        if (!state.contains("hearth") || id==null) return null;
        var level = p.server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
        var pos = BlockPos.of(state.getLong("hearth"));
        if (level==null) return null;
        if (!level.hasChunkAt(pos)) {
            // An unloaded campfire cannot change. Use only a verified lit snapshot from its last unload.
            return GroveRecords.of(level).owned(pos,p.getUUID()) ? new Fire(level,pos) : null;
        }
        if (!CampfireBlock.isLitCampfire(level.getBlockState(pos))) return null;
        var tile = level.getBlockEntity(pos);
        if (tile==null || !tile.getPersistentData().hasUUID(OWNER)
            || !tile.getPersistentData().getUUID(OWNER).equals(p.getUUID())) return null;
        return new Fire(level,pos);
    }

    private static void unload(net.neoforged.neoforge.event.level.ChunkEvent.Unload e) {
        if (!(e.getLevel() instanceof ServerLevel level)
            || !(e.getChunk() instanceof net.minecraft.world.level.chunk.LevelChunk chunk)) return;
        for (var tile : chunk.getBlockEntities().values()) {
            if (!(tile instanceof net.minecraft.world.level.block.entity.CampfireBlockEntity)
                || !tile.getPersistentData().hasUUID(OWNER)) continue;
            var storage = GroveRecords.of(level);
            storage.storeFire(tile.getBlockPos(),CampfireBlock.isLitCampfire(tile.getBlockState())
                ? tile.getPersistentData().getUUID(OWNER) : null);
        }
    }

    static boolean near(ServerPlayer p,int radius) {
        var fire = fire(p);
        return fire!=null && p.level()==fire.level() && fire.pos().closerToCenterThan(p.position(),radius);
    }

    static double maxFuel(int rank) { return 3600*(1+.2*rank); }
    static double burn(double fuel,int rank) { return Math.max(0,fuel-1/(1+.4*rank)); }
    static double cost(int rank) { return 30*(1-.1*rank); }

    static boolean offer(ServerPlayer p,BlockPos pos,ItemStack held) {
        if (!CampfireBlock.isLitCampfire(p.level().getBlockState(pos))) return false;
        var tile = p.level().getBlockEntity(pos);
        if (tile==null || (tile.getPersistentData().hasUUID(OWNER)
            && !p.getUUID().equals(tile.getPersistentData().getUUID(OWNER)))) return false;
        if (held.is(Items.HONEY_BOTTLE)) {
            int flowers=0;
            boolean cake=false;
            for (var site : BlockPos.betweenClosed(pos.offset(-2,0,-2),pos.offset(2,0,2))) {
                if (flower(p,site)) flowers++;
                if (site.distManhattan(pos)==1 && p.level().getBlockState(site).is(Blocks.CAKE)) cake=true;
            }
            if (!cake || flowers<4 || (!active(p,HEARTH) && !join(p,HEARTH))) return false;
            held.shrink(1);
            p.getInventory().placeItemBackInInventory(new ItemStack(Items.GLASS_BOTTLE));
            var state = data(p);
            if (!near(p,8) || state.getLong("hearth")!=pos.asLong()) state.putDouble("fuel",0);
            state.putLong("hearth",pos.asLong());
            state.putString("hearthLevel",p.level().dimension().location().toString());
            GroveRecords.of(p.serverLevel()).storeFire(pos,null);
            tile.getPersistentData().putUUID(OWNER,p.getUUID());
            tile.setChanged();
            return true;
        }
        if (!active(p,HEARTH) || !near(p,8) || data(p).getLong("hearth")!=pos.asLong()) return false;
        if (held.is(ItemTags.LOGS)) {
            double fuel = data(p).getDouble("fuel"), max=maxFuel(rank(p,"banked_embers"));
            if (fuel>=max) return false;
            held.shrink(1);
            data(p).putDouble("fuel",Math.min(max,fuel+600));
            p.displayClientMessage(Component.literal("Hearth fuel "+(int)data(p).getDouble("fuel")+" s"),true);
            return true;
        }
        if (held.is(Items.DANDELION) && rank(p,"purify")==0 && cleanse(p)) {
            held.shrink(1);
            deed(p,"hearth_fae/purify");
            return true;
        }
        return false;
    }

    private static boolean curable(MobEffectInstance e) {
        return e.getEffect().value().getCategory()==MobEffectCategory.HARMFUL && e.getCures().contains(EffectCures.MILK);
    }

    private static boolean cleanse(LivingEntity entity) {
        for (var effect : List.copyOf(entity.getActiveEffects()))
            if (curable(effect) && entity.removeEffect(effect.getEffect())) return true;
        return false;
    }

    static void aid(ServerPlayer p,LivingEntity target) {
        if (target instanceof ServerPlayer || (target instanceof TamableAnimal animal && animal.isTame()))
            deed(p,"hearth_fae/blessing");
    }

    static boolean action(ServerPlayer p,String name) {
        var state = data(p);
        switch (name) {
            case "home" -> {
                if (rank(p,"hurry_home")==0 || p.getRespawnPosition()==null) return false;
                if (ModList.get().isLoaded("ftbessentials")) return GroveHome.request(p);
                if (!safe(p) || now(p)<state.getLong("homeReady")) return false;
                TRAVEL.put(p,new Journey(now(p)+100,p.position(),p.level().dimension()));
                p.displayClientMessage(Component.literal("Stand still for 5 seconds."),true);
                return true;
            }
            case "jump" -> {
                if (rank(p,"flight_i")==0 || p.onGround() || p.isPassenger() || p.isInWater() || p.getAbilities().flying
                    || p.isFallFlying() || p.isSleeping() || p.isInLava() || p.isNoGravity()
                    || now(p)<state.getLong("jumpReady") || state.getInt("jumps")>=2) return false;
                state.putLong("jumpReady",now(p)+3);
                var v = p.getDeltaMovement();
                p.setDeltaMovement(v.x,.42*(1+.2*rank(p,"windborne")),v.z);
                p.hurtMarked=true;
                state.putInt("jumps",state.getInt("jumps")+1);
                return true;
            }
            case "dart" -> { return rank(p,"flight_iv")>0 && toggle(p,name); }
            case "touch","bless","purify" -> { }
            default -> { return false; }
        }
        double price = cost(rank(p,"economy_of_grace"));
        double fuel = state.getDouble("fuel");
        if (now(p)<state.getLong("spellReady") || fuel<price || fire(p)==null) return false;
        var target = aim(p,p.entityInteractionRange());
        if (target==null) target=p;
        switch (name) {
            case "touch" -> {
                float hp = target.getHealth();
                target.heal(4*(1+.3f*rank(p,"potent_touch")));
                if (hp>=target.getHealth()) return false;
                if (target!=p) aid(p,target);
            }
            case "bless" -> {
                if (rank(p,"blessing")==0 || !target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,
                    400,0),p)) return false;
            }
            case "purify" -> {
                if (rank(p,"purify")==0 || !cleanse(target)) return false;
                if (p.getRandom().nextDouble()<.15*rank(p,"purifying_touch")) cleanse(target);
            }
        }
        state.putDouble("fuel",fuel-price);
        state.putLong("spellReady",now(p)+(long)Math.ceil(200/(1+.2*rank(p,"kindle"))));
        return true;
    }

    static void stopTravel(ServerPlayer p) { TRAVEL.remove(p); }

    private static boolean safe(ServerPlayer p) {
        return !p.isPassenger() && !p.isSleeping() && !p.isFallFlying() && !p.isOnFire() && !p.isInLava()
            && now(p)>=data(p).getLong("combat");
    }

    private static void combat(LivingDamageEvent.Post e) {
        if (e.getNewDamage()<=0) return;
        if (e.getEntity() instanceof ServerPlayer p && active(p,HEARTH)) data(p).putLong("combat",now(p)+200);
        if (e.getSource().getEntity() instanceof ServerPlayer p && active(p,HEARTH)) data(p).putLong("combat",now(p)+200);
    }

    private static void travel(ServerPlayer p,Journey journey) {
        if (!safe(p) || !p.level().dimension().equals(journey.dimension()) || p.position().distanceToSqr(journey.start())>.01) {
            TRAVEL.remove(p);
            return;
        }
        if (journey.end()>now(p)) return;
        TRAVEL.remove(p);
        var pos = bedArrival(p);
        if (pos==null) return;
        var level = p.server.getLevel(p.getRespawnDimension());
        var destination = Vec3.atBottomCenterOf(pos);
        if (!p.teleportTo(level,destination.x,destination.y,destination.z,Set.of(),p.getRespawnAngle(),0)) return;
        data(p).putLong("homeReady",now(p)+6000);
        homecoming(p);
    }

    static BlockPos bedArrival(ServerPlayer p) {
        var pos = p.getRespawnPosition();
        var level = p.server.getLevel(p.getRespawnDimension());
        if (pos==null || level==null || !level.getWorldBorder().isWithinBounds(pos)) return null;
        var bed = level.getBlockState(pos);
        if (!(bed.getBlock() instanceof BedBlock) || bed.getValue(BedBlock.OCCUPIED)) return null;
        var destination = BedBlock.findStandUpPosition(EntityType.PLAYER,level,pos,bed.getValue(BedBlock.FACING),
            p.getRespawnAngle()).orElse(null);
        if (destination==null) return null;
        var arrival = BlockPos.containing(destination);
        var center = Vec3.atBottomCenterOf(arrival);
        if (!level.getWorldBorder().isWithinBounds(arrival) || !level.getFluidState(arrival).isEmpty()
            || !level.noCollision(p,p.getBoundingBox().move(center.subtract(p.position())).expandTowards(0,.1,0))) return null;
        return arrival;
    }

    static void homecoming(ServerPlayer p) {
        var level = p.serverLevel();
        int n = rank(p,"homecoming");
        if (n>0) for (var guest : level.players())
            if (guest!=p && guest.distanceTo(p)<=4+2*rank(p,"greater_sanctuary")) shield(p,guest,n,1200);
    }

    static void shield(ServerPlayer p,LivingEntity target,int n,int duration) {
        float before = target.getAbsorptionAmount();
        if (before>=2*n) return;
        if (target.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,duration,(n-1)/2),p))
            target.setAbsorptionAmount(2*n);
    }

    static void tick(ServerPlayer p) {
        var state = data(p);
        var journey = TRAVEL.get(p);
        if (journey!=null) travel(p,journey);
        if (p.isSleeping() && p.getSleepTimer()==1 && p.getSleepingPos().filter(pos -> pos.equals(p.getRespawnPosition())).isPresent())
            deed(p,"hearth_fae/hurry_home");
        if (now(p)%5!=0) return;
        if (rank(p,"flight_i")>0) {
            if (p.onGround()) state.putInt("jumps",0);
            else if (!p.isFallFlying() && !p.getAbilities().flying && !p.isShiftKeyDown())
                p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,10,0,false,false));
        }
        if (p.isFallFlying() && p.getDeltaMovement().horizontalDistance()<1.05 && rank(p,"windborne")>0) {
            p.setDeltaMovement(p.getDeltaMovement().add(p.getLookAngle().scale(.016*rank(p,"windborne"))));
            p.hurtMarked=true;
        }
        if (now(p)%20!=0) return;
        if (rank(p,"flight_i")>0 && !io.github.heatwaveqc.tyr.progression.core.ProgressionApi
            .track(p,HEARTH).skills().containsKey(HEARTH+"/flight_ii") && p.getInventory().contains(i -> i.is(Items.ELYTRA)))
            deed(p,"hearth_fae/flight_ii");
        var center = p.blockPosition();
        for (var pos : BlockPos.withinManhattan(center,3,3,3)) {
            if (!pos.closerToCenterThan(p.position(),3) || !flower(p,pos)) continue;
            int rest = state.getInt("rest")+1;
            if (rest>=60) {
                rest=0;
                p.heal(2+2*rank(p,"flower_rest"));
                var food = p.getFoodData();
                food.setFoodLevel(Math.min(20,food.getFoodLevel()+1));
                food.setSaturation(Math.min(active(p,DRYAD)?30+4*Dryad.rank(p,"winter_stores"):20,food.getSaturationLevel()+1));
            }
            state.putInt("rest",rest);
            break;
        }
        if (now(p)%200==0) {
            Dryad.grow(p,center,rank(p,"verdant_presence"));
            int helpers=rank(p,"garden_helpers");
            if (helpers>0) for (Animal a : p.level().getEntitiesOfClass(Animal.class,p.getBoundingBox().inflate(8))) {
                if (!a.getPersistentData().hasUUID(OWNER) || !p.getUUID().equals(a.getPersistentData().getUUID(OWNER))) continue;
                Dryad.grow(p,a.blockPosition(),helpers);
                break;
            }
        }
        double fuel = state.getDouble("fuel");
        if (fuel<=0) return;
        var fire = fire(p);
        if (fire==null) return;
        state.putDouble("fuel",burn(fuel,rank(p,"everlasting_hearth")));
        if (now(p)%200!=0 || !fire.level().hasChunkAt(fire.pos())) return;
        int radius = 4+2*rank(p,"greater_sanctuary");
        for (var guest : fire.level().getEntitiesOfClass(LivingEntity.class,new AABB(fire.pos()).inflate(radius))) {
            if (guest instanceof Enemy || guest.isSpectator() || !fire.pos().closerToCenterThan(guest.position(),radius)
                || guest.getPersistentData().getLong(NS+"pulse")==now(p)) continue;
            guest.getPersistentData().putLong(NS+"pulse",now(p));
            guest.heal(1+rank(p,"welcoming_hearth"));
        }
    }

    private static void spawn(MobSpawnEvent.PositionCheck e) {
        if (e.getSpawnType()!=MobSpawnType.NATURAL || !(e.getEntity() instanceof Enemy)
            || !(e.getLevel() instanceof ServerLevel level)) return;
        for (var p : level.getServer().getPlayerList().getPlayers()) {
            if (!active(p,HEARTH) || data(p).getDouble("fuel")<=0) continue;
            var fire = fire(p);
            if (fire!=null && fire.level()==level && fire.pos().closerToCenterThan(e.getEntity().position(),8+2*rank(p,"sacred_ground"))) {
                e.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
                return;
            }
        }
    }

    private static void plant(BlockEvent.EntityPlaceEvent e) {
        if (Dryad.growing() || !(e.getEntity() instanceof ServerPlayer p) || !active(p,HEARTH) || !flower(p,e.getPos())
            || !near(p,12) || !e.getPos().closerThan(BlockPos.of(data(p).getLong("hearth")),8.01)) return;
        var state = data(p);
        var slots = state.getCompound("flowerSlots");
        if (slots.size()<8) slots.putBoolean(Long.toString(e.getPos().asLong()),true);
        state.put("flowerSlots",slots);
        if (slots.size()==8) deed(p,"hearth_fae/flight_i");
    }

    private static void kill(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || !active(p,HEARTH) || MartialPaths.alliedKill(p,e.getEntity())) return;
        if (ModList.get().isLoaded("feywild")
            ? e.getEntity().getType().is(TagKey.create(Registries.ENTITY_TYPE,ResourceLocation.parse(NS+"fey_sovereigns")))
            : e.getEntity().getType()==EntityType.ENDER_DRAGON) deed(p,"hearth_fae/flight_iii");
    }

    private static void craft(PlayerEvent.ItemCraftedEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && active(p,HEARTH) && (ModList.get().isLoaded("feywild")
            ? e.getCrafting().is(TagKey.create(Registries.ITEM,ResourceLocation.parse(NS+"upgraded_wing_tiaras")))
            : e.getCrafting().is(Items.BEACON))) deed(p,"hearth_fae/flight_iv");
    }

    private static void fall(LivingFallEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && active(p,HEARTH) && rank(p,"flight_i")>0)
            e.setDamageMultiplier(e.getDamageMultiplier()*.25f);
    }

    private static void diet(LivingEntityUseItemEvent.Start e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !active(p,HEARTH)) return;
        var stack = e.getItem();
        if (stack.is(Items.MILK_BUCKET)) data(p).putBoolean("milk",p.getActiveEffects().stream().anyMatch(Hearth::curable));
        if (stack.getFoodProperties(p)!=null && !DomesticPaths.mixedMeal(stack) && !DietPermissions.alcohol(stack) && !FoodPolicyRegistry.universallyPermitted(stack))
            e.setCanceled(true);
    }

    private static void consume(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !active(p,HEARTH)) return;
        if (e.getItem().is(Items.MILK_BUCKET) && data(p).getBoolean("milk")
            && p.getActiveEffects().stream().noneMatch(Hearth::curable)) deed(p,"hearth_fae/purify");
        if (DomesticPaths.mixedMeal(e.getItem())) reward(p,"dish",BuiltInRegistries.ITEM.getKey(e.getItem().getItem()).toString());
    }

    private static void fish(ItemFishedEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && active(p,HEARTH)
            && e.getDrops().stream().anyMatch(i -> i.is(ItemTags.FISHES))) reward(p,"fish",null);
    }

    private static void breed(BabyEntitySpawnEvent e) {
        if (!(e.getCausedByPlayer() instanceof ServerPlayer p) || !active(p,HEARTH) || e.getChild()==null) return;
        var child = e.getChild();
        p.server.tell(new net.minecraft.server.TickTask(p.server.getTickCount()+1,() -> {
            if (!child.isAddedToLevel() || !active(p,HEARTH)) return;
            reward(p,"offspring",null);
            for (var parent : List.of(e.getParentA(),e.getParentB())) if (parent instanceof Animal animal) {
                animal.getPersistentData().putUUID(OWNER,p.getUUID());
                animal.setAge(Math.max(0,animal.getAge()-600*rank(p,"animal_husbandry")));
            }
        }));
    }
}
