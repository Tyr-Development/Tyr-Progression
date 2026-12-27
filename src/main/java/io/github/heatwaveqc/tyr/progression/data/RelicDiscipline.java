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

    static JsonObject build(JsonArray catalogue, Function<String,String> version) {
        var row = new JsonObject();
        row.addProperty("name","Artifacts & Relics");
        row.addProperty("mod","relics");
        row.addProperty("version","0.12.9");
        row.addProperty("accessories",true);
        row.addProperty("independent",true);
        var skills = new JsonArray();
        row.add("skills",skills);
        boolean converted = "13.2.5".equals(version.apply("artifacts"))
                && "1.0.9".equals(version.apply("reliquified_artifacts"));
        boolean ars = "5.14.0".equals(version.apply("ars_nouveau"))
                && "0.8.2".equals(version.apply("reliquified_ars_nouveau"));
        var seen = new HashSet<String>();
        for (var entry : catalogue) {
            var relic = entry.getAsJsonObject();
            String item = relic.get("item").getAsString(), slot = relic.get("slot").getAsString();
            if (!item.matches("(relics|artifacts|reliquified_ars_nouveau):[a-z0-9_]+") || !seen.add(item)
                    || item.equals("relics:experience_disperser") || !slot.matches("[a-z0-9_]+"))
                throw new IllegalArgumentException("Invalid or duplicate wearable relic " + item);
            if (item.startsWith("artifacts:") && !converted) continue;

            if (item.startsWith("reliquified_ars_nouveau:") && !ars) continue;
            var skill = new JsonObject();
            skill.addProperty("id","relic/" + key(item));
            skill.addProperty("title",relic.get("name").getAsString());
            skill.addProperty("description","Offer this relic at maximum native rank and level with its abilities mastered. "
                    + "Permanently lose one purchased " + slot + " slot. Toggle its powers at 110% strength within native limits. Use Inner Relic Action for modes. Sneak to select. Master any ten distinct relics.");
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
