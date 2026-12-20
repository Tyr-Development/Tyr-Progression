# Scholar authoring pilot

This opt-in slice exercises 15 of the approved 100 paid ranks and one of four free discoveries. The pilot checks both required advancements at enrollment. The two excavations, remaining skills and fieldwork MXP are still pending. See [Scholar's full entry requirements](https://github.com/Tyr-Development/Tyr-Progression/blob/9229f992b119d77ced22fa216687e10895d7b0b5/design/skill-trees-2026-12-19/Professions.md#scholar). Existing Paths keep their current data and save IDs.

| Part | Owner and responsibility |
|---|---|
| [scholar.toml](../src/main/resources/config/tyr_progression/paths/scholar.toml) | The server selects abilities, local names, lanes, levels, minimum ranks, challenges, entry conditions and exclusions. |
| [skill_catalog.json](../src/main/resources/data/tyr_progression/tyr_progression/skill_catalog.json) | The datapack supplies reusable skill names, descriptions, effects, challenge criteria and entry conditions. A higher priority copy currently replaces the whole file. |
| Tyr Progression JAR | The reload listener resolves references and hands the result to the existing validator, purchase gates, ledger and effect handlers. The server reports timed effect expiration only for configured targets. No Java logic checks for Scholar. |

## Entry checks

The Scholar template selects **Local Brewery** (`minecraft:nether/brew_potion`) and **Enchanter** (`minecraft:story/enchant_item`). The server checks all selected conditions when a player joins. Existing advancement progress counts in either order. Revoking one after joining does not disable owned skills. Rejoining requires both again. These checks award no MXP.

## Try it in a disposable test instance

1. Copy the template from the JAR to the instance's external `config/tyr_progression/paths/scholar.toml`. The directory is shared across worlds in that instance. Leaving it absent keeps the pilot off. If using the earlier template, add the new `entry_conditions` line before the skill tables. The server leaves existing operator files untouched.
2. Start or reload the server. As a graduated survival operator with no other specialist Path, run `/tyrprogress admin join tyr_progression:scholar`. Check that neither advancement alone permits joining and that both together do. Try the other order on a fresh character. Use a build that includes [the shared MXP fix](https://github.com/Tyr-Development/Tyr-Progression/pull/167). Start with some free points and partial progress toward the next level. Check that both rejected and successful joins preserve the full MXP total and free points. Earlier builds can clear unallocated MXP on entry.
3. Buy one Soft Shoes rank and check that Low Profile is still locked. Buy rank two and check the unlock. Each Soft Shoes rank adds 0.06 to sneaking speed. Each Low Profile rank removes 8% of native initial detection range while crouched for the existing `monk_training_hostiles` tag. Lucky Find adds one Luck per rank where native loot reads Luck. Buying ranks should allocate points without changing MXP.
4. Survive Darkness until it times out. Eyes Adjusted should grant immunity for free. Check removal before expiry and expiry of another effect separately. The event proves expiration while alive. It cannot distinguish a natural encounter from command-applied Darkness or prove when the exposure began.
5. Reload with an unknown ability and check the prior configuration stays active. Restore the valid file. Keep local IDs stable across edits because the ledger uses the Path and local name together.

## Before enabling additional Paths

- Give each first discovery a stable identity for each player. Reuse existing MXP routing for one award per action. Test reopening a Lootr chest, two players opening the same chest, repeat structure types by dimension, and brush recovery versus chest discovery. Read actual enchanting cost after payment.
- Reuse the shared night-vision toggle for Scholar. Other runtime-defined activations can use the existing skill menu keybindings. Only native Controls entries depend on the build-time catalog.
- Apply acquisition order and the intersection of restrictions to the whole active set. The pilot excludes the six bundled specialists and retains Core. Pairwise exclusions alone cannot express every approved combination.
- Track successful brush completions before enrollment. One player must fully brush two distinct structures with at least three original suspicious blocks each. Keep completed sites credited if either advancement is still missing. Recheck qualification when the last requirement is met. Exercise mixed sand and gravel, lost blocks before first contact, shared digs, multi-chunk sites and reloads. A count of remaining blocks cannot establish a clean excavation. This pilot still uses operator enrollment.
- Resolve natural Darkness provenance for Eyes Adjusted.
