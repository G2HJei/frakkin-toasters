# Bot play review: round 2

What the bots do with every card and ability they may choose to play, before and after your updates of 2026-12-25 and
the tuning of the suspicion that followed. Round 1 is this file at commit `f29e5b3f`. The last columns are empty again
for the next round: leave a row empty to keep it as it is.

**The games.** "Steady" bots on both sides, 1,000 games for each objective and each player count: the same 20,000 seeds
as in round 1. A difference of less than 3 points in one cell of the first table, or 0.7 in its last corner, is within
the noise.

**How to read a play:** `31% → 28% (4,300 → 3,900)` is the share of the chances to play it that were taken, before and
after, and the plays in 1,000 games. A card held for three turns counts as three chances or more, so a low share isn't
"never". "-" means it never came up.

**Changed by** names the update; "-" is a play whose values are as they were (its share still moves, as the bots now
trust different players).

## Results

### Human win rate, %

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---|---|---|---|---|---|
| Kobol | 23.6 → 25.2 (+1.6) | 30.7 → 33.5 (+2.8) | 14.1 → 17.7 (+3.6) | 22.0 → 25.5 (+3.5) | 14.7 → 16.7 (+2.0) | 21.0 → 23.7 (+2.7) |
| Earth | 10.7 → 9.1 (-1.6) | 11.5 → 14.6 (+3.1) | 6.0 → 5.7 (-0.3) | 9.6 → 9.8 (+0.2) | 5.8 → 6.7 (+0.9) | 8.7 → 9.2 (+0.5) |
| Ionian Nebula | 12.2 → 13.7 (+1.5) | 16.6 → 18.9 (+2.3) | 7.0 → 8.7 (+1.7) | 11.0 → 13.4 (+2.4) | 6.9 → 8.2 (+1.3) | 10.7 → 12.6 (+1.8) |
| New Caprica | 8.4 → 9.3 (+0.9) | 12.0 → 12.2 (+0.2) | 4.3 → 4.9 (+0.6) | 5.1 → 6.4 (+1.3) | 4.7 → 3.6 (-1.1) | 6.9 → 7.3 (+0.4) |
| **All** | 13.7 → 14.3 (+0.6) | 17.7 → 19.8 (+2.1) | 7.8 → 9.2 (+1.4) | 11.9 → 13.8 (+1.8) | 8.0 → 8.8 (+0.8) | **11.8 → 13.2 (+1.3)** |

**The humans win 2,638 games instead of 2,369: 13.2% from 11.8%, about four standard errors.** Kobol and the Ionian Nebula
gain 2 to 3 points. Earth and New Caprica gain about half a point, within the noise.

**Your updates did it, not the tuning.** With my first values for the suspicion they already won 2,648 of the same games (13.2%).
The tuning made the bots much better at telling who is a Cylon, and won nothing more (finding 1).

Fewer games end on population, more on morale. The updates were measured together, so their shares aren't known.

| A game | Before → after |
|---|---|
| Turns | 33.9 → 34.1 |
| Distance reached | 6.9 → 7.0 |
| Lost with fuel at 0 | 9% → 9% |
| Lost with food at 0 | <1% → 1% |
| Lost with morale at 0 | 17% → 19% |
| Lost with population at 0 | 51% → 44% |

## 1. Your updates, and what came of them

