# Tyr Progression · Skill trees

**Design review · 19 December 2026 · [Progression #1](https://github.com/Tyr-Development/Tyr-Progression/issues/1)**

This guide covers seven professions, fourteen base transformations, Core and the two lifecycle states. The existing tree reference preserves current effects where there is already a complete allocation. Proposed ranks, deeds, rites, XP and balance are for playtest review. Nothing here activates a Path or changes a save.

| Profession | Transformation | Shared or advanced |
|---|---|---|
| [Scholar](Professions.md#scholar) | [Dryad](Forms.md#dryad) | [Newbie, Normie and Core](Existing.md#core) |
| [Hearthkeeper](Professions.md#hearthkeeper) | [Hearth Fae](Forms.md#hearth-fae) | [Dragon ascensions](Forms.md#dragon-ascensions) |
| [Beastfriend](Professions.md#beastfriend) | [Pixie](Forms.md#pixie) | [Archlich](Existing.md#lich) |
| [Rōnin](Professions.md#rōnin) | [Sapient Slime](Forms.md#sapient-slime) | [Unlimited Monk](Monk.md#unlimited-monk) |
| [Bare Zerker](Professions.md#bare-zerker) | [Spawn](Forms.md#spawn) | [Gilded and Sovereign](Existing.md#gilded) |
| [Hunter](Existing.md#hunter) | [Vampire](Forms.md#vampire) and [Werewolf](Forms.md#werewolf) | [Sexy Demon](Existing.md#sexy-demon) |
| [Classic Monk](Monk.md#classic-monk) | [Cave, Sea and Forest Dragon](Existing.md#dragon) | [JAWR and Goety Lich](Existing.md#lich) |

The columns are navigation only. Sharing a row says nothing about compatibility.

## Reading a tree

- **Levels** counts all ranks in a node. Each paid rank costs one point and requires the previous rank. **—** means enrollment alone. A name followed by a number means at least that level. A deed or a family name requires that free unlock. A plus between prerequisites requires both. Conditions in the effect govern use, even if a hybrid cannot currently benefit.
- In the proposals, each stated increment applies **per level**, additively against the original value, unless a sequence or different rule is given. An arrow shows the final result. Example · Steady Brush III adds 90% progress per stroke. That already satisfies the rank requirement for Treasure in the Sands. A purchase never grants the actual relic.
- HP means health points. Two HP make one heart. Times are in seconds unless marked. **pp** means percentage points. A base 10% chance plus 10 pp becomes 20%. A +20% change to that same base makes it 12%. Keep fractional progress until a whole unit is earned. Respect native caps and minimum payments. Effects never pay for their own activation.
- Free physiology, challenges and choices cost zero, each with one unlock unless stages are shown. A deed must be achievable without its reward. Unless stated otherwise, deeds count personal actions after enrollment. Trial access permits the attempt, never permanent use. All proposed MXP values feed the shared ledger before normal growth. No new action pays twice for the same achievement. No tree pays for simply enrolling. No credit for previews, repeated delivery of one event, idle ticks or your own generated loot.
- New positive percentage bonuses use the [owner’s balance rule](https://github.com/Tyr-Development/Tyr-Progression/issues/1#issuecomment-7446525127). Each rank adds at least 20% of its reference, normally reaching +100%, +150%, +200% or +250%. Damage reductions, odds, durations, fixed units, Growth and existing ranks have their own explicit scales. Different bonuses to the same underlying stat add from its base unless native rules specify otherwise. Distinct reductions apply to remaining damage. Repeated timed effects refresh instead of stacking unless explicitly stated.
- One legal build is the budget unit. Unselected routes do not grant extra ranks. For a free respec, refund dependent purchases before removing their prerequisite. Ordinary respec cannot change native form or bypass a rite. Current choices and challenge credit persist through relog.

## Mastery check

| Path | Compatible ranks | How to count |
|---|---:|---|
| Newbie / Normie | 0 | Lifecycle only |
| Core | 100 | Separate from specialization slots |
| Scholar, Hearthkeeper, Beastfriend, Rōnin, Dryad, Pixie, Hearth Fae, Vampire, Werewolf | 100 each | Four groups of 25 |
| Bare Zerker | 100 | 30 + 25 + 25 + 20 |
| Hunter | 100 | 62 shared + one style of 8 + one prey of 30 |
| Spawn | 100 | 50 trunk + 20 major + 30 minor. 210 listed ranks, 1,568 distinct organ sets |
| Sapient Slime | 100 | 35 body + 35 colony + one family of 30 |
| Sexy Demon | 100 | 35 biology + 35 charisma + 30 magic |
| Gilded | 101 | 100 ordinary + Sovereign |
| Lich | 100 or 200 | One common tree + 100 only with both native lichdoms |
| Dragon | 100 / 175 / 300 | 50 foundation + 50 per species + 25 per pair + 25 for all three |
| Monk | 125 Classic | Practice target. Unlimited has a separate current schedule and a proposed installed-module model |

## Combination rules

Use the [whole-set and acquisition-order decisions](https://github.com/Tyr-Development/Too-Much-Magic-Modpack/issues/916) for each transition. Named combinations use their constituent trees. No extra point pools for Abomination, Dracolich, Tinkerhellion, Fairy Queen or other nicknames. The Dragon pair branches and Archlich extension belong to their existing trees.

- Apply the intersection of permissions, then explicit exceptions. Magical foods and alcoholic beverages are universally permitted by physiology. Separate item requirements stand. Learned fire immunity cancels covered Dryad fire vulnerability. An empty dragon claw can qualify as a fist, a weapon or breath cannot.
- Confirm the path into a combination as well as the result. Examples include Hunter before single Lich, Sea Dragon before Spawn, Gold Fairy before Bare Zerker, and Scholar last on Gilded Archlich. Only Tinkerhellion adds the Pixie golden weapon exception. Unlimited excludes every other specialization in both directions. Core is independent. [Dedicated Human](Existing.md#dedicated-human) is a free choice for three compatible professions. It blocks transformations, including Unlimited Monk. Switching it off or being forcibly transformed suspends the third profession without leaving it.
- If a cure breaks eligibility, preserve the tree greyed out, its ranks and receipts intact, with a restoration instruction. Disable purchases and effects until valid again. One death has one resolution. Keep Dragon’s native passive before a single Lich rescue and the [typed Archlich order](../ARCHLICH-DEATH-KNOWS-NO-BORDERS-2026-12-06.md) for two lichdoms.
- First-party forms retain a standalone route. External systems apply only to verified eligible actions. Native transformations still need their own providers. No player gets another mod’s mechanics simply because an action has a similar name.

## Decisions most worth testing

1. **Is splitting worth the lost health?** Test 80 → 17 HP, pet healing and rejoining. Compare deliberate recovery against keeping the children as fighters. Closed lines make consumption valuable.
2. **Do Spawn choices matter?** Two major and three minor organs give a complete build. A costly remolt lets a player correct a bad fit without a mid-fight loadout menu.
3. **Can a household progress without fighting?** Have one player cook, another eat a stored portion and a third heal an undead servant. Check the maker’s benefit survives a handoff and the pet receives care exactly once.
4. **Does a hybrid keep its weaknesses?** Test Dryad before and after Fire Discipline, Gilded with three versus four Piercings, and Bare Zerker at pre-hit Fury 50 versus 51.
5. **Provider limits.** Compare Woad with actual Sentient Armor costs and protections, Treasure in the Sands with its native roll, and Hearth Fae travel with the installed home settings. Numbers and fallbacks here are proposals. No native parity or gameplay result is claimed.

## Decision trail

The existing allocations are pinned in each reference. The historical [first pass](../tree-drafts/REMAINING-PATHS-100PT-FIRST-PASS.md) informs the three revised combat trees. Later owner decisions take priority. The relevant design records are [the four forms and Armor Absorption](https://github.com/Tyr-Development/Too-Much-Magic-Modpack/issues/415), [the domestic Paths](https://github.com/Tyr-Development/Too-Much-Magic-Modpack/issues/822), [Scholar](https://github.com/Tyr-Development/Too-Much-Magic-Modpack/issues/860), [Rōnin](https://github.com/Tyr-Development/Too-Much-Magic-Modpack/issues/932), [Bare Zerker](https://github.com/Tyr-Development/Too-Much-Magic-Modpack/issues/454), [Barbell Piercing](https://github.com/Tyr-Development/Tyr-Progression/issues/138), [Dragon evolution](../tree-drafts/dragon-v2-runtime-candidates/README.md) and [Monk](https://github.com/Tyr-Development/Too-Much-Magic-Modpack/issues/721). No schedule, implementation assignment or distribution decision follows from this proposal.
