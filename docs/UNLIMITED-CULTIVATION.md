# Unlimited Monk playtest

After Classic graduation, open Monk and choose an Unlimited discipline. Each skill shows the next deed or sacrifice. For an offering, hold the exact stack or enchanted book in the main hand and choose **Sacrifice**. Each book unlocks one step and consumes the entire book, including any other enchantments. A stale click cannot buy the following rank. The server checks the held item and current objective again.

Unlimited requires Apotheosis. Native realm advancements gate practice. Frontier also opens the individual mod disciplines. The five offerings cost five matching salvage items apiece. The first four replace only the equipment criterion in packs with the Monk advancement alternatives. The player still needs Newbie graduation, an Invader, the Wither and the Ender Dragon respectively. Mythic is a milestone within Pinnacle.

## What to try

- Practice combat, movement, mining and survival across 51 skills and 710 rank positions, including alternative elemental techniques. Select a technique to activate it. Prior purchased ranks count toward the corresponding training without a second payment.
- Offer books in Apothic Enchanting. Compare Boon of the Earth V on stone and both area Palms with a real tool. Compare Stable Footing I on land, airborne and underwater with Aqua Affinity on and off. Compare Scavenger III with the same sword enchantment. Switch Knowledge of the Ages III off and on and check mob drops, vanilla XP and Greater Reaping Palm.
- Select Intrinsic Staff after offering a Hexcasting staff. While unarmored, use an empty main hand in air. Check targeting with an off-hand item, mishaps, sneak clearing, Enlightenment and overcasting. Offer a partially full Phial and verify capacity and charge through reconnect and death. A larger Phial replaces both. Recharge from dropped Media without a rechargeable held item. Offer a Cypher, Trinket and Artifact for Recurrent Patterns.
- In Ars Nouveau, finish one matching armor set to open four thread slots. Expand to twelve and upgrade each twice. Exercise the twelve supported threads alongside native armor to check equipment restrictions. Check that competing equipment foundations use the highest contribution per attribute.
- Try the individual disciplines for Botania, Mahou Tsukai, Occultism, EvilCraft, Iron’s Spells, Primal Magick, Malum, Neo Vitae, Eidolon, Goety, Astral Sorcery, Hexerei, Witchery, Forbidden & Arcanus, Theurgy, Roots Classic and Psi. Availability follows installed mods and supported native versions. Compare a fresh character with a previous save and a client connecting to a dedicated server.

## Configuration and limits

The bundled config/tyr_progression/paths/monk.toml selects cultivation modules under config/tyr_progression/cultivation. A server with a custom Monk TOML must include the cultivation list to opt into these rules. Individual JSON files there override bundled modules. Keep realms and practice enabled. The datapack retains its original effect templates for assembly.

For playtesting, inherited magic bonuses use 80% of the old per-rank values. Grand Master of Flowers requires four completed major disciplines among Mahou, Ars core, Iron’s, Malum and Goety. With fewer than four installed, complete all available groups and reach Pinnacle. These defaults need balance review.

The disciplines cover specific abilities. Open work includes permanent Curio slot costs and the Scrying Lens, Mahou Power Consolidation, Botania personal mana storage, additional intrinsic casting implements, advanced Psi CAD profiles, extra Ars threads and component-specific Neo Vitae tome offerings. Test native effect ordering and actual progression in the pack before accepting gameplay parity.

See [Progression #159](https://github.com/Tyr-Development/Tyr-Progression/issues/159) and the [discipline survey](https://github.com/Tyr-Development/Too-Much-Magic-Modpack/issues/721).

### Aquatic Attunement (TMM #404)

With Aquamirae 7.2.13, two independent, unarmored toggles earn ranks at Flowing Water I, V, X, XV and XX. The `requires_deed` field in a cultivation offer adds a strict prerequisite before that counter can start. Each Fury rank requires another 1, 2, 3, 4 or 5 unarmed kills against the native Fury tag. Each Resilience rank requires surviving another 2, 4, 6, 8 or 10 damaging attacks from native Resilience-tagged opponents. Zero damage, friendly or tamed attackers, players and lethal hits do not count. These numbers are tunable in `aquamirae.json`.

The verified 7.2.13 archive (SHA-1 `9ecfe49fcdc9266d4e2d3c6a05b7374ebc5f6f45`) registers both attributes at base/minimum 1, maximum 2. Native effects use +0.1 multiplied base per level. Each toggle follows that scale. Sea Dragon form supplies V once, giving 1.5 on a clean character, independent of purchases. Switching out restores the active Monk contributions. Ordinary seafood or glyph modifiers stack through Aquamirae's native cap. Both combat tags reference `#aquamirae:ice_maze_creatures`. No player tag, combat formula, water condition or difficulty override is added.

The JAR defaults to `BALANCED`. Check the generated server difficulty separately before testing full-strength behavior. Compare a tagged creature and an untagged control, dry and wet, at baseline, with food, toggles, Sea Dragon, and combined effects. Repeat after leaving form, toggling off, relog and death. Confirm base preservation, no duplicate modifiers, and zero benefit against ordinary players.
