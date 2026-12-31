# Wizard and personal magic

## Wizard for Alpha (#256)

Every graduate gets Wizard automatically, including players who use the approved graduation skip. It takes no profession slot and has no rite. The first spellbook, Scholar's excavation credit, Dedicated Human, transformations and shared menu services keep their existing rules. Newbies must graduate first.

Wizard offers **38 paid ranks** when all providers are present. Reservoir, Wellspring, Thrift and Potency have five ranks each, Quickening has ten and Expanded Library has two. The two new skills each cost one shared MXP point per rank, up to three ranks each. Expanding Ideaspace still awards four free challenges with its supported PsiTweaks provider.

### Preparing a spell

Use your main hand for the casting tool. Choose an offhand item before casting and keep it equipped through the cast. The item occupies the slot that would otherwise hold a shield or another tool. Neither skill consumes the item.

| Skill | Server check | Result per rank | Supported personal casts |
|---|---|---|---|
| Crystal Thrift | Amethyst shard in the off hand when the spell is priced | Save 3% of the spell quote, up to 9%. A price of 100 becomes 97, 94 or 91 before other modifiers. | Ars Nouveau spells, Iron’s spells and Goety wand spells |
| Clockwork Reprise | Clock in the off hand when a cooldown is assigned | Shorten the new cooldown by 5%, up to 15%. A 100-tick cooldown becomes 95, 90 or 85 ticks. | Iron’s spell cooldowns, Goety wand cooldowns and Ars Conflux result cooldowns with a verified spell context |

A single check sees only the item equipped then. Changing hands between pricing and cooldown assignment can affect the later check. The clock leaves current timers, cast windup, channel duration and pulse cadence alone. A managed Ars ’n Spells quote keeps the original rate through repricing. There is no second discount at payment. Free casts remain free, and integer rounding can hide a small change.

On Ars and Iron’s, Crystal Thrift adds to Thrift at the original quote. Both at maximum give a 39% discount before other effects. Goety applies its native soul discount separately and preserves a positive debit. Quickening uses native attributes on these providers. Clockwork Reprise then scales the timer supplied by the provider. Each existing quote or timer adapter caps the combined direct reduction at 95% and keeps a positive integer minimum of one. Neither focus increases MXP.

The server offers a new skill only if it can use a supported adapter. The checked versions are Ars Nouveau 5.13.5 or 5.14.0, Iron’s 3.16.3 or 3.16.4 for Minecraft 1.21.1, Goety 3.2.3 and Ars Conflux 0.1.56. Ars Nouveau by itself supports only Crystal Thrift. With Ars ’n Spells installed, the shared pricing adapter requires a complete approved version group. Removing an optional provider hides unsupported purchases and keeps earned ranks for its return.

### Existing characters

The save ID remains `tyr_progression:core`. On reconciliation, 21 retired skills release their committed points, up to 68 former default ranks. Warding also retires because it reduces incoming damage independently of casting. Removing the commitments leaves lifetime MXP unchanged and clears any corresponding administrative debt. Reconnecting, respawning and reloading cannot issue a second payment. A copied default `core.toml` selection updates in memory. A custom subset drops retired IDs and keeps its chosen skills. Add `tyr_progression:crystal_thrift` and `tyr_progression:clockwork_reprise` explicitly to opt such a subset into the new skills.

For a live upgrade check, record a mixed character's balance, purchases, maximum health, attributes, spellbook access, brushings, Ideaspace challenges and profession or form. Compare after login, death, reload and reconnect. Expect one Wizard tree, the same earned XP, returned points, no retired bonuses and unchanged casting progress. Check a fresh Newbie and both graduation routes independently. Test each focus at rank zero, one and three alongside an empty off hand, then repeat without a provider. Observe the server's actual resource debit or time until the next allowed cast. Confirm that removing the health bonus clamps current health to the new maximum without healing.

`WizardUpgradeTest` exercises mixed purchases, repeated reconciliation and administrative debt. `WizardCastingTest` checks provider selection, equipment gates, loaded ranks, quote and timer math. These tests leave actual native hand changes, player cloning and on-screen feedback for the live pass.

## Shared provider coverage (#226)

