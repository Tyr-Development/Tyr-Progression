package io.github.heatwaveqc.tyr.progression.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.HashSet;
import java.util.function.Function;

/** Only genuine Relics qualify, including Artifacts converted by Reliquified Artifacts. */
public final class RelicDiscipline {
    private RelicDiscipline() {}
    public static final int MASTERY = 10;
    public static final String ROOT = "tyr_progression:unlimited/relic/";
    public static String key(String item) { return item.replace(':','/'); }
    public static String skill(String item) { return ROOT + key(item); }
    public static String power(String item) { return "monk/relic/" + key(item); }

    public static boolean supported(String namespace, Function<String,String> version) {
        if (!"0.12.9".equals(version.apply("relics")) || version.apply("curios")==null) return false;
        return switch (namespace) {
            case "relics" -> true;
            case "artifacts" -> "13.2.5".equals(version.apply("artifacts"))
                    && "1.0.9".equals(version.apply("reliquified_artifacts"));
            case "reliquified_ars_nouveau" -> "5.14.0".equals(version.apply("ars_nouveau"))
                    && "0.8.2".equals(version.apply("reliquified_ars_nouveau"));
            default -> false;
        };
    }

    /** Prefer an actual slot over the universal fallback. Aggregate tags never grant eligibility. */
    public static String slot(java.util.stream.Stream<String> tags) {
        return tags.filter(s -> s.matches("[a-z0-9_]{1,64}") && !s.equals("all"))
                .min(java.util.Comparator.comparing((String s) -> s.equals("curio")).thenComparing(s -> s))
                .orElse("");
    }

    /** Payment unlocks the power forever. Only the native state earns mastery credit. */
    public static java.util.Set<String> masteryReceipts(java.util.Collection<String> paid, java.util.Set<String> mastered) {
        var view = new HashSet<>(paid);
        view.removeIf(key -> key.startsWith(ROOT) && !mastered.contains(key));
        return view;
    }

    static JsonObject build(JsonArray catalogue, Function<String,String> version) {
        var row = new JsonObject();
        row.addProperty("name","Artifacts & Relics");
        row.addProperty("mod","relics");
        row.addProperty("version","0.12.9");
        row.addProperty("accessories",true);
        row.addProperty("independent",true);
        var skills = new JsonArray();
        row.add("skills",skills);
        var seen = new HashSet<String>();
        for (var entry : catalogue) {
            var relic = entry.getAsJsonObject();
            String item = relic.get("item").getAsString(), slot = relic.get("slot").getAsString();
            if (!item.matches("(relics|artifacts|reliquified_ars_nouveau):[a-z0-9_]+") || !seen.add(item)
                    || item.equals("relics:experience_disperser") || !slot.matches("[a-z0-9_]+"))
                throw new IllegalArgumentException("Invalid or duplicate wearable relic " + item);
            if (!supported(item.substring(0,item.indexOf(':')),version)) continue;
            var skill = new JsonObject();
            skill.addProperty("id","relic/" + key(item));
            skill.addProperty("title",relic.get("name").getAsString());
            skill.addProperty("description","Offer this relic at any level and permanently spend one purchased "
                    + slot + " slot. Its native progress stays with you. Right-click the active node to study and upgrade. "
                    + "Use Inner Relic Action for modes. Sneak to select. Fully master ten different relics. "
                    + "Mastery improves beneficial stats up to 110% within native limits.");
            var activation = new JsonObject();
            activation.addProperty("mode","toggle");
            skill.add("activation",activation);
            var cost = new JsonObject();
            cost.addProperty("target",item);
            cost.addProperty("sacrifice_purchased_slot",slot);
            var offers = new JsonArray();
            offers.add(cost);
            skill.add("offers",offers);

            var ability = new JsonObject();
            ability.addProperty("type","path_power");
            ability.addProperty("per_rank",1);
            ability.addProperty("unarmored",true);
            var params = new JsonObject();
            params.addProperty("power",power(item));
            ability.add("params",params);
            var ban = new JsonObject();
            ban.addProperty("type","equipment_exclusion");
            ban.addProperty("target",item);
            var passive = new JsonObject();
            passive.addProperty("passive",true);
            ban.add("params",passive);
            var effects = new JsonArray();
            effects.add(ability);
            effects.add(ban);
            skill.add("effects",effects);
            skills.add(skill);
        }
        row.addProperty("major",skills.size() >= MASTERY);
        return row;
    }
}
