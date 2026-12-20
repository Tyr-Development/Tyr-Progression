package io.github.heatwaveqc.tyr.progression.runtime.paths.grove;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.data.Eligibility;
import io.github.heatwaveqc.tyr.progression.foundation.Condition;
import io.github.heatwaveqc.tyr.progression.runtime.PassivePowers;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.library.attribute.OwnedAttributeModifiers;
import java.util.List;
import java.util.Set;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Server-side rites, aimed actions and environmental effects shared by the three woodland forms. */
public final class GrovePaths {
    private GrovePaths() {}
    static final String NS = "tyr_progression:";
    static final String DRYAD = NS+"dryad", PIXIE = NS+"pixie", HEARTH = NS+"hearth_fae";
    static final String JUMP = NS+"hearth_jump";
    private static final ResourceLocation WALK = ResourceLocation.parse(NS+"grove_walk");
    private static ServerPlayer petitioner;
    private static String petition;

    public static void register() {
        for (String id : List.of(DRYAD, PIXIE, HEARTH))
            Eligibility.registerFlag(id+"_rite", p -> p == petitioner && id.equals(petition)
                ? Condition.Result.PASS : Condition.Result.FAIL);
        PassivePowers.register(JUMP,p -> active(p,HEARTH) && Hearth.rank(p,"flight_i")>0
            ? Set.of(HEARTH+"/flight_i") : Set.of());
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(GrovePaths::commands);
        bus.addListener(GrovePaths::tick);
        bus.addListener(EventPriority.LOW, GrovePaths::offer);
        Dryad.register();
        Hearth.register();
        GroveSage.register();
        Pixie.register();
        Absorption.register();
    }

    // Synchronous join checks can observe a rite only while the offer is being committed.
    static boolean join(ServerPlayer p, String path) {
        if (petitioner != null || ProgressionApi.track(p,path).joined()) return false;
        try {
            petitioner = p;
            petition = path;
            if (!ProgressionApi.join(p,path)) return false;
        } finally {
            petitioner = null;
            petition = null;
        }
        gift(p,path);
        return true;
    }

    private static void gift(ServerPlayer p, String path) {
        String id = path + (path.equals(DRYAD) ? "/plant_first" :
            path.equals(PIXIE) ? "/little_wings" : "/hearth_magic");
        if (ProgressionApi.track(p,path).skillRank(id)==0) ProgressionApi.recordExternal(p,id);
    }

