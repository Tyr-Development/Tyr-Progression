# Path admission and recovery

## Offline matrix

[Progression #62](https://github.com/Tyr-Development/Tyr-Progression/issues/62) checks the [TMM #916](https://github.com/Tyr-Development/Too-Much-Magic-Modpack/issues/916) whitelist, ordered exceptions and [Progression #232](https://github.com/Tyr-Development/Tyr-Progression/issues/232) Forge groups. The Gradle test task writes two separate comparisons under `build/reports/compatibility/`.

| Output | Scope |
|---|---|
| `identity-summary.md`, `identity-cases.tsv`, `identity-inputs.sha256` | Bundled JSON and TOML admission fields, expanded Dragon and Lich identities, whole sets and directed exceptions |
| `summary.md`, `cases.tsv`, `inputs.sha256` | Legacy JSON and provider filters in isolation, including historical gaps and unresolved cases |

`src/test/resources/compatibility/admissions.txt` encodes the independent review. Each row describes a whole set. Commas mark alternatives in one position. For each reachable held set, the suite requests every other identity, including a fifth identity and every applicable Slime family. Unknown provider observations have their own rejection checks. Wizard, Newbie and Normie consume no identity slots.

An allowed edge checks identity policy only. The suite also checks declarations, pure Unlimited conditions, profession capacity and the Gilded Scholar recovery hint. It does not execute a rite, verify faction standing, spend an item, load a world or establish that the packaged server uses bundled defaults.

## Dedicated server checks

Record the pack revision, module versions, config overrides, provider versions and player state before and after each transition. Use two separate players, including one control. Compare ranks, item counts, skill receipts, XP, profession slots and native flags. A rejected attempt must leave all of them unchanged. Repeat accepted and rejected attempts after death, relog and restart.

- Exercise the [approved Forge triples](https://github.com/Tyr-Development/Too-Much-Magic-Modpack/issues/916#issuecomment-8125064210) and their pairs in every permitted order. Include Brownie (Dwarf + Hearth Fae), Dwarf Archlich and the Dwarf/Golem/Smith trio. Reject Werebear, Golem/Monk/Hunter and any fourth Forge identity. Check native and faction vetoes before consuming an offering.
- Repair an unplated Golem Monk with one iron ingot and return to empty hands. Verify armor still breaks Monk eligibility. Install Smith gear on a Golem, interrupt fitting, die and recover, then leave. Verify exactly one original item and its properties survive. Repeat transfer to a non-Smith.
- Acquire Sea Dragon before Spawn, then try the reverse. Check only the approved Dragon lineage. Test Hunter before each lich provider and the reverse. Check Rōnin faction conflicts separately from identity membership.
- Without Dedicated Human, qualify for Unlimited only as a solo human Classic Monk. With it, take Smith or Scholar before or after Unlimited. The only permitted triple requires all three while still Classic. Try adding the second companion later and leaving and rejoining Monk without that original receipt. Both must fail. Try missing mastery, other professions, forced forms and a fourth identity.
- Turn Dedicated Human off after the triple, relog and restore it. Unlimited stays active while both companions suspend with all ranks and receipts intact. Verify with each possible third enrollee. Repeat the ordinary third-profession test without Unlimited.
- Test Hunter with a missing Darkness effect, with an incompatible second profession and with a successful catalyst rite. Failure keeps Hunter, purchases, item and MXP. Success consumes one shard and replaces Hunter with Spawn, releasing Hunter points and clearing its active skills. Keep Beastfriend if present. Direct Hunter + Spawn enrollment must fail.
- Classic Monk can take a single Dragon form before mastery. To add a lineage, earn all 125 ranks **before** first taking the body and retain mastery. Test 124 then 125, same-species refresh, relog and 125 then acquisition. A save without that evidence can cure and reacquire the original species after mastery. Check the usual lineage and pair mastery costs before consuming a heart.
- Try every order of Beastfriend, Gilded and either or both lichdoms. Cure and restore either provider. Beastfriend stays active, including on Piglich. The Scholar exception below is unchanged.
- Rōnin defaults to the village side of raids. Villagers, wandering traders and iron golems are allies. Pillagers, vindicators, evokers and ravagers are enemies. Witches outside raids have no assumed allegiance. Gilded also inherits the piglin allies tag. Verify signed allied penalties, Hunter reward veto, enemy credit and a neutral control. Add a conflicting piglin to the enemy tag in a test datapack, verify both acquisition orders fail, then remove that override.
- Establish Gilded and both lichdoms, then add Scholar last. Cure either lichdom and inspect the same tick and the next tick. Piglich must remain active. Scholar must stay visible, grey even at maximum rank, and give a restoration hint. Check purchases, powers and XP are blocked while dormant. Restore the missing lichdom lawfully. Compare ranks and receipts against the original state without paying for Scholar again. A fresh Piglich must be denied Scholar.
- Verify the base Pixie gold armor permission and its intersection with a second Path. Check the specific Tinkerhellion exception independently. Confirm restricted equipment never grants unrelated actions.

## Sparse spellbook recovery (#231)

The TMM integration pins at `0abdb302748e7910e20c78a0329fac29e263d965` were checked against the downloaded JAR hashes. Corail Tombstone 9.5.6 iterates from the last slot toward zero in `CompatibilityCurio.autoEquip`. Its per-handler method receives a stack and handler with no original slot index. Curios 9.6.1 excludes inactive slots in the two-argument `findCurio`. Iron's 3.16.4 rebuilds its server selection for a cast but caches its client manager. Its generic Curios pass skips all spellbooks. This establishes the placement behavior and a possible stale client selection. It does not establish the cause of the reported casting failure in a live game.

Progression preserves actual indexed identities, gives the first available book priority over other Curio implements when the primary is missing and refreshes native client selection after local stack, active state, capacity or full inventory sync. No stack write, slot grant or new cast path is involved. Changes to Corail's restore ordering belong with the shared compatibility owner.

For gameplay acceptance, use a disposable player with one, two and three legal slots. Compare normal equip, empty primary, inactive secondaries, a lone last book, duplicate spells at different tiers, other casting implements and multiple distinct books. Die and recover with Keep Inventory disabled, then repeat with it enabled. Record active slot counts, indexed stacks, selected spell, tier, exact highlighted book, mana debit and cooldown. Repeat after respec, relog, dimension travel and with another player nearby. Check that removing the only book invalidates its selection and does not move, duplicate or delete any stack.

## Forge rites

Each of the three new paths has 100 purchasable ranks. The innate body and deed rewards spend none. Start after Newbie graduation.

| Path | Enrollment | First comparison |
|---|---|---|
| Dwarf | Crouch and offer a golden apple to the bedrock underfoot in the lowest five layers. | Try the same rite mounted and one layer too high. Compare stone movement, ore extraction with and without Silk Touch, and incoming damage with depth. |
| Golem | Remove armor and use one Ancient Motive Core from Embers. Crafting an Ancient Codex takes a separate core. | Try an occupied armor slot, canceled use and incompatible identities. Only success consumes one core. |
| Smith | Craft an anvil and an iron hoe. Personally craft and reforge all four iron armor pieces, sword, pickaxe, axe and shovel to Apotheosis Uncommon or better. Crouch and offer one iron ingot to an anvil. | Compare a new craft, shift-clicking with full inventory, a failed take, repair, transfer to another player, and an ordinary crafter. |

For Golem, hold a valid armor piece and run `/forgepath install`. Run `/forgepath remove chest` to remove chest plating. Each operation takes 200 server ticks. Take damage before completion and verify cancellation leaves one unchanged item in its original location. Check Binding, changes to held items and a second fitting. Confirm installed plating survives death with keep inventory off, cannot simultaneously enter a grave, and returns once on voluntary departure. Use `/forgepath repair` with an iron ingot. Test a Mending chest piece, another damaged item and an orb of known value. Gear receives Mending first. Only the remaining XP pays for missing health. Repeat at full health.

## Enrollment and Comparative Magic

- On a narrow screen inspect Wizard → Path Rites. A new graduate should see 21 unjoined specialists in the directory. Verify that selecting, scrolling and closing it never grants a Path or marks an offering complete. Compare Smith work, Scholar brushings, First Light, a night’s kills and Rōnin turn-ins before and after a drink or a gear reset. Remove each native mod in turn and check that a missing route is never offered as available. Verify the active carousel still lists only joined Paths. Replay a stale enrollment request and try a non-operator enrollment command. Neither can join a Path. Repeat each rite while blocked by another Path, while a Newbie, on cancellation and after a successful join. Only a fresh accepted offering may cost an item. Repeat after reconnect and death.
- **Dwarf** — compare eating with a crouching offer. Test the block underfoot at floor +4, a neighboring block, floor +5, roof bedrock, a mounted player and a jump. Only the first crouching offer on your actual floor qualifies.
- **Smith** — personally craft the anvil and iron hoe. For all eight other iron items compare a preview, failed shift-transfer, donated gear, Common and a paid Uncommon reforge. Only the last successful upgrade on personally crafted gear qualifies. Check all result slots and an absent provider. Crouch and offer an ingot to any anvil. Check the one-ingot debit and retained tools.
- **Scholar** — get Local Brewery, Enchanter and 15 personal excavations. Try an unsigned book, another player's Thesis, a copy, a differently titled original and an occupied lectern. Only placing your own signed original Thesis on an empty lectern completes the rite. Retrieve the same book afterwards.
- **Hearthkeeper** — make bread and mushroom stew, then set your own cake next to a lit campfire. Crouch and ring a bell eight blocks away. Compare nine blocks, a different dimension, unlit fire, a traded cake, an ordinary ring and redstone.
- **Beastfriend** — try a poppy before and after personally healing a companion or traveling 500 blocks together. Compare standing, a different pet and a different owner. Old saves without a pet-specific receipt retain their existing qualification with an owned companion.
- **Bare Zerker** — crouch-use blue dye looking into the air after five qualifying hostile kills in one night. Compare four kills, dawn, armor, shield, a spell, a block target and standing. Confirm the first successful paint both enrolls and applies woad. An active member can refresh normally.
- **Rōnin** — an eligible tenth contract still enrolls immediately. If blocked, remove the conflict and visit a bounty board in trial gear to exercise the saved oath.
- Complete ten qualifying bounty redemptions with drinks between. Confirm automatic Rōnin enrollment on the tenth, then repeat with broken armor conditions or a duplicate. Verify each native transformation on first success, declined attempt, level change, cure, restoration and relog. Check original ranks and balances. A canceled attempt must leave the Path unchanged.
- Scholar has 95 paid ranks and five Comparative Magic deeds. Take Marginalia III and Expanded Catalogue I. Finish verified rituals from five different mods. Repeat one provider, fail a ritual and try another player's ritual. Each new provider grants one permanent Potency rank. Compare a capped personal spell and a finite potion before and after a discovery and after 60 seconds. The old potion window must be gone. Test a save with prior purchases and verify those ranks count once.
- A server TOML overrides the bundled Path of the same ID. Check for older overrides before comparing the bundled results.

## Ideaspace

Use a native PsiTweaks Ideaspace program with two owners. Store 256, 512, 1,024 and 2,048 distinct types, checking effective limits of 512, 1,024, 2,048 and 4,096 respectively. The four free Wizard deeds use committed changes. A screen read, a simulated insertion or more items of the same type must give no extra rank. Test an offline owner's connector at different ranks before and after restart. Check owners never share a limit, a higher configured limit is preserved, and losing entitlement limits new insertions without deleting stored items or blocking withdrawal. Bulk counts, fluids, energy and the native Psi unlock remain independent.
