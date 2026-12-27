package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.foundation.IntrinsicCasting;
import io.github.heatwaveqc.tyr.progression.network.AbilityNetwork;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** JAWR 0.5.42. The native infusion and symbology handlers still own every action,
 * target, rite, chosen infusion, learned symbol, level and charge payment. */
public final class JawrFocus implements IntrinsicCasting.Adapter<ServerPlayer> {
    public static final String HAND = IntrinsicFocus.ROOT + "witches_hand";
    public static final String BRANCH = IntrinsicFocus.ROOT + "mystic_branch";
    public static final String RELEASE = "tyr_progression:release/witches_hand";
    private static final ResourceLocation TWIG = ResourceLocation.parse("witchery:ent_twig");
    private static final ResourceLocation WITCH = ResourceLocation.parse("witchery:witches_hand");
    private static final Map<ServerPlayer,Hold> HELD = new WeakHashMap<>();
    private record Hold(int start, ResourceLocation level, ItemStack hand) {}
    private static boolean supported;
    private final String skill;

    private JawrFocus(String skill) { this.skill = skill; }
    static void register(List<IntrinsicCasting.Adapter<ServerPlayer>> adapters) {
        supported = true;
        adapters.add(new JawrFocus(HAND));
        adapters.add(new JawrFocus(BRANCH));
        NeoForge.EVENT_BUS.addListener(JawrFocus::tick);
        NeoForge.EVENT_BUS.addListener(JawrAccessories::logout);
        NeoForge.EVENT_BUS.addListener(JawrAccessories::cloned);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,JawrFocus::block);
    }

    static boolean supported() { return supported; }

    public static boolean accepts(String skill, ItemStack stack) {
        if (skill.startsWith(IntrinsicFocus.ROOT+"witchery_hag_"))
            return supported && JawrAccessories.accepts(skill.substring(IntrinsicFocus.ROOT.length()),stack);
        if (!BRANCH.equals(skill)) return true;
        var ointment = BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.parse("witchery:has_ointment"));
        return supported && TWIG.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))
            && ointment != null && Boolean.TRUE.equals(stack.get(ointment));
    }

    @Override public String id() { return skill; }
    @Override public boolean supports(IntrinsicCasting.Input input) { return input == IntrinsicCasting.Input.DEDICATED_KEY; }
    @Override public boolean available(ServerPlayer p) { return supported; }
    static boolean busy(ServerPlayer p) { return HELD.containsKey(p); }

    private static boolean ready(ServerPlayer p, String skill) {
        if (!supported || !p.getMainHandItem().isEmpty() || p.isUsingItem() || p.isSleeping()
                || p.containerMenu != p.inventoryMenu || !PassivePowers.active(p,skill)) return false;
        var item = BuiltInRegistries.ITEM.getOptional(HAND.equals(skill) ? WITCH : TWIG).orElse(null);
        return item != null && item.isEnabled(p.level().enabledFeatures()) && !p.getCooldowns().isOnCooldown(item);
    }

    /** Used only by InfusionHandler.hasWitchesHand. No selection or charge is supplied here. */
    public static boolean hand(Player player) {
        return player instanceof ServerPlayer p && ready(p,HAND);
    }
    /** The single EntTwigItem type check in the native server packet precedes all native validation. */
    public static ItemStack branchCheck(ServerPlayer p, ItemStack actual) {
        if (!actual.isEmpty() || !ready(p,BRANCH)) return actual;
        return BuiltInRegistries.ITEM.get(TWIG).getDefaultInstance();
    }

    public static void draw(Player p) {
        if (!p.level().isClientSide() || !BRANCH.equals(IntrinsicFocus.clientAction(p))) return;
        BuiltInRegistries.ITEM.getOptional(TWIG).ifPresent(item -> item.use(p.level(),p,InteractionHand.MAIN_HAND));
    }

    @Override public boolean initiate(ServerPlayer p, IntrinsicCasting.Input input) {
        if (!ready(p,skill)) return false;
        if (BRANCH.equals(skill)) PacketDistributor.sendToPlayer(p,new AbilityNetwork.DrawBranch());
        else HELD.put(p,new Hold(p.tickCount,p.level().dimension().location(),BuiltInRegistries.ITEM.get(WITCH).getDefaultInstance()));
        return true;
    }

    private static boolean valid(ServerPlayer p, Hold hold) {
        return hold != null && p.level().dimension().location().equals(hold.level())
            && p.tickCount - hold.start() >= 0 && p.tickCount - hold.start() < 72000 && hand(p);
    }
    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        var hold = HELD.get(p);
        if (hold == null) return;
        if (!valid(p,hold)) { HELD.remove(p); return; }
        hold.hand().getItem().onUseTick(p.level(),p,hold.hand(),72000 - (p.tickCount - hold.start()));
    }
    public static void release(ServerPlayer p) {
        var hold = HELD.remove(p);
        if (valid(p,hold))
            hold.hand().getItem().releaseUsing(hold.hand(),p.level(),p,72000 - (p.tickCount - hold.start()));
    }

    // Entity interactions and left clicks already reach JAWR's own NeoForge listeners.
    private static void block(PlayerInteractEvent.RightClickBlock event) {
        if (event.isCanceled() || event.getUseItem() == TriState.FALSE || event.getUseBlock() == TriState.FALSE
                || event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p)
                || busy(p) || !hand(p) || !p.serverLevel().mayInteract(p,event.getPos())) return;
        var hand = BuiltInRegistries.ITEM.get(WITCH);
        var result = JawrAccessories.useHand(p,hand,new UseOnContext(p,InteractionHand.MAIN_HAND,event.getHitVec()));
        if (result == InteractionResult.CONSUME) {
            // This is JAWR's "start using item" fallthrough, which cannot start on an empty stack.
            // Use the dedicated key for continuous hold and release.
            return;
        }
        if (result.consumesAction()) {
            event.setCancellationResult(result);
            event.setCanceled(true);
        }
    }
}
