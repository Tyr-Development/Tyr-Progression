package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.core.ProgressionApi;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import io.github.heatwaveqc.tyr.progression.mxp.hooks.MxpReflect;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** The sacrificed stack remains the sole store of Media. Hexcasting performs every debit and recharge. */
public final class HexPhial {
    private static final String MONK = "tyr_progression:monk";
    private static final String SKILL = "tyr_progression:unlimited/inner_phial";
    public static final String REPLACE = "tyr_progression:replace_inner_phial";
    private static final String ENV = "at.petrak.hexcasting.api.casting.eval.";

    private HexPhial() {}

    public static boolean matches(String path, String skill) {
        return MONK.equals(path) && SKILL.equals(skill);
    }

    private static Object holder(ItemStack stack) {
        if (stack.isEmpty() || !BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals("hexcasting:battery"))
            return null;
        var api = MxpReflect.staticCall("at.petrak.hexcasting.api.HexAPI", "instance");
        return api == null ? null : MxpReflect.call(api, "findMediaHolder", stack);
    }

    private static long capacity(Object holder) {
        return holder != null && MxpReflect.call(holder, "getMaxMedia") instanceof Long n ? n : 0L;
    }

    static boolean accepts(long previous, long capacity, long media) {
        return capacity > previous && media >= 0 && media <= capacity;
    }

    public static boolean canBind(ServerPlayer player) {
        var stack = player.getMainHandItem();
        if (stack.getCount() != 1) return false;
        var next = holder(stack);
        if (next == null || !(MxpReflect.call(next, "getMedia") instanceof Long media)) return false;
        var old = player.getData(ProgressionAttachments.INNER_PHIAL.get());
        return accepts(capacity(holder(old)), capacity(next), media);
    }

    /** Called only after checking the corresponding deed or an already earned replacement. */
    public static boolean bind(ServerPlayer player) {
        if (!canBind(player)) return false;
        player.setData(ProgressionAttachments.INNER_PHIAL.get(), player.getMainHandItem().copy());
        return true;
    }

    public static String status(ServerPlayer player) {
        var store = holder(player.getData(ProgressionAttachments.INNER_PHIAL.get()));
        return store == null ? "Offer a Phial" : "Media " + MxpReflect.call(store, "getMedia") + "/" + capacity(store);
    }

    private static ItemStack active(Object environment) {
        if (!environment.getClass().getName().equals(ENV + "env.StaffCastEnv")
                || !(MxpReflect.call(environment, "getCaster") instanceof ServerPlayer player)
                || !player.hasData(ProgressionAttachments.INNER_PHIAL.get())) return ItemStack.EMPTY;
        var path = PathRegistry.get(MONK);
        if (path == null || path.skill(SKILL) == null || !PathRegistry.skillEligible(player, MONK, SKILL))
            return ItemStack.EMPTY;
        var track = ProgressionApi.track(player, MONK);
        return track.joined() && track.skillRank(SKILL) > 0
            ? player.getData(ProgressionAttachments.INNER_PHIAL.get()) : ItemStack.EMPTY;
    }

    /** Feed the native holder through the existing payment loop and its measured MXP receipt. */
    public static List<?> withReserve(Object environment, List<?> inventory) {
        var reserve = holder(active(environment));
        if (reserve == null) return inventory;
        var combined = new ArrayList<Object>(inventory.size() + 1);
        combined.add(reserve);
        combined.addAll(inventory);
        return combined;
    }

    /** Only the native Recharge spell sees this fallback, never ordinary hand or item extraction. */
    public static Object rechargeTarget(Object environment, Predicate<ItemStack> accepts) {
        var stack = active(environment);
        if (stack.isEmpty() || !accepts.test(stack)) return null;
        try {
            return Class.forName(ENV + "CastingEnvironment$HeldItemInfo")
                .getConstructor(ItemStack.class, InteractionHand.class).newInstance(stack, InteractionHand.OFF_HAND);
        } catch (ReflectiveOperationException unavailable) {
            return null;
        }
    }
}
