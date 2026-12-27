# Personal magic checks for #226

The bundled Core and Classic Monk definitions each carry 55 bindings for the five common benefits. A cell can use more than one binding, for example cast time and cooldown. The table names the native quantity to observe. An empty cell (—) has no verified ordinary personal modifier in this integration. The supported versions come from the provider contracts and the module's pinned archive checks. This is a source and test inventory. A gameplay pass needs the installed server and client.

| Provider | Reservoir | Wellspring | Thrift | Potency | Quickening |
|---|---|---|---|---|---|
| Ars Nouveau and Conflux | Maximum mana | Mana regen | Spell quote | Spell damage | Cast and cooldown |
| Iron’s Spells | Maximum mana | Mana regen | Spell quote | Spell power | Cast and cooldown |
| Psi and PsiTweaks | Total Psi | Regen | CAD cast | Spell damage factor | — |
| Goety | — | — | Soul discount | Spell potency | Cast and cooldown |
| Dragon Survival | Learned Magic capacity | Base mana recovery | Active ability | Ability damage | Active cooldown |
| Roots Classic | Terra capacity | Terra recovery | Staff quote | Staff effect | Staff charge |
| Mahou Tsukai | Personal maximum | Personal recovery | Scroll activation | — | — |
| Botania | — | — | Mana for tools | — | — |
| Hexcasting | — | — | Funded personal Media | — | Packaged hex |
| Malum | Staff charges | Charge recovery | — | Arcane resonance | — |
| Forbidden & Arcanus | — | Aureal regeneration | Magic Wand | Aureal Missile | Wand charge |
| Thaumaturge | — | — | Personal Vis | Focus power | Focus cooldown |
| Neo Vitae | — | — | Sigil cost | — | — |
| Witchery | Player blood | Blood recovery | — | — | — |
| Primal Magick | — | — | — | — | Spell cooldown |
| Eidolon | — | — | — | Frost | — |
| Scriptor | — | — | — | — | Personal and artifact timing |
| Voidscape | — | — | — | — | Tome charge and cooldown |

## Evidence and boundaries

- `CoreMagicPilotTest` checks all endpoints and intermediate ranks. `UnlimitedMonkRecoveryTest` independently compares Classic and the original Unlimited templates. `UnlimitedCultivationTest.installedProviderMatrixAndFullTreeTransport` assembles supported families together and checks Core and Classic parity, applicable Unlimited effects and the complete compressed graph. Core receives its own grants. Classic requires an unarmored Monk. Dragon, Witchery blood, Eidolon frost, Scriptor and Voidscape lack a separate Unlimited increase. A native Dragon can combine with Classic under the admission rules. Unlimited excludes the form.
- Ars Nouveau 5.14.0 and Iron’s 3.16.4 under Ars 'n Spells 3.4.3 have a managed quote owner. Check initial admission and final-event repricing against the same undiscounted spell. Test native-only, managed and crossover casts, including addons that resolve through these parents. Keep the native owner and one payment. Check a canceled spell and an account just below the undiscounted cost. Preserve nominal XP receipts. Check both long casting and a continuous spell whose useful duration must stay intact.
- Dragon Survival 2.0.76 uses a base mana reference of one plus the learned species Magic rank. Gear and temporary mana from vanilla XP stay outside it. Check each species and a cured player. Compare an activation, ticking debit and release timer on the server and owning client. Passive, reserved and XP conversion rules remain native. Compare direct and secondary damage separately.
- In Forbidden & Arcanus 2.6.1 compare a real Magic Wand and Inner Magic Wand. The latter shares the first Aureal Current offering. Tap the cast key to charge while empty-handed. A fresh wand uses its native Aureal cost component, 30 ticks and 5 missile damage before bonuses. Check insufficient Aureal, an early release, a canceled channel, changing equipment and actual surviving balance. Scaling the missile leaves its damage source alone. The forge has its own storage rules.
- For Thaumaturge 1.1.1, compare personal Vis by aspect before admission and after settlement. Verify centivis rounding, event power and the two native cooldown displays. Ambient aura is separate. In Hexcasting test fully funded, underfunded and overcasting cases. Programmed delays remain intact in Hex and Psi. Psi's recovery lockout has no second generic speed grant. Malum charge duration has separate semantics from charge recovery. No generic reduction applies to Mahou circle upkeep or sword training.
- Native tools, learned runes, armor, relics and unique techniques are covered separately in [Unlimited cultivation](UNLIMITED-CULTIVATION.md). An observation that grants practice or attributes damage does not by itself establish a generic modifier. No general credit or discount applies to world rituals, automated production, stored items, pooled energy, remote damage, an unverified addon bypass or a passive proc.

## Runtime acceptance

On two non-operator players record versions, server configuration, active paths, equipment, skill ranks, displayed quote and native resource, timer or effect before and after. Check rank zero, one and maximum, Core alone and alongside Classic, plus relevant Unlimited training. Remove armor and put it back, respec, switch focus, repeat after death and reconnect. The second player supplies a control. Repeat with the optional provider missing. A registry entry or successful archive audit cannot establish gameplay equivalence.
