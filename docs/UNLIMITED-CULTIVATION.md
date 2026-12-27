# Unlimited Monk playtest

After Classic graduation, open Monk and choose **Unlimited**. The hub holds realm objectives, Grand Master of Flowers, general training and links to installed disciplines. Each skill shows the next deed or sacrifice. For an offering, hold the exact stack or enchanted book in the main hand and choose **Sacrifice**. Each book unlocks one step and consumes the entire book, including any other enchantments. A stale click cannot buy the following rank. The server checks the held item and current objective again.

Unlimited requires Apotheosis. Native realm advancements gate practice. Frontier also opens the individual mod disciplines. The five offerings cost five matching salvage items apiece. The first four replace only the equipment criterion in packs with the Monk advancement alternatives. The player still needs Newbie graduation, an Invader, the Wither and the Ender Dragon respectively. Mythic is a milestone within Pinnacle.

## Finding a discipline

Unlock Frontier, then click a discipline on the hub or use the dropdown beside **Hub**. Scroll the list or use its arrows. **Hub** returns to general training. **Classic** returns to the original tree. Reopening Monk restores the last page. If a provider disappears or becomes unavailable, the menu returns to the hub.

Grey means no work recorded, blue means progress and gold means completion. Read the text for eligibility. A sacrifice can be available while still grey. An unfinished rank turns blue as soon as the server records a qualifying action or an installment. A suspended Path keeps its earned colors and shows why it is inactive.

Major discipline links show the requirements for Grand Master of Flowers. The tooltip identifies which skills count. Other links count fully trained skills. Use **Details** to follow a named prerequisite on another page. The arrow takes you to that skill.

## Navigation and progress checks

- Try Classic before graduation, then graduate before reaching Frontier. Check the locked links and the Frontier objective. Advance through normal play and use both a hub link and the dropdown. Check small, medium and large GUI scales, including the last page of the list.
- Select Depths Fury in Aquatic Attunement and follow the Flowing Water link in Details. Pan and zoom, select a skill, toggle **Hide max**, switch pages and return. Leave the screen open through a refresh. Reopen Monk, reconnect and compare two players with different selections. Remove a provider in a disposable test profile and check the fallback.
- Test an untouched payment, one piece of Manasteel Weave, a complete set, partial first-rank practice, partial owned ranks, a completed deed and a suspended Path. Check the graph, guided rows, tooltip, activation key, transient rank notice and available actions. Check another Path with both earned and purchasable skills. An owned paid skill blocked from buying another rank stays grey-blue.
- Verify that navigating cannot buy, activate, consume an item or repeat a reward. Confirm Iron’s core mastery with untrained optional accessories and the tenth distinct mastered relic with others still untrained.

## What to try

