# Changelog

## 0.1.13-dev — Second Light, Field Notes and Unlimited cultivation

- Complete Classic Monk with Second Light. Once qualified, crouch motionless on a mountain summit at sunrise for 10 seconds. Existing Unlimited characters keep their progress. The Dedicated Human companion rules from 0.1.12-dev still apply.
- Train barehand harvest access beyond Diamond through five successful practice breaks in an eligible material family. The new access starts on the next break. Perfect Metabolism and earned Fruit of Grisaia nutrition can work alongside a bound Elixir of Life. Upgrade Botania bands while keeping their purchased slots and stored mana.
- Offer a programmed Thaumaturge wand, infused runic armor, Pastel equipment and Angelsteel gear for native abilities. ProjectE cultivation requires Grand Master of Flowers and personal Philosopher’s Stone progress. Paid recovery and ring powers draw from the player's own transmutation account. Ordinary ProjectE equipment and the separate Matter harvest trials remain available under their existing rules.
- Scholars map discoveries with personal FTB Chunks waypoints. Completed brushing can reveal one unknown site in observed terrain. Visit it to earn discovery credit. Cartographer extends the search and Surveyor shows nearby structure boundaries while holding a map. Toggle the one-time bearing in skills or Controls.
- Toggle Purification to let Darkness expire naturally for Eyes Adjusted. Comparative Magic keeps Marginalia III and the five-provider ritual challenge without the archaeology prerequisite. Practice bars show progress within the current rank. Hunter diagnostics now trace kill eligibility without changing MXP rates.
- Use matching client and server versions with Tyr Library 0.4.0 or later. [Gameplay checks for the next matched build](https://github.com/Tyr-Development/Tyr-Progression/issues/232#issuecomment-8297743302) include old saves, native payments, private waypoints and the open Hunter report.

## 0.1.12-dev — Wizard, Path rites and Unlimited Monk companions

- Graduate automatically into Wizard (existing Core identity). Return investments in retired non-caster skills without removing other progress; gain Crystal Thrift and Clockwork Reprise where the required providers are installed. Open Wizard → Path Rites to see survival initiation requirements, progress, conflicts and native route availability. Improved rejection and Rōnin feedback.
- With Dedicated Human and an actual human form, Unlimited Monk can retain up to two allowed companion professions already selected during Classic Monk. A single companion can be selected before or after graduation. Defaults: Scholar, Smith, Hunter, Beastfriend and Hearthkeeper; all ten valid pairs work when earned before graduation. Existing Smith + Scholar evidence remains valid. Server datapacks can override the [companion whitelist](docs/PATH-ADMISSION-QA.md); existing ineligible companions pause rather than lose progress.
- Keep repeatable Path actions out of permanent MXP first-action history; recover matching legacy receipts and preserve genuine first-action awards without changing the XP curve.
- Normalize supported Mahou exchange results and Fae food comparisons for shared iron, gold and quartz powders while preserving native diamond, emerald, Ender and Eye powders.
- Intended for paired client/server testing. Install Tyr Library 0.4.0 or later on both sides. Source and native packaging checks do not establish gameplay acceptance; verify the [Path admission checks](docs/PATH-ADMISSION-QA.md) and the matched TMM providers.

## 0.1.11-dev — Hunter brewing, Monk training and player attribution

- Learn the Dwarf, Smith, Scholar, Hearthkeeper, Beastfriend and Bare Zerker rites from Core → Path Rites. Perform them in survival. Rōnin can recover a completed, blocked oath at a bounty board.
- Hunters can use non-instant effects from registered brewing recipes across mods. Bottle eligible Iron’s cauldron potions before adding Bio-Mutagen in a stand. [Blacklist and reload behavior](docs/HUNTER-BREWING.md).
- Train internal relics in the Relics interface and learn seven additional Unlimited book techniques. Soul-Shattering Palm tracks collected combat spirits. Reaping Palm recognizes eligible unarmed spell kills.
- See partial progress for Fortunate Hands and other multi-part challenges on the purple rank bar. Match client and server versions for the updated display.
- Install Tyr Library 0.4.0 or later on both sides. It now identifies the caster for Drain Life. Use the matching Trader’s Vengeance update for shared attribution.

## 0.1.10-dev — Path combinations, initiation and personal magic

- Add Dwarf, Golem and Smith, including the approved pairs and triples. Eat a golden apple on bottom bedrock for Dwarf or use an Ancient Motive Core without armor for Golem.
- Open Core → Join Path to review profession requirements and confirm enrollment. Smith requires ten personal crafts and eight Uncommon or better reforges. The anvil and iron hoe need no upgrade. Native transformations and a completed Rōnin oath enroll directly.
- With Dedicated Human, combine Unlimited with Smith or Scholar. To keep both, join both before finishing Classic Monk. Switching Dedicated Human off pauses the companion professions.
- Earn permanent Comparative Magic potency through rituals from five distinct mods. Existing paid ranks count toward the five until refunded. Earned ritual ranks survive refunds. The old timed discovery bonus no longer applies.
- Browse Unlimited disciplines, track challenges and use earned casting abilities. Expand provider coverage, restore loaded Mystic Code use and fix spellbook recovery, Reaping Palm, Hunter replacement, Dragon order and Beastfriend combinations. Some provider fixes need matching Utilities support.
- Test the [gameplay checks](docs/PATH-ADMISSION-QA.md) on the paired client and server before treating this development build as gameplay-verified.

## 0.1.9-dev — Progression lookup performance

- Skip unrelated potion checks, including Pastel Calming when no Path or mutation grants it. Resolve only matching permanent grants and keep the strongest eligible effect (#228).
- Reuse each player's earned ranks and effect candidates across gameplay queries. Keep challenge counters current and check toggles, transformations, equipment and action conditions live (#228).
- Keep the Jade ProjectE tooltip filter out of dedicated-server class verification (#223, #224).
- Same-save performance and gameplay verification at simulation distance 12 remain open under #228.

## 0.1.8-dev — Progression tick cleanup and weapon bonuses

- Refresh training weight when armor changes or the player’s eligibility changes. Reduce repeated work for companion bonuses, permanent buffs, timed enrollment and challenge HUD updates (#220, #221).
- Refresh conditional attributes when swapping weapons directly (#217, #218).
- Show the active Path damage bonus on hovered weapons, including qualifying gold tools (#216, #219).

## 0.1.7-dev — Tyr Library compatibility and Lone Druid

- Malum’s Pact of the Lone Druid ignores qualifying clothing, including weighted training outfits, for every wearer. Real armor and disallowed gear still count toward coverage (#214).
- Improve Wall Climbing at ledges, keep Blindness Ordeal steady through lag, and prevent soul fire contact from bypassing Fire Discipline (#209–211).
- Check both permanent tooltip milestones in one inventory pass (#213).
- Accept Tyr Library 0.2.1 or later on both sides. Builds and tests still use the verified 0.2.1 JAR.
- Respect actual hostility for Flying Kick bystanders and Beyond Sight (#206). Credit verified Mahou Drain Life practitioners in combat and kill hooks (#207).

## 0.1.6-dev — next TMM test build

- Resonant Palm follows corner-connected ore. Shattering Palm accepts harder eligible blocks and charges their actual hardness. Verified unclassified hostile kills earn one general kill and one third per style. Includes integrated Monk challenge, mining, combat, movement and vision fixes.
- Gameplay verification remains pending on the next authorized pack build.

## 0.1.5-dev — authored Paths and challenge progression

- Ship the twelve approved Path trees and their shared progression rules, including Dragon ascensions, cross-Path interactions and data-driven TOML/JSON assembly (PR #170).
- Add challenge-earned Unlimited Monk cultivation with practice, sacrifice and mod-specific disciplines instead of MXP spending (PR #175).
- Include the current transformation, profession, persistence, UI and compatibility work already integrated on `main`, including Dedicated Human and last-open Path handling.
- Preserve immutable Tyr-Library 0.2.1 and the reviewed Minecraft 1.21.1 / NeoForge dependency contract.
- Development release candidate for the upcoming TMM Prism QA build; native gameplay acceptance remains part of that build. No new bundled providers or unidentified third-party material.

## 0.1.4-dev — compatibility patch

- Restore Mahou catalyst exchange by matching the verified native loader version `1.21.1-v1.36.31` (PR #69).
- Require immutable Tyr-Library 0.2.1 to restore specialist admission observations with the reviewed Dragon Survival and Witchery/Forbidden Magic roster.
- Exact dependency, native CI and release verification synchronized; existing product policy and provider pins preserved.
- Development release candidate; TMM runtime QA remains outstanding. No new bundled providers or licensing changes.

Previous releases and provenance: [GitHub releases](https://github.com/heatwaveqc/Tyr-Progression/releases).
