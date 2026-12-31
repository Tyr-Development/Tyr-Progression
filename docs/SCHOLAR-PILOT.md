# Path configuration and playtest notes

The [server templates](../src/main/resources/config/tyr_progression/paths) cover 24 Path IDs. A single Dragon tree represents all lineages. One Lich tree handles either lichdom and Archlich. Wizard, Newbie and Normie stay outside the specialist limit. The approved [profession](https://github.com/Tyr-Development/Tyr-Progression/blob/e39343bf10c32a0fdd0bf52c8ecbd882e49dfb02/design/skill-trees-2026-12-19/Professions.md) and [form](https://github.com/Tyr-Development/Tyr-Progression/blob/e39343bf10c32a0fdd0bf52c8ecbd882e49dfb02/design/skill-trees-2026-12-19/Forms.md) tables describe the intended balance.

## Configuration

| Layer | Responsibility |
|---|---|
| `config/tyr_progression/paths/*.toml` | Select abilities, levels, prerequisites, trials, subscriptions and entry conditions. The index lists the built-in defaults. |
| [Shared catalog](../src/main/resources/data/tyr_progression/tyr_progression/skill_catalog.json) and [fragments](../src/main/resources/data/tyr_progression/tyr_progression/skill_catalog) | Define reusable effects, conditions, deeds, profiles and reward values. The highest-priority datapack copy of a particular file wins. Duplicate keys across files reject the reload. |
| Tyr Progression | Observe committed actions, enforce eligibility and acquisition order, apply effects and maintain the existing ledger. |

The JAR includes defaults. To change one Path, copy only its TOML to the instance's external config directory and reload. A local file with the same Path ID overrides that default. The server leaves operator files untouched. **An old Scholar pilot override keeps the small tree.** Back it up and remove that override to use the complete bundled tree. Invalid references leave the previous generation active. Keep the Path, skill and deed IDs stable across changes.

Use `extends_existing = true` to reuse a [direct Path document](../src/main/resources/data/tyr_progression/tyr_progression/paths). The `include_skills` list selects original save IDs before any additional rows. Existing rites, counters, observations and generated harvest families survive this selection. A new skill row can use `requires = { soft_shoes = 2 }` for a minimum rank, or `requires_any` for alternatives. Every paid rank allocates one point on these new trees. Joining and unlocking free deeds preserve MXP. Leaving releases allocated points while retaining the earned total and deed history.

## Dwarf, Golem and Smith

Each of these three trees has ten paid skills of ten ranks each. The entry deed is free. [Admission and recovery](PATH-ADMISSION-QA.md) covers approved pairs, triples and acquisition order.

| Path | Enrollment | Native checks |
|---|---|---|
| Dwarf | Stand on bedrock in the lowest five layers, crouch and offer a golden apple to that block. | Compare the floor with roof bedrock and check ordinary hits separately from void or administrative damage. Relative to the distance from sea level to the build floor, maximum Deep Roots mitigates 12.5%, 25% and 50% at one quarter, half and three quarters down. Iron Beard blocks direct and projectile hits every 60 to 15 seconds. |
| Golem | Remove armor and use one Ancient Motive Core from Embers. Crafting an Ancient Codex takes a separate core. | Start at 100 HP. Check healing potions, natural regeneration, fire, freezing, cactus, berries, poison, wither and hunger. Fall damage still applies. Hold an iron ingot and use `/forgepath repair` for 8 to 28 HP. An undamaged Golem keeps the ingot. |
| Smith | Craft an anvil and an iron hoe. Personally craft and reforge all four iron armor pieces, sword, pickaxe, axe and shovel to Apotheosis Uncommon or better. Crouch and offer one iron ingot to an anvil. | Compare a single result and shift-crafting. Check that previews, a full inventory and a repair recipe produce no extra equipment. Give the result to a non-Smith and check its durability and native enchantments. |

Dwarf mounts and worked stone are selected by [entity type](../src/main/resources/data/tyr_progression/tags/entity_type/dwarf_mounts.json) and [block](../src/main/resources/data/tyr_progression/tags/block/worked_stone.json) tags. Test the one-block step, sprint versus walk exhaustion, leaving worked stone, the owner-only Stone Sense toggle and ore mining with and without Silk Touch.

For Golem, hold a piece of armor and run `/forgepath install`. To remove a piece use `/forgepath remove head`, `chest`, `legs` or `feet`. Time both actions at 200 ticks. Test damage, changing the held item and disconnecting mid-fit. Each should leave the original stack in place. Check equipped armor, enchantments, gems, affixes and wear across relog and death with keepInventory both on and off. The existing death path respects Vanishing. With a fitted Mending chestplate, damage both equipment and the Golem. Native equipment repair spends orb XP first. Missing HP then consumes only the required whole points and the remainder goes to the player.

Smith improvements are rolled at transfer on single, undamaged equipment made from materials. Test incompatible enchantments, native level caps, and Apotheosis 8.9.0 with different player tiers. With the provider absent, Arcane Forging can still add Mending. Compare vanilla and Smith costs on anvil repairs and repeated book merges. Check that conserving a material never returns books, a second tool or anything from a canceled preview.

## Shared rewards

The Dryad catalog defines `tyr_progression:grove_hand_harvest` once. Dryad and Hearth Fae select it in their TOML subscriptions. The server observes the action once. At least one joined, eligible subscriber qualifies the player. Firsts use the reward identity and the committed target, independent of which eligible tree matched. Existing Monk advancement receipts retain their original scope. A suspended third profession never acts as the only qualifying subscriber.

Scholar filters the existing advancement reward to the eight Witchery guidebook category requirements and seven Botania Lexica main progression gates. A Monk who is also a Scholar still earns one award per advancement, regardless of how many pages become available.

The #860 provider audit used the TMM integration pins at `0abdb302748e7910e20c78a0329fac29e263d965`. These are native source checks. Multiplayer and gameplay verification remain separate.

| Scholar subscription | Server evidence and gameplay check |
|---|---|
| Container | Lootr 1.11.38.127 first personal opener branch, generated loot table, UUID and successful visible menu. Check two players independently. Reopening, refill of that UUID, reference inventories, hidden opens and failed menus give nothing. Without Lootr this subscription is dormant. |
| Excavation | Vanilla and Lootr use separate successful final brush callbacks. Lootr also increments its general looted stat here, which cannot award a container. Test partial strokes and player handoff. |
| Structure | Enter a valid loaded structure bounding box. First per structure type and dimension is permanent even after journal eviction. |
| Enchantment | Enchant a book and an item through the enchanting menu. Require paid levels and changed resulting enchantments. Compare preview and rejected offers. |
| Observation and theory | Primal Magick 6.0.7 and Thaumaturge 1.1.1 share the subscriptions. Count the positive whole-unit delta after the native write. Compare sublevel points, cancellation, multiple levels and knowledge spending. |
| Chapter | Verify Witchery 0.5.42 guidebook gates and Botania Revived 3.0.1 Lexica main gates, including the Gaia ritual follow-up. Enchanted 4.2.7's Modopedia entries have no advancement conditions. Opening a book and unrelated challenge advancements grant nothing. |

Bare Zerker’s [magical objects](../src/main/resources/data/tyr_progression/tags/block/magical_objects.json) default to monster spawners, trial spawners and sculk catalysts. The speed bonus applies to tagged blocks. Only tagged block entities observed during initial chunk generation can award MXP on a legal personal harvest. Existing chunks have no reliable original placement evidence.

Rōnin checks scoreboard allies and the entity type tags `tyr_progression:ronin_allies` and `tyr_progression:ronin_enemies`. Supply additional faction evidence with a suffix such as `/gilded` for any active identity in the combination table. A creature type on both sides blocks acquiring that combination in either order. A hostile creature alone does not prove a faction relationship. No enemy roster is assumed.

For Bloodmaster, test a self-bound Neo Vitae Fast Miner sigil after a successful network debit. Haste I contributes 20% normally and 40% at rank five. A free sigil tick without a paid interval, someone else's binding and alchemy arrays do not qualify. For Hematurgy, compare a paid EvilCraft Primed Pendant effect with the same effect from another source. A 270-tick benefit lasts 675 ticks at rank five. Woad uses the standalone armor benefit.

For Hearthkeeper, log out as the cook, eat two identical prepared meals as another player, and log back in as the eligible cook. The server holds one diner reward per recipe, diner and overworld day. A second login must not repeat the reward.

## Playing the new Paths

After graduation, Wizard → Path Rites explains each initiation. Complete the final action in the world. The server checks eligibility at the final act. A qualifying tenth bounty directly enrolls Rōnin. Successful native Vampire, Werewolf, Lich and Dragon transformations enroll their corresponding Paths. Cure and restore each form without buying the same ranks again.

| Path | What to try |
|---|---|
| Scholar | Complete 15 suspicious sand or gravel excavations personally and earn Local Brewery and Enchanter. Sign your own original book titled Thesis and place it on an empty lectern. Partial strokes never count. Check the four discoveries, 95 paid ranks and five Comparative Magic ranks. With Marginalia III and Expanded Catalogue I, complete a ritual from each of five different mods. Repeat rituals from one mod grant no extra rank. Refunding a prior purchase reopens its step and preserves later rituals. |
| Hearthkeeper | Prepare bread, mushroom stew and cake. Place your cake beside a lit campfire, crouch and ring a bell within eight blocks of the cake, then light your kitchen. Pass finished food to a second player and verify the original bonuses. |
| Beastfriend | Heal your companion or travel 500 blocks together. Crouch and offer it a poppy. Test `/beastfriend rally` and a healed split returning its actual HP. |
| Rōnin | Finish ten qualifying contracts with a drink between each pair. Test `/ronin draw` and an allied kill. Its 250 MXP debt offsets future gains without revoking ranks. |
| Bare Zerker | Win five unarmored sword or axe kills in one night, then crouch and use blue dye in the air before morning. Test lethal hits at 50 and 51 pre-hit Fury. |
| Dryad | Grow oak, birch and spruce. Offer a flower at sunrise. Use `/grove absorb` to test repaired durability, binding, death and removal. |
| Hearth Fae | Place cake beside a lit campfire with four planted flowers and offer honey. Check flight stages, fuel and `/grove home`. |
| Pixie | Offer feather, glowstone dust and honey at a flowering azalea at night. Verify shears, brushes, axe and the restricted tool classes. |
| Vampire and Werewolf | Acquire the native JAWR condition and verify automatic enrollment. Cure and restore it. Ranks should stay visible and unavailable during the cure. |
| Sapient Slime | Alter Oozing at a cauldron with a slimeball in the offhand and drink it. At 80 maximum HP, dropping from 80 to 17 crosses 40 and 20. Expect six children. Each threshold splits its own budget three ways. Select one 30-rank family alongside the 70 shared ranks. |
| Spawn | Successful initiation replaces Hunter if applicable. Sneak and use an echo shard at a Deep Dark catalyst under Darkness. Use `/tyr_anatomy` for trials, choices and remolting. A complete build combines 50 trunk ranks, two major organs and three minor organs. |
| Dragon | Use `/tyrdragon evolve` after mastery while holding the Elder Dragon Heart. Use `/tyrdragon breath` to select a learned breath. Check 100, 175 and 300 cumulative ranks and native costs. |

[Approved combinations](../src/main/resources/data/tyr_progression/tyr_progression/combinations.json) describe whole sets. Order is checked before acquiring another identity. Confirm Hunter before Lich, Sea Dragon before Spawn, Gold Fairy before Bare Zerker and Scholar last on Gilded Archlich. With Dedicated Human enabled in Wizard, add three compatible professions. Turning it off or a forced transformation must suspend the same third profession through relog and retain its allocated points. Re-enable the choice or cure the transformation to recover access. Unlimited is the exception. With Dedicated Human, add one configured compatible companion before or after Unlimited. By default five professions are whitelisted: Beastfriend, Hearthkeeper, Hunter, Scholar, Smith. To keep two companions, enroll both together with Classic Monk before earning Unlimited; the exact pair has a permanent graduation receipt. All ten default pairs meet the Classic whole-set matrix, subject to native/provider, rite and other existing gates. Disabling Dedicated Human or removing a companion/matrix permission suspends the held companions and leaves Unlimited active; restore the qualifying configuration and human form to resume without repurchasing.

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

This shortened example needs matching catalog entries. Use a full milestone object in `challenges` to preserve an existing receipt ID. Its `after` array references other catalog deeds. The loader includes each dependency once. Set `strict_order` to true to reject early progress. Without it, a player can bank progress before qualifying for completion. An explicit `skill_id` keeps the existing skill save key. The original single `challenge` with a criteria array keeps its local receipt. A Path can select `harvest_families` by ID for the existing tool survey. The regression test assembles the seven real Classic combat candidates in isolation. The separate [Classic practice conversion](https://github.com/Tyr-Development/Tyr-Progression/issues/114) still owns migration of the live Monk schedule.

### Departure and restoration

Test Smith with an iron ingot at an anvil. Cancel a reforge, preview one, fail a transfer, try another player’s craft, and finish all eight upgrades on your own gear. Check the missing list after relog. Only your committed upgrades count. Only the offered ingot is consumed at enrollment. Dwarf and Golem require the matching petition even after voluntary departure. The body deed survives, while the ordinary economy policy handles purchased ranks. Depart mid-fitting and immediately rejoin to check that an unfinished fitting cannot resume. Depart while wearing plating and verify that the same items become removable and maximum health reconciles immediately.

An approved pair does not need a third identity. Either partner can continue alone after the other leaves. A temporary eligibility failure must suppress effects and preserve ownership and the fitted item markers. Restoring eligibility should not require another initiation. Test entering a conflicting native transformation in both directions. The shared native form checks should reject the acquisition before any offering is consumed.
