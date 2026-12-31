package io.github.heatwaveqc.tyr.progression.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyGateway;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy.Decision;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy.Form;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import io.github.heatwaveqc.tyr.progression.runtime.Enrollment;
import io.github.heatwaveqc.tyr.progression.runtime.NewbieMode;
import io.github.heatwaveqc.tyr.progression.runtime.forms.ProviderFlags;
import io.github.heatwaveqc.tyr.progression.runtime.paths.forge.Smithing;
import io.github.heatwaveqc.tyr.progression.runtime.paths.martial.BareZerker;
import io.github.heatwaveqc.tyr.progression.runtime.paths.martial.Ronin;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

/** Describes the current registry. Never supply a final-act flag, call a join veto or grant an identity here. */
public final class RiteGuide {
    private RiteGuide() {}
    private static final String NS = "tyr_progression:";

    static List<String> visible(java.util.Collection<String> registered, Predicate<String> joined) {
        return registered.stream().filter(BaselinePaths::isSpecialist).filter(joined.negate()).sorted().toList();
    }

    public static JsonArray options(ServerPlayer player) {
        var ledger = player.getData(ProgressionAttachments.LEDGER.get());
        var access = PathRegistry.snapshot().access();
        var forms = ProviderFlags.adminSnapshot(player);
        var choices = new JsonArray();
        for (String id : visible(PathRegistry.all().keySet(), path -> ledger.get(path).joined())) {
            var spec = PathRegistry.presentation(id, "");
            var option = new JsonObject();
            option.addProperty("id", id);
            option.addProperty("title", spec.title().isBlank() ? label(id) : spec.title());
            String kind = access.compatibility().professions().contains(id) ? "Profession" : "Specialist";
            String guide = instructions(id, spec.description());
            String progress = progress(player, id);
            option.addProperty("description", kind + ". " + guide + (progress.isEmpty() ? "" : "\n\n" + progress));
            String reason = blocker(player, id, forms);
            option.addProperty("blocker", reason.isEmpty()
                ? "The server checks the final act, equipment and other requirements at the rite." : reason);
            choices.add(option);
        }
        return choices;
    }