| Update | What was done | Measured | Your call |
|---|---|---|---|
| Fix the 2 bugs | An execution still waiting its turn after the order to leave New Caprica is dropped where it can no longer happen. Whoever can't be moved out of "Detention" is passed over | No game of the 20,000 stopped, and no answer was refused | |
| Who could have hurt a skill check | By your correction: the Destiny cards in it (2; none after "Guts and Initiative"; the 2 of "Trust Instincts" are face up, so taken out exactly) × the share of the 6 colors that don't count, effects included. The cards against it beyond that are blamed on those who put cards in and can draw the color, by how many cards they put in. The bots' model of the Destiny deck had left Treachery out: fixed | [Below](#the-suspicion) | |
| Credit for a check with no more than that against it, passed or failed | By the cards put in | [Below](#the-suspicion) | |
| Much more credit for cards face up, by value | By their strength, color effects and a 0 counting as 1 included; as much against for a card that hurts | [Below](#the-suspicion) | |
| The "Brig" counts only by choice | Only the "Admiral's Quarters", a Quorum Card or a character's action. A known Cylon sent there counts for the sender | [Below](#the-suspicion) | |
| "Investigative Committee", "Executive Order", "Preventive Policy", "Major Victory", "Change of Plans", Cylon ships destroyed, roll cards for the humans, resources gained, 3 distance, repairs | Each clears its player. A roll card against the humans counts as much against him | [Below](#the-suspicion) | |
| "Executive Order" for the fight in space | 0.5 more for a human who flies (in a fighter, a pilot at the "Hangar Deck", at "Command" or "Communications") with 5 Cylon ships around Galactica (a basestar counts 2) or 3 civilian ships there, 1 more once raiders are in or next to a civilian ship's area. For its target, escorts, shots at raiders next to civilian ships, "Command" and "Communications" count twice | "Executive Order" 27% → 48% (3832 → 6430). "Communications" 73% → 65% (1441 → 1714), "Command" 77% → 75% (5056 → 6004). Games lost with population at 0: 51% → 44% | |
| Two actions before a move and one | Always, with one exception: he moves first where nothing at his location is worth an action and he holds no card with one | not counted | |
| Never pass a free ability among the top 3 | The pass leaves the draw. "Free" is no card and no once-per-game use | "Memento" 88% → 100% (1405 → 1544), "Recon" 88% → 100% (1622 → 1817), "Adaptable" 88% → 100% (114 → 131) | |
| "Dradis Contact" a little less | Half its gain with fewer than 3 raiders and at most 1 basestar both around Galactica and on the Cylon Fleet board, or with the jump one space away. **The real cause was a bug**: a Treachery card of strength 0 put into a check was worth 10 more than its ability, by the rule for "At Any Cost". Fixed | "Dradis Contact" 21% → 18% (1433 → 1462). See finding 7 | |

### The suspicion

It starts from the Loyalty deck and moves by what each player did, in points: 0.7 points double the odds that he is a
Cylon or halve them, 2.3 points are ten times. The first values were my guesses. The last ones come from comparing, in
3,000 games, what hidden Cylons and humans had done, then trying the changes one after the other. "Seen of" is how many
of the hidden Cylons and of the humans had done it, at an average moment of the game. Some of those Cylons were human
until the Sleeper Agent phase, and did it then.

| Evidence | First value | Now | Seen of Cylons | Seen of humans | Your value |
|---|---|---|---|---|---|
| A card against a check beyond the Destiny cards, shared | +0.5 | +0.8 | 76% | 66% | |
| A card in a check without any | −0.1 | −0.02 | 65% | 68% | |
| A card shown that hurts a check, per strength | +0.6 | +1.2 | 8% | 0% | |
| A card shown that helps, per strength | −0.4 | −0.05 | 56% | 43% | |
| "Investigative Committee" | −1.5 | −2 | 8% | 27% | |
| Another card before a check | −0.3 | −1.3 | 13% | 44% | |
| "Executive Order" | −0.8 | −1.3 | 19% | 50% | |
| "Strategic Planning" or "Calculations" for the humans (against them: +) | −0.4 | −1.2 | 14% | 40% | |
| "Preventive Policy" | −0.4 | −1 | 1% | 5% | |
| A repair | −0.8 | −0.8 | 3% | 5% | |
| 3 distance chosen as Admiral | −0.8 | −0.8 | 6% | 6% | |
| A Cylon ship or centurion destroyed | −0.2 | −0.4 | 13% | 38% | |
| "Major Victory" | −0.4 | −0.4 | 1% | 3% | |
| "Change of Plans" | −0.4 | −0.4 | 2% | 7% | |
| A resource gained by a card or an ability | −0.4 | −0.4 | 7% | 6% | |
| A human sent to the "Brig" by choice (a known Cylon: −) | +1.2 | +1.2 | 0.1% | 0.1% | |
| A crisis choice that cost more, per resource | +0.3 | +0.05 | 29% | 22% | |
| Drew the check's color, then stayed out of it as it failed | +0.4 | +0.4 | 26% | 28% | |
| Helped before the Sleeper Agent phase, held back after | +0.7 | +0.7 | 2.7% | 3.0% | |
| What counts after the Sleeper Agent phase of what was before | half | a quarter | - | - | |

One rule is mine: **the Cylon cards are only so many.** Before, every player was judged alone, and a table could suspect
three players of one card. Now what clears one player speaks against the others, and a Cylon found clears them.

Each step below is 5,000 games on seeds of their own, so that the values aren't fitted to the games of the first table.
"Told apart" is how often a hidden Cylon looks more suspect than a human picked at random: 50% is a coin, 100% perfect.

| Step | Told apart | "Admiral's Quarters" in 1,000 games | A Cylon was named | Human win rate |
|---|---|---|---|---|
| Round 1 | 65% | 135 | 33% | 11.6% (other seeds) |
| Your rules, first values | 71% | 35 | 89% | 12.3% |
| The Cylon cards are only so many | 71% | 36 | 80% | 13.0% |
| Cards against a check +1 | 70% | 49 | 73% | 12.8% |
| Cards shown +2.5 and −0.1, clean checks −0.05 | 79% | 52 | 85% | 12.3% |
| Cards before a check −1 | 81% | 50 | 88% | 12.7% |
| "Executive Order" −1.2, "Preventive Policy" −0.8, Cylon ships −0.4, roll cards −0.8 | 83% | 51 | 89% | 12.9% |
| Crisis choices +0.1, held back +0.2 | 83% | 55 | 91% | 12.5% |
| A quarter counts after the Sleeper Agent phase | 84% | 54 | 89% | 12.9% |
| Cards against a check +0.8, shown +1.2 and −0.05, clean checks −0.02 | 86% | 54 | 96% | 11.9% |
| Before a check −1.3, roll cards −1.2, "Executive Order" −1.3, "Preventive Policy" −1 | 87% | 47 | 95% | 12.3% |
| The values of the table above, and the "Dradis Contact" fix | 87% | 51 | 96% | 12.3% |

**The percentages now mean what they say.** How often a player was a Cylon, by how suspicious the human bots found them:

| Suspicion | 0-10% | 10-20% | 20-30% | 30-50% | 50-70% | 70-85% | 85-99% | Known |
|---|---|---|---|---|---|---|---|---|
| Round 1 | 9% | 16% | 23% | 28% | 29% | 24% | 23% | 100% |
| Your rules, first values | 12% | 22% | 42% | 57% | 71% | 72% | 76% | 100% |
| Now | 3% | 23% | 38% | 53% | 68% | 74% | 91% | 100% |

The average suspicion of the hidden Cylons and of the humans, by the round:

| Rounds | Cylons, round 1 → now | Humans, round 1 → now |
|---|---|---|
| 1 to 3 | 24% → 27% | 17% → 10% |
| 4 to 6 | 40% → 41% | 27% → 7% |
| 7 to 9 | 54% → 44% | 22% → 3% |
| 10 on | 63% → 46% | 21% → 1% |

### The accusation threshold

With a better suspicion the threshold could be lower. It still doesn't pay: each step down names more Cylons in all, and
the humans win no more, rather less. Measured at the values of the step "Crisis choices +0.1", 5,000 games each.

| Suspicion needed | Human win rate | Accusations in 1,000 games | A Cylon was named |
|---|---|---|---|
| 95% (as now) | 12.5% | 54 | 92% |
| 85% | 12.2% | 104 | 86% |
| 70% | 12.2% | 195 | 76% |
| 60% | 12.0% | 296 | 73% |
| 50% | 11.5% | 435 | 69% |

One step's difference is within the noise (0.7 points), but the direction is the same as in round 1. I haven't traced why:
an accusation costs an action and everybody's cards for the check, and a Cylon can still reveal himself from the "Brig".
All presets keep their thresholds.

### New findings, for the next round

| # | Finding | Your call |
|---|---|---|
| 1 | **Knowing the Cylons better doesn't win games.** The bots tell them apart 87% of the time instead of 65%, and the win rate is the same with either set of values. They do little with it: they accuse rarely, and otherwise it only weighs whom a card names. What should a human do about a player he is fairly sure of, short of the "Brig"? | |
| 2 | **Some of the clues are habits of these bots.** A hidden Cylon bot hardly ever plays an "Executive Order", a card on a roll or a card before a check. A person who is a Cylon can clear himself with a few of them. Either the Cylon bots learn to do it too, or the credit one player can collect is capped | |
| 3 | **3 distance says nothing between bots**: 6% of the Cylons and 6% of the humans had chosen it. I kept your rule at its first value. Without it the bots would be slightly better at telling Cylons apart | |
| 4 | **So do resources gained**: 7% of the Cylons, 6% of the humans. Kept as well | |
| 5 | **Cards shown to help are a Cylon's cover.** Under "Investigative Committee" hidden Cylon bots show more helping cards than humans do, so a high credit cleared the wrong players. That is why it is down to 0.05 per strength. A card shown still clears several times as much as a card face down. If Cylons covered no harder than humans, it could go up again | |
| 6 | **Most accusers are Cylons.** Of the "Admiral's Quarters" uses by players not revealed, 113 in 1,000 games are by hidden Cylons and 45 by humans. The suspicion only counts an accusation of a player the bot knows. Should accusing somebody nobody suspects count against the accuser? | |
| 7 | **"Dradis Contact" is seldom held in a quiet game**: about 1 in 10 of the chances that suit it. There it is played 54% to 61% of the time, from about 90% before the fix, and 72% otherwise. The total hardly moves; a stronger cut has to reach the busy boards too | |
| 8 | **Raiders are still the main way to lose**: a civilian ship they destroy is the last loss in 5,827 of the 20,000 games (6,958 in round 1). New Caprica is still the lowest of the four | |

### Whom the plays hit

How often the player named was a Cylon, by human bots. Good effects should go down, bad ones up; the last column is what
a random player would have been.

| Play | A Cylon was named | A random player |
|---|---|---|
| "Testimony" (Crossroads) | 58% → 69% | 16% → 14% |
| "Cylon Detector" (a look) | 20% → 40% | 20% → 21% |
| "Release Cylon Mugshots" (a look) | 31% → 50% | 21% → 26% |
| "Probation" | 15% → 54% | 20% → 25% |
| "Arrest Order" | 29% → 91% | 23% → 28% |
| A card that sends to the "Brig" | 15% → 26% | 18% → 17% |
| "Execute Prisoner" | too few → too few | too few → too few |
| "Discharge of a Firearm" | - → - | - → - |
| "Presidential Pardon" (good) | 6% → 5% | 10% → 12% |
| "Executive Order" (good) | 4% → 2% | 13% → 14% |
| "Treatment" (good) | 12% → 3% | 14% → 15% |

## 2. What every decision shares

All values are in one unit: **1 = one resource lost while it stands at 8**. The same loss counts more the lower the
resource, and 40 more when it ends the game.

| Knob | Now | Your value |
|---|---|---|
| Position | jump track space 1, distance 1.5 (more near the end), Galactica location 1.25 for the first, rising to 3.25 for the fifth, raider 0.4, heavy raider 0.8, basestar 2.5, centurion 1, viper 0.5, raptor 0.4, nuke 1.5, a human in the "Brig" 1.5, in "Sickbay" 0.5, executed 2, a Skill Card 0.5 | |
| Score of the best answer | 33 when worth nothing, 50 at 0.5, 60 at 1, on toward 99; 100 from 20 on, which decides the game | |
| Score of the others | falls to about a third of the best one's at 0.15 less worth. Below the pass: 0. The pass itself is out where one of the top 3 is a free ability | |
| Cost of playing a card | 0.15 for strength 0 to 0.27 for strength 5, down to 30% of that at the final jump | |
| Free cards | A card the hand limit would take counts 0, the next draw included | |
| Action without a card | 0.25 more than letting the action go | |
| Action he moved for | taken whenever it is one of the three highest scores | |
| Interrupt cards | played when worth 1.2 times the card, "Declare Emergency" 2 times | |
| Once-per-game use | 1.3 times the worth of a good use at the start of the game, 0.1 times at its end | |
| Mutiny Card in hand | playing it is worth 0.6 more than its effect, 0.9 when the next one means the "Brig" | |
| Hidden Cylon, actions | a neutral one where one is listed: draws, looks, neutral Quorum Cards, Mutiny Cards, "Launch Scout", "Consolidate Power", "Popular Influence". Otherwise the answer about half as good as the best | |
| Hidden Cylon, visible harm | counts 3 times against him; not for what nobody can blame him for: Mutiny Cards, "Negotiation" | |
| Hidden Cylon, interrupt cards | only against the humans, when it costs them 6 or more, or over the "Brig" (section 4) | |
| Rolls bots aren't asked about | "Strategic Planning", "Calculations", "ECO Officer" and "Hotshot" are passed for them on raider attacks, attacks on raiders, Cylon Fleet placement, "Launch Scout", "Main Batteries", "Pegasus CIC" and "Basestar Bridge" | |

## 3. Skill Cards: "Action:" and "Movement:"

`TurnPolicy`, with the values of `ActionValues`. "− card" is the cost of playing the card. A revealed Cylon plays none
of these.

| Card | Changed by | What drives it now | Human | Hidden Cylon | Your rule |
|---|---|---|---|---|---|
| Executive Order | "Executive Order" | Twice the best action at the target's location (0.3 at least), by trust in him: nothing at 50% suspicion, against at more. 10% more per civilian ship in space for one at "Communications" or "Command". In a battle (5 Cylon ships around Galactica, a basestar counting 2, or 3 civilian ships) 0.5 more for one who flies: in a fighter, a pilot at the "Hangar Deck", or anyone at "Command" or "Communications". 1 more instead when raiders are in or next to an area with a civilian ship | 27% → 48% (3832 → 6430) | <1% → <1% (19 → 21) | |
| State of Emergency | - | 0.2 per player − 1 food − card. Ignores what each would do, and who is a Cylon | <1% → <1% (2.7 → 3.6) | <1% → <1% (0.3 → 0.4) | |
| Consolidate Power | - | 0.6 − card | 6% → 6% (804 → 810) | 9% → 9% (185 → 179) | |
| Popular Influence | - | 0.6 − card. He plays the better of the two himself, by its worth now (section 6), and the other goes to a trusted President, or is discarded where a Cylon chooses | 5% → 4% (151 → 151) | 6% → 6% (34 → 33) | |
| Negotiation | - | Human: only with no Cylon ship around Galactica (1.2 for the pursuit track held + 0.3 − half a basestar − card). Hidden Cylon: with Cylon ships there and no jump near | 6% → 5% (92 → 89) | 37% → 36% (81 → 80) | |
| Preventive Policy (Movement) | - | Human: only on a resource at 2 or less, or on fuel when the next crisis may jump: half the worth of a point − card. Cylon: never | 22% → 21% (724 → 691) | 0% → 0% (0 → 0) | |
| Launch Scout | - | Human: as before, and a little more for it. Hidden Cylon: as cover, and puts the good card under | 4% → 4% (649 → 740) | 40% → 39% (871 → 854) | |
| Scouting for Fuel | - | 5 in 8 of a fuel at its worth now, more at Earth or with fuel at 2 or less, − 3 in 8 of a raptor − card | 20% → 18% (352 → 342) | <1% → <1% (1.1 → 2.2) | |
| Critical Situation (Movement) | - | The best action where he stands − 0.6 − card, against moving | 20% → 20% (826 → 820) | <1% → <1% (3.7 → 3.5) | |
| Unorthodox Plan | - | The best action at that location − card, a damaged location as if it were whole | 15% → 12% (544 → 487) | <1% → <1% (4.8 → 5.5) | |
| Maximum Firepower | - | His attacks on up to 4 targets, the best first − card. Only with 2 targets or more in his area | 29% → 28% (289 → 364) | 6% → 6% (0.9 → 1.0) | |
| Full Throttle (either) | - | What his fighter brings to the area and leaves behind, and his best attack there − card. Replaces his plain attack | 48% → 48% (370 → 399) | 29% → 32% (4.9 → 4.9) | |
| Combat Veteran | - | 2.5 times the first activation − card | 13% → 12% (333 → 346) | <1% → 1% (2.4 → 3.0) | |
| Launch Reserves | - | The shield each viper brings and its activation, more with more Cylon ships on the board − card | 10% → 12% (83 → 116) | 2% → 2% (0.6 → 0.5) | |
| Repair | - | As before. He now moves to a damaged location for it: worth the repair less the card, less a card more where the move costs one, more the more is damaged | 36% → 35% (335 → 364) | 3% → 3% (0.2 → 0.2) | |
| Build Nuke | - | 1.05 − card, only below 2 nukes | 13% → 11% (111 → 110) | <1% → <1% (0.4 → 0.6) | |
| Raptor Specialist | - | 0.4 − card: a raptor back where none is left, else an assault raptor. Cylon: never | 5% → 5% (100 → 108) | 0% → 0% (0 → 0) | |
| Test the Limits | - | A jump space − half a Galactica location − card, plus a bonus that falls with each damaged location, Pegasus' too | 11% → 9% (63 → 60) | <1% → <1% (0.2 → 0.2) | |

## 4. Interrupt cards

`InterruptPolicy`. A play is worth what it changes less 1.2 times the card.

| Card | Changed by | What drives it now | Human | Hidden Cylon | Your rule |
|---|---|---|---|---|---|
| Strategic Planning | - | What +2 adds to the expected result, each result at its measured worth. Rolls not measured: a raider hit 0.4, heavy raider 0.8, basestar 0.9, fighter 0.5, Galactica 1 a step. "FTL Control": the population it saves | 62% → 62% (5342 → 5340) | 0% → 0% (0 → 0) | |
| Calculations | - | What it changes the rolled result to, exactly, by the same worths | 49% → 48% (442 → 461) | <1% → <1% (1.9 → 1.1) | |
| Evasive Maneuvers | - | After a hit: the steps the reroll at −2 is expected to save, at 0.75 each. Any piloted viper, his or another's. Never after a miss | 98% → 98% (1483 → 1471) | 0% → 0% (0 → 0) | |
| Run Interference | - | 0.25 per raider in his viper's area, half more with a civilian ship there | 93% → 94% (211 → 226) | 0% → 0% (0 → 0) | |
| Best of the Best | - | The raiders the roll destroys beyond his attack's one, more when the battle goes badly | 51% → 46% (73 → 87) | 0% → 0% (0 → 0) | |
| Major Victory | - | Half a morale at its worth now | 91% → 90% (212 → 197) | 0% → 0% (0 → 0) | |
| Declare Emergency | - | The better result at 2 less difficulty, or the fail "Iron Will" then prevents. Has to be worth twice the card | 80% → 80% (646 → 664) | <1% → <1% (0.2 → 0.1) | |
| Change of Plans | - | As before. Hidden Cylon: also where a player he takes for human would leave the "Brig" | 66% → 65% (441 → 459) | 6% → 8% (11 → 13) | |
| Political Prowess | - | Human: lets a prisoner out below his accusation threshold and keeps a suspect in; past the threshold sends him to the "Brig", past a little more out of the "Airlock". Hidden Cylon: gets himself out, keeps a human in | 82% → 87% (188 → 198) | 55% → 61% (23 → 27) | |

## 5. Skill checks

`SkillCheckPolicy`, with the gains of `CheckAbilities`.

### Cards before a check

A human plays a card when its gain beats its cost and what its strength would add in the check instead. One of each,
and one Reckless or "Restore Order" card at most. A Reckless card costs 0.5 more.

| Card | Changed by | What drives it now | Human | Hidden Cylon | Your rule |
|---|---|---|---|---|---|
| Investigative Committee | - | The sabotage it prevents: no Cylon puts a card against the check in sight | 35% → 29% (3329 → 2849) | 0% → 0% (0 → 0) | |
| Scientific Research | - | Human: as before, only on a check of 2 colors at most. Cylon: never | 55% → 58% (2221 → 2391) | 0% → 0% (0 → 0) | |
| At Any Cost (Reckless) | - | As before, and more for each Treachery card the others drew in the last two turns | 9% → 9% (553 → 612) | <1% → <1% (6.8 → 5.0) | |
| Jury Rigged (Reckless) | - | Human: the odds at 4 less difficulty, more on 2 colors. Cylon: only to send a player he takes for human to the "Brig" or the "Airlock", or to get a Cylon out of the "Brig" | 49% → 52% (732 → 796) | 2% → 2% (8.9 → 9.3) | |
| Guts and Initiative (Reckless) | - | The odds without the Destiny cards | 12% → 16% (431 → 565) | 0% → 0% (0 → 0) | |
| Support the People (Reckless) | - | 0.6 per trusted human with 4 cards or less, less for suspects | 25% → 31% (806 → 959) | 0% → 0% (0 → 0) | |
| Restore Order | - | The Treachery abilities it stops, by each player's suspicion, for half as much as before | 36% → 27% (1154 → 955) | 0% → 0% (0 → 0) | |
| A Second Chance | - | The odds of 4 over the difficulty × 0.6, for a trusted current player without a miracle token, on a check of 3 colors or more or with many cards in the hands | 4% → 5% (81 → 107) | 0% → 0% (0 → 0) | |

### Cards of strength 0 put in for their ability

Cards with strength go in by the check's odds against their cost, and aren't listed. "Exploit a Weakness", "A Better
Machine", "Personal Vices" and "Violent Outbursts" (3 to 5) go in for their strength too: nobody weighs what their
ability does.

| Card | Changed by | What drives it now | Human | Hidden Cylon | Your rule |
|---|---|---|---|---|---|
| Iron Will | - | The fail it prevents within 4, against the morale lost at 0 or less | 26% → 30% (1136 → 1315) | 0% → 0% (0 → 0) | |
| All Hands on Deck | - | His own strength 0 cards in the check as 1 each. Ignores the others' | 36% → 39% (927 → 1015) | 0% → 0% (0 → 0) | |
| Trust Instincts | - | Two more Destiny cards at their average | 23% → 19% (1106 → 993) | 0% → 0% (0 → 0) | |
| Establish Network | - | His own Engineering strength in the check again. Ignores the others' | 26% → 28% (868 → 944) | 0% → 0% (0 → 0) | |
| Install Upgrades | - | 0.3 per card drawn, by trust in the current player | 62% → 69% (479 → 534) | 0% → 0% (0 → 0) | |
| Protect the Fleet | - | 0.4 where vipers have work, else 0.1, with 3 Piloting strength in, by trust | 25% → 28% (463 → 520) | 0% → 0% (0 → 0) | |
| Quick Thinking | - | 0.15 by trust in the current player | 40% → 46% (1262 → 1398) | 0% → 0% (0 → 0) | |
| Red Tape | - | Human: never. Cylon: 0.3 of a point off each card of the others, by the check's odds | 0% → 0% (0 → 0) | 36% → 32% (226 → 209) | |
| Dogfight | - | 2 strength where the check counts Piloting, less the viper it may damage | 5% → 5% (72 → 86) | 0% → 0% (0 → 0) | |
| Force Their Hand | "Dradis Contact" | Human: a current player without a Mutiny Card. Cylon: another current player who holds one | 42% → 41% (841 → 874) | 11% → 11% (65 → 65) | |
| Bait | "Dradis Contact" | Human: 3 raiders or more and no civilian ship in space. Cylon: raiders where its civilian ship lands, or next to it (30% → 31% (421 → 461) for revealed Cylons) | 3% → 4% (334 → 430) | 24% → 23% (273 → 275) | |
| Dradis Contact | "Dradis Contact" | Human: 0.3 in a space without raiders and no civilian ship in front of Galactica, half of that with both boards nearly empty or the jump one space away. Cylon: raiders already there or next to it, no jump near and no Treachery card in hand that hurts more; more with civilian ships there (16% → 17% (274 → 310) for revealed Cylons) | 21% → 18% (1433 → 1462) | 18% → 17% (199 → 201) | |

## 6. Quorum Cards

`TurnPolicy`, with the values of `CardPlays`; "Arrest Order" is `AccusePolicy`'s. A resource counts at its worth now,
and 1.3 times for the one the objective takes most: morale at the Ionian Nebula and New Caprica, fuel at Earth. A
President keeps a card worth nothing now.

| Card | Changed by | What drives it now | Human | Hidden Cylon | Your rule |
|---|---|---|---|---|---|
| Inspirational Speech | - | 3 in 8 of a morale at its worth now | 13% → 13% (224 → 233) | 6% → 7% (15 → 15) | |
| Eulogy | - | A morale at its worth now | 61% → 56% (15 → 15) | 2% → 2% (0.1 → 0.1) | |
| Food Rationing | - | 3 in 8 of a food at its worth now | 9% → 9% (87 → 90) | 8% → 7% (9.5 → 8.4) | |
| Enact Production Quotas | - | A food for a morale, each at its worth now | 1% → 1% (10 → 9.8) | 1% → 2% (1.1 → 1.4) | |
| Establish Dogsville | - | A population for a morale, each at its worth now | 3% → 3% (22 → 19) | <1% → <1% (0.2 → 0.3) | |
| Unsavory Connections | - | The resource at its worth now, less 2 random cards and 2 Treachery cards | 23% → 22% (76 → 77) | 8% → 7% (4.5 → 3.9) | |
| Authorization of Brutal Force | - | The Cylon ships it destroys, by the danger of each, less 2 in 8 of a population | 22% → 19% (111 → 110) | 2% → 2% (1.8 → 1.5) | |
| Civilian Self Defense | - | The Cylon ship it hits, less 2 in 8 of a civilian ship | 4% → 2% (18 → 14) | 1% → 1% (1.0 → 1.0) | |
| Resources for Galactica | - | The location or vipers it repairs, as "Repair" | 27% → 26% (79 → 82) | 1% → 2% (0.7 → 1.1) | |
| Accept Prophecy | - | A card and, for a trusted President, a little protection. Neutral for a Cylon | 8% → 8% (39 → 41) | 1% → 2% (0.8 → 1.1) | |
| Consult the Oracle | - | 0.2, a look. Neutral for a Cylon | 4% → 3% (21 → 20) | 41% → 43% (18 → 19) | |
| Release Cylon Mugshots | - | A look at one random card, worth more on a suspect, less 3 in 8 of a morale | <1% → <1% (5.4 → 1.9) | <1% → <1% (0.6 → 0.3) | |
| Assign Vice President | - | 0.3 × trust in the holder. Neutral for a Cylon | 35% → 35% (72 → 72) | 34% → 37% (12 → 12) | |
| Assign Mission Specialist | - | 0.3 × trust in the holder. Neutral for a Cylon | 34% → 34% (69 → 72) | 30% → 35% (10 → 11) | |
| Assign Arbitrator | - | 0.3 × trust in the holder. Neutral for a Cylon | 35% → 37% (75 → 79) | 34% → 31% (11 → 9.3) | |
| ... used by its holder | - | always passed | 0% → 0% (0 → 0) | 0% → 0% (0 → 0) | |
| Assign Chief of Staff | - | 0.3 × trust in the holder. Neutral for a Cylon | 34% → 36% (72 → 75) | 34% → 31% (11 → 9.7) | |
| ... used by its holder | - | always passed | 0% → 0% (0 → 0) | 0% → 0% (0 → 0) | |
| Probation | - | More on a suspect, never himself. Neutral for a Cylon | 1% → <1% (7.6 → 4.7) | 5% → 4% (3.9 → 3.4) | |
| ... used by the President | - | always passed | 0% → 0% (0 → 0) | 0% → 0% (0 → 0) | |
| Presidential Order | - | The title for a player trusted more than its holder | 7% → 4% (31 → 20) | 3% → 2% (2.0 → 1.6) | |
| Presidential Pardon | - | The release of a trusted prisoner; against for a suspect | 32% → 47% (45 → 53) | <1% → 2% (0.2 → 0.5) | |
| Encourage Mutiny | - | 6 in 8 of the title for a player trusted more than the Admiral, less 2 in 8 of a morale | <1% → <1% (1.3 → 0.9) | <1% → <1% (0.2 → 0.2) | |
| Resignation | - | A card, against the title of a President the seat trusts | <1% → <1% (0.7 → 0.1) | 19% → 19% (12 → 12) | |
| Arrest Order | suspicion | The most suspect player past his threshold (95%) | 1% → <1% (13 → 4.8) | 2% → 2% (3.4 → 3.1) | |
| Execute Prisoner | - | Only a player he knows to be a Cylon | <1% → <1% (0.1 → 0.1) | 0% → 0% (0 → 0) | |

## 7. Mutiny Cards

`TurnPolicy`, with the values of `CardPlays`: what the card does for the humans on this board, and 0.6 or 0.9 for the
"Brig" the next one brings. A hidden Cylon plays it for its harm: the table expects Mutiny Cards to be played. A
revealed Cylon holds none.

| Card | Changed by | What drives it now | Human | Hidden Cylon | Your rule |
|---|---|---|---|---|---|
| Weapons Armed | - | 0.3 − the raiders each basestar launches (2 each) | 13% → 11% (89 → 87) | 61% → 58% (36 → 38) | |
| Send a Message | - | Half the worst centurion aboard, less a Galactica damage | 8% → 6% (57 → 54) | 58% → 56% (36 → 35) | |
| The Strong Survive | - | A jump space less the civilian ship lost | 4% → 4% (29 → 31) | 61% → 59% (40 → 41) | |
| Scavenging for Parts | - | The civilian ship's escort less a Galactica damage | 6% → 4% (40 → 33) | 61% → 57% (36 → 35) | |
| Make a Deal | - | The prisoner's release by trust, less a Mutiny Card for the player he names | 63% → 66% (182 → 188) | 49% → 46% (22 → 20) | |
| Set the Agenda | - | 0.2 × trust in the President | 19% → 18% (114 → 114) | 55% → 52% (30 → 30) | |
| Selfish Act | - | 2 cards for himself | 31% → 26% (201 → 191) | 63% → 55% (42 → 40) | |
| Panic | - | A viper's activation less the civilian ship in the raiders' reach | 8% → 6% (64 → 55) | 60% → 53% (40 → 36) | |
| Betrayal of Trust | - | A look less 2 Treachery cards | 14% → 11% (106 → 102) | 58% → 58% (38 → 40) | |
| Assume Command | - | The Admiral's title for himself against its holder, by trust, less the cards it costs | 18% → 11% (48 → 37) | 76% → 72% (25 → 24) | |
| Impeachment | - | The President's title for himself against its holder, by trust, less the cards it costs | 20% → 13% (70 → 53) | 57% → 54% (27 → 28) | |
| Blackmail | - | 3 cards from a President he trusts less than himself | 17% → 13% (83 → 68) | 57% → 58% (28 → 29) | |
| Ruined Reputation | - | 2 cards for the target, and 4 in 8 of the "Brig", by trust | 13% → 9% (111 → 92) | 63% → 61% (45 → 42) | |
| Violent Protest | - | 2 cards for himself, less the President sent to "Sickbay" | 8% → 5% (70 → 53) | 61% → 57% (42 → 43) | |
| Unauthorized Usage | - | The nuke's hit where it lands, less every nuke after the first | 30% → 25% (77 → 75) | 70% → 70% (25 → 25) | |
| Armed Resistance | - | 0.2, less the Admiral sent to "Sickbay" | 3% → <1% (27 → 9.8) | 59% → 58% (39 → 43) | |
| Peaceful Resistance | - | Himself to "Sickbay" and 4 in 8 of the Admiral to the "Brig", by trust | 3% → <1% (24 → 4.5) | 53% → 50% (34 → 34) | |
| Controversial Speech | - | 3 in 8 of a morale at its worth now, less 5 in 8 of a Treachery card for each player | 25% → 21% (177 → 171) | 56% → 57% (37 → 39) | |
| Necessary Risk | - | A food at its worth now, less a basestar, 3 raiders and up to 3 civilian ships in their reach | <1% → <1% (3.9 → 4.1) | 64% → 56% (38 → 37) | |
| Feed the People | - | A food at its worth now, less 2 jump spaces | 10% → 9% (82 → 86) | 58% → 55% (38 → 38) | |
| Bait and Switch | - | 2 cards less 2 Treachery cards in the Destiny deck | 11% → 10% (88 → 89) | 61% → 58% (40 → 38) | |
| Clipped Wings | - | The damaged vipers repaired, less what the vipers in space hold off and 2 Treachery cards | 53% → 49% (192 → 198) | 40% → 38% (19 → 19) | |

## 8. Character abilities

### "Action:"

`TurnPolicy`, with the values of `CardPlays`, 0.25 more for spending no card, less the once-per-game cost. ◆ is once per
game. A Cylon Leader's column counts his uses on either side.

| Ability | Character | Changed by | What drives it now | Human | Hidden Cylon | Your rule |
|---|---|---|---|---|---|---|
| ◆ Discharge of a Firearm | Cally | - | Human: only a player he knows to be a Cylon. Hidden Cylon: a human he can shoot without showing himself | 0% → 0% (0 → 0) | <1% → 1% (0.4 → 0.9) | |
| ◆ Coup | Gaeta | - | The title against the Admiral's trust, and the way out of the "Brig" | 27% → 20% (39 → 34) | 0% → 0% (0 → 0) | |
| ◆ Declare Martial Law | Saul Tigh | - | The Admiral's trust against the President's | 2% → 1% (16 → 11) | 0% → <1% (0 → 0.1) | |
| ◆ Cylon Detector | Baltar | - | A look, worth more on a suspect with a title | 22% → 14% (81 → 69) | <1% → <1% (0.2 → 0.1) | |
| Cult Leader | Baltar (alt.) | - | A token to a player he trusts, or from a suspect | 4% → 4% (31 → 34) | <1% → 1% (0.2 → 1.0) | |
| ◆ Broadcast | Baltar (alt.) | - | 2 of the resource at its worth now | 62% → 50% (1.2 → 0.6) | 0% → 10% (0 → 0.1) | |
| ◆ Blind Jump | Cain | - | 1.7 distance and the Cylon ships it escapes, less 2 civilian ships | 15% → 13% (89 → 87) | 0% → 0% (0 → 0) | |
| ◆ Skilled Politician | Roslin | - | The best of 4 Quorum Cards on this board | 6% → 5% (49 → 50) | 0% → 0% (0 → 0) | |
| ◆ CAG | Apollo | - | The best 6 viper activations | 50% → 14% (0.1 → 0.1) | - | |
| ◆ Sacrifice | Kat | - | The Cylon ships destroyed, less the civilian ones and himself to "Sickbay" | - | - | |
| ◆ Organized | Hoshi | - | The best actions of 3 different locations | 30% → 32% (113 → 122) | <1% → 0% (0.1 → 0) | |
| Star Player | Anders | - | The new cards of a color he needs against the weakest he discards | 11% → 13% (2.0 → 2.5) | 0% → 0% (0 → 0) | |
| Treatment | Cottle | - | 2 cards for a player by trust | 10% → 12% (213 → 280) | <1% → <1% (1.8 → 2.6) | |
| ◆ Quarantine | Cottle | - | A civilian ship in space, a little | <1% → 0% (1.5 → 0) | 0% → 0% (0 → 0) | |
| ◆ Unconventional Tactics | Zarek | - | A resource for a population, each at its worth now | 5% → 5% (44 → 48) | 0% → 0% (0 → 0) | |
| ◆ Abuse Power | Zarek (alt.) | - | The best of 4 Mutiny Cards for his side | 3% → 3% (25 → 25) | 0% → <1% (0 → 0.2) | |
| ◆ Influential | Tory Foster | - | A look for a trusted President | <1% → 1% (9.2 → 12) | 0% → <1% (0 → 0.1) | |
| ◆ Attorney | Romo Lampkin | - | **Board**: frees himself above all, or a player he trusts, by the action where he goes. Pays the once-per-game cost | 30% → 34% (59 → 64) | 0% → 0% (0 → 0) | |

| Cylon Leader's ability | Character | Changed by | What drives it now | Leader | Your rule |
|---|---|---|---|---|---|
| Primacy | Cavil | - | A basestar, or raiders and a civilian ship, for his side, and "End the Chase"'s damage | 81% → 79% (130 → 131) | |
| ◆ Don't Trust Anyone | D'Anna Biers | - | A Super Crisis Card, on the Cylons' side | 3% → 3% (3.9 → 3.5) | |
| Visions | D'Anna Biers | - | A look, for the Motive Cards it serves, and against her Infiltration | 9% → 6% (5.1 → 3.7) | |
| ◆ Cryptic Message | Leoben Conoy | - | The hands exchanged, by trust in each | 4% → 5% (4.4 → 5.7) | |
| ◆ Resolute | Athena | - | The best action of the location | 37% → 35% (26 → 27) | |

### "Movement:" (Cylon Leaders)

| Ability | Character | Changed by | What drives it now | Leader | Your rule |
|---|---|---|---|---|---|
| Intimate | Caprica Six | - | The card and the color, for his side | 60% → 60% (73 → 75) | |
| ◆ Aggressive Tactics | Cavil | - | 2 actions | 27% → 26% (23 → 22) | |
| Glimpse the Face of God | Leoben Conoy | - | 0.2, a look, for the Motive Cards it serves | 38% → 38% (45 → 47) | |

### Offered when something happens

`AbilityPolicy`, but for the four on a die roll (`InterruptPolicy`) and "Escort" (`CombatPolicy`). "The use" is the
once-per-game cost.

| Ability | Character | Changed by | What drives it now | Human | Hidden Cylon | Your rule |
|---|---|---|---|---|---|---|
| ◆ Secret Destiny | Starbuck | - | An average crisis against this one, less the use | 10% → 9% (272 → 270) | <1% → <1% (8.1 → 4.8) | |
| ◆ Choose a Different Path | Lee Adama | - | The crisis gone, for 5 of the current player's Skill Cards, less the use | 21% → 20% (77 → 78) | 37% → 37% (22 → 21) | |
| ◆ Moral Compass | Helo | - | The better section, less the use | 9% → 9% (77 → 78) | <1% → <1% (0.7 → 0.6) | |
| ◆ Mysterious Intuition | Boomer | - | The result he picks against the expected one, less the use | 12% → 11% (208 → 200) | 1% → <1% (6.0 → 4.0) | |
| ◆ Command Authority | William Adama | - | 0.2 per card of the check that fits his hand, less the use | 41% → 41% (132 → 134) | 2% → 2% (2.9 → 3.3) | |
| ◆ Manipulative | Ellen Tigh | - | 0.5 for the turn's title, more the less its holder is trusted, less the use | 34% → 29% (120 → 117) | 7% → 7% (6.4 → 6.5) | |
| ◆ Blind Devotion | Chief Tyrol | - | A color the check doesn't count, by the check's stakes and how often the color comes, less the use | 13% → 13% (263 → 271) | 18% → 16% (71 → 66) | |
| ◆ Fast Learner | Dualla | - | The three cards by the need for their color, less the use. Then they go into the check by its odds (57% → 58% (158 → 162)) | 14% → 14% (276 → 281) | 12% → 12% (59 → 56) | |
| ◆ Escort | Hot Dog | - | The civilian ship's cargo against a viper, less the use | 80% → 79% (251 → 248) | 100% → 100% (55 → 52) | |
| ◆ No One Gets Left Behind | Helo (alt.) | - | 2 population for a fuel, each at its worth now, less the use | - → 33% (0 → 0.1) | - | |
| ◆ Longshot | Anders | - | The best face against the expected roll, less the use | - → 25% (0 → 0.1) | - | |
| Hotshot | Kat | - | The card's strength + 2 against the expected roll − card | 72% → 54% (2.4 → 1.2) | 100% → - (0.1 → 0) | |
| ECO Officer | Helo | free ability | Rerolls a result worse than the expected one. Never passed when that scores in the top 3 | 46% → 50% (208 → 216) | 46% → 41% (13 → 12) | |
| FTL Operator | Gaeta | free ability | As "ECO Officer", on "FTL Control" | 58% → 64% (147 → 160) | 40% → 35% (16 → 14) | |
| Cylon Hatred | Saul Tigh | free ability | Always. Ignores who is accused: 35% → 38% of the time himself | 88% → 100% (23 → 16) | 59% → 100% (4.0 → 4.8) | |
| Intolerant | Cain | - | Never executes, always the "Brig" | 0% → 0% (0 → 0) | 0% → 0% (0 → 0) | |
| Friends in Low Places | Zarek | free ability | Always. Easier for a prisoner he trusts, harder for a suspect | 83% → 100% (110 → 151) | 50% → 100% (8.3 → 18) | |
| Quick Fix | Cally | - | Takes out the card that hurts the check's odds most | 76% → 97% (537 → 720) | 76% → 100% (94 → 124) | |
| Necessary Steps | Zarek (alt.) | - | The Mutiny Card with the least harm to the player who draws, more so for a suspect | 100% → 100% (1075 → 1103) | 100% → 100% (138 → 154) | |
| Politically Adroit | Ellen Tigh | - | A trusted player there gets her cheapest card, she draws 2. Always when one is there | 92% → 97% (212 → 197) | 68% → 68% (16 → 16) | |
| Memento | Hot Dog | free ability | Always | 88% → 100% (1405 → 1544) | 49% → 100% (143 → 221) | |
| Adaptable | Tory Foster | free ability | Always | 88% → 100% (114 → 131) | 50% → 100% (8.4 → 16) | |
| Recon | Boomer | free ability | Always. Where the card goes back reads the board | 88% → 100% (1622 → 1817) | 50% → 100% (105 → 186) | |
| Forward Thinker | Lee Adama | free ability | Always | 87% → 100% (59 → 125) | 75% → 100% (0.2 → 0.1) | |
| Maintenance Engineer | Chief Tyrol | free ability | Always | 88% → 100% (57 → 71) | - → 100% (0 → 0.1) | |
| Alert Viper Pilot | Apollo | free ability | Always | 91% → 100% (2.6 → 1.9) | 67% → 100% (0.2 → 0.2) | |
| Dutiful | Hoshi | - | Always, and pays a random card of his hand | 100% → 99% (170 → 135) | 80% → 60% (0.4 → 0.3) | |
| Raptor Pilot | Helo (alt.) | - | Which deck he looks at is random. Where the cards go back reads the board | 100% → 100% (0.4 → 0.3) | 100% → 100% (0.3 → 0.1) | |

| Cylon Leader's ability | Character | Changed by | What drives it now | Leader | Your rule |
|---|---|---|---|---|---|
| ◆ Human Delusion | Caprica Six | - | The cards' effect on the check's odds, less the use | 1% → <1% (3.5 → 3.1) | |
| ◆ Modifications | Simon O'Neill | - | The activation that suits his side against the card's own, less the use | 22% → 21% (30 → 30) | |
| ◆ Meticulous | Aaron Doral | - | The extra action, less the use | 100% → 100% (0.5 → 0.6) | |
| For Love, a forced discard | Athena | - | 0.3 as help for the humans, so never on the Cylons' side. Ignores who discards | 27% → 28% (87 → 93) | |
| For Love, a card paid | Athena | - | Always passed | 0% → 0% (0 → 0) | |

## 9. Titles, Loyalty Cards and accusations

`TurnPolicy` for the title actions and the Personal Goal, `AccusePolicy` for the accusations, `RevealPolicy` for the
reveal.

| Play | Changed by | What drives it now | Human | Hidden Cylon | Your rule |
|---|---|---|---|---|---|
| President draws a Quorum Card | - | 0.3, less with every Quorum Card already in hand | 5% → 5% (445 → 527) | 17% → 17% (189 → 182) | |
| "Quorum Chamber": then draw another or play one | - | Another card, or the best Quorum Card in his hand, by their worth now | 22% → 23% (125 → 122) | 67% → 66% (24 → 21) | |
| Admiral launches a nuke | - | 6 in 8 of the Cylon ships in the area, up to double and more when the battle goes badly, − 1.5 | 32% → 29% (1488 → 1505) | <1% → 1% (4.5 → 12) | |
| CAG: an unmanned viper, then another action | - | The activation + 0.4, only where the activation does something | 41% → 41% (1432 → 1705) | 3% → 5% (1.9 → 2.9) | |
| CAG passes the title | - | The activation − 0.2. Who gets it is random | 4% → 5% (404 → 592) | <1% → 1% (11 → 14) | |
| "Admiral's Quarters" | suspicion | The most suspect player past his threshold (95%); he moves there for it | 83% → 64% (136 → 45) | 32% → 35% (89 → 113) | |
| "Airlock" | suspicion | A suspect in the "Brig" past his threshold, or anyone he knows to be a Cylon | 1% → 1% (0.2 → 0.1) | 0% → 0% (0 → 0) | |
| Personal Goal | - | 2.5 or more: before almost anything else. Kept short of 7 distance while its resource is above 3 | not measured: off in these games | - | |
| Cylon reveal | - | Found out (60% exposed, card seen, accused into the "Brig", stuck there), or a power worth 4 or more | - | 24% → 25% (1044 → 1094) | |

A revealed Cylon goes where his action hurts the humans most ("Caprica", the "Cylon Fleet", the "Resurrection Ship")
and plays his worst Super Crisis Card for them. A Cylon Leader reveals a Motive Card as soon as he may.

## 10. Other choices

| Choice | Decided now by | Measured | Your rule |
|---|---|---|---|
| "A Civilian Convoy": 1 morale for 1 fuel | Human: the fuel when morale is higher. Cylon: the opposite, until he is nearly exposed | not counted | |
| How many damage tokens "Damage Galactica" takes from which pile | Human: as many as he can from Pegasus. Cylon: from Galactica, until he is nearly exposed | Rare: 2.1 → 2.8 by humans | |
| A Crossroads Card's target | What each card does to its target, by trust | "Testimony" named a Cylon 58% → 69% of the time, "Strange Music" himself 10% → 9% | |
| An effect that may free a player from the "Brig" or "Detention" | Himself, or a player he trusts | 86% → 92% (72 → 72) | |
| Which raiders "Scanned" (a Crossroads Card) takes off the board | Human: those next to civilian ships. Cylon: the others | not counted | |
| Whether to send somebody to the "Brig" where a card says "may" | Human: a player past his accusation threshold. Cylon: always a human | 75% → 77% (127 → 117), hidden Cylons 100% → 100% (47 → 42) | |
| An ally's target | Bad effects to suspects, good ones to trusted players; a Cylon the opposite | "Saul Tigh" named a Cylon too few → too few of the time | |
| Who takes a title a card gives away | Human: the player he trusts most. Cylon: himself | not counted | |

Still at random (`DefaultPolicy`), as you left them:

| Choice | Your rule |
|---|---|
| The setup location, where there is a choice | |
| How a launch splits over two basestars when the supply runs short | |
| Which basestar takes the damage of a Crossroads Card | |
| Where the Battle of the Ionian Nebula places its ships | |
| How many of an area's ships collateral damage takes | |
| A holder's use of "Assign Arbitrator", "Assign Chief of Staff" and "Probation" (always passed) | |
| The order several skill check abilities resolve in | |
