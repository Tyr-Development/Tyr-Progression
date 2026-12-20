# Existing trees and mastery conditions

[All Paths](README.md) · [Professions](Professions.md) · [Transformations](Forms.md) · [Existing trees](Existing.md) · [Monk](Monk.md)

**Reading the tables.** Levels are one point each, in order, unless marked free. — requires only the active Path. A numbered skill requires that rank. Each increment applies per level, arrows show endpoints, and pp means percentage points. See [the shared rules](README.md#reading-a-tree) for stacking and exceptions.

This reference captures the bundled allocations at [6266d959](https://github.com/Tyr-Development/Tyr-Progression/tree/6266d959e01af4982dfa633a3bd9916a25c9d63e). These numbers stay intact. A provider-specific effect still requires the corresponding native action. The linked allocation for each tree gives the exact finer conditions.

## Core

**Newbie** has zero paid levels, introductory protections, limited travel, no MXP and no specialization entry. The personal Introduction checkmark graduates that player once. **Normie** has zero levels and is the graduated state without another specialization. Keep both out of the paid tree menu. **Core** opens after graduation, independent of identity and worth 100 ranks. The first spellbook slot comes with acquisition.

### Dedicated Human

**Core button · free, reversible · one choice, no paid ranks.** A graduated human with no transformation can switch this on. Classic Monk is a profession. Unlimited Monk counts as a transformation, so it prevents choosing Dedicated Human and cannot be unlocked or entered while dedicated.

| State | Profession access | Transformation rule |
|---|---|---|
| Off | Two regular slots. A previously selected third profession stays owned and inactive. | Normal compatibility checks apply. |
| On and human | A third compatible profession is available. | Block voluntary transformations, including native forms and Unlimited Monk. |
| On with a forced transformation | Suspend the third profession. The other two still follow their own requirements. | Keep the selection on. Restore access when the player returns to human form. |

The last profession acquired in the additional slot keeps that slot across saves. Show the suspended tree greyed out with instructions to return to human form or switch Dedicated Human back on. Suspend its powers, purchases, trials and event subscriptions. Preserve membership, ranks, history, allocated points and total MXP. A suspended profession still occupies its slot. Turning the button back on restores the same tree without enrollment or a second reward. Actually leaving releases its points under the ordinary departure rule.

[Bundled allocation](https://github.com/Tyr-Development/Tyr-Progression/blob/6266d959e01af4982dfa633a3bd9916a25c9d63e/src/main/resources/data/tyr_progression/tyr_progression/paths/core.json)

| Skill | Levels | Prerequisites | Effect |
|---|---:|---|---|
| Reservoir I | 5 | — | +20 Ars or Iron’s mana, +1,000 Psi or +20% Mahou, Terra or personal blood capacity per level. |
| Wellspring I | 5 | — | +0.5 Ars or Aureal regeneration, +5 Psi regeneration, +0.2 Iron’s regeneration or +20% Mahou, Terra or personal blood recovery per level. |
| Thrift I | 5 | — | Reduce Goety, Neo Vitae and Roots Classic staff costs by 6% per rank. |
| Potency I | 5 | — | +1 Ars spell damage, +0.2 Iron’s spell power, +20 Goety potency or +20% Eidolon frost or Roots staff potency per level. |
| Expanded Library | 2 | First spellbook | Learn to carry one additional equipped spellbook per rank. Your first spellbook slot is unlocked through acquisition. |
| Quickening | 10 | — | +0.05 to supported timing modifiers per level, subject to native timing floors and soft caps. |
| Health Boost | 5 | — | Gain 4 maximum HP per rank. +20 HP at mastery. |
| Block Reach | 2 | — | Gain 1.125 blocks of ordinary block interaction range per rank. Normal interaction permissions remain. |
| Attack Damage | 3 | — | Increase melee attack damage by 50% per rank, including weapon attack attributes. +150% at mastery. |
| Sneak Speed | 2 | — | Gain 50% of ordinary sneaking speed per rank. |
| Movement Speed | 4 | — | Gain 50% of ordinary ground movement speed per rank. +200% at mastery. |
| Swim Speed | 2 | — | Gain 50% of native base swim speed per rank. |
| Mining Speed | 2 | — | Increase native block break speed by 25% per rank. Harvest tiers are unchanged. |
| Metabolism | 5 | — | Each ordinary exhaustion debit has a 10% per rank chance to spare its saturation or hunger point. Exhaustion is still spent. |
| Wisdom | 4 | — | Gain 50% more positive vanilla experience per rank, up to +200%. MXP is unchanged. |
| Warding | 5 | — | Reduce classified elemental and direct magic damage by 10% per rank, once per hit. |
| Attack Speed | 2 | — | Gain 50% of native base attack speed per rank. |
| Ranged Damage | 3 | — | Gain 50% arrow damage per rank (including thrown tridents). Stacks with Projectile Speed. Requires Apothic Attributes. |
| Projectile Speed | 2 | — | Gain 50% arrow and thrown-trident velocity per rank. Velocity also increases arrow impact damage. Requires Apothic Attributes. |
| Jump Strength | 2 | — | Gain 50% of native base jump strength per rank. |
| Knockback Resistance | 5 | — | Gain 10 percentage points of native knockback resistance per rank. |
| Fall Resistance | 5 | — | Reduce fall damage by 10% per rank. |
| Breath Holding | 4 | — | Increase expected underwater breath duration by 50% per rank. Not permanent water breathing. |
| Armor Penetration | 4 | — | Ignore 10 percentage points of enemy armor per rank using Apothic Attributes armor shred. |
| Luck | 2 | — | Gain one native Luck point per rank. |
| Critical Strike | 3 | — | Gain 10 percentage points of critical chance per rank using Apothic Attributes. |
| Critical Damage | 2 | — | Gain 0.5 critical damage multiplier per rank using Apothic Attributes. Ordinary 1.5 becomes 2.5 at mastery. |

## Hunter

After a monster kill, finish drinking Poison while Regeneration is active for the Trial of Venom. Clear the trial poison. Train the first 62 ranks, plus one eight-rank style and one 30-rank quarry. The style and quarry choices are independent. The free quarry choice supplies the existing favored-enemy XP multiplier.

Choose one of Undead, Illager, Dragon, Void, Piglin, Sculk, Aquatic, Construct, Beast, Arthropod, Plant, Elemental, Ooze or Demon. The three rows headed by Quarry below apply to each of the fourteen choices individually. A faction ally never becomes profitable prey for a Rōnin.

[Bundled allocation](https://github.com/Tyr-Development/Tyr-Progression/blob/6266d959e01af4982dfa633a3bd9916a25c9d63e/src/main/resources/data/tyr_progression/tyr_progression/paths/hunter.json)

| Skill | Levels | Prerequisites | Effect |
|---|---:|---|---|
| Rooted | 5 | — | +10 pp knockback resistance per level. |
| Monster Resilience | 5 | — | +2 armor per level. |
| Sword Specialist | 5 | — | +2 damage per level with the named weapon. |
| Axe Specialist | 5 | — | +2 damage per level with the named weapon. |
| Scythe Specialist | 5 | — | +2 damage per level with the named weapon. |
| Bow Specialist | 5 | — | +2 damage per level with the named weapon. |
| Crossbow Specialist | 5 | — | +2 damage per level with the named weapon. |
| Fast Hands · Bow | 5 | — | +20% draw or reload rate per level for the named weapon. |
| Fast Hands · Crossbow | 5 | — | +20% draw or reload rate per level for the named weapon. |
| Silver Hunter | 5 | — | +3 silver weapon damage per level against lycanthropes. |
| Hardy Constitution | 4 | — | +2 maximum HP per level. |
| Alchemical Practice | 4 | — | +20% beneficial effect duration per level. |
| Fleet Footed | 4 | — | +20% base movement speed per level. |
| Equipment Care | 8 | One style only | Repair damageable worn armor and main-hand equipment by one durability per invested rank each ten seconds. |
| Fortified Training | 8 | One style only | +1 armor per level. |
| Quarry Slayer | 12 | Selected prey | +1.5 melee damage per level against prey. Sword for Undead, axe for Illager, any eligible melee for others. |
| Quarry Evasion | 8 | Selected prey | +5 pp evasion per level against prey. |
| Quarry Marksman | 10 | Selected prey | +1.5 arrow damage per level against prey. Called Ranged Quarry for Undead. |
| Hunter's Instinct | Free × 1 | Defeat 20 eligible undead personally. | Privately highlights eligible creatures targeting you within 24 blocks. |
| Ammunition Economy | Free × 1 | Defeat 20 eligible raiders personally. | 40% chance to conserve plain arrows fired from a vanilla crossbow. |
| Venom Ward | Free × 1 | Defeat 50 eligible arthropods personally. | Become immune to new applications of vanilla Poison. |
| Master Hunter | Free × 1 | Master all shared training, one style and one favored prey branch (100 points). | While the complete 100-point build remains mastered, add 5 direct melee or arrow damage and 15 percentage points of evasion against your selected prey. |

## Dragon

Native Dragon Survival enrollment opens one 50-rank foundation and the current 50-rank species. The current pure build excludes paid ranks in another species. [Proposed evolution](Forms.md#dragon-ascensions) replaces that exclusion only after the explicit rite. Keep all 20 Verdant Sorcery ranks pending the [Forest review](https://github.com/Tyr-Development/Tyr-Progression/issues/28).

[Bundled allocation](https://github.com/Tyr-Development/Tyr-Progression/blob/6266d959e01af4982dfa633a3bd9916a25c9d63e/src/main/resources/data/tyr_progression/tyr_progression/paths/dragon.json)

| Skill | Levels | Prerequisites | Effect |
|---|---:|---|---|
| Draconic Reservoir | 10 | — | Increase eligible personal base magic capacity by 100% per rank. |
| Draconic Potency | 10 | — | Increase eligible external personal spell potency by 20% per rank. |
| Ancient Power | 10 | — | Increase native offensive ability damage by 20% of base per rank. |
| Draconic Vitality | 5 | Effective at growth 10 / 25 / 40 / 50 / 60 | Gain 92 maximum health per growth-eligible purchased rank. |
| Draconic Scales | 5 | — | Gain 2 armor per rank. |
| Draconic Claws | 5 | — | Gain 2 natural melee damage per rank. |
| Draconic Talons | 5 | — | Gain 2 legal native specialty harvesting speed per rank. |
| Stonehide | 5 | Cave | Gain 6 armor toughness per rank. |
| Mountain Bastion | 5 | Cave | Reduce eligible remaining physical damage by 5% per rank while on native stone or in lava. |
| Magma Heart | 5 | Cave | Recover 0.4 health per second per rank while immersed in lava. |
| Crushing Bite | 5 | Cave | Gain 4 armor pierce per rank on natural melee. |
| Pyromancy | 10 | Cave | Gain 10% external fire spell potency per rank. |
| Infernal Dominion | 10 | Cave | Gain 10% external infernal spell potency per rank. |
| Earth's Bounty | 10 | Cave | Gain 1 effective Fortune level per rank on eligible native claw ore breaks. |
| Infernal Communion | Free × 1 | Cave + Defeat the Wither | Defeat the Wither as a Cave Dragon to gain eligible Demon neutrality. |
| Understone Sight | Free × 1 | Cave + Defeat the Warden | Defeat the Warden as a Cave Dragon to gain Darkness immunity. |
| Lava Lung | Free × 1 | Cave + Harvest Ancient Debris | Legally harvest Ancient Debris as a Cave Dragon. Breathe in lava and route legal mining drops to inventory while eyes are submerged. |
| Sleek Form | 5 | Sea | Gain 0.5 swim speed per rank. |
| Slipstream | 5 | Sea | Gain 2 percentage points of underwater direct-hit evasion per rank. |
| Brine Scales | 5 | Sea | Reduce eligible remaining physical damage by 5% per rank while submerged. |
| Deepwater Refuge | 5 | Sea | Recover 0.4 health per second per rank while submerged. |
| Tidal Attunement | 10 | Sea | Gain 10% external water or ice spell potency per rank. |
| Stormcalling | 10 | Sea | Gain 10% external storm spell potency per rank. |
| Abyssal Fortune | 10 | Sea | Gain 10 Luck per rank. |
| Aquatic Communion | Free × 1 | Sea + Defeat an Elder Guardian | Defeat an Elder Guardian as a Sea Dragon to gain eligible aquatic neutrality. |
| Ocean Leap | Free × 3 | Sea I · enter Nether → II · enter End → III · receive native blessing | Intentional surface jump. Breach targets 2, 4, and 8 blocks. Native blessing is required for the final height. |
| Undertow | Free × 1 | Sea + Defeat Ghost of Captain Cornelia | Defeat Cornelia as a Sea Dragon. Natural melee while swimming applies Slowness II for 60 ticks. |
| Green Recovery | 5 | Forest | Recover 0.4 health per second per rank on grassy ground or in direct daylight. |
| Living Bark | 5 | Forest | Reduce eligible remaining physical damage by 5% per rank on native forest ground. |
| Woodland Accord | 5 | Forest | Grant eligible owned Beast or Fae companions 20% base maximum health per rank. |
| Fae Champion | 5 | Forest | Grant eligible owned Beast or Fae companions 20% base attack damage per rank. |
| Verdant Sorcery | 20 | Forest | Gain 10% external Nature spell potency per rank, up to 200%. |
| Nature's Bounty | 10 | Forest | Gain 50% additional eligible mature produce and 1 effective Looting level per rank. |
| Fae Communion | Free × 1 | Forest + Defeat a Feywild Sovereign | Defeat Oberon, Titania, Ashen Lord, or Mab as a Forest Dragon to gain eligible Fae neutrality. |
| Shepherd's Blessing | Free × 1 | Forest + Successfully Breed 50 Animals | Complete 50 actual breeding events as a Forest Dragon. Halve subsequent parent cooldown and baby maturation. |
| Bramble Breath | Free × 1 | Forest + Defeat the Wilden Chimera | Defeat the Wilden Chimera as a Forest Dragon. Native Forest Breath hits apply Slowness II for 60 ticks. |

## Lich

Either JAWR or Goety lichdom opens the same 100 ordinary ranks. A genuine second lichdom opens the 100 Archlich ranks in Soul Dominion, Undead Dominion, Black Apotheosis and Immortality. There is no second ordinary tree or extra ordinary mastery requirement. A native benefit still needs that provider. For rescue, try greater phylactery, then Arca, then lesser phylactery. Try eligible remote anchors after local ones within each grade.

[Bundled allocation](https://github.com/Tyr-Development/Tyr-Progression/blob/6266d959e01af4982dfa633a3bd9916a25c9d63e/src/main/resources/data/tyr_progression/tyr_progression/paths/lich.json)

| Skill | Levels | Prerequisites | Effect |
|---|---:|---|---|
| Dark Mastery | 10 | — | Primary +40, secondary +20, other classified +10 and opposed −7.5 percentage points of reference potency per rank. Unknown and conflicting actions remain native. Stacks with Core. |
| Soul Reserve | 5 | — | +40% supported native reference capacity per rank, up to +200%. No new pools or phylactery charges. |
| Soul Recovery | 5 | — | +40% supported native reference recovery per rank, up to +200%. Goety bonus applies to earned soul gain. |
| Soul Conservation | 10 | — | Six percentage points less eligible personal spell cost per rank, up to 60%. Native cost floors apply. |
| Grave Quickening | 5 | — | 15 percentage points less eligible native spell preparation time per rank, up to 75%. Channels and pulse intervals stay native. |
| Death's Tempo | 5 | — | 15 percentage points less eligible new spell cooldown duration per rank, up to 75%. Existing cooldowns are not rewritten. |
| Bone Captain | 10 | — | +10% native owned undead servant damage per rank. |
| Grave Vigil | 10 | — | +10% native owned undead maximum health per rank. No automatic healing. |
| Deathless Legion | 10 | — | 3% less eligible incoming servant damage per rank. |
| Grave Regiment | 10 | — | +1 supported Goety native family slot or +10% newly raised JAWR servant lifetime per rank. Existing Goety boost ceiling 64 per family. Existing higher native limits remain native. |
| Ossuary Skin | 10 | — | +3 intrinsic armor per rank. |
| Deathless Frame | 10 | — | +2 intrinsic armor toughness per rank. |
| Intrinsic Defense | Free × 1 | — | Suppress identifiable ordinary armor and toughness supplied by worn equipment. Retain special bonuses, enchantments and other stats. |
| Manasteel Attunement | Free × 1 | Equip all four Manasteel pieces | After the Manasteel deed, native Botania mana repair may repair eligible durable equipped or held items using actual mana. |
| Otherworld Sight | Free × 1 | — | Reveal native Otherworld textures without the Demon's Dream shader or potion. Native tool requirements remain unchanged. |
| Soul Reaper — Spirits | Free × 1 | Five of each of nine Malum spirits | Collect five of each of the nine native Malum spirits. Eligible direct Killing and Leeching spell kills then harvest native spirits. |
| Soul Reaper — Shards | Free × 1 | One Crystal Ritual with five undead kills | Complete one Eidolon Crystal Ritual killing at least five undead. Toggle native crystallization on eligible direct Killing and Leeching spell kills. |
| Soul Sovereignty | 10 | Both lichdoms | +50% earned native Soul Energy per rank. Multiplicative with ordinary Lich Soul Recovery. Max combined 18x native gain. |
| Ravenous Arca | 5 | Both lichdoms | +100% native Soul Absorber work throughput per rank. Six times native at mastery. |
| Infinite Vessel | 5 | Both lichdoms | +100% native personal Soul Energy capacity per rank, multiplicative with ordinary Soul Reserve. Max combined 18x. |
| Soul Refinement | 5 | Both lichdoms | +20% native sacrificed-item soul yield per rank, not transfers. |
| Grave Magi | 5 | Both lichdoms | Verified native servant Soul Bolt and Ice Spike, +20% projectile magnitude per rank. |
| Deathless Host | 5 | Both lichdoms | +10 percentage points chance of native servant combat resurrection at 50% HP per rank. |
| Spoils of the Dead | 5 | Both lichdoms | +1 native servant Looting level per rank. |
| Soul Harvesters | 5 | Both lichdoms | +10 percentage points independent native Malum/Eidolon admission chance per rank. |
| Unholy Bulwark | 5 | Both lichdoms | +10 percentage points resistance to verified area damage per rank. |
| Master's Mercy | Free × 1 | Both lichdoms | Free immunity of native servants to verified owner spell-area damage. Not all direct hits or non-damage effects. |
| Black Apotheosis | 10 | Both lichdoms | Additional +50/+30/+20 percentage points primary/secondary/neutral per rank. No extra opposed penalty. |
| Deathless Wellspring | 10 | Both lichdoms | Additional +50% reference magical recovery per rank, native provider limits apply. |
| Endless Reservoir | 5 | Both lichdoms | Proposed additional +100% reference mana capacity per rank. |
| Fragmented Eternity | 5 | Both lichdoms | +1 native phylactery per dimension per rank. |
| Arcane Reconstruction | 10 | Both lichdoms | Toggle resource-funded healing at 0.5 HP/s per rank, 10 native resource units per actual HP. Product example uses Iron's. TMM override uses Mahou. |
| Death Denied | 5 | Both lichdoms | Restore 20% of remaining missing health per rank after successful native resurrection. |
| Death's Retribution | 5 | Both lichdoms | After a confirmed greater-soul resurrection (local or remote), gain complete damage immunity and +80% personally attributed damage per rank for 6 seconds per rank. Max 30 seconds, +400% damage. Refreshes, never stacks. No additional cooldown or cost. |
| Death Knows No Borders | Free × 1 | Both lichdoms + charged phylacteries in five dimensions | Free deed · own charged phylacteries in five dimensions. Unlock eligible remote greater and lesser souls in the native greater/Arca/lesser chain. |

## Sexy Demon

Drink a Potion of Infestation in the Nether. Retain the Infested effect. Incubus and Succubus share one allocation of 35 Infernal Biology, 35 Supernatural Charisma and 30 Demonic Magic. Charm breaks on damage. Keep the real initiation independent of Lilith or jewelry.

[Bundled allocation](https://github.com/Tyr-Development/Tyr-Progression/blob/6266d959e01af4982dfa633a3bd9916a25c9d63e/src/main/resources/data/tyr_progression/tyr_progression/paths/sexy_demon.json)

| Skill | Levels | Prerequisites | Effect |
|---|---:|---|---|
| Infernal Nature | Free × 1 | — | Fire and lava damage immunity without clearing burning. |
| Unholy Physiology | Free × 1 | — | Water and rain cause periodic damage. |
| Hell's Appetite | Free × 1 | — | Restricts ordinary food to Nether and charred foods. Shared universal exceptions remain. |
| Demonic Constitution | Free × 1 | — | +4 armor, +4 max HP and +1 empty-hand damage. |
| Demonic Visage | Free × 1 | — | Horns in both forms. Toggle to switch between Incubus (off) and Succubus (on). No mechanical change. Your selection persists through death and relog. |
| Dark Vision | Free × 1 | Remain in underground darkness throughout one full night. | See in darkness. |
| Lava Vision | Free × 1 | Remain with your eyes submerged in lava for one second in the Nether. | See through lava. |
| Charm | Free × 1 | Successfully Charm an eligible creature using trial access. | Temporarily pacify an eligible creature for 30 seconds, broken by damage. |
| Permanent Taming | Free × 1 | Successfully tame an eligible creature using trial access. | Recruit an eligible creature permanently. Same action toggles follow/wait. |
| Hover | Free × 1 | Travel twenty continuous horizontal blocks through lava in the Nether. | Float just above the ground or water/lava. Toggle on after Hot Stuff. Crouch to descend. Knockback temporarily interrupts it. No flight or damaging-fall immunity. |
| Hellforged Hide | 8 | — | +1 natural armor per rank. |
| Demonic Vitality | 6 | — | +2 maximum HP per rank. |
| Infernal Claws | 5 | — | +0.5 unarmed damage per rank. |
| Obsidian Bones | 4 | — | +1 armor toughness per rank. |
| Born of Flame | 5 | — | Regenerate 0.2 HP/s per rank while burning. |
| Feed the Fire | 4 | — | Generate 0.25 saturation/s per rank while burning, subject to native cap. |
| Devil's Grace | 3 | Travel twenty continuous horizontal blocks through lava in the Nether. | +10% base movement speed per rank while hovering. |
| Silver Tongue | 6 | Successfully Charm an eligible creature using trial access. | +0.5 blocks Charm range per rank. |
| Irresistible Presence | 4 | Successfully Charm an eligible creature using trial access. | Reduce Charm cooldown by five ticks per rank. |
| Hell's Legion | 7 | Successfully tame an eligible creature using trial access. | +10% companion damage per rank. |
| Infernal Fortitude | 6 | Successfully tame an eligible creature using trial access. | +10% base companion health per rank. |
| Demonic Protection | 5 | Successfully tame an eligible creature using trial access. | +1 companion armor per rank. |
| Loyal Until Death | 4 | Successfully tame an eligible creature using trial access. | +0.2 HP/s companion regeneration per rank. |
| March of Hell | 3 | Successfully tame an eligible creature using trial access. | +10% base companion movement speed per rank. |
| Abyssal Reservoir | 6 | — | +10% of the supported native reference resource capacity per rank, +60% at mastery. Shared personal pools are not school-specific. Every invested rank contributes to the shared affinity curve. |
| Infernal Wellspring | 6 | — | +10% of supported native reference resource recovery per rank, +60% at mastery. No invented mana pools. Every invested rank contributes to the shared affinity curve. |
| Dark Bargain | 6 | — | Five percentage points of native Goety and Neo Vitae cost reduction per rank, up to 30 points. Native costs and provider bounds apply. Every invested rank contributes to the shared affinity curve. |
| Hellfire Mastery | 6 | — | Specialized potency · +6.6667 percentage points of favorable affinity per rank instead of +2.5. Does not add a second universal spell-power multiplier. Every invested rank contributes to the shared affinity curve. |
| Wicked Haste | 3 | — | Aim for +10% baseline casting/recovery rate per rank (timer reductions 9.09%, 16.67%, 23.08% at ranks 1–3). Native attribute soft caps and adapters determine effective timing. Every invested rank contributes to the shared affinity curve. |
| Lingering Curse | 3 | — | Provisional native Goety duration level +1 per rank (integer stat, not a promise of +10% actual duration on every spell). Other duration adapters held until validated. Every invested rank contributes to the shared affinity curve. |

## Gilded

Finish a qualifying rite food in the Nether while wearing the full actual golden armor set. Base gifts are Nether diet and gold food efficiency, Piglin kinship, eligible gold gear improvements, passive gear repair every 5 s, virtual Fortune III and Looting III on qualifying tools or weapons. The six gifts cost zero. Four actual pieces of gold regalia or [Piercings](https://github.com/Tyr-Development/Tyr-Progression/issues/138) enable the regalia effects after enrollment. They do not replace the initial suit. Golden Penetration requires the Nether. Sovereign works in any dimension.

[Bundled allocation](https://github.com/Tyr-Development/Tyr-Progression/blob/6266d959e01af4982dfa633a3bd9916a25c9d63e/src/main/resources/data/tyr_progression/tyr_progression/paths/gilded.json)

| Skill | Levels | Prerequisites | Effect |
|---|---:|---|---|
| All That Glitters | 3 | — | +1 virtual Fortune per rank (up to +3) on eligible gold ore, diamond ore and gilded blackstone, using the same real gold or Netherite tools as Fortune Mastery. Stacks with general Fortune and stored enchantments. Silk Touch takes precedence. |
| Undying Ember | Free × 1 | Become a Lich while enrolled in Gilded. | Free challenge reward for becoming a Gilded Lich. Immune to direct lava damage while genuinely a Lich. |
| Fortune's Favor | 7 | — | +1 virtual Fortune per level on eligible non-Dragon tool breaks, up to 10 total. |
| Golden Spoils | 7 | — | +1 virtual Looting per level on qualifying direct melee, up to 10 total. |
| Lasting Gilt | 5 | — | +1 virtual Unbreaking per rank on equipped gold and Netherite gear (up to +5), in addition to stored enchantments. |
| Golden Renewal | 5 | Lasting Gilt | Reduce the innate equipped gold and Netherite repair interval by 10% per rank, to 50% shorter. Changes the single innate cadence. No second repair stream. |
| Gilded Grip Mastery | 4 | — | +25% legal golden-tool mining speed per rank (100% maximum). |
| Metallurgist | 4 | Gilded Grip Mastery | +25% direct gold sword/axe melee damage per rank against hostile mobs (100% maximum). |
| Hoglin Pursuit | 4 | — | +50% direct gold sword/axe melee damage per rank against Hoglins and Zoglins (200% maximum). |
| Piglin Diplomacy | 5 | — | 15% shorter accepted barter wait per rank (75% maximum). |
| Barter Acumen | 4 | Piglin Diplomacy | 12.5 percentage points per rank chance to roll the full native barter table again, repeating until failure (50% maximum. Safety-bounded). |
| Warband Camaraderie | 5 | Piglin Diplomacy | 10% ordinary physical hit reduction per rank near two calm Piglins/Brutes in the Nether (50% maximum). |
| Lava Angler | 5 | — | 15% shorter legal lava bite wait per rank (75% maximum. Audited provider adapters). |
| Magma Linecraft | 4 | Lava Angler | 25% per rank chance to prevent one actual rod durability loss on a genuine lava catch (100% maximum). |
| Gold Nourishment | 4 | — | Heal 2 HP per rank after verified golden food (8 HP maximum), 10-second personal cooldown. Resets on server restart. |
| Nether Forager | 3 | — | +50% native theoretical saturation points per rank for non-golden Nether food (150% maximum). No extra hunger. |
| Nether Affinity | 5 | — | +20% grounded movement speed per rank on Nether stone/soil in the Nether (100% maximum). |
| Basalt Footing | 4 | — | 25% less native fall damage per rank when landing on basalt/blackstone in the Nether (immunity at rank four). |
| Molten Reflex | 4 | Nether Affinity | 10 percentage points per rank projectile evasion in the Nether (40% maximum). |
| Ashen Resolve | 3 | Basalt Footing | +50% healing received per rank below half health in the Nether (150% maximum). |
| Glittering Luck | 4 | — | +1 Luck per rank (4 maximum). |
| Ember Salvage | 4 | Lava Angler | +10 percentage points per rank to original eligible lava treasure-category chance (40pp maximum), renormalizing fish and junk. No additional catch. |
| Prospector's Practice | 4 | Nether Affinity | +50% original eligible Gilded gold-mining MXP per rank (200% maximum). Exact configured source multiplier, not a separate award. |
| Golden Penetration | 3 | — | In the Nether, a golden sword or axe ignores 10% of enemy armor per rank (up to 30%). Fill all four armor slots with gold armor or Barbell Piercings. |
| Gilded Sovereign | 1 | All 100 ordinary ranks | Master all 100 ordinary ranks and fill all four armor slots with gold armor or Barbell Piercings. Gain 50% damage reduction, +150% direct melee and crossbow damage, and nearby friendly Piglin defense against hostile mobs and non-Gilded player attackers in any dimension. |