    public static String label(String id) {
        String name = id.substring(id.indexOf(':') + 1).replace('_', ' ');
        return name.isBlank() ? id : Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    // Only supplement the configured presentation where a bundled rite needs more context.
    static String instructions(String id, String description) {
        return switch (id) {
            case NS+"monk" -> "First Light. Stand outside in the dry Overworld, unarmored with an empty main hand. Look level east at dawn or west at sunset for ten seconds. Join before becoming a Dragon. Then train Flurry of Blows with your fists.";
            case NS+"hunter" -> "Earn Monster Hunter. Drink a plain Potion of Poison while Regeneration is active. Success clears Poison. A failed trial can leave you poisoned. Join before lichdom. Start with Undead Studies.";
            case NS+"gilded" -> "Eat a golden carrot or golden apple in the Nether wearing all four pieces of vanilla gold armor. Remove a piece to defer the rite. Mine gold ore without Silk Touch for your first trial.";
            case NS+"spawn" -> "Joining replaces Hunter and frees its points. Take Sea Dragon first if you want both forms. " + description;
            case NS+"lich" -> "Take Hunter first if desired. Bind a phylactery in Forbidden Magic or establish an Arca in Goety. Keep the anchor safe. Both bonds share one Lich tree.";
            case NS+"dragon" -> "Take Monk first if desired. Use Dragon Survival to choose Cave, Forest or Sea. Check your new diet and learn your lineage’s breath.";
            case NS+"sexy_demon" -> description + " Change before taking Monk. Seek shelter from rain.";
            case NS+"bare_zerker" -> description + " Take Gilded and Pixie first for Tinkerhellion. Fight without armor.";
            case NS+"beastfriend" -> description + " Start by breeding animals yourself.";
            case NS+"pixie" -> description + " Try pollinating two flowers with an empty hand.";
            case NS+"dryad" -> description + " Sapient Slime needs the green family. Plant your next sapling.";
            case NS+"vampire" -> description + " Seek Lilith’s blood before becoming Spawn. Find shelter before sunrise.";
            case NS+"werewolf" -> description + " Follow the Huntsman rite before becoming Spawn. Plan for your next transformation.";
            case NS+"scholar" -> description + " Then compare rituals from different traditions.";
            case NS+"smith" -> description + " Inspect your first forging challenge.";
            case NS+"ronin" -> description + " Begin your next sword duel in trial gear.";
            default -> description.isBlank() ? "Check this server’s Path instructions before attempting the rite." : description;
        };
    }

    private static String progress(ServerPlayer player, String id) {
        return switch (id) {
            case NS+"smith" -> {
                String missing = Smithing.missing(player);
                yield missing.isEmpty() ? "Crafts and reforges complete." : "Still needed — " + missing;
            }
            case NS+"ronin" -> Ronin.preview(player);
            case NS+"bare_zerker" -> BareZerker.preview(player);
            case NS+"scholar" -> {
                String deed = NS+"field_archaeology";
                var wizard = ProgressionApi.track(player, BaselinePaths.CORE);
                int brushed = wizard.completed(deed) ? 15 : wizard.criterionCount(ProgressionMath.counterKey(deed, 0));
                yield "Brushings " + Math.min(15, brushed) + "/15. " + (PathRegistry.entryAllowed(player, id)
                    ? "Academic prerequisites complete." : "Check Local Brewery, Enchanter and your fieldwork.");
            }
            default -> Enrollment.preview(player, id);
        };
    }

    public static String rejection(ServerPlayer player, String path) {
        String reason = blocker(player, path, ProviderFlags.adminSnapshot(player));
        return label(path) + " — " + (reason.isEmpty() ? "Check the entry requirements in Path Rites." : reason);
    }

    private static String blocker(ServerPlayer player, String id, NativePhysiologyPolicy.Snapshot forms) {
        if (!NewbieMode.mayInitiate(player)) return "Requires a graduated survival player.";
        // The two Aberration forms have private world callbacks under admin-mode definitions.
        if ("admin".equals(PathRegistry.enrollment(id)) && !id.equals(NS+"spawn") && !id.equals(NS+"sapient_slime"))
            return "No public enrollment method is configured.";
        var ledger = player.getData(ProgressionAttachments.LEDGER.get());
        String reason = DedicatedHuman.joinBlocker(player, id, ledger);
        if (!reason.isEmpty()) return reason;
        var access = PathRegistry.snapshot().access();
        if (forms.hasUnknown()) return "A native form could not be verified. Check its provider before attempting this rite.";
        var provider = nativeOptions(id, mod -> ModList.get().isLoaded(mod));
        if (provider != null) {
            if (provider.isEmpty()) return "The required transformation mod is absent.";
            var allowed = provider.stream().filter(f -> NativePhysiologyGateway.mayAcquire(player, f,
                access.nativeCompatibility(), forms) == Decision.ALLOW).map(f -> label(f.name().toLowerCase(java.util.Locale.ROOT))).toList();
            return allowed.isEmpty() ? "Your current Paths or form block this transformation."
                : "Possible forms here — " + String.join(", ", allowed) + ". Complete the native rite to confirm.";
        }
        if (id.equals(NS+"golem") && !ModList.get().isLoaded("embers")) return "Requires Embers for the Ancient Motive Core.";
        if (NativePhysiologyPolicy.mayJoin(false, id, forms, access.nativeCompatibility()) != Decision.ALLOW)
            return "Your current native form blocks this Path.";
        var jobs = access.compatibility().professions();
        for (String other : ledger.paths().keySet()) {
            if (!ledger.get(other).joined() || !BaselinePaths.isSpecialist(other)) continue;
            if (id.equals(NS+"spawn") && other.equals(NS+"hunter")) continue;
            if (!jobs.contains(id) && DedicatedHuman.suspended(player, other)) continue;
            if (!PathRegistry.canCoexist(id, other)) return "Incompatible with " + label(other) + ".";
        }
        if (!access.identities().permitsProfession(NativePhysiologyGateway.joinedPaths(player), jobs, id)
                || !access.identities().preview(player, id, forms))
            return "Your combination or the order of your Paths blocks this rite.";
        return "";
    }

    static List<Form> nativeOptions(String id, Predicate<String> loaded) {
        return switch (id) {
            case NS+"vampire" -> loaded.test("witchery") ? List.of(Form.JAWR_VAMPIRE) : List.of();
            case NS+"werewolf" -> loaded.test("witchery") ? List.of(Form.JAWR_WEREWOLF) : List.of();
            case NS+"dragon" -> loaded.test("dragonsurvival") ? List.of(Form.CAVE_DRAGON, Form.FOREST_DRAGON, Form.SEA_DRAGON) : List.of();
            case NS+"lich" -> java.util.stream.Stream.of(Form.GOETY_LICH, Form.FORBIDDEN_MAGIC_LICH)
                .filter(f -> loaded.test(f == Form.GOETY_LICH ? "goety" : "witchery_forbidden_magic")).toList();
            default -> null;
        };
    }
}