    static CompoundTag data(ServerPlayer p) {
        var root = p.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG,new CompoundTag());
        var saved = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (!saved.contains(NS+"grove")) saved.put(NS+"grove",new CompoundTag());
        return saved.getCompound(NS+"grove");
    }

    static boolean active(ServerPlayer p,String id) {
        return !(p instanceof FakePlayer) && !p.isSpectator() && !p.isCreative() && PathPowers.active(p,id);
    }

    public static double helpfulDuration(ServerPlayer caster,LivingEntity recipient) {
        int hearth = active(caster,HEARTH) ? Hearth.rank(caster,"long_blessing") : 0;
        int pixie = caster!=recipient && active(caster,PIXIE) ? Pixie.rank(caster,"blessing") : 0;
        return .2*(hearth+pixie);
    }

    public static void potionHeal(ServerPlayer p,LivingEntity recipient) {
        if (active(p,DRYAD)) deed(p,"dryad/sap");
        if (active(p,HEARTH)) Hearth.aid(p,recipient);
    }

    static void deed(ServerPlayer p,String key) {
        ProgressionApi.recordExternal(p,NS+key);
    }

    static void reward(ServerPlayer p,String key,String first) {
        PathPowers.reward(p,NS+"grove_"+key,first,1);
    }

    static long now(ServerPlayer p) { return p.serverLevel().getGameTime(); }

    static boolean flower(ServerPlayer p,BlockPos pos) {
        var level = p.serverLevel();
        return level.hasChunkAt(pos) && level.getBlockState(pos).is(BlockTags.FLOWERS)
            && !level.getBlockState(pos).is(BlockTags.LEAVES)
            && !level.getBlockState(pos.below()).is(BlockTags.FLOWERS);
    }

    private static void offer(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer
                || p.isCreative() || p.isSpectator() || event.getHand()!=InteractionHand.MAIN_HAND
                || !p.serverLevel().mayInteract(p,event.getPos())) return;
        BlockPos pos = event.getPos();
        ItemStack held = event.getItemStack();
        if (Dryad.offer(p,pos,held) || Hearth.offer(p,pos,held) || Pixie.offer(p,pos,held)) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    public static void jump(ServerPlayer p) {
        if (p.server.isSameThread() && p.server.getPlayerList().getPlayer(p.getUUID())==p
            && p.isAlive() && active(p,HEARTH)) Hearth.action(p,"jump");
    }

    private static void commands(RegisterCommandsEvent event) {
        var tree = Commands.literal("grove");
        for (String name : List.of("greening","absorb","sap","touch","bless","purify","home",
                                   "jump","dart","spark","dust","glimmer")) {
            tree.then(Commands.literal(name).executes(c -> {
                var p = c.getSource().getPlayerOrException();
                if (p.isAlive() && ((active(p,DRYAD) && Dryad.action(p,name))
                    || (active(p,HEARTH) && Hearth.action(p,name))
                    || (active(p,PIXIE) && Pixie.action(p,name)))) return 1;
                p.displayClientMessage(Component.literal("Check your deed, aim, cost and recovery."),true);
                return 0;
            }));
        }
        event.getDispatcher().register(tree);
    }

    static LivingEntity aim(ServerPlayer p,double range) {
        var start = p.getEyePosition();
        var end = p.pick(range,1,false).getLocation();
        var hit = ProjectileUtil.getEntityHitResult(p,start,end,
            p.getBoundingBox().expandTowards(end.subtract(start)).inflate(1),
            e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator() && e.isPickable(),
            start.distanceToSqr(end));
        return hit == null ? null : (LivingEntity)hit.getEntity();
    }

    static boolean toggle(ServerPlayer p,String id) {
        var state = data(p);
        state.putBoolean(id,!state.getBoolean(id));
        p.displayClientMessage(Component.literal(id+(state.getBoolean(id) ? " enabled" : " disabled")),true);
        return true;
    }

    static void speed(LivingEntity entity,ResourceLocation id,double amount) {
        var instance = entity.getAttribute(Attributes.MOVEMENT_SPEED);
        if (instance == null) return;
        if (amount == 0) instance.removeModifier(id);
        else OwnedAttributeModifiers.reconcileTransient(instance,id,amount,AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    }

    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.isAlive() || p instanceof FakePlayer) return;
        boolean dryad = active(p,DRYAD), hearth = active(p,HEARTH), pixie = active(p,PIXIE);
        if (dryad) Dryad.tick(p);
        if (hearth) Hearth.tick(p);
        else Hearth.stopTravel(p);
        Pixie.flight(p,pixie,hearth);
        if (pixie) Pixie.tick(p);
        if (p.tickCount%20 != 0) return;
        if (dryad) gift(p,DRYAD);
        if (hearth) gift(p,HEARTH);
        if (pixie) gift(p,PIXIE);
        var ground = p.level().getBlockState(p.getOnPos());
        int bonus = 0;
        if (dryad && p.onGround() && (ground.is(BlockTags.LEAVES) || ground.is(Blocks.MOSS_BLOCK) || ground.is(Blocks.GRASS_BLOCK)))
            bonus += Dryad.rank(p,"woodland_walk");
        if (hearth && p.onGround() && (ground.is(Blocks.DIRT_PATH) || Hearth.near(p,8)))
            bonus += Hearth.rank(p,"fairy_footsteps");
        speed(p,WALK,bonus*.2);
        Absorption.reconcile(p,dryad);
    }
}
