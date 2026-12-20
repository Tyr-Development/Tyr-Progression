# Scholar authoring pilot

This opt-in slice exercises 15 of the approved 100 paid ranks and one of four free discoveries. The remaining skills, fieldwork MXP and entry requirement are specified in [the skill trees](https://github.com/Tyr-Development/Tyr-Progression/pull/157). Existing Paths keep their current data and save IDs.

| Part | Owner and responsibility |
|---|---|
| [scholar.toml](../src/main/resources/config/tyr_progression/paths/scholar.toml) | The server selects abilities, local names, lanes, levels, minimum ranks, challenges and exclusions. |
| [skill_catalog.json](../src/main/resources/data/tyr_progression/tyr_progression/skill_catalog.json) | The datapack supplies reusable skill names, descriptions, effects and challenge criteria. A higher priority copy currently replaces the whole file. |
| Tyr Progression JAR | The reload listener resolves references and hands the result to the existing validator, purchase gates, ledger and effect handlers. The server reports timed effect expiration only for configured targets. No Java logic checks for Scholar. |

## Try it in a disposable test instance

1. Copy the template from the JAR to the instance's external `config/tyr_progression/paths/scholar.toml`. The directory is shared across worlds in that instance. Leaving it absent keeps the pilot off.
2. Start or reload the server. As a graduated survival operator with no other specialist Path, run `/tyrprogress admin join tyr_progression:scholar`. Joining a specialist forfeits unallocated MXP under the default economy. Earn test points after joining.
3. Buy one Soft Shoes rank and check that Low Profile is still locked. Buy rank two and check the unlock. Each Soft Shoes rank adds 0.06 to sneaking speed. Each Low Profile rank removes 8% of native initial detection range while crouched for the existing `monk_training_hostiles` tag. Lucky Find adds one Luck per rank where native loot reads Luck.
4. Survive Darkness until it times out. Eyes Adjusted should grant immunity for free. Check removal before expiry and expiry of another effect separately. The event proves expiration while alive. It cannot distinguish a natural encounter from command-applied Darkness or prove when the exposure began.
5. Reload with an unknown ability and check the prior configuration stays active. Restore the valid file. Keep local IDs stable across edits because the ledger uses the Path and local name together.

## Before enabling additional Paths

- Give each first discovery a stable identity for each player. Reuse existing MXP routing for one award per action. Test reopening a Lootr chest, two players opening the same chest, repeat structure types by dimension, and brush recovery versus chest discovery. Read actual enchanting cost after payment.
- Reuse the shared night-vision toggle for Scholar. Other runtime-defined activations can use the existing skill menu keybindings. Only native Controls entries depend on the build-time catalog.
- Apply acquisition order and the intersection of restrictions to the whole active set. The pilot excludes the six bundled specialists and retains Core. Pairwise exclusions alone cannot express every approved combination.
- Track successful brush completions before enrollment. [Scholar entry](https://github.com/Tyr-Development/Tyr-Progression/blob/e0780efcbaba66daaf19513bc4734274ada82404/design/skill-trees-2026-12-19/Professions.md#scholar) requires one player to clear two distinct structures with at least three original suspicious blocks each. Exercise mixed sand and gravel, lost blocks before first contact, shared digs, multi-chunk sites and reloads. A count of remaining blocks cannot establish a clean excavation. This pilot still uses operator enrollment.
- Resolve natural Darkness provenance for Eyes Adjusted.