The bundled Wizard and Classic Monk definitions each carry 69 bindings for the five common benefits. Reservoir has 8 bindings, Wellspring 9, Thrift 18, Potency 14 and Quickening 20. Scholar’s Comparative Magic shares the 14 Potency targets. A cell can use more than one binding, for example cast time and cooldown. The table names the native quantity to observe. An empty cell (—) has no verified ordinary personal modifier in this integration. The supported versions come from the provider contracts and the module's pinned archive checks. This is a source and test inventory. A gameplay pass needs the installed server and client.

| Provider | Reservoir | Wellspring | Thrift | Potency | Quickening |
|---|---|---|---|---|---|
| Ars Nouveau and Conflux | Maximum mana | Mana regen | Spell quote | Spell damage | Cast and cooldown |
| Iron’s Spells | Maximum mana | Mana regen | Spell quote | Spell power | Cast and cooldown |
| Psi and PsiTweaks | Total Psi | Regen | CAD cast | Spell damage factor | — |
| Goety | — | — | Soul discount | Spell potency | Cast and cooldown |
| Dragon Survival | Learned Magic capacity | Base mana recovery | Active ability | Ability damage | Active cooldown |
| Roots Classic | Terra capacity | Terra recovery | Staff quote | Staff effect | Staff charge |
| Mahou Tsukai | Personal maximum | Personal recovery | Scroll activation and active staff use | — | — |
| Botania | — | — | Mana for tools | — | — |
| Hexcasting | — | — | Funded personal Media | — | Packaged hex |
| Malum | Staff charges | Charge recovery | — | Arcane resonance and projectile power | Staff windup |
| Forbidden & Arcanus | — | Aureal regeneration | Magic Wand | Aureal Missile | Wand charge |
| Thaumaturge | — | — | Personal Vis | Focus power | Focus cooldown |
| Neo Vitae | — | — | Sigil cost | — | — |
| Witchery | Player blood | Blood recovery | — | — | — |
| Primal Magick | — | — | Per-source wand price | — | Spell cooldown |
| Embers | — | — | Personal shots | Projectile damage | Charge and recovery |
| Pastel | — | — | Active tool ink | — | — |
| EvilCraft | — | — | Necromancer Staff and teleport pearl | — | — |
| Eidolon | — | — | Five direct chants | Frost and healing | Final chant delay |
| Scriptor | — | — | — | Heal and Harm on living targets | Personal and artifact timing |
| Voidscape | — | — | — | — | Tome charge and cooldown |

## Evidence and boundaries

- `CoreMagicPilotTest` checks all endpoints and intermediate ranks. `UnlimitedMonkRecoveryTest` independently compares Classic and the original Unlimited templates. `UnlimitedCultivationTest.installedProviderMatrixAndFullTreeTransport` assembles supported families together and compares each Classic benefit with the corresponding Wizard benefit, checks Scholar’s Potency targets, applicable Unlimited effects and the complete compressed graph. Wizard receives its own grants. Classic requires an unarmored Monk. Dragon, Witchery blood, Eidolon chants, Scriptor and Voidscape lack a separate Unlimited increase. A native Dragon can combine with Classic under the admission rules. Unlimited excludes the form.
- Ars Nouveau 5.14.0 and Iron’s 3.16.4 under Ars 'n Spells 3.4.3 have a managed quote owner. Check initial admission and final-event repricing against the same undiscounted spell. Test native-only, managed and crossover casts, including addons that resolve through these parents. Keep the native owner and one payment. Check a canceled spell and an account just below the undiscounted cost. Preserve nominal XP receipts. Check both long casting and a continuous spell whose useful duration must stay intact.
- Dragon Survival 2.0.76 uses a base mana reference of one plus the learned species Magic rank. Gear and temporary mana from vanilla XP stay outside it. Check each species and a cured player. Compare an activation, ticking debit and release timer on the server and owning client. Passive, reserved and XP conversion rules remain native. Compare direct and secondary damage separately.
- In Forbidden & Arcanus 2.6.1 compare a real Magic Wand and Inner Magic Wand. The latter shares the first Aureal Current offering. Tap the cast key to charge while empty-handed. A fresh wand uses its native Aureal cost component, 30 ticks and 5 missile damage before bonuses. Check insufficient Aureal, an early release, a canceled channel, changing equipment and actual surviving balance. Scaling the missile leaves its damage source alone. The forge has its own storage rules.
- For Thaumaturge 1.1.1, compare personal Vis by aspect before admission and after settlement. Verify centivis rounding, event power and the two native cooldown displays. Ambient aura is separate. In Hexcasting test fully funded, underfunded and overcasting cases. Programmed delays remain intact in Hex and Psi. Psi's recovery lockout has no second generic speed grant. Malum charge duration has separate semantics from charge recovery. No generic reduction applies to Mahou circle upkeep or sword training.
- Native tools, learned runes, armor, relics and unique techniques are covered separately in [Unlimited cultivation](UNLIMITED-CULTIVATION.md). An observation that grants practice or attributes damage does not by itself establish a generic modifier. No general credit or discount applies to world rituals, automated production, stored items, pooled energy, remote damage, an unverified addon bypass or a passive proc.

