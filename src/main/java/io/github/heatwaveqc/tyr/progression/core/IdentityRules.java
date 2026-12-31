package io.github.heatwaveqc.tyr.progression.core;

import com.google.gson.JsonObject;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy.Form;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy.Presence;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy.Snapshot;
import io.github.heatwaveqc.tyr.progression.data.PathRegistry;
import io.github.heatwaveqc.tyr.progression.runtime.forms.ProviderFlags;
import io.github.heatwaveqc.tyr.progression.runtime.paths.aberration.AberrationPaths;
import io.github.heatwaveqc.tyr.progression.runtime.paths.ascension.AscensionPaths;
import io.github.heatwaveqc.tyr.progression.state.Ledger;
import io.github.heatwaveqc.tyr.progression.state.Track;
import io.github.heatwaveqc.tyr.progression.state.ProgressionAttachments;
import io.github.heatwaveqc.tyr.progression.runtime.paths.martial.RoninFactions;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;

/** Whole-set admission at the pre-payment boundary. Provider identities count even
 * before a skill tree is opened. A native body and its own tree count once. */
public record IdentityRules(Set<String> identities,Set<Set<String>> combinations,
                            Set<String> unlimitedCompanions,Set<Set<String>> unlimitedCompanionSets) {
    private static final String NS="tyr_progression:";
    private static final Set<String> LICHES=Set.of("goety_lich","forbidden_magic_lich");
    private static final Set<String> DRAGONS=Set.of("cave_dragon","forest_dragon","sea_dragon");
    private static final Set<String> NATIVE=Set.of("dragon","lich","vampire","werewolf");
    public static final IdentityRules EMPTY=new IdentityRules(Set.of(),Set.of());

    public IdentityRules(Set<String> identities,Set<Set<String>> combinations) {
        this(identities,combinations,Set.of(),Set.of());
    }
    public IdentityRules {
        identities=Set.copyOf(identities);
        combinations=combinations.stream().map(Set::copyOf).collect(java.util.stream.Collectors.toUnmodifiableSet());
        unlimitedCompanions=Set.copyOf(unlimitedCompanions);
        unlimitedCompanionSets=unlimitedCompanionSets.stream().map(Set::copyOf)
            .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    public static IdentityRules read(JsonObject data) {
        var ids=new HashSet<String>();
        var groups=new HashSet<Set<String>>();
        for(String key:java.util.List.of("professions","transformations"))for(var item:data.getAsJsonArray(key))
            if(!ids.add(item.getAsString()))throw new IllegalArgumentException("Repeated identity "+item);
        for(var array:data.getAsJsonArray("combinations")){
            var group=new HashSet<String>();
            for(var item:array.getAsJsonArray())
                if(!ids.contains(item.getAsString())||!group.add(item.getAsString()))
                    throw new IllegalArgumentException("Invalid combination "+array);
            if(group.size()<2||group.size()>4||!groups.add(Set.copyOf(group)))
                throw new IllegalArgumentException("Invalid or repeated combination "+array);
        }
        return new IdentityRules(Set.copyOf(ids),Set.copyOf(groups));
    }

    /** Resolve the server whitelist with the same immutable generation as ordinary Path rules.
     * A listed profession never implies a new Classic combination or a pairwise exception. */
    public static IdentityRules read(JsonObject data,JsonObject configuration,Set<String> registeredProfessions,
            java.util.function.BiPredicate<String,String> canCoexist) {
        var matrix=read(data);
        if(!configuration.keySet().equals(Set.of("professions")) || !configuration.get("professions").isJsonArray())
            throw new IllegalArgumentException("Unlimited companion configuration requires a professions array");
        var declared=new HashSet<String>();
        for(var item:data.getAsJsonArray("professions"))declared.add(qualified(item.getAsString()));
        var whitelist=new HashSet<String>();
        for(var item:configuration.getAsJsonArray("professions")){
            if(!item.isJsonPrimitive()||!item.getAsJsonPrimitive().isString())
                throw new IllegalArgumentException("Unlimited companion must be a profession ID");
            String id=item.getAsString();
            if(MONK.equals(id)||!id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                    ||!declared.contains(id)||!registeredProfessions.contains(id)||!whitelist.add(id))
                throw new IllegalArgumentException("Invalid or duplicate Unlimited companion "+id);
        }
        // Compile effective groups once, not on every effect or admission query.
        var permitted=new HashSet<Set<String>>();
        for(var group:matrix.combinations()) {
            if(!declared.contains(MONK)||!registeredProfessions.contains(MONK)
                    ||!group.contains("monk")||group.size()>3)continue;
            var companions=new HashSet<String>();
            for(String member:group)if(!member.equals("monk"))companions.add(qualified(member));
            if(!whitelist.containsAll(companions))continue;
            boolean compatible=true;
            for(String first:group)for(String second:group)if(first.compareTo(second)<0
                    && (!matrix.combinations().contains(Set.of(first,second))
                        || !canCoexist.test(qualified(first),qualified(second))))compatible=false;
            if(compatible)permitted.add(Set.copyOf(companions));
        }
        return new IdentityRules(matrix.identities(),matrix.combinations(),whitelist,permitted);
    }
    public Set<String> availableUnlimitedCompanions() {
        return unlimitedCompanions.stream().filter(id->unlimitedCompanionSets.contains(Set.of(id)))
            .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    public boolean permits(Set<String> before,String add,String family) {
        if(!identities.contains(add)||before.contains(add))return true;
        var next=new HashSet<>(before);
        next.add(add);
        if(next.size()>1&&!combinations.contains(next))return false;
        if(add.equals("hunter")&&before.stream().anyMatch(LICHES::contains))return false;
        if(add.equals("monk")&&before.stream().anyMatch(DRAGONS::contains))return false;
        if(add.equals("sexy_demon")&&before.contains("monk"))return false;
        if(before.contains("spawn")&&Set.of("vampire","werewolf","sexy_demon","sea_dragon").contains(add))return false;
        if(next.containsAll(Set.of("bare_zerker","pixie","gilded"))&&!add.equals("bare_zerker"))return false;
        if(next.containsAll(Set.of("hearth_fae","pixie","hearthkeeper","beastfriend"))&&!add.equals("pixie"))return false;
        if(next.containsAll(LICHES)&&next.contains("gilded")&&next.contains("scholar")&&!add.equals("scholar"))return false;
        if(next.contains("sapient_slime")&&!family.isEmpty()){
            if(next.contains("dryad")&&!family.equals("green"))return false;
            if(next.contains("forest_dragon")&&!family.equals("green"))return false;
            if(next.contains("sea_dragon")&&!family.equals("blood"))return false;
            if(next.contains("cave_dragon")&&!family.equals("magma"))return false;
        }
        return true;
    }

    private static String local(String id) {return id.startsWith(NS)?id.substring(NS.length()):id;}
    private static String qualified(String id) {return id.contains(":")?id:NS+id;}
    private static String nativeName(Form form) {
        return switch(form){
            case JAWR_VAMPIRE->"vampire";
            case JAWR_WEREWOLF->"werewolf";
            default->form.name().toLowerCase(java.util.Locale.ROOT);
        };
    }
    /** An exception-only tree outlives the native form that made it possible.
     * Suspend only the dependent tree until a lawful restoration. */
    public static String missingPrerequisite(ServerPlayer p,String path) {
        if(p==null)return "";
        if(path.equals(NS+"scholar")){
            var ledger=p.getData(ProgressionAttachments.LEDGER.get());
            if(ledger.get(path).joined()&&ledger.get(NS+"gilded").joined())
                return scholarRestoration(ProviderFlags.adminSnapshot(p));
        }else if(path.equals(NS+"sapient_slime")){
            var ledger=p.getData(ProgressionAttachments.LEDGER.get());
            if(ledger.get(path).joined()){
                var forms=ProviderFlags.adminSnapshot(p);
                boolean dragon=forms.states().entrySet().stream().anyMatch(e->e.getValue()==Presence.PRESENT
                    && DRAGONS.contains(nativeName(e.getKey())));
                boolean lich=forms.get(Form.GOETY_LICH)==Presence.PRESENT||forms.get(Form.FORBIDDEN_MAGIC_LICH)==Presence.PRESENT;
                if(dragon!=lich)return "Restore Dracolich or return to a compatible form to use Slime.";
            }
        }
        return "";
    }

    static String scholarRestoration(Snapshot forms) {
        return forms.get(Form.GOETY_LICH)==Presence.PRESENT && forms.get(Form.FORBIDDEN_MAGIC_LICH)==Presence.PRESENT
            ? "" : "Restore both lichdoms to use Scholar while Gilded.";
    }

    private static final String MONK=NS+"monk";
    private static final String LEGACY_TRIO=NS+"classic/scholar_smith_before_unlimited";
    private static final Set<String> LEGACY_PAIR=Set.of(NS+"scholar",NS+"smith");
    private static final String PREDECESSOR=NS+"classic/companions_before_unlimited";

    // Count held (including dormant) specialists, not just currently eligible ones.
    private static Set<String> heldCompanions(Ledger ledger) {
        var held=new HashSet<String>();
        for(var row:ledger.paths().entrySet())
            if(row.getValue().joined()&&BaselinePaths.isSpecialist(row.getKey())&&!MONK.equals(row.getKey()))
                held.add(row.getKey());
        return held;
    }
    private static String predecessorKey(Set<String> pair) {
        // Resource IDs cannot contain '|', so this encoding binds one exact unordered pair.
        return PREDECESSOR+"|"+String.join("|",pair.stream().sorted().toList());
    }
    static boolean witnessed(Ledger ledger,Set<String> pair) {
        var monk=ledger.get(MONK);
        return pair.size()==2&&(monk.criterionCount(predecessorKey(pair))>0
            || LEGACY_PAIR.equals(pair)&&monk.criterionCount(LEGACY_TRIO)>0);
    }
    private boolean permitsCompanions(Set<String> held) {
        return held.isEmpty()||unlimitedCompanionSets.contains(held);
    }
    boolean activeUnlimitedCompanions(Ledger ledger) {
        var held=heldCompanions(ledger);
        return permitsCompanions(held)&&(held.size()<2||witnessed(ledger,held));
    }
    // Only the authoritative first Classic completion can witness its exact legal predecessor.
    Track graduation(Ledger ledger,Track completed,Snapshot forms,boolean dedicated) {
        if(!ledger.get(MONK).joined()||unlimited(ledger)||!completed.completed(DedicatedHuman.UNLIMITED)
                ||!canUnlockUnlimited(ledger,forms,dedicated))return completed;
        var held=heldCompanions(ledger);
        return held.size()==2 ? completed.withCounter(predecessorKey(held),1) : completed;
    }

    public static boolean canUnlockUnlimited(ServerPlayer player) {
        return PathRegistry.snapshot().access().identities().canUnlockUnlimited(
            player.getData(ProgressionAttachments.LEDGER.get()),ProviderFlags.adminSnapshot(player),
            DedicatedHuman.chosen(player));
    }
    boolean canUnlockUnlimited(Ledger ledger,Snapshot forms,boolean dedicated) {
        if(!DedicatedHuman.human(forms))return false;
        var monk=ledger.get(MONK);
        if(!monk.joined()&&!monk.completed(DedicatedHuman.UNLIMITED))return false;
        var held=heldCompanions(ledger);
        if(!held.isEmpty()&&(!dedicated||!permitsCompanions(held)))return false;
        // A returning Unlimited Monk cannot turn a later/different pair into a Classic predecessor.
        return held.size()<2||!monk.completed(DedicatedHuman.UNLIMITED)||witnessed(ledger,held);
    }
    static boolean unlimited(Ledger ledger) {
        var monk=ledger.get(MONK);
        return monk.joined()&&monk.completed(DedicatedHuman.UNLIMITED);
    }
    boolean unlimitedBlocks(Ledger ledger,String requested,boolean dedicated) {
        if(!unlimited(ledger)||!BaselinePaths.isSpecialist(requested)||MONK.equals(requested))return false;
        if(!dedicated||!permitsCompanions(Set.of(requested)))return true;
        // A dormant companion still occupies its slot. No second acquisition after graduation.
        return heldCompanions(ledger).stream().anyMatch(path->!path.equals(requested));
    }

    public Set<String> current(ServerPlayer p) {
        return current(p,ProviderFlags.adminSnapshot(p));
    }
    private Set<String> current(ServerPlayer p,Snapshot forms) {
        var held=new HashSet<String>();
        for(var row:p.getData(ProgressionAttachments.LEDGER.get()).paths().entrySet()){
            String id=local(row.getKey());
            if(row.getValue().joined()&&identities.contains(id)&&!NATIVE.contains(id)
                    &&!DedicatedHuman.suspended(p,row.getKey())&&missingPrerequisite(p,row.getKey()).isEmpty())held.add(id);
        }
        forms.states().forEach((form,state)->{if(state==Presence.PRESENT)held.add(nativeName(form));});
        if(held.stream().anyMatch(DRAGONS::contains))held.addAll(AscensionPaths.lineages(p));
        return held;
    }
    // Replacing either primary profession must leave a legal set when the
    // reserved third slot resumes. It still has no veto over transformations.
    public boolean permitsProfession(Set<String> joined, Set<String> professions, String path) {
        if (!professions.contains(path)) return true;
        var jobs = new HashSet<String>();
        for (var id : joined) if (professions.contains(id) && identities.contains(local(id))) jobs.add(local(id));
        return permits(jobs, local(path), "");
    }

    // Replacement is distinct from permanent Hunter + Spawn membership.
    boolean permitsJoin(Set<String> held,String request,String family,boolean spawnRite) {
        if(spawnRite && request.equals("spawn") && held.contains("hunter")){
            held=new HashSet<>(held);
            held.remove("hunter");
        }
        return !RoninFactions.conflict(held,request) && permits(held,request,family);
    }

    public boolean join(ServerPlayer p,String path,Snapshot forms) {
        return permitsEntry(p,path,forms,AberrationPaths.spawnRite(p,path));
    }
    // Forecast the validated catalyst exchange without ever setting its transient rite flag.
    boolean preview(ServerPlayer p,String path,Snapshot forms) {
        return permitsEntry(p,path,forms,path.equals(NS+"spawn"));
    }
    private boolean permitsEntry(ServerPlayer p,String path,Snapshot forms,boolean spawnRite) {
        if(!BaselinePaths.isSpecialist(path))return true;
        var ledger=p.getData(ProgressionAttachments.LEDGER.get());
        if(unlimitedBlocks(ledger,path,DedicatedHuman.chosen(p))
                || unlimited(ledger)&&!DedicatedHuman.human(forms))return false;
        if(path.equals(MONK)&&ledger.get(path).completed(DedicatedHuman.UNLIMITED)
                &&!canUnlockUnlimited(ledger,forms,DedicatedHuman.chosen(p)))return false;
        var held=current(p,forms);
        var requested=local(path);
        if(NATIVE.contains(requested))return !RoninFactions.conflict(held,"")
            && (held.size()<2||combinations.contains(held));
        return permitsJoin(held,requested,AberrationPaths.family(p),spawnRite);
    }
    public boolean acquire(ServerPlayer p,Snapshot forms,Form form) {
        var held=current(p,forms);
        return !unlimited(p.getData(ProgressionAttachments.LEDGER.get()))
            && permits(held,nativeName(form),AberrationPaths.family(p))
            && !RoninFactions.conflict(held,nativeName(form));
    }
    public static boolean canAscend(ServerPlayer p,String lineage) {
        var rules=PathRegistry.snapshot().access().identities();
        var nativeState=ProviderFlags.adminSnapshot(p);
        return !nativeState.hasUnknown()&&!DedicatedHuman.chosen(p)
            &&!unlimited(p.getData(ProgressionAttachments.LEDGER.get()))
            &&rules.permits(rules.current(p,nativeState),lineage,AberrationPaths.family(p));
    }
}
