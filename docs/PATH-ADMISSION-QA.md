# Path admission and recovery

## Offline matrix

[Progression #62](https://github.com/Tyr-Development/Tyr-Progression/issues/62) checks the [TMM #916](https://github.com/Tyr-Development/Too-Much-Magic-Modpack/issues/916) whitelist, ordered exceptions and [Progression #232](https://github.com/Tyr-Development/Tyr-Progression/issues/232) forge pairs. The Gradle test task writes two separate comparisons under `build/reports/compatibility/`.

| Output | Scope |
|---|---|
| `identity-summary.md`, `identity-cases.tsv`, `identity-inputs.sha256` | Bundled JSON and TOML admission fields, expanded Dragon and Lich identities, whole sets and directed exceptions |
| `summary.md`, `cases.tsv`, `inputs.sha256` | Legacy JSON and provider filters in isolation, including historical gaps and unresolved cases |

`src/test/resources/compatibility/admissions.txt` encodes the independent review. Each row describes a whole set. Commas mark alternatives in one position. For each reachable held set, the suite requests every other identity, including a fifth identity and every applicable Slime family. Unknown provider observations have their own rejection checks. Core, Newbie and Normie consume no identity slots.

An allowed edge checks identity policy only. The suite also checks declarations, pure Unlimited conditions, profession capacity and the Gilded Scholar recovery hint. It does not execute a rite, verify faction standing, spend an item, load a world or establish that the packaged server uses bundled defaults.

## Dedicated server checks

Record the pack revision, module versions, config overrides, provider versions and player state before and after each transition. Use two separate players, including one control. Compare ranks, item counts, skill receipts, XP, profession slots and native flags. A rejected attempt must leave all of them unchanged. Repeat accepted and rejected attempts after death, relog and restart.

- Try Smith with Dwarf and with Golem in both orders. Reject Dwarf plus Golem, a third member, and any other specialization with one of the three. Check the actual forge rite before and after rejection.
- Acquire Sea Dragon before Spawn, then try the reverse. Check only the approved Dragon lineage. Test Hunter before each lich provider and the reverse. Check Rōnin faction conflicts separately from identity membership.
- With only Core and Classic Monk, qualify for Unlimited. Repeat with each other profession, native form and transformation. Each must block entry. While Unlimited is active, reject new professions and transformations. Preserve ordinary approved Classic hybrids. Exercise Dedicated Human with a third compatible profession and verify suspension and restoration preserve its slot.
- Compare the first native Dragon acquisition with later lineage rites. The ordinary Monk pair requires Monk first. Ascension separately checks 125 invested Monk ranks before further lineages, plus foundation, current lineage and pair requirements. The offline report cannot prove that a legacy save completed Classic before its first Dragon body. Record the chronology for the full True Dragon Monk route.
- Establish Gilded and both lichdoms, then add Scholar last. Cure either lichdom and inspect the same tick and the next tick. Piglich must remain active. Scholar must stay visible, grey even at maximum rank, and give a restoration hint. Check purchases, powers and XP are blocked while dormant. Restore the missing lichdom lawfully. Compare ranks and receipts against the original state without paying for Scholar again. A fresh Piglich must be denied Scholar.
- Verify the base Pixie gold armor permission and its intersection with a second Path. Check the specific Tinkerhellion exception independently. Confirm restricted equipment never grants unrelated actions.

## Sparse spellbook recovery (#231)

The TMM integration pins at `0abdb302748e7910e20c78a0329fac29e263d965` were checked against the downloaded JAR hashes. Corail Tombstone 9.5.6 iterates from the last slot toward zero in `CompatibilityCurio.autoEquip`. Its per-handler method receives a stack and handler with no original slot index. Curios 9.6.1 excludes inactive slots in the two-argument `findCurio`. Iron's 3.16.4 rebuilds its server selection for a cast but caches its client manager. Its generic Curios pass skips all spellbooks. This establishes the placement behavior and a possible stale client selection. It does not establish the cause of the reported casting failure in a live game.

Progression preserves actual indexed identities, gives the first available book priority over other Curio implements when the primary is missing and refreshes native client selection after local stack, active state, capacity or full inventory sync. No stack write, slot grant or new cast path is involved. Changes to Corail's restore ordering belong with the shared compatibility owner.

For gameplay acceptance, use a disposable player with one, two and three legal slots. Compare normal equip, empty primary, inactive secondaries, a lone last book, duplicate spells at different tiers, other casting implements and multiple distinct books. Die and recover with Keep Inventory disabled, then repeat with it enabled. Record active slot counts, indexed stacks, selected spell, tier, exact highlighted book, mana debit and cooldown. Repeat after respec, relog, dimension travel and with another player nearby. Check that removing the only book invalidates its selection and does not move, duplicate or delete any stack.
