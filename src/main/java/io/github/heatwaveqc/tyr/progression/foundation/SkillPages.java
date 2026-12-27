package io.github.heatwaveqc.tyr.progression.foundation;

import com.google.gson.JsonObject;
import java.util.*;
import static io.github.heatwaveqc.tyr.progression.foundation.SkillPresentation.*;

/** One snapshot's navigation index. Links are display rows and have no skill IDs or transactions. */
public final class SkillPages {
    private final Map<String,String> available = new LinkedHashMap<>();
    private final Map<String,Set<String>> rewards = new HashMap<>();
    private final boolean graduated;

    public SkillPages(JsonObject snapshot, Map<String,JsonObject> nodes) {
        graduated = snapshot.has("phase_unlocked") && snapshot.get("phase_unlocked").getAsBoolean();
        available.put(HUB,"Unlimited hub");
        for (var node : nodes.values()) {
            if (!node.has("auto_achievements")) continue;
            for (var deed : node.getAsJsonArray("auto_achievements"))
                rewards.computeIfAbsent(deed.getAsString(), k -> new HashSet<>()).add(of(node));
        }
        if (!graduated || !snapshot.has("disciplines")) return;
        for (var entry : snapshot.getAsJsonArray("disciplines")) {
            var link = entry.getAsJsonObject().deepCopy();
            String page = link.get("destination").getAsString();
            if (link.get("eligible").getAsBoolean()) available.put(page,link.get("title").getAsString());
            link.addProperty("phase","unlimited");
            link.addProperty("lane",link.get("major").getAsBoolean() ? "Major disciplines" : "Disciplines");
            link.addProperty("auto",true);
            nodes.put("@"+page,link); // '@' cannot be a server skill ID
        }
    }

    public static String of(JsonObject node) {
        if (!node.has("phase") || !node.get("phase").getAsString().equals("unlimited")) return CLASSIC;
        return node.has("page") ? node.get("page").getAsString() : HUB;
    }
    public boolean crossPage(String current,JsonObject target) {
        if (target==null) return false;
        String other=of(target);
        return !current.equals(other) && restore(other).equals(other);
    }

    public boolean shows(String page,String deed) {
        var owners=rewards.get(deed);
        return owners==null ? CLASSIC.equals(page) : owners.contains(page);
    }
    public String restore(String hint) { return page(hint,graduated,available.keySet()); }
    public List<String> options() { return List.copyOf(available.keySet()); }
    public String title(String id) { return CLASSIC.equals(id) ? "Classic" : available.getOrDefault(id,"Locked"); }
}