## Additional personal casts checked against the pack

The [integration index](https://github.com/Tyr-Development/Too-Much-Magic-Modpack/blob/0abdb302748e7910e20c78a0329fac29e263d965/index.toml) identifies the archives. All files below matched their full Packwiz digests. Short prefixes identify the files in this review. The checks cover bytecode, source, data assembly and arithmetic. They do not exercise a running mixin.

| Archive and digest prefix | Check in game |
|---|---|
| Embers 1.21.1-1.5.9 · 7e0f7b72f6 | Use a Cinder Staff, Blazing Ray and Caster Orb. Compare admission, the remove event, actual debit, recovery and projectile damage. Keep the orb’s strict greater-than check. On the two charged items compare the partial and fully charged fraction. Check a passive augment as a negative control. |
| Pastel 1.1.5.5 · 53a582520b | Drain the same ink color across two reservoirs with a Radiance Staff. Keep the original practice basis for a fully paid use. Verify that an ampoule, a pendant and a machine keep their costs. |
| EvilCraft 1.2.103 · 10d3b323b6 | Test funding from the held item alone and with an extra tank. A 100-unit pearl with 30% reduction should admit at 70 and reject at 69. Test an Invigorating Pendant as a control. |
| Mahou Tsukai 1.21.1-v1.36.31 · 0c4f3bc823 | Compare scroll, real Mystic Code, intrinsic Code, active Emrys, Mystic Staff and both Spatial Disorientation modes. The area reserve is ten times the rounded tick debit. Check passive Emrys lightning as a control. Only a full measured debit earns the full nominal practice basis. |
| Primal Magick 6.0.7 · 165a849fe2 | Use a two-source package with a real wand and Inner Primal Wand. After native wand modifiers, reduce each positive cost separately. Underfund just one source. Check no cast, no partial approval and no change to the stored package. Compare refill and ritual controls. |
| Malum 1.8.2 · dd9ccc1dea and Lodestone 1.8.2 · 6917080339 | Compare the windup and release fraction of Hex Staff, Erosion Scepter and Unwinding Chaos. Check each projectile's native damage with and without equipment. Charges, durability, instant casts and the geas penalty stay native. |
| Eidolon Repraised 0.5.0.8 · 12a816c11a | Compare Frost, Heal, Fire Touch, Light and Water. Test insufficient patron mana and the final delay after the last sign. Keep the sign cadence, prayer, conversion and command costs unchanged. Check healing on a second player. |
| Scriptor 2.0.14-1.21.1 · 32fece570d | Test spoken, book and artifact Heal and Harm on a living player and on undead. Compare a lectern as a control. Keep inversion and native descriptors. No item damage or repair increase. Do not infer a caster from the recipient. |

Only the owner receives the extra prediction values. Both sides require the same Progression build with snapshot protocol 8. Test removing the provider, a stale prediction, armor changes and respec. A disabled MXP source must not switch off the corresponding skill.

### Remaining scope

A dash means there is no grant here. A wand, tank or battery is not by itself a personal maximum or regeneration mechanic. One indivisible staff charge retains its native cost. Voidscape's Ichor effect duration, Scriptor world edits, paid conversions, accessory triggers and ritual schedules have no generic magnitude multiplier. Other concrete actions, including addon bypasses of the parent hooks, still need individual evidence. Keep #226 open for runtime verification and any remaining provider gaps.

## Runtime acceptance

On two non-operator players record versions, server configuration, active paths, equipment, skill ranks, displayed quote and native resource, timer or effect before and after. Check rank zero, one and maximum, Wizard alone and alongside Classic, plus relevant Unlimited training. Remove armor and put it back, respec, switch focus, repeat after death and reconnect. The second player supplies a control. Repeat with the optional provider missing. A registry entry or successful archive audit cannot establish gameplay equivalence.
