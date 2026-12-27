package io.github.heatwaveqc.tyr.progression.runtime;

import static io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect.call;

import io.github.heatwaveqc.tyr.progression.foundation.IntrinsicCasting;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.RootsResourceSkills;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Roots Classic 1.5.10. A tap channels the native staff for its minimum release time.
 * The ritual remains responsible for the entire spell list, including all powder modifiers. */
public final class RootsFocus implements IntrinsicCasting.Adapter<ServerPlayer> {
    public static final String REPLACE = "tyr_progression:replace/roots_staff";
    private static final String FOCUS = IntrinsicFocus.ROOT + "roots_focus";
    private static final String RESERVOIR = IntrinsicFocus.ROOT + "terra_reservoir_1";
    private static final ResourceLocation STAFF = ResourceLocation.parse("rootsclassic:crystal_staff");
    private static final Map<ServerPlayer,Channel> CHANNELS = new WeakHashMap<>();
    private record Channel(int start, ResourceLocation level, ItemStack staff) {}

    static void register(List<IntrinsicCasting.Adapter<ServerPlayer>> adapters) {
        adapters.add(new RootsFocus());
        NeoForge.EVENT_BUS.addListener(RootsFocus::tick);
    }
    @Override public String id() { return FOCUS; }
    @Override public boolean supports(IntrinsicCasting.Input input) { return input == IntrinsicCasting.Input.DEDICATED_KEY; }
    @Override public boolean available(ServerPlayer p) { return RootsResourceSkills.supported(); }
    static boolean busy(ServerPlayer p) { return CHANNELS.containsKey(p); }

    public static boolean matches(String path, String skill) {
        return FOCUS.equals(skill) && IntrinsicFocus.MONK.equals(path) && RootsResourceSkills.supported();
    }

    private static ItemStack saved(ServerPlayer p) {
        return p.getData(ProgressionAttachments.INNER_STAFF.get());
    }
    private static boolean staff(ItemStack stack) {
        return !stack.isEmpty() && STAFF.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }
    private static DataComponentType<?> type(String name) {
        return BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.fromNamespaceAndPath("rootsclassic",name));
    }
    private static List<?> slots(ItemStack stack) {
        if (!staff(stack)) return List.of();
        var spells = type("spells");
        if (spells == null || !stack.has(spells)) return List.of();
        Object list = call(stack.get(spells), "spellList");
        return list instanceof List<?> entries && entries.size() == 4 ? entries : List.of();
    }
    private static String spell(List<?> slots, int slot) {
        if (slot < 1 || slot > slots.size()) return "";
        Object id = call(slots.get(slot - 1), "effect");
        return id instanceof String name && ResourceLocation.tryParse(name) != null ? name : "";
    }
    private static int selected(ItemStack staff) {
        var key = type("selected");
        return key != null && staff.get(key) instanceof Integer slot ? slot : 0;
    }
    private static int next(List<?> slots, int current) {
        for (int i = 0; i < 4; i++) {
            int index = (current + i) % 4 + 1;
            if (!spell(slots, index).isEmpty()) return index;
        }
        return 0;
    }
    @SuppressWarnings("unchecked")
    private static boolean select(ItemStack stack, int slot) {
        if (slot < 1 || slot > 4 || selected(stack) == 0) return false;
        stack.set((DataComponentType<Integer>)type("selected"), slot);
        return true;
    }
    private static boolean imbued(ItemStack stack) {
        int selected = selected(stack);
        return selected >= 1 && selected <= 4 && next(slots(stack),0) > 0;
    }
    public static boolean canReplace(ServerPlayer p) {
        return !busy(p) && imbued(p.getMainHandItem())
            && !ItemStack.isSameItemSameComponents(saved(p), p.getMainHandItem());
    }
    public static void remember(ServerPlayer p, String deed, ItemStack hand) {
        if ((RESERVOIR.equals(deed) || REPLACE.equals(deed)) && staff(hand) && RootsResourceSkills.supported()) {
            var stack = hand.copyWithCount(1);
            var slots = slots(stack);
            if (spell(slots,selected(stack)).isEmpty()) select(stack,next(slots,0));
            p.setData(ProgressionAttachments.INNER_STAFF.get(), stack);
        }
    }
    public static String status(ServerPlayer p) {
        var staff = saved(p);
        int slot = selected(staff);
        String name = spell(slots(staff),slot);
        return name.isEmpty() ? "Offer an imbued Crystal Staff to set your spells." : "Crystal Staff " + slot + " • " + name;
    }

    @Override public boolean initiate(ServerPlayer p, IntrinsicCasting.Input input) {
        var staff = saved(p).copy();
        if (!imbued(staff) || !staff.getItem().isEnabled(p.level().enabledFeatures())
                || p.getCooldowns().isOnCooldown(staff.getItem())) {
            p.displayClientMessage(Component.literal(status(p)),true);
            return false;
        }
        if (p.isShiftKeyDown()) {
            if (!select(staff,next(slots(staff),selected(staff)))) return false;
            p.setData(ProgressionAttachments.INNER_STAFF.get(),staff);
        } else if (!spell(slots(staff),selected(staff)).isEmpty()) {
            CHANNELS.put(p,new Channel(p.tickCount,p.level().dimension().location(),staff));
        } else return false;
        p.displayClientMessage(Component.literal(status(p)),true);
        return true;
    }

    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        var channel = CHANNELS.get(p);
        if (channel == null) return;
        var staff = channel.staff();
        int elapsed = p.tickCount - channel.start();
        if (!p.isAlive() || p.isSleeping() || p.isSpectator() || p.isUsingItem() || p.containerMenu != p.inventoryMenu
                || !p.getMainHandItem().isEmpty() || !channel.level().equals(p.level().dimension().location())
                || !SkillActivation.active(p,IntrinsicFocus.MONK,FOCUS) || PathPowers.rank(p,"monk/roots_focus") < 1
                || p.getCooldowns().isOnCooldown(staff.getItem()) || elapsed < 0 || elapsed > 13) {
            CHANNELS.remove(p);
            return;
        }
        if (elapsed == 0) return;
        staff.getItem().onUseTick(p.level(),p,staff,72001 - elapsed);
        if (elapsed >= RootsResourceSkills.charge(p)) {
            CHANNELS.remove(p);
            // The release mixin observes native Terra debit and effect completion, including insufficient mana.
            if (p.isAlive() && p.getMainHandItem().isEmpty())
                staff.getItem().releaseUsing(staff,p.level(),p,72000 - elapsed);
        }
    }
}
