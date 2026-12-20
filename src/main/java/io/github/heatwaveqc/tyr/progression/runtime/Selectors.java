package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.progression.core.Signal;
import io.github.heatwaveqc.tyr.library.condition.NativeSelectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import java.util.Set;
import java.util.stream.Collectors;

/** Common exact-ID/tag predicates used by both rewards and gameplay effects. */
public final class Selectors {
    private Selectors() {}
    public static boolean damageSource(String selector,DamageSource source){
        return NativeSelectors.damageSource(selector,source);
    }
    public static boolean block(String selector,BlockState state){
        return NativeSelectors.block(selector,state);
    }
    public static boolean entity(String selector, LivingEntity target) {
        if (selector.isEmpty() || selector.equals("*")) return true;
        // JAWR lycanthropy belongs to the player attachment, never all players.
        if (selector.equals("#tyr_progression:lycanthropes")
                && target instanceof net.minecraft.world.entity.player.Player)
            return jawrLycanthrope(target);
        return NativeSelectors.entity(selector,target);
    }
    private static boolean jawrLycanthrope(LivingEntity target) {
        if (!net.neoforged.fml.ModList.get().isLoaded("witchery")) return false;
        try {
            Class<?> attachment = Class.forName(
                "dev.sterner.witchery.feature.affliction.werewolf.WerewolfPlayerAttachment");
            Object data = attachment.getMethod("getData",
                net.minecraft.world.entity.player.Player.class).invoke(null,target);
            return data != null && Boolean.TRUE.equals(
                data.getClass().getMethod("isWerewolf").invoke(data));
        } catch (ReflectiveOperationException | LinkageError ex) {
            return false;
        }
    }
    public static boolean item(String selector,ItemStack stack){
        return NativeSelectors.item(selector,stack);
    }
    public static Signal blockBreak(BlockState state) {
        Set<String> tags = state.getTags().map(tag -> tag.location().toString())
            .collect(Collectors.toSet());
        return new Signal("block_break",
            BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(), tags);
    }
    /** Credited post-break physical practice, excluding tools and pre-break attempts. */
    public static Signal barehandBlockBreak(BlockState state) {
        Signal original = blockBreak(state);
        return new Signal("barehand_block_break",original.target(),original.tags());
    }
    /** Player attribution alone also matches secondary damage such as Elemental Chain. */
    static boolean directFist(ServerPlayer player,DamageSource source) {
        return source.is(DamageTypes.PLAYER_ATTACK) && source.getEntity()==player
            && source.getDirectEntity()==player && player.getMainHandItem().isEmpty();
    }
    public static Signal itemAction(String event, ItemStack stack) {
        Set<String> tags = stack.getTags().map(tag -> tag.location().toString())
            .collect(Collectors.toSet());
        return new Signal(event,BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),tags);
    }
    public static Signal entityAction(String event, LivingEntity entity) {
        Set<String> tags = entity.getType().getTags().map(tag -> tag.location().toString())
            .collect(Collectors.toSet());
        return new Signal(event,BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString(),tags,entity.getUUID());
    }
    public static Signal kill(LivingEntity target) {
        Set<String> tags = target.getType().getTags().map(tag -> tag.location().toString())
            .collect(Collectors.toSet());
        return new Signal("kill",
            BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString(), tags);
    }
}
