# Scholar authoring pilot

This opt-in slice exercises 15 of the approved 100 paid ranks and one of four free discoveries. The pilot checks both advancements and Field Archaeology at enrollment. The remaining skills and fieldwork MXP are still pending. See [Scholar's full entry requirements](https://github.com/Tyr-Development/Tyr-Progression/blob/e39343bf10c32a0fdd0bf52c8ecbd882e49dfb02/design/skill-trees-2026-12-19/Professions.md#scholar). Existing Paths keep their current data and save IDs.

| Part | Owner and responsibility |
|---|---|
| [scholar.toml](../src/main/resources/config/tyr_progression/paths/scholar.toml) | The server selects abilities, local names, lanes, levels, minimum ranks, challenges, entry conditions and exclusions. |
| [skill_catalog.json](../src/main/resources/data/tyr_progression/tyr_progression/skill_catalog.json) | The datapack supplies reusable skill names, descriptions, effects, challenge criteria and entry conditions. A higher priority copy currently replaces the whole file. |
| Tyr Progression JAR | The reload listener resolves references and hands the result to the existing validator, purchase gates, ledger and effect handlers. The server reports timed effect expiration only for configured targets. No Java logic checks for Scholar. |

## Entry checks

The Scholar template selects **Field Archaeology**, **Local Brewery** (`minecraft:nether/brew_potion`) and **Enchanter** (`minecraft:story/enchant_item`). Field Archaeology is a zero-reward Core milestone. After graduation, personally finish 15 suspicious sand or gravel blocks in any mix. The server counts only a successful final stroke, regardless of loot or location. Losing another block never invalidates prior progress. The server checks all three conditions when a player joins. Existing advancement progress counts in either order. Revoking one after joining does not disable owned skills. Rejoining requires both again. These checks award no MXP.

## Try it in a disposable test instance

1. Copy the template from the JAR to the instance's external `config/tyr_progression/paths/scholar.toml`. The directory is shared across worlds in that instance. Leaving it absent keeps the pilot off. If using the earlier template, refresh the entry conditions, profession flag and compatibility list before the skill tables. The server leaves existing operator files untouched.
2. Start or reload the server. As a graduated survival operator with no other specialist Path, run `/tyrprogress admin join tyr_progression:scholar`. Try both advancements with 14 brushings and only one advancement with 15. Both must fail. Check that all three requirements in any order allow entry. Use a build that includes [the shared MXP fix](https://github.com/Tyr-Development/Tyr-Progression/pull/167). Start with some free points and partial progress toward the next level. Check that both rejected and successful joins preserve the full MXP total and free points. Earlier builds can clear unallocated MXP on entry.
3. Buy one Soft Shoes rank and check that Low Profile is still locked. Buy rank two and check the unlock. Each Soft Shoes rank adds 0.06 to sneaking speed. Each Low Profile rank removes 8% of native initial detection range while crouched for the existing `monk_training_hostiles` tag. Lucky Find adds one Luck per rank where native loot reads Luck. Buying ranks should allocate points without changing MXP.
4. Survive Darkness until it times out. Eyes Adjusted should grant immunity for free. Check removal before expiry and expiry of another effect separately. The event proves expiration while alive. It cannot distinguish a natural encounter from command-applied Darkness or prove when the exposure began.
5. Reload with an unknown ability and check the prior configuration stays active. Restore the valid file. Keep local IDs stable across edits because the ledger uses the Path and local name together.

## Exercise the third profession

Use the shared Core change and this pilot together. Start with Classic Monk and Hunter and qualify for Scholar. Confirm ordinary entry rejects a third profession. Enable Dedicated Human in Core and join Scholar. Allocate a rank and record the point balance. Disable the choice, then check the greyed-out Scholar tree, inactive effects and unchanged allocations. Relog and re-enable the choice. Repeat with a forced native form while the choice stays on, then cure it. In each case the same rank must return without another purchase. Also test a different order with Classic Monk or Hunter last.

## Before enabling additional Paths

- Give each first discovery a stable identity for each player. Reuse existing MXP routing for one award per action. Test reopening a Lootr chest, two players opening the same chest, repeat structure types by dimension, and brush recovery versus chest discovery. Read actual enchanting cost after payment.
- Reuse the shared night-vision toggle for Scholar. Other runtime-defined activations can use the existing skill menu keybindings. Only native Controls entries depend on the build-time catalog.
- Apply acquisition order and the intersection of restrictions to the whole active set. Test the pilot together with the Dedicated Human change. The template allows Hunter and Classic Monk for the third profession test and excludes the other four bundled specialists. Pairwise exclusions alone cannot express every approved combination.
- Exercise mixed sand and gravel, partial strokes, loot unpacking, another player finishing, a fall or explosion, and a relog at 14. Confirm that one eligible finisher gets one credit per completed block. The first stroke can unpack loot and must never count as completion. The hook cannot reconstruct earlier excavations from existing worlds.
- Resolve natural Darkness provenance for Eyes Adjusted.

## Multi-rank training

A skill can select an ordered list of distinct challenge IDs, one per level. Each completed deed adds one rank. Multiple skills can use the same deed. The list alone never forces the order in which players train.

```toml
[[skills]]
id = "iron_palm"
skill_id = "tyr_progression:classic/iron_palm"
ability = "tyr_progression:classic/iron_palm"
lane = "Combat"
levels = 2
challenges = ["tyr_progression:classic/three_fist_finishes", "tyr_progression:classic/ten_fist_finishes"]
```

This shortened example needs matching catalog entries. Use a full milestone object in `challenges` to preserve an existing receipt ID. Its `after` array references other catalog deeds. The loader includes each dependency once. Set `strict_order` to true to reject early progress. Without it, a player can bank progress before qualifying for completion. An explicit `skill_id` keeps the existing skill save key. The original single `challenge` with a criteria array keeps its local receipt. A Path can select `harvest_families` by ID for the existing tool survey. The regression test assembles the seven real Classic combat candidates in isolation. This pilot leaves live Monk progression unchanged.
