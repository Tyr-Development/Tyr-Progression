package io.github.heatwaveqc.tyr.progression.runtime.paths.domestic;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Integer carries for the native whole-unit actions and the two supplementary loot rolls. */
public final class DomesticRules {
    private DomesticRules() {}

    // The XP key intentionally identifies a type. Navigational memory identifies a single site.
    static String siteKey(String type,long center) {
        return type+"/"+Long.toUnsignedString(center,36);
    }

    static String instanceKey(String type,long chunk) {
        return type+"@"+Long.toUnsignedString(chunk,36);
    }

    static boolean known(CompoundTag state,String key,String legacy) {
        var visited=visited(state);
        return visited.contains(key)||visited.contains(legacy)||state.getCompound("mapped").contains(key);
    }

    static boolean mark(CompoundTag state,String key,String legacy,boolean visit) {
        if (visit) {
            var visited=visited(state);
            if (visited.contains(key)) return false;
            visited.putBoolean(key,true);
            return !visited.contains(legacy);
        }
        if (known(state,key,legacy)) return false;
        if (!state.contains("mapped",Tag.TAG_COMPOUND)) state.put("mapped",new CompoundTag());
        state.getCompound("mapped").putBoolean(key,true);
        return true;
    }

    static int range(int start,int step,int rank) {
        return Math.clamp((long)Math.clamp(start,16,2048)+(long)Math.clamp(step,0,512)*Math.clamp(rank,0,5),16,2048);
    }

    public static String readable(String value) {
        StringBuilder text=new StringBuilder();
        for(String word:value.split("[_./-]+")) {
            if(word.isEmpty())continue;
            if(!text.isEmpty())text.append(' ');
            text.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return text.toString();
    }

    static CompoundTag visited(CompoundTag state) {
        if (!state.contains("visited",Tag.TAG_COMPOUND)) {
            var visited=new CompoundTag();
            for (var raw:state.getList("sites",Tag.TAG_COMPOUND)) {
                var site=(CompoundTag)raw;
                visited.putBoolean(siteKey(site.getString("key"),site.getLong("pos")),true);
            }
            state.put("visited",visited);
        }
        return state.getCompound("visited");
    }

    // Category conditions in Witchery 0.5.42's Modonomicon guidebook and
    // the seven main progression gates shared by Botania Revived 3.0.1 Lexica entries.
    // A gate is one discovery regardless of how many pages it opens.
    private static final java.util.Set<String> CHAPTERS = java.util.Set.of(
        "witchery:cauldron", "witchery:spirit_world", "witchery:vampire/1", "witchery:tarot",
        "witchery:chalk", "witchery:symbology", "witchery:brazier", "witchery:werewolf_altar",
        "botania:main/flower_pickup_lexicon", "botania:main/pure_daisy_pickup",
        "botania:main/mana_pool_pickup_lexicon", "botania:main/runic_altar_pickup",
        "botania:main/terrasteel_pickup_lexicon", "botania:main/elf_lexicon_pickup",
        "botania:main/gaia_guardian_kill");

    public static java.util.Set<String> advancementTags(String id) {
        return CHAPTERS.contains(id) ? java.util.Set.of("tyr_progression:research_chapters") : java.util.Set.of();
    }

    public static int brushTenths(int carried,int rank) {
        return carried+3*rank;
    }

    static double sherdChance(int rank) {
        double weight=1+.4*rank;
        return weight/(7+weight);
    }

    static double treasureChance(double base,int rank) {
        return Math.min(1,base*(1+.2*rank));
    }

    static int duration(int base,int rank) {
        return (int)Math.min(Integer.MAX_VALUE,(long)base*(5+rank)/5);
    }

    static long nutritionFifths(int base,int rank,int carry) {
        return (long)base*(5+rank)+carry;
    }

    static double saturation(double base,int rank) {
        return base*(1+.3*rank);
    }

    static boolean supportedResearch(String provider,String version) {
        return switch(provider) {
            case "primalmagick" -> "6.0.7".equals(version);
            case "thaumaturge" -> "1.1.1".equals(version);
            default -> false;
        };
    }

    static String knowledge(String kind,int delta) {
        if (delta<=0) return null;
        return switch (kind) {
            case "OBSERVATION" -> "observation";
            case "THEORY" -> "theory";
            default -> null;
        };
    }

    static int comparison(io.github.heatwaveqc.tyr.progression.state.Track track,boolean repeated,
                          java.util.List<String> deeds) {
        String prefix="tyr_progression:scholar/";
        if (repeated || !track.joined() || track.skillRank(prefix+"marginalia")<3) return 0;
        // A refund can uncover an earlier step without erasing a later ritual.
        if (deeds.size()!=5) return 0;
        for (int i=0;i<deeds.size();i++) if (!track.completed(deeds.get(i))) return i+1;
        return 0;
    }

    static boolean thesis(String title,String author,String player,int generation) {
        return generation==0 && "Thesis".equals(title) && player.equals(author);
    }

    static boolean nearbyBell(double distanceSquared) {
        return distanceSquared<=8*8;
    }

    static boolean naturalExpiry(long expected,long now) {
        return expected>0 && Math.abs(expected-now)<=1;
    }
}
