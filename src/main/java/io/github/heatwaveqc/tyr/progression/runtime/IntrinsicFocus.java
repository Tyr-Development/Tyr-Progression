package io.github.heatwaveqc.tyr.progression.runtime;

import io.github.heatwaveqc.tyr.library.compat.NeoForgeProviderVersions;
import io.github.heatwaveqc.tyr.library.compat.ProviderVersions;
import io.github.heatwaveqc.tyr.progression.foundation.IntrinsicCasting;
import io.github.heatwaveqc.tyr.progression.foundation.IntrinsicCasting.Input;
import io.github.heatwaveqc.tyr.progression.runtime.paths.PathPowers;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** The exclusive skill group is the only selection store. Inputs carry just a focus ID. */
public final class IntrinsicFocus implements IntrinsicCasting.Host<ServerPlayer> {
    static final String GROUP = "tyr_progression:intrinsic_focus";
    static final String MONK = "tyr_progression:monk";
    static final String ROOT = "tyr_progression:unlimited/";
    private static final IntrinsicFocus HOST = new IntrinsicFocus();
    private static IntrinsicCasting<ServerPlayer> policy = new IntrinsicCasting<>(HOST, List.of());
    private static Function<ServerPlayer,String> selection = p -> IntrinsicCasting.OFF;
    private static boolean iron;
    private IntrinsicFocus() {}

    public static void register() {
        var versions = ProviderVersions.from(NeoForgeProviderVersions.runtime());
        var adapters = new ArrayList<IntrinsicCasting.Adapter<ServerPlayer>>();
        MartialItems.register(versions.exact("projecte","1.1.0"),versions.exact("aura","0.2.1+1.21.1"),versions.exact("pastel","1.1.5.5"));
        if (versions.exact("hexcasting","0.11.1-19+neoforge.1.21.1")) adapters.add(new HexStaffFocus());
        iron = versions.exact("irons_spellbooks", "1.21.1-3.16.4");
        if (iron) {
            adapters.add(new IronFocus());
            IronAssimilation.register();
        }
        if (versions.exact("mahoutsukai","1.21.1-v1.36.31")) MahouFocus.register(adapters);
        if (versions.exact("ars_nouveau", "5.14.0")) {
            adapters.add(new ArsFocus());
            ArsThreadEvents.register();
        }
        if (versions.exact("psi", "1.21.1-110"))
            PsiFocus.register(adapters, versions.exact("psitweaks", "1.21.1-0.10.10-hotfix"));
        if (versions.exact("forbidden_arcanus","2.6.1")) adapters.add(new AurealFocus());
        if (versions.exact("rootsclassic","1.21.1-1.5.10")) RootsFocus.register(adapters);
        NativeWandFocus.register(adapters,versions.exact("goety","3.2.3"),versions.exact("primalmagick","6.0.7"),
                versions.exact("thaumaturge","1.1.1"));
        if (versions.exact("witchery","0.5.42") || versions.exact("witchery","0.5.42+mc1.21.1"))
            JawrFocus.register(adapters);

        if (versions.exact("botania", "3.0.1")) BotanicalPowers.register(versions.exact("extrabotany", "1.0.4"));
        if (versions.exact("astralsorcery", "2.0.3")) AstralBindings.register(adapters);
        if (versions.exact("neovitae", "1.1.55")) SentientPowers.register();
        policy = new IntrinsicCasting<>(HOST, adapters);
        selection = SkillActivation.groupSelection(MONK, GROUP, policy.registered(), IntrinsicCasting.OFF);
    }

    /** Only the selected implement can contribute to a prediction heartbeat. */
    static String projected(ServerPlayer player) {
        String skill = selection.apply(player);
        return !IntrinsicCasting.OFF.equals(skill) && enabled(player,skill) ? skill : null;
    }

    private static boolean enabled(ServerPlayer player, String skill) {
        return PathPowers.rank(player, "monk/" + skill.substring(ROOT.length())) > 0;
    }

    public static String clientAction(Player player) {
        if (player == null || !player.getMainHandItem().isEmpty() || !ClothingApi.isUnarmored(player)) return "";
        for (String id : policy.registered()) if (ClientPowerSnapshot.leased(player, id)) return id;
        return "";
    }

    public static boolean handle(ServerPlayer player, String action) {
        if (!policy.registered().contains(action)) return false;
        if (player.isAlive() && player.containerMenu == player.inventoryMenu && !player.isSleeping()
                && enabled(player, action)) policy.cast(player, action, Input.DEDICATED_KEY);
        return true;
    }

    public static String current(ServerPlayer player) { return HOST.selected(player); }
    public static List<String> available(ServerPlayer player) { return policy.available(player); }

    /** Selecting and casting are separate packets and mutually exclusive operations. */
    public static IntrinsicCasting.Result choose(ServerPlayer p,String expected,String next) {
        if (!p.isAlive() || p.isSleeping() || p.containerMenu!=p.inventoryMenu)
            return IntrinsicCasting.Result.DENIED;
        var result=policy.select(p,expected,next);
        if (result==IntrinsicCasting.Result.SELECTED) {
            EffectRuntime.reconcile(p);
            PassivePowers.reconcile(p,true);
        }
        return result;
    }

    static boolean mayChange(ServerPlayer p) {
        return !HOST.busy(p);
    }

    static boolean handles(String path, String skill) {
        return MONK.equals(path) && policy.registered().contains(skill);
    }

    static boolean toggle(ServerPlayer p, String skill) {
        String selected = HOST.selected(p);
        String next = selected.equals(skill) ? IntrinsicCasting.OFF : skill;
        return policy.select(p, selected, next) == IntrinsicCasting.Result.SELECTED;
    }

    @Override public boolean serverThread(ServerPlayer p) {
        return p.getServer() != null && p.getServer().isSameThread();
    }
    @Override public boolean emptyHand(ServerPlayer p) { return p.getMainHandItem().isEmpty(); }
    @Override public boolean busy(ServerPlayer p) { return p.isUsingItem() || NativeWandFocus.busy(p) || iron && IronFocus.casting(p) || PsiFocus.looping(p) || RootsFocus.busy(p) || AurealFocus.busy(p) || JawrFocus.busy(p) || AstralBindings.charging(p); }
    @Override public boolean granted(ServerPlayer p, String skill) {
        return SkillActivation.owned(p, MONK, skill) && !ClothingApi.powersSuspended(p, MONK);
    }
    @Override public String selected(ServerPlayer p) {
        String skill = selection.apply(p);
        return !IntrinsicCasting.OFF.equals(skill) && SkillActivation.active(p, MONK, skill)
            ? skill : IntrinsicCasting.OFF;
    }
    @Override public boolean select(ServerPlayer p, String skill) {
        String toggle = IntrinsicCasting.OFF.equals(skill) ? selected(p) : skill;
        return SkillActivation.toggleExclusive(p, MONK, GROUP, toggle);
    }
}