- Practice combat, movement, mining and survival across 51 skills and 710 rank positions, including alternative elemental techniques. Select a technique to activate it. Prior purchased ranks count toward the corresponding training without a second payment.
- Capturing and Severing share the enchantment page but have independent providers. Offer a matching enchanted book for each ordered level. Test a missing enchantment, a lower datapack cap and a disabled or incompatible provider. Rejoin and relog after each payment. Keep both hands empty and stay unarmored for direct kills. Compare the same enchanted sword, projectiles, armor and offhand items. Classic Monk gets neither effect.
- At the TMM snapshot `0abdb302748e7910e20c78a0329fac29e263d965`, Apothic Spawners 1.4.0 has Capturing III. Its own drops callback checks the spawner blacklist (including TMM's replication blacklist), per-rank chance and real spawn egg. Reliquary 2.0.87.1606 has Severing V. Its loot tables use the vanilla enchanted chance condition, for example on zombie hearts. Check an eligible and excluded mob with Reaping Palm, Scavenger and Knowledge of the Ages individually and together. Verify one native roll per applicable condition, no invented heads and no duplicate XP and item conversion.
- With Cultivating Hands selected and both hands empty, right-click a bonemealable plant without sneaking. Nature’s Blessing uses the loaded bonemeal effect and charges the native durability number as hunger exhaustion after a successful use (5/4/3 by default). Check failure, sneaking, protected land, ordinary tilling, an exhausted player and a real enchanted hoe.
- Check Growth Serum I on actual Shearing Hands. Compare the native regrowth roll with real shears. Leave animal friendship, wool colors and sheep health unchanged. Temptation I uses the registry name `tempting` and affects following only.
- Test all eight on/off combinations of Temptation, Icy Thorns III and Rebounding III. Each starts off. Compare direct melee with a chestplate carrying the same enchantments. Verify slowdown and knockback separately, at range, against projectiles and after equipping armor. Keep both hands empty. Check ordinary held food, attacks and Forceful Palm with all three off.
- Offer books in Apothic Enchanting. Compare Boon of the Earth V on stone and both area Palms with a real tool. Compare Stable Footing I on land, airborne and underwater with Aqua Affinity on and off. Compare Scavenger III with the same sword enchantment. Switch Knowledge of the Ages III off and on and check mob drops, vanilla XP and Greater Reaping Palm.
- Select Intrinsic Staff after offering a Hexcasting staff. While unarmored, use an empty main hand in air. Check targeting with an off-hand item, mishaps, sneak clearing, Enlightenment and overcasting. Offer a partially full Phial and verify capacity and charge through reconnect and death. A larger Phial replaces both. Recharge from dropped Media without a rechargeable held item. Offer a Cypher, Trinket and Artifact for Recurrent Patterns.
- In Ars Nouveau, finish one matching armor set to open four thread slots. Expand to twelve and upgrade each twice. Exercise the twenty supported threads alongside native armor to check equipment restrictions. Check that competing equipment foundations use the highest contribution per attribute.
- Try the individual disciplines for Botania, Mahou Tsukai, Occultism, EvilCraft, Iron’s Spells, Primal Magick, Malum, Neo Vitae, Eidolon, Goety, Astral Sorcery, Hexerei, Witchery, Forbidden & Arcanus, Theurgy, Roots Classic and Psi. Availability follows installed mods and supported native versions. Compare a fresh character with a previous save and a client connecting to a dedicated server.

## Configuration and limits

The bundled config/tyr_progression/paths/monk.toml selects cultivation modules under config/tyr_progression/cultivation. A server with a custom Monk TOML must include the cultivation list to opt into these rules. Individual JSON files there override bundled modules. Keep realms and practice enabled. The datapack retains its original effect templates for assembly.

A discipline row defaults to its stable `mod` ID as its page. Set `page` to the parent ID for an add-on, or to an empty string for a shared hub lane. The first loaded lane names the page. Renaming a lane keeps the saved page. The IDs `classic` and `hub` are reserved. Keep the existing `major` rows and receipts when adjusting presentation.

For playtesting, inherited magic bonuses use 80% of the old per-rank values. Grand Master of Flowers requires four completed major disciplines among Mahou, Ars core, Iron’s, Malum, Goety and the combined Artifacts and Relics discipline. With fewer than four installed, complete all available groups and reach Pinnacle. These defaults need balance review.

## Focus controls

Bind **Select Intrinsic Focus** and **Cast Intrinsic Focus** in Controls. Both start unbound. Open the selector with no item in the main hand. Click a learned focus or press 1–8. Scroll or use left and right to change pages. Escape or the center cancels. Press 0 to switch off. Selecting a focus never casts a spell. The server checks your old selection, current eligibility and any ongoing cast before switching. Try changing equipment while the wheel is open.

Use the cast key with the focus selected. Some implements also accept an empty-hand right-click. A physical tool, armor, missing research or insufficient personal resources can still prevent use. See [native casting and equipment checks](MONK-NATIVE-QA.md) for Iron’s, Ars Nouveau, Primal Magick and Goety.

## Permanent equipment offerings

Check the slot named in the objective. A valid payment removes the offered item and a permanently purchased slot. Clear both the last real and cosmetic positions first. Starting capacity and temporary increases cannot pay. Respec, suspension, death and changing the active power never refund payment.

- Offer a Scrying Lens and compare Hex sight and grid zoom. Try equipping a second copy while the power is available.
- Offer a tuned Ring of Affinity. Record the actual spell and level bonus. Offer another ring tuned to the same spell and check both bonuses. Each offering costs another purchased ring slot. Check rejection of an untuned ring, a physical duplicate and a stale click.
- The 24 Malum and eight Gaze runes use universal Curio capacity. The pack sells permanent universal slots and native Curios accepts these rune items there. Compare abilities on consecutive casts, verify charge and cooldown retention, then check removal of the corresponding provider.
- The combined Artifacts and Relics page uses the configured native wearables and their effective Curios tags. Offer a fresh, partially trained or mastered item and one compatible purchased slot. Activate the node while unarmored. Right-click the node to open native study. Use **Inner Relic Action** for modes and active abilities.

### Internal relic checks

1. Compare a partially trained Jellyfish Necklace with an identical physical control. Record quality, points, rank, XP, modes, research, charges and cooldowns before payment. A duplicate, stale click, equipped copy or unavailable slot must leave the offering and capacity intact. An accepted offering removes exactly one item and one purchased slot.
2. Accumulate a shock ring. Compare native `shock/rings_accumulating` credit and the metric against the control. Check unrelated casting gives neither. Change a constellation link, buy a hint with and without enough vanilla XP, upgrade, reroll and change modes. Check the other stack and inventory remain unchanged. Repeat with a converted Artifact.
3. Toggle off, wear armor, switch containers, die, leave and rejoin, save and reopen. Check stale study addresses fail and restored instances keep their native data. A physical study screen must still write to its real slot. No internal item should appear in inventory, equipped searches for the Experience Disperser, or as an extractable stack.
4. Compare an ordinary provider pack with TMM. Removing the Seven Deadly Sins ring's Curios tag hides it, suspends its effects and prevents payment. Re-enable to recover existing ownership. A valid tagged accessory with no native loot remains eligible. Check absent providers and a roster smaller than ten.
5. Sacrifice ten untrained items. Progress should still read zero of ten. Fully research and upgrade ten distinct enabled relics to maximum rank and level. Compare both the hub and Grand Master of Flowers, including toggled-off mastered items. Continue training an eleventh. Check native strength until mastery, then beneficial numerical stats up to 110% within native limits, including decreasing cooldowns and capped probabilities. Binary effects stay native.

## Personal tool offerings

After Frontier, offer a Cinder Staff for Ember efficiency, a Blazing Ray for shot damage and a Caster Orb for faster personal casts. These challenges are independent. A Radiance Staff trains Pastel ink efficiency and a Necromancer Staff trains the cost of EvilCraft staff shots and teleport pearls. Offering consumes the item. Keep another to cast with. These challenges do not add major disciplines to Grand Master of Flowers.

Mnemonic Charges includes staff windup and bolt damage. Primal Rhythm includes per-source wand efficiency. Flowing Circuit includes active staff payments. The [provider checks](MAGIC-SKILL-COVERAGE.md) list the applicable actions. Existing local cultivation overrides need to include the new definitions to expose these challenges.

## Mahou Tsukai

Inner Mystic Code shares the Mystic Eyes of Binding offering. Load a real Mystic Code or First Sorcery and select one of its three scrolls with Mahou's usual controls. Put the Code in the first hotbar slot, select an empty slot, choose Inner Mystic Code and tap Cast Intrinsic Focus. The Code stays in slot 1. Block-targeted boundaries, Gandr and Fallen Down still require holding it.

Test all three positions and both Codes. Compare an ordinary release and focused release for binding, blacklist, insufficient mana, scroll count, durability including breakage, and exactly one payment and outcome. First Sorcery retains native wear even on attempts where the provider charges wear without producing a spell. Try an empty slot, swap the implement away, switch focus, equip armor and reconnect. Check both players' inventories and both sides of the screen.

Offer an unbound scroll or one bound to you for each of the twelve selectable powers. Select the matching focus and use the cast key. Compare the initial price, targeting, cancellation, cooldown and outcome against releasing a physical scroll. Check another player's bound scroll and insufficient funds.

The real Staff of Emrys, Mystic Staff and Spatial Disorientation Staff retain held use. Their active effects depend on sustained use, selected mode or stored target state. An empty-hand release cannot preserve those conditions. Malum also reads equipped attributes and consumes staff charges and durability on the held stack. See [the approved Malum scope](https://github.com/Tyr-Development/Too-Much-Magic-Modpack/issues/721#issuecomment-7712542050). [Neo Vitae](https://github.com/Tyr-Development/Too-Much-Magic-Modpack/issues/721#issuecomment-7713101685) keeps its normal sigils and existing bound exception. [Eidolon](https://github.com/Tyr-Development/Too-Much-Magic-Modpack/issues/721#issuecomment-7713233257) uses its learned signs and personal chant controls directly.

Offering Caliburn or Morgan fixes your lineage. Enable Consolidation Stance while unarmored. Caliburn counts undead and Morgan counts villagers. Use empty-hand kills or a Drain Life boundary with confirmed ownership. Boundary kills must give no fist-only rewards. Each still-needed ordinary kill or Wither costs the loaded Morgan payment (400 Mahou by default). Only a successfully paid, still-needed boss forfeits its drops. Check stance off, another player's kill, lack of funds and an already satisfied gate. Check direct rewards and ordinary advancements independently of drops.

Power Consolidation has 25 geometric damage targets. Ordinary kill thresholds use the native sword's starting damage of 3 and adult growth of 0.2 by default. Wither thresholds count the loaded cap steps below each target. The two counters are cumulative. Completing the counters makes the rank eligible for purchase with vanilla XP points. This spends no MXP.

Each rank costs the number of fresh Smite V applications needed for that rank's additional damage, rounded up. Each application contributes 12.5 undead damage times the fraction retained by native consolidation, or 5 damage at the default settings. Each costs the point equivalent of applying one Smite V book on a clean sword (55 XP by default). The first rank starts at 20 fist damage. Neither the player's current XP level nor anvil prior work changes the point price.

| Rank | Damage | Paid kills to date | Withers to date | Applications this rank | XP points this rank |
|---:|---:|---:|---:|---:|---:|
| 1 | 40.00 | 185 | 0 | 4 | 220 |
| 2 | 65.23 | 312 | 0 | 6 | 330 |
| 3 | 106.37 | 517 | 1 | 9 | 495 |
| 5 | 282.84 | 1,400 | 4 | 22 | 1,210 |
| 10 | 3,261.38 | 16,292 | 21 | 253 | 13,915 |
| 15 | 37,606.03 | 188,016 | 41 | 2,909 | 159,995 |
| 20 | 433,624.44 | 2,168,108 | 61 | 33,542 | 1,844,810 |
| 25 | 5,000,000.00 | 24,999,985 | 82 | 386,763 | 21,271,965 |

With the default 83 cap entries, all ranks together cost 55,000,385 XP points. Test at one point short, exact payment, and with an existing partial XP bar. Reconnect before paying and after advancing. Confirm the next objective and that no repeated input pays twice. Repeat with a reduced cap and a missing cap step.

See [Progression #159](https://github.com/Tyr-Development/Tyr-Progression/issues/159) and the [discipline survey](https://github.com/Tyr-Development/Too-Much-Magic-Modpack/issues/721).

### Aquatic Attunement (TMM #404)

With Aquamirae 7.2.13, two independent, unarmored toggles earn ranks at Flowing Water I, V, X, XV and XX. The `requires_deed` field in a cultivation offer adds a strict prerequisite before that counter can start. Each Fury rank requires another 1, 2, 3, 4 or 5 unarmed kills against the native Fury tag. Each Resilience rank requires surviving another 2, 4, 6, 8 or 10 damaging attacks from native Resilience-tagged opponents. Zero damage, friendly or tamed attackers, players and lethal hits do not count. These numbers are tunable in `aquamirae.json`.

The verified 7.2.13 archive (SHA-1 `9ecfe49fcdc9266d4e2d3c6a05b7374ebc5f6f45`) registers both attributes at base/minimum 1, maximum 2. Native effects use +0.1 multiplied base per level. Each toggle follows that scale. Sea Dragon form supplies V once, giving 1.5 on a clean character, independent of purchases. Switching out restores the active Monk contributions. Ordinary seafood or glyph modifiers stack through Aquamirae's native cap. Both combat tags reference `#aquamirae:ice_maze_creatures`. No player tag, combat formula, water condition or difficulty override is added.

The JAR defaults to `BALANCED`. Check the generated server difficulty separately before testing full-strength behavior. Compare a tagged creature and an untagged control, dry and wet, at baseline, with food, toggles, Sea Dragon, and combined effects. Repeat after leaving form, toggling off, relog and death. Confirm base preservation, no duplicate modifiers, and zero benefit against ordinary players.

## Inner CAD

Psi 1.21.1-110 uses the first Psionic Reservoir sacrifice as a native CAD. Offer a survival assembly with a core and socket. A battery is optional. Characters who already paid before retention can use `/psifocus bind` once with a functional CAD in the offhand.

Select Inner CAD, empty the main hand and store physical CADs outside your inventory. Use the intrinsic cast key or right-click open air. Psi checks research, compilation, structural limits and cost against one actual hardware profile. Use `/psifocus stop` to stop a loopcast. Equipment or focus changes must end virtual use.

| Action | Server command |
|---|---|
| Inspect installed parts and stored alternatives | `/psifocus status` |
| Sacrifice a new assembly, core, socket or battery from the offhand | `/psifocus component` |
| Select one previously offered component | `/psifocus profile psi:cad_socket_huge` |
| Sacrifice a programmed offhand bullet, replacing that socket | `/psifocus load cad 1` |
| Select a loaded program | `/psifocus select cad 1` |
| Sacrifice an offhand sensor for the current helmet | `/psifocus sensor` |
| Disable one armor trigger | `/psifocus disable boots` |

After a full exosuit offering, use `helmet`, `chestplate`, `leggings` or `boots` instead of `cad` in the load and select commands. Each supports its own three programs. Selecting or loading a program enables that piece. Test the configured helmet sensor, receiving damage, ticking and jumping separately. A full M.O.V.A.L. suit takes over those triggers on PsiTweaks 1.21.1-0.10.10-hotfix. Validate that incompatible batteries and armor tiers never contribute duplicate bonuses. Check program selection and actual outstanding Psi across swaps, death and relog. No sacrificed item can be withdrawn.

Each Psimetal tool has three separate sockets. Offer the tool, then use `/psifocus load sword 1`, `/psifocus select sword 1` or `/psifocus disable sword`. Test a successful bare-handed melee hit against a blocked hit and a projectile. For `pickaxe`, `axe` and `shovel`, harvest a matching block bare-handed. Only one program should run after a confirmed harvest. Canceled harvests, generated drops and recursive breaks must never start another cast.

Each PsiTweaks calculation device consumes the item and one purchased universal Curio slot permanently. Empty the last equipment and cosmetic positions first. Verify that a failed offering consumes neither and that a physical copy cannot stack. Use the same load, select and disable commands for `auto_caster_tick` or `auto_caster_custom_tick`, each with seven native sockets. Configure the latter using `/psifocus interval 20` with 1 to 1200 ticks. Check both against actual Psi consumption and switch away from Inner CAD to stop the triggers. Toggle the Interference Range Extender, Third Eye Device and Sorcery Booster individually. Check the 64-block calculation area, Third Eye’s native range behavior and the extra 0.24 spell damage factor while unarmored.

### Shared divination (TMM #721)

Theurgy 1.79.0 and Occultism 1.227.0 use the existing exclusive sense, twelve-block radius and loaded, protected-position checks. A sacrifice unlocks one selectable technique. No extra scan loop or personal alchemy resource is created. The three historical sample techniques keep their save IDs.

- Select a general rod technique, empty both hands and sneak-use the block to attune. A Theurgy rod checks the live incorrect-tool, allowed and disallowed block tags, then uses the native variant mapping. The four tiers stay independently selectable because their tags can diverge on reload. Occultism resolves its native Otherworld mappings with the actual server ore setting and no creative bypass.
- Offer the actual linked sulfur or amethyst rod. An unbound stack cannot complete that offering. A different linked sulfur rod of the same grade may be offered later to replace the saved link. The native recipe determines the block or tag, including custom sulfur source mappings.
- For gameplay verification, compare each native rod and its matching sense with a stone, a log, a permitted and a denied ore and a material above tier. Check custom tag changes, rebinding, no scan through claim protection, a chunk boundary, relog and provider removal.

### Inner Crystal Staff

Roots Classic 1.21.1-1.5.10 shares Terra Reservoir’s first offering. Imbue the staff at the real altar before offering it to retain its four slots. Existing graduates and owners of blank staffs can offer an imbued staff on Inner Crystal Staff. A replacement consumes the new staff and replaces all slots, including their native potency, efficiency and size.

Select the focus, empty your main hand and tap Cast Intrinsic Focus. Sneak and tap to cycle populated slots. A normal tap runs thirteen native use ticks at baseline and one release. Quickening reduces the wait for both a real staff and this focus. Equipping a weapon, changing dimension, suspending the focus or opening a container interrupts the channel. Verify held effects and insufficient Terra separately. Only the existing measured Terra debit plus completed native effect can earn a release receipt.

### Witchery infusions and symbols

JAWR 0.5.42 uses two independent offerings in the same exclusive focus group. Inner Witch’s Hand enables the native entity and attack handlers. Sneak-use a block to invoke its native block action. Hold and release Cast Intrinsic Focus to direct the current infusion, including its sneaking variant. Switching away or losing eligibility ends a channel.

Inner Mystic Branch requires a ritual-anointed Ent Twig with the actual `witchery:has_ointment` component. Activate it with an empty main hand to open the native drawing screen. The server checks the selected focus again when the drawing arrives. In both modes JAWR still requires the infusion, learned symbols and charge. Test an untreated twig, a lost selection, an unknown symbol, insufficient charge and a physical offhand twig.

## Botania and ExtraBotany

Botania 3.0.1 treats the sacrificed tablet and rings as personal mana storage. Check `/botanical mana` before and after charging from a mana generator or using a mana tool, and again after death and rejoining. Creative tablets are invalid. Each ring and each ExtraBotany 1.0.4 accessory also consumes a purchased Curio slot and excludes its physical counterpart. Verify that an unavailable slot leaves the offering intact.

Select one botanical armor mode while unarmored. Manaweave and Terrasteel reuse their original four sacrifices. The six Ancient Wills apply to the active Terrasteel helmet and can be offered separately. Try switching sets before a critical hit. Test daylight and darkness with Goblin Slayer and Shadow Warrior, and swing an empty hand with the Feather of Jingwei. The armor discount uses the higher of the selected mode and the original cumulative milestones.

### Eidolon accessories

Each of the eleven Eidolon: Repraised 0.5.0.8 accessories consumes the physical item and one purchased matching slot. Check the equipment and cosmetic positions are empty. Equipping a second copy is excluded. Sanguine Amulet and Void Amulet retain their surrendered charge and cooldown and run their native ticks while active. Other event lookups are confined to the corresponding native Eidolon listeners. The surrendered stacks never enter general Curios searches.

One Archangel’s Sight unlocks three exclusive targets. Test all living targets, non-player creatures and enemies separately. Verify the native Soulbone cap, Sanguine food cost, 100-tick projectile cooldown, Resolute retaliation, Gravity fall handling and Mind Shielding death ordering in the pack. Warded Body uses native generic damage conversion and loses original attacker attribution. Glass Hand trades 80% more attributable damage for taking five times as much damage. Gravity, knockback resistance, block-only reach and chanting speed use 80% of the item bonuses.

### Eidolon tools

Athame Palm applies the native Looting formula once to earned fist Looting, within the existing cap. The End creature bonus is 80% of the native increase. Sneak-use an eligible plant with an empty main hand for the actual Athame interaction. Cleaving Palm uses the existing Axe of Cleaving head roll, including its duplicate check and Looting adjustment. Test a skeleton that already dropped its skull. Deathbringer Palm invokes the scythe against surviving non-boss, non-player, non-undead opponents after a positive direct blow. The Crystal Ritual entitlement and initiation requirements are unchanged.

### Bark Engraving

Offering the first Roots Classic Engraved Blade learns its actual bark components alongside Engraved Fist. Offer a blade with a stronger engraving on Bark Engraving to raise learned limits and select that blade’s pattern. Use `/engraving` for status and `/engraving 1 1 1 1` to allocate one learned level each to Spikes, Holy, Aquatic and Shadowstep. Four total levels can be active. Forceful consumes a physical slot but has no confirmed native action.

Spikes adds 0.8 damage per level. Holy adds 1.2 per level against undead. Aquatic attempts separate drowning damage of 0.4 per level, subject to invulnerability frames. Shadowstep adds 10 percentage points per level to the existing capped dodge roll.

## Astral Sorcery

Astral Sorcery 2.0.3.59 reports 2.0.3. Reach Resonance, discover an aspect and offer Stardust to unlock up to five roles. Equip no armor. Put Stardust in the main hand and a typed Lumen Crystal in the offhand. Use `/lumen bind helmet` or substitute `chestplate`, `leggings`, `boots`, `melee` or `tool`. The hand roles replace each other and require an empty hand during use. Rebinding spends both items and replaces any enhancement.

- Check `/lumen status` before and after dealing damage, walking or mining with a matching aspect. The native effects and charge usage depend on the loaded binding. A crystal adds up to 2,000 charge.
- Use `/lumen recharge helmet` with a matching offhand crystal. Wrong aspects and full roles should reject payment. At Radiance, `/lumen enhance helmet` adds a discovered Prismatic crystal. It cannot power a depleted base binding. The `clear` action discards a binding without refund.
- At Luminance, compare the exact generated prism roll before and after paying a purchased necklace slot. Blank prisms must be rejected. Offer an Iridescent Crystal Sword and select Celestial Strike. Start with the intrinsic key while standing for a 30-tick strike or crouched for a 12-tick wave. Change the main hand mid-charge to cancel. Test cooldown and attunement changes.

### Forbidden & Arcanus prisms

On 2.6.1, Smelter places the native Fiery modifier on the temporary barehand loot tool. Verify ordinary, Fortune, Silk and shearing drops separately. Terrastomp uses the shared mining preview, face direction and protected secondary breaks, limited to a 3×3 plane of matching blocks. Ferrognetic Mixture uses bounded, visible item touch every five ticks, respects pickup reservations, leaves experience orbs alone and yields to Gathering Aura. Sea Prism heals two health every 100 ticks with submerged eyes and shares its airborne mining correction with Stable Footing. It grants neither breathing nor a second submerged-speed bonus.

## Neo Vitae

On 1.1.55, offer a Sentient Sword and turn on Sentient Fists. Compare barehanded kills with and without carried Spiritus Gems. The sword calculates the dominant aspect, drain and drops. The attack gains 80% of the aspect bonus. Try a projectile kill and check that it grants no fist harvest. Offer a personally bound Sigil of the Damned and check native kill healing and the Blood Siphon attribute.

Offer all four Sentient pieces. The plate retains its evolution and trained levels. Each discipline then requires the specific Upgrade Tome named on the skill. Toggle a discipline to activate the higher of its saved plate and tome levels. Each level consumes the loaded upgrade cost from the same plate capacity. `/vitae status` shows levels, active choices and points.

Use `/vitae replace` with an offhand plate or a stronger trained tome to sacrifice it as a replacement. The swap must preserve existing unlocked levels and active affordability. Deus Sanguinis requires a Hellforged plate and its matching tome. Test with both an empty and a funded network. Check that Blood Shield pays native EV and Blood Siphon observes the configured cap. Experienced affects vanilla orb pickup. Test sprint and damage-tag conditions with Charging Strike and Tough.

### Classic Arcane Attunement brewing checks

The one-time brew feat uses the existing training channel, independently of MXP awards. The ordinary stand still requires a manually supplied ingredient and changed potion output. Check the following pinned machines with two players and a second automated run.

- In Iron’s 1.21.1-3.16.4, insert an ingredient by hand. The same split ingredient must be consumed and its completed potion mix must fill the requested volume. Ordinary cauldron transfers and ink recipes are excluded.
- In Botania 3.0.1, manually supply the last missing ingredient. The same native recipe must spend its mana and emit a brew vial or flask. Incense, rejected spawns and automated final inserts give no credit.
- In JAWR 0.5.42, finish a cauldron brew by bottling the potion. In Goety 3.2.3, personally bottle a completed brew. Water and refuse do not qualify. The player who spends the bottle receives credit.
- Automated Ars Wixie and Potion Melder production has no verified player on the operation. Extracting a previously stored potion from a container is insufficient evidence. Delayed machine credits are session-bound and require the owner online in the same world.

## Witchery accessories

Offer each device with a purchased belt or ring slot. A wrong Hag’s Ring infusion must leave the ring and slot intact. A paid device excludes its physical item, including the other physical Hag’s Ring variants.

- Check that bark starts empty, regains one point every 100 ticks up to ten, absorbs up to half a hit and depletes using Witchery’s integer rules. A tagged wooden weapon should clear it without reducing the blow. Suspend the Path to remove the protection.
- Toggle Gulg’s Gurdle for two armor and Witchery’s empty-hand launch. The native handler sets damage to four. Test partner resistance with a separate nearby player and again alone. Mog’s Quiver stays physical.
- Offer the miner and lumber infusions separately. Select Inner Witch’s Hand and right-click an eligible ore or log without sneaking. Confirm one drop pipeline, cancellation in a protected area, and immediate stop after changing focus. Native size and timing still apply. Bare hands must qualify for the harvest. The Reach infusion toggles +1 block and +0.2 entity interaction range independently.

## Reaping Palm and Soul-Shattering Palm

- Compare the native Looting count and chance formulas at 0, I, III and X on livestock, a hostile and an unclassified modded mob. Use a Looting-sensitive drop and a fixed control. Check direct fists, an Iron’s Magic Missile, an Ars damage glyph and an intrinsic Psi Explode trick with the player as focal point. Compare each with an equivalent real sword. No reroll, extra practice, Flying Kick or fists-only achievement from the spell.
- Check launch and impact with a physical weapon or wand, incompatible offhand, armor, and a swapped item. Repeat with a Neo Vitae orb as the allowed offhand. Unrelated explosions, reflected projectiles, automatic casts, a different caster, an inactive skill, an unsupported provider and PvP must grant no spell Looting.
- Soul-Shattering Palm keeps its old completion ID. If unfinished, collect five each of Aerial, Aqueous, Arcane, Earthen, Eldritch, Infernal, Sacred and Wicked from Malum combat drops. A carried stack cannot prove a previous combat delivery. The separate Lich inventory deed is unchanged.
- With Malum 1.8.2, test animated and plain drops, the delayed ensouled carrier, a denied pickup, full inventory, merged drops and partial pickups. Only delivered units count, capped per kind. Spend, store, re-drop, die and reconnect. Check the named counters, 39/40 with one kind missing its fifth unit and one rank at 40/40. Test Umbral, noncombat collection events, ordinary transfers and an absent provider as controls. Compare already-earned native harvesting with the previous build.
