# Hunter brewing and migration (#247)

Use an ordinary stand result or bottle a regular, splash or lingering potion from Iron’s Alchemist Cauldron, then put the bottle and Bio-Mutagen in a stand. A traded or looted matching bottle works too. The server checks the registered potion or exact custom result both at conversion and consumption. It evaluates each effect separately and counts the original positive duration at its potency. Infinite, instant and denied effects earn no credit.

The [verified 3.16.4 cauldron](https://github.com/Tyr-Development/Tyr-Progression/issues/247) uses the same typed potion mixes, spends one reagent and preserves fluid volume. Each glass bottle draws 250 mB. The fluid keeps potion contents and bottle form but cannot preserve the distinct Mutagenic Brew item. Bio-Mutagen is a NeoForge brewing recipe, not a typed fluid mix. No cauldron injection or fluid provenance shortcut is needed. Ink, standalone elixirs and instant mana are ineligible.

## Pack configuration

- Use `hunter_mutations.effect_blacklist` for exact IDs in any namespace. The legacy `vanilla_effect_blacklist` accepts Minecraft IDs only. Supply exactly one list. Existing exclusions including `tombstone:ghostly_shape` still apply.
- Omit `modded_effect_whitelist` for default admission. An explicit old list still limits modded effects, including an empty list. Denial always wins.
- To add pack exclusions across Paths, supply a normal mob effect tag at `data/tyr_progression/tags/mob_effect/hunter_mutation_blacklist.json`. Tag IDs are folded into the reload snapshot. They never remove existing denials.
- Removing a recipe stops new conversion and credit from that source. Denying the effect also suspends earned powers and exhaustion without deleting progress. Temporary potions stay native. Check effects with provider-specific lifecycle hooks before relying on them.

## Checks on a matched server

At startup and after a successful global reload inspect the sorted Hunter brewing log for allowed and excluded results. Remove and restore the only mix for a potion without reconnecting. Test old bottles, custom extra effects, mixed recipes, a cancelled conversion and a disabled cauldron. Compare 250, 500 and 1,000 mB batches with native stand controls and verify actual consumption, remainders and XP.

Apothic Attributes 2.11.0 Knowledge I lasts 2,400 ticks, extended I 4,800 and strong IV 1,200. At 720,000 ticks these take 300, 150 and 600 doses. Compare temporary and permanent XP multipliers on blocks and mobs. Check the TMM tag excludes permanent Flying only. Relog and retest with two players, including a saved mutation, its 0.0005 exhaustion per tick and subsequent policy restoration.
