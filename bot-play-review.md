# Bot play review: before and after the rules

What the bots do with every card and ability they may choose to play, before and after the rules you wrote into this
file on 2026-12-24 and the changes asked with them. Your filled-in version is this file at commit `1fdecbf9`. The last
columns are empty again for the next round: leave a row empty to keep it as it is.

**The games.** "Steady" bots on both sides, 1,000 games for each objective and each player count: 20,000 games before
the change and the same 20,000 seeds after it. A difference of less than 3 points in one cell of the first table,
or 0.6 in its last corner, is within the noise.

**How to read a play:** `31% → 28% (4,300 → 3,900)` is the share of the chances to play it that were taken, before and
after, and the plays in 1,000 games. A card held for three turns counts as three chances or more, so a low share isn't
"never". "-" means it never came up.

**Changed by** names the rule: `rule` is the row's own cell, `finding N` a call of section 1, `board` your request that
Mutiny Cards go by the board, "-" a play whose values are as they were (its share still moves, as others now compete).

## Results

### Human win rate, %

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---|---|---|---|---|---|
| Kobol | 18.8 → 23.6 (+4.8) | 25.9 → 30.7 (+4.8) | 13.2 → 14.1 (+0.9) | 18.2 → 22.0 (+3.8) | 12.9 → 14.7 (+1.8) | 17.8 → 21.0 (+3.2) |
| Earth | 8.3 → 10.7 (+2.4) | 9.3 → 11.5 (+2.2) | 3.9 → 6.0 (+2.1) | 7.2 → 9.6 (+2.4) | 4.9 → 5.8 (+0.9) | 6.7 → 8.7 (+2.0) |
| Ionian Nebula | 8.9 → 12.2 (+3.3) | 14.3 → 16.6 (+2.3) | 6.3 → 7.0 (+0.7) | 8.6 → 11.0 (+2.4) | 5.5 → 6.9 (+1.4) | 8.7 → 10.7 (+2.0) |
| New Caprica | 8.6 → 8.4 (-0.2) | 12.0 → 12.0 (+0.0) | 5.3 → 4.3 (-1.0) | 7.5 → 5.1 (-2.4) | 4.7 → 4.7 (+0.0) | 7.6 → 6.9 (-0.7) |
| **All** | 11.2 → 13.7 (+2.6) | 15.4 → 17.7 (+2.3) | 7.2 → 7.8 (+0.7) | 10.4 → 11.9 (+1.6) | 7.0 → 8.0 (+1.0) | **10.2 → 11.8 (+1.6)** |

**The humans win 2,369 games instead of 2,043: 11.8% from 10.2%, about five standard errors.** Kobol, Earth and the
Ionian Nebula are up at every player count, by 2 to 3 points. New Caprica isn't: 5,000 more games of it on other seeds
gave 6.8% before and 6.7% after, so over 10,000 games each it is 7.2% → 6.8%, within the noise.

What moved with it: the humans pass 59% of the checks of medium stakes (54% before) and 51% of those of high
stakes (47%), 3.1 players go to the "Brig" a game (3.6), and fewer games end on morale. The changes were measured
together, so their shares aren't known.

| A game | Before → after |
|---|---|
| Turns | 33.8 → 33.9 |
| Distance reached | 6.7 → 6.9 |
| Lost with fuel at 0 | 9% → 9% |
| Lost with food at 0 | 2% → <1% |
| Lost with morale at 0 | 22% → 17% |
| Lost with population at 0 | 44% → 51% |

### What you asked for beside the table

| Request | Done | Measured, in 1,000 games |
|---|---|---|
| Every policy scores 0 to 100, one of the top 3 drawn by its share of the scores | All 17 policies are asked, and their answers share one draw. The best scores by its worth, the others by how close they come. The same position gives the same draw, so a seed replays exactly. 100 is kept for what decides the game and is taken at once | - |
| As much Politics as possible in the first 3 cards | Every Politics card the skill set allows, then the color the checks count most | Politics cards drawn before the first turn: 2568 → 4196 by humans, 474 → 745 by hidden Cylons |
| Plan the move with the action there | A move is worth the best action at its destination, "Repair" there included. The action moved for is taken when it is one of the top 3. With no action worth 0.35 anywhere, he goes where an "Executive Order" serves him: the President to the "Quorum Chamber", a pilot to the "Hangar Deck", others to the draws, "Command", "Communications", or the "Armory" with a centurion aboard | Moves by humans to the "Quorum Chamber" 53 → 463, "Hangar Deck" 1004 → 1290, "Command" 2564 → 3155, "Communications" 812 → 1128, "Armory" 652 → 817, "Research Lab" 233 → 267, "President's Office" 915 → 986 |
| Mutiny Cards by the board | Each card's effect is weighed on the board as it stands (section 7), plus 0.6 for the "Brig" the next card brings, or 0.9 when the next one means it, so a card that does little is played | Section 7 |

## 1. The findings, and what came of them

| # | Finding | What was done | Measured | Your call |
|---|---|---|---|---|
| 1 | "Secret Destiny" was never used | A crisis is compared with the average one, no longer with the whole position | Used <1% → 10% (2.0 → 272) | |
| 2 | "Choose a Different Path", "Send a Message" and "Make a Deal" missed their values | The lookup finds names with a lone "A". A test covers every Quorum and Mutiny Card. "Choose a Different Path" is now 5 discarded cards, "Send a Message" counts the damage to Galactica, "Make a Deal" the prisoner's release | "Choose a Different Path" 33% → 21% (89 → 77), "Send a Message" <1% → 8% (11 → 57), "Make a Deal" <1% → 63% (4.7 → 182) | |
| 3 | Accusations are no better than chance | Raised in 5-point steps, 1,000 games of each player count per step. "Steady" now accuses from 95% (was 65%) | "Admiral's Quarters" 94% → 83% (816 → 136); it named a Cylon 26% → 34% of the time, a random player would be one 26% → 27%. See [below](#the-accusation-threshold) | |
| 4 | "Discharge of a Firearm" kills humans | A human shoots only a player the bot knows to be a Cylon; a hidden Cylon a human, when it doesn't show. First tried at 85% suspicion, it still hit humans 9 times in 10 | 6% → 0% (56 → 0) by humans, a Cylon hit 4% → - of the time | |
| 5 | The President hoards Quorum Cards | Each card is worth its effect on the board: a scarce resource more, morale 1.3 times at the Ionian Nebula and New Caprica, fuel at Earth, a pardon only for a trusted prisoner. A drawn card is worth less the more he holds. The second step of the "Quorum Chamber" is decided too | Section 6; "Quorum Chamber" 88% → 82% (62 → 564), President's own draw 11% → 5% (1000 → 445) | |
| 6 | Nobody moves to a damaged location to repair it | See the move plan above | "Repair" 4% → 36% (21 → 335) | |
| 7 | Once-per-game actions cost nothing to use | Each ability has its own cost: 1.3 times what a good use of it brings at the start of the game, down to 0.1 times at its end | Section 8 | |
| 8 | Targets are random on most fixed cards | Each card weighs its targets by what it does to them and by how much the bot trusts them | The table below | |
| 9 | Cylons never put "Bait" or "Dradis Contact" into a check | Your rules for both, humans and Cylons | Hidden Cylons: "Bait" 0% → 24% (0 → 273), "Dradis Contact" 0% → 18% (0 → 199) | |
| 10 | A hidden Cylon President plays the good Quorum Cards | Neutral whatever the board: "Accept Prophecy", the four offices, "Consult the Oracle", "Probation". Neutral at times: any card that does no more than 0.35 either way right now. He plays only those | "Inspirational Speech" 31% → 6% (56 → 15), "Eulogy" 26% → 2% (1.9 → 0.1), "Consult the Oracle" 17% → 41% (9.4 → 18) | |
| 11 | A Cylon Leader on the Cylons' side never uses his "Action:" abilities | Each ability is worth what it does for his side and for the requirement of every Motive Card he still holds | "Primacy" 2% → 81% (2.6 → 130), "Resolute" 2% → 37% (2.5 → 26), "Intimate" 6% → 60% (7.0 → 73) | |

### New findings, for the next round

| # | Finding | Your call |
|---|---|---|
| 1 | **Raiders cost even more games than before.** They destroy more population a game (5.1, from 4.7), and a civilian ship they destroy is the last loss in 6,958 of the 20,000 games (5,809 before). Part of it may be that fewer games end on morale first. Vipers and escorts were not among your rules | |
| 2 | **New Caprica gained nothing**, while the other three objectives gained 2 to 3 points. Its morale holds better now, but more games end on population: 54%, from 49% | |
| 3 | **The suspicion is overconfident**: above 30% it says almost nothing (see [below](#the-accusation-threshold)). Every rule by trust leans on it | |
| 4 | **A free ability is passed one time in eight** ("Memento", "Recon", "Adaptable", "Cylon Hatred", and others that were always used). Passing is among the top 3 answers, so the draw picks it at times. A rule that never draws a pass against something free would end it | |
| 5 | **Executions have all but stopped.** "Execute Prisoner", "Discharge of a Firearm" and the "Airlock" want a known Cylon, and a Cylon somebody saw has usually revealed by the time one can be played | |
| 6 | **"Dradis Contact" goes into checks often**: 1,433 times in 1,000 games by humans, at your rule (a space without raiders, no civilian ship in front of Galactica). Whether its raiders feed finding 1 isn't measured | |

Two engine bugs stop a New Caprica game now and then, before and after the change alike. Neither is fixed:

- An execution still waiting its turn is refused as invalid, after the Admiral's order to leave New Caprica:
  `./gradlew :core:arena -Pobjective=all -Pplayers=5 -Pseed=2700`.
- A player asked to move somebody out of "Detention" has no legal answer:
  `./gradlew :core:arena -Pobjective=all -Pplayers=7 -Pseed=1804`.

### Whom the plays hit

How often the player named was a Cylon, by human bots. Good effects should go down, bad ones up; the last column is what
a random player would have been.

| Play | A Cylon was named | A random player |
|---|---|---|
| "Testimony" (Crossroads) | 32% → 58% | 15% → 16% |
| "Cylon Detector" (a look) | 13% → 20% | 16% → 20% |
| "Release Cylon Mugshots" (a look) | 11% → 31% | 15% → 21% |
| "Probation" | 8% → 15% | 15% → 20% |
| "Arrest Order" | 24% → 29% | 23% → 23% |
| A card that sends to the "Brig" | 15% → 15% | 18% → 18% |
| "Execute Prisoner" | 6% → too few | 18% → too few |
| "Discharge of a Firearm" | 4% → - | 16% → - |
| "Presidential Pardon" (good) | 1% → 6% | 13% → 10% |
| "Executive Order" (good) | 3% → 4% | 13% → 13% |
| "Treatment" (good) | 14% → 12% | 15% → 14% |

### The accusation threshold

Finding 3's rule was to raise the threshold by 5 points a step and see where to stop. Each step is 1,000 games for each
player count (5,000 in all, the four objectives by turns, the same seeds), with only the human side's threshold moved.
Measured before two last fixes (executions kept for known Cylons, and the costs of "Fast Learner" and "Escort").

| Suspicion needed | Human win rate | 3 | 4 | 5 | 6 | 7 players | Accusations in 1,000 games | A Cylon was named |
|---|---|---|---|---|---|---|---|---|
| 65% | 12.1% | 14.2% | 17.7% | 8.5% | 12.6% | 7.4% | 556 | 27% |
| 70% | 11.9% | 13.7% | 18.1% | 7.7% | 12.0% | 7.9% | 477 | 27% |
| 75% | 12.0% | 13.6% | 18.1% | 7.6% | 12.9% | 7.6% | 422 | 27% |
| 80% | 12.2% | 14.1% | 18.2% | 8.2% | 12.7% | 7.7% | 373 | 29% |
| 85% | 12.4% | 13.6% | 18.8% | 8.2% | 13.2% | 8.4% | 307 | 30% |
| 90% | 12.3% | 13.9% | 18.7% | 7.7% | 13.0% | 8.4% | 239 | 32% |
| 95% | 12.7% | 14.5% | 19.4% | 7.8% | 13.4% | 8.2% | 153 | 33% |
| known Cylons only | 13.0% | 14.7% | 19.4% | 8.4% | 13.8% | 8.6% | 9 | 56% |

In the last row 17 plays in the 5,000 games still named a human, 12 of them an "Arrest Order". I haven't traced them.

**There is no peak to stop at.** One step's difference is within the noise (a standard error of 0.7 points between two
steps), but the column climbs to its end: the fewer accusations on suspicion alone, the better for the humans.
"Steady" is now at 95%, the last 5-point step. The other presets keep their distance from it: "Bold" 85% (was 55%),
"Rookie" 90% (was 60%), "Wary" known Cylons only (was 75%). Each seat's threshold varies by up to 10% either way, and a known Cylon always passes it. Hidden
Cylons use the same threshold for the humans they accuse, or their accusations would give them away.

**Why accusations miss.** The suspicion is far too sure of itself. How often a player was a Cylon, by how suspicious the
human bots found them (500 games, one reading a turn for each player):

| Suspicion | 0-10% | 10-20% | 20-30% | 30-50% | 50-70% | 70-85% | 85-99% | Known |
|---|---|---|---|---|---|---|---|---|
| A Cylon | 10% | 16% | 23% | 27% | 30% | 22% | 19% | 100% |

Up to 30% it is about right; above that it says almost nothing. Part of the reason is that a hidden Cylon reveals once he
looks guilty, so those who still look guilty are mostly unlucky humans: with Cylons who never reveal for it, 85-99%
means a Cylon 40% of the time. Correcting how the evidence adds up would help more than any threshold. It wasn't among
your rules, so it isn't done.

| Question | Your call |
|---|---|
| "Steady" accuses from 95%, or only known Cylons (0.3 points better, within the noise, but bots then never act on a suspicion)? | |
| Recalibrate the suspicion, so that 70% means 70%? | |

## 2. What every decision shares

All values are in one unit: **1 = one resource lost while it stands at 8**. The same loss counts more the lower the
resource, and 40 more when it ends the game.

| Knob | Now | Your value |
|---|---|---|
| Position | jump track space 1, distance 1.5 (more near the end), Galactica location 1.25 for the first, rising to 3.25 for the fifth, raider 0.4, heavy raider 0.8, basestar 2.5, centurion 1, viper 0.5, raptor 0.4, nuke 1.5, a human in the "Brig" 1.5, in "Sickbay" 0.5, executed 2, a Skill Card 0.5 | |
| Score of the best answer | 33 when worth nothing, 50 at 0.5, 60 at 1, on toward 99; 100 from 20 on, which decides the game | |
| Score of the others | falls to about a third of the best one's at 0.15 less worth. Below the pass: 0 | |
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
| Executive Order | - | Twice the best action at the target's location (0.3 at least), by trust in him: nothing at 50% suspicion, against at more. 10% more per civilian ship in space for one at "Communications" or "Command". Ignores a move he could make first | 31% → 27% (4319 → 3832) | <1% → <1% (11 → 19) | |
| State of Emergency | - | 0.2 per player − 1 food − card. Ignores what each would do, and who is a Cylon | <1% → <1% (2.3 → 2.7) | <1% → <1% (0.2 → 0.3) | |
| Consolidate Power | - | 0.6 − card | 9% → 6% (1106 → 804) | 27% → 9% (467 → 185) | |
| Popular Influence | rule | 0.6 − card. He plays the better of the two himself, by its worth now (section 6), and the other goes to a trusted President, or is discarded where a Cylon chooses | 6% → 5% (176 → 151) | 19% → 6% (81 → 34) | |
| Negotiation | rule | Human: only with no Cylon ship around Galactica (1.2 for the pursuit track held + 0.3 − half a basestar − card). Hidden Cylon: with Cylon ships there and no jump near | 0% → 6% (0 → 92) | 0% → 37% (0 → 81) | |
| Preventive Policy (Movement) | rule | Human: only on a resource at 2 or less, or on fuel when the next crisis may jump: half the worth of a point − card. Cylon: never | 59% → 22% (1570 → 724) | 11% → 0% (70 → 0) | |
| Launch Scout | rule | Human: as before, and a little more for it. Hidden Cylon: as cover, and puts the good card under | 1% → 4% (248 → 649) | 49% → 40% (1055 → 871) | |
| Scouting for Fuel | rule | 5 in 8 of a fuel at its worth now, more at Earth or with fuel at 2 or less, − 3 in 8 of a raptor − card | 21% → 20% (369 → 352) | <1% → <1% (0.8 → 1.1) | |
| Critical Situation (Movement) | - | The best action where he stands − 0.6 − card, against moving | 19% → 20% (781 → 826) | <1% → <1% (6.8 → 3.7) | |
| Unorthodox Plan | rule | The best action at that location − card, a damaged location as if it were whole | 24% → 15% (815 → 544) | <1% → <1% (3.9 → 4.8) | |
| Maximum Firepower | rule | His attacks on up to 4 targets, the best first − card. Only with 2 targets or more in his area | 68% → 29% (550 → 289) | 7% → 6% (1.1 → 0.9) | |
| Full Throttle (either) | - | What his fighter brings to the area and leaves behind, and his best attack there − card. Replaces his plain attack | 57% → 48% (382 → 370) | 32% → 29% (6.3 → 4.9) | |
| Combat Veteran | rule | 2.5 times the first activation − card | 10% → 13% (265 → 333) | <1% → <1% (1.9 → 2.4) | |
| Launch Reserves | rule | The shield each viper brings and its activation, more with more Cylon ships on the board − card | 2% → 10% (15 → 83) | 2% → 2% (0.7 → 0.6) | |
| Repair | finding 6 | As before. He now moves to a damaged location for it: worth the repair less the card, less a card more where the move costs one, more the more is damaged | 4% → 36% (21 → 335) | 1% → 3% (0.1 → 0.2) | |
| Build Nuke | rule | 1.05 − card, only below 2 nukes | 24% → 13% (179 → 111) | <1% → <1% (0.1 → 0.4) | |
| Raptor Specialist | rule | 0.4 − card: a raptor back where none is left, else an assault raptor. Cylon: never | 6% → 5% (99 → 100) | <1% → 0% (0.8 → 0) | |
| Test the Limits | rule | A jump space − half a Galactica location − card, plus a bonus that falls with each damaged location, Pegasus' too | 4% → 11% (25 → 63) | <1% → <1% (0.3 → 0.2) | |

## 4. Interrupt cards

`InterruptPolicy`. A play is worth what it changes less 1.2 times the card.

| Card | Changed by | What drives it now | Human | Hidden Cylon | Your rule |
|---|---|---|---|---|---|
| Strategic Planning | - | What +2 adds to the expected result, each result at its measured worth. Rolls not measured: a raider hit 0.4, heavy raider 0.8, basestar 0.9, fighter 0.5, Galactica 1 a step. "FTL Control": the population it saves | 68% → 62% (5524 → 5342) | 0% → 0% (0 → 0) | |
| Calculations | - | What it changes the rolled result to, exactly, by the same worths | 48% → 49% (409 → 442) | <1% → <1% (1.4 → 1.9) | |
| Evasive Maneuvers | - | After a hit: the steps the reroll at −2 is expected to save, at 0.75 each. Any piloted viper, his or another's. Never after a miss | 100% → 98% (1354 → 1483) | 0% → 0% (0 → 0) | |
| Run Interference | - | 0.25 per raider in his viper's area, half more with a civilian ship there | 99% → 93% (215 → 211) | 0% → 0% (0 → 0) | |
| Best of the Best | - | The raiders the roll destroys beyond his attack's one, more when the battle goes badly | 39% → 51% (86 → 73) | 0% → 0% (0 → 0) | |
| Major Victory | - | Half a morale at its worth now | 100% → 91% (208 → 212) | 0% → 0% (0 → 0) | |
| Declare Emergency | - | The better result at 2 less difficulty, or the fail "Iron Will" then prevents. Has to be worth twice the card | 80% → 80% (730 → 646) | <1% → <1% (0.1 → 0.2) | |
| Change of Plans | rule | As before. Hidden Cylon: also where a player he takes for human would leave the "Brig" | 62% → 66% (438 → 441) | 0% → 6% (0 → 11) | |
| Political Prowess | rule | Human: lets a prisoner out below his accusation threshold and keeps a suspect in; past the threshold sends him to the "Brig", past a little more out of the "Airlock". Hidden Cylon: gets himself out, keeps a human in | 95% → 82% (299 → 188) | 0% → 55% (0 → 23) | |

## 5. Skill checks

`SkillCheckPolicy`, with the gains of `CheckAbilities`.

### Cards before a check

A human plays a card when its gain beats its cost and what its strength would add in the check instead. One of each,
and one Reckless or "Restore Order" card at most. A Reckless card costs 0.5 more.

| Card | Changed by | What drives it now | Human | Hidden Cylon | Your rule |
|---|---|---|---|---|---|
| Investigative Committee | - | The sabotage it prevents: no Cylon puts a card against the check in sight | 43% → 35% (3641 → 3329) | 0% → 0% (0 → 0) | |
| Scientific Research | rule | Human: as before, only on a check of 2 colors at most. Cylon: never | 86% → 55% (2912 → 2221) | 0% → 0% (0 → 0) | |
| At Any Cost (Reckless) | rule | As before, and more for each Treachery card the others drew in the last two turns | 3% → 9% (175 → 553) | 3% → <1% (31 → 6.8) | |
| Jury Rigged (Reckless) | rule | Human: the odds at 4 less difficulty, more on 2 colors. Cylon: only to send a player he takes for human to the "Brig" or the "Airlock", or to get a Cylon out of the "Brig" | 16% → 49% (379 → 732) | 6% → 2% (29 → 8.9) | |
| Guts and Initiative (Reckless) | - | The odds without the Destiny cards | 14% → 12% (544 → 431) | 0% → 0% (0 → 0) | |
| Support the People (Reckless) | - | 0.6 per trusted human with 4 cards or less, less for suspects | 27% → 25% (795 → 806) | 0% → 0% (0 → 0) | |
| Restore Order | rule | The Treachery abilities it stops, by each player's suspicion, for half as much as before | 67% → 36% (1726 → 1154) | 0% → 0% (0 → 0) | |
| A Second Chance | rule | The odds of 4 over the difficulty × 0.6, for a trusted current player without a miracle token, on a check of 3 colors or more or with many cards in the hands | 21% → 4% (353 → 81) | 0% → 0% (0 → 0) | |

### Cards of strength 0 put in for their ability

Cards with strength go in by the check's odds against their cost, and aren't listed. "Exploit a Weakness", "A Better
Machine", "Personal Vices" and "Violent Outbursts" (3 to 5) go in for their strength too: nobody weighs what their
ability does.

| Card | Changed by | What drives it now | Human | Hidden Cylon | Your rule |
|---|---|---|---|---|---|
| Iron Will | - | The fail it prevents within 4, against the morale lost at 0 or less | 22% → 26% (1098 → 1136) | 0% → 0% (0 → 0) | |
| All Hands on Deck | - | His own strength 0 cards in the check as 1 each. Ignores the others' | 34% → 36% (938 → 927) | 0% → 0% (0 → 0) | |
| Trust Instincts | - | Two more Destiny cards at their average | 24% → 23% (1279 → 1106) | 0% → 0% (0 → 0) | |
| Establish Network | - | His own Engineering strength in the check again. Ignores the others' | 24% → 26% (904 → 868) | 0% → 0% (0 → 0) | |
| Install Upgrades | - | 0.3 per card drawn, by trust in the current player | 63% → 62% (522 → 479) | 0% → 0% (0 → 0) | |
| Protect the Fleet | - | 0.4 where vipers have work, else 0.1, with 3 Piloting strength in, by trust | 24% → 25% (500 → 463) | 0% → 0% (0 → 0) | |
| Quick Thinking | - | 0.15 by trust in the current player | 43% → 40% (1432 → 1262) | 0% → 0% (0 → 0) | |
| Red Tape | rule | Human: never. Cylon: 0.3 of a point off each card of the others, by the check's odds | 0% → 0% (0 → 0) | 0% → 36% (0 → 226) | |
| Dogfight | rule | 2 strength where the check counts Piloting, less the viper it may damage | 0% → 5% (0 → 72) | 0% → 0% (0 → 0) | |
| Force Their Hand | rule | Human: a current player without a Mutiny Card. Cylon: another current player who holds one | 0% → 42% (0 → 841) | 0% → 11% (0 → 65) | |
| Bait | finding 9 | Human: 3 raiders or more and no civilian ship in space. Cylon: raiders where its civilian ship lands, or next to it (0% → 30% (0 → 421) for revealed Cylons) | 0% → 3% (0 → 334) | 0% → 24% (0 → 273) | |
| Dradis Contact | finding 9 | Human: a space without raiders, no civilian ship in front of Galactica. Cylon: raiders already there or next to it, no jump near and no Treachery card in hand that hurts more; more with civilian ships there (0% → 16% (0 → 274) for revealed Cylons) | 0% → 21% (0 → 1433) | 0% → 18% (0 → 199) | |

## 6. Quorum Cards

`TurnPolicy`, with the values of `CardPlays`; "Arrest Order" is `AccusePolicy`'s. A resource counts at its worth now,
and 1.3 times for the one the objective takes most: morale at the Ionian Nebula and New Caprica, fuel at Earth. A
President keeps a card worth nothing now.

| Card | Changed by | What drives it now | Human | Hidden Cylon | Your rule |
|---|---|---|---|---|---|
| Inspirational Speech | finding 5 | 3 in 8 of a morale at its worth now | 1% → 13% (29 → 224) | 31% → 6% (56 → 15) | |
| Eulogy | finding 5 | A morale at its worth now | <1% → 61% (1.1 → 15) | 26% → 2% (1.9 → 0.1) | |
| Food Rationing | finding 5 | 3 in 8 of a food at its worth now | 1% → 9% (14 → 87) | 24% → 8% (24 → 9.5) | |
| Enact Production Quotas | finding 5 | A food for a morale, each at its worth now | 1% → 1% (7.0 → 10) | 15% → 1% (8.9 → 1.1) | |
| Establish Dogsville | finding 5 | A population for a morale, each at its worth now | 1% → 3% (8.0 → 22) | 2% → <1% (1.1 → 0.2) | |
| Unsavory Connections | finding 5 | The resource at its worth now, less 2 random cards and 2 Treachery cards | 2% → 23% (9.6 → 76) | 1% → 8% (0.8 → 4.5) | |
| Authorization of Brutal Force | finding 5 | The Cylon ships it destroys, by the danger of each, less 2 in 8 of a population | <1% → 22% (5.5 → 111) | 32% → 2% (22 → 1.8) | |
| Civilian Self Defense | finding 5 | The Cylon ship it hits, less 2 in 8 of a civilian ship | <1% → 4% (4.8 → 18) | 14% → 1% (7.3 → 1.0) | |
| Resources for Galactica | finding 5 | The location or vipers it repairs, as "Repair" | 1% → 27% (8.2 → 79) | 28% → 1% (12 → 0.7) | |
| Accept Prophecy | finding 10 | A card and, for a trusted President, a little protection. Neutral for a Cylon | 1% → 8% (7.9 → 39) | 16% → 1% (8.7 → 0.8) | |
| Consult the Oracle | finding 10 | 0.2, a look. Neutral for a Cylon | 1% → 4% (7.8 → 21) | 17% → 41% (9.4 → 18) | |
| Release Cylon Mugshots | finding 8 | A look at one random card, worth more on a suspect, less 3 in 8 of a morale | 1% → <1% (8.2 → 5.4) | 29% → <1% (12 → 0.6) | |
| Assign Vice President | finding 8 | 0.3 × trust in the holder. Neutral for a Cylon | 1% → 35% (6.6 → 72) | 38% → 34% (15 → 12) | |
| Assign Mission Specialist | finding 8 | 0.3 × trust in the holder. Neutral for a Cylon | 1% → 34% (7.9 → 69) | 35% → 30% (15 → 10) | |
| Assign Arbitrator | finding 8 | 0.3 × trust in the holder. Neutral for a Cylon | 1% → 35% (7.8 → 75) | 37% → 34% (15 → 11) | |
| ... used by its holder | - | always passed | 0% → 0% (0 → 0) | 0% → 0% (0 → 0) | |
| Assign Chief of Staff | finding 8 | 0.3 × trust in the holder. Neutral for a Cylon | 1% → 34% (7.7 → 72) | 36% → 34% (14 → 11) | |
| ... used by its holder | - | always passed | 0% → 0% (0 → 0) | 0% → 0% (0 → 0) | |
| Probation | finding 8 | More on a suspect, never himself. Neutral for a Cylon | 1% → 1% (7.8 → 7.6) | 2% → 5% (1.1 → 3.9) | |
| ... used by the President | - | always passed | 0% → 0% (0 → 0) | 0% → 0% (0 → 0) | |
| Presidential Order | finding 8 | The title for a player trusted more than its holder | 2% → 7% (8.1 → 31) | 3% → 3% (1.8 → 2.0) | |
| Presidential Pardon | finding 8 | The release of a trusted prisoner; against for a suspect | 1% → 32% (3.8 → 45) | <1% → <1% (0.1 → 0.2) | |
| Encourage Mutiny | finding 8 | 6 in 8 of the title for a player trusted more than the Admiral, less 2 in 8 of a morale | 1% → <1% (5.2 → 1.3) | <1% → <1% (0.3 → 0.2) | |
| Resignation | finding 10 | A card, against the title of a President the seat trusts | 1% → <1% (8.0 → 0.7) | 4% → 19% (2.8 → 12) | |
| Arrest Order | finding 3 | The most suspect player past his threshold (95%) | 7% → 1% (57 → 13) | 6% → 2% (6.7 → 3.4) | |
| Execute Prisoner | finding 8 | Only a player he knows to be a Cylon | 1% → <1% (5.0 → 0.1) | 1% → 0% (0.3 → 0) | |

## 7. Mutiny Cards

`TurnPolicy`, with the values of `CardPlays`: what the card does for the humans on this board, and 0.6 or 0.9 for the
"Brig" the next one brings. A hidden Cylon plays it for its harm: the table expects Mutiny Cards to be played. A
revealed Cylon holds none.

| Card | Changed by | What drives it now | Human | Hidden Cylon | Your rule |
|---|---|---|---|---|---|
| Weapons Armed | board | 0.3 − the raiders each basestar launches (2 each) | 22% → 13% (149 → 89) | 14% → 61% (12 → 36) | |
| Send a Message | finding 2 | Half the worst centurion aboard, less a Galactica damage | <1% → 8% (11 → 57) | 6% → 58% (5.9 → 36) | |
| The Strong Survive | board | A jump space less the civilian ship lost | 13% → 4% (109 → 29) | 24% → 61% (20 → 40) | |
| Scavenging for Parts | board | The civilian ship's escort less a Galactica damage | 14% → 6% (104 → 40) | 27% → 61% (20 → 36) | |
| Make a Deal | finding 2 | The prisoner's release by trust, less a Mutiny Card for the player he names | <1% → 63% (4.7 → 182) | 7% → 49% (4.1 → 22) | |
| Set the Agenda | board | 0.2 × trust in the President | 7% → 19% (46 → 114) | 49% → 55% (24 → 30) | |
| Selfish Act | board | 2 cards for himself | 4% → 31% (42 → 201) | 42% → 63% (27 → 42) | |
| Panic | board | A viper's activation less the civilian ship in the raiders' reach | 4% → 8% (42 → 64) | 41% → 60% (25 → 40) | |
| Betrayal of Trust | board | A look less 2 Treachery cards | 5% → 14% (45 → 106) | 41% → 58% (28 → 38) | |
| Assume Command | board | The Admiral's title for himself against its holder, by trust, less the cards it costs | <1% → 18% (3.1 → 48) | 36% → 76% (13 → 25) | |
| Impeachment | board | The President's title for himself against its holder, by trust, less the cards it costs | <1% → 20% (5.2 → 70) | 37% → 57% (18 → 27) | |
| Blackmail | board | 3 cards from a President he trusts less than himself | 2% → 17% (9.6 → 83) | 36% → 57% (15 → 28) | |
| Ruined Reputation | board | 2 cards for the target, and 4 in 8 of the "Brig", by trust | 2% → 13% (13 → 111) | 30% → 63% (22 → 45) | |
| Violent Protest | board | 2 cards for himself, less the President sent to "Sickbay" | 1% → 8% (12 → 70) | 32% → 61% (23 → 42) | |
| Unauthorized Usage | board | The nuke's hit where it lands, less every nuke after the first | 1% → 30% (5.2 → 77) | 37% → 70% (15 → 25) | |
| Armed Resistance | board | 0.2, less the Admiral sent to "Sickbay" | <1% → 3% (4.6 → 27) | 5% → 59% (4.5 → 39) | |
| Peaceful Resistance | board | Himself to "Sickbay" and 4 in 8 of the Admiral to the "Brig", by trust | <1% → 3% (5.2 → 24) | 4% → 53% (4.3 → 34) | |
| Controversial Speech | board | 3 in 8 of a morale at its worth now, less 5 in 8 of a Treachery card for each player | <1% → 25% (6.7 → 177) | 3% → 56% (3.0 → 37) | |
| Necessary Risk | board | A food at its worth now, less a basestar, 3 raiders and up to 3 civilian ships in their reach | 1% → <1% (8.2 → 3.9) | 6% → 64% (5.7 → 38) | |
| Feed the People | board | A food at its worth now, less 2 jump spaces | <1% → 10% (2.5 → 82) | <1% → 58% (0.1 → 38) | |
| Bait and Switch | board | 2 cards less 2 Treachery cards in the Destiny deck | <1% → 11% (1.7 → 88) | <1% → 61% (0.1 → 40) | |
| Clipped Wings | board | The damaged vipers repaired, less what the vipers in space hold off and 2 Treachery cards | <1% → 53% (1.0 → 192) | <1% → 40% (0.1 → 19) | |

## 8. Character abilities

### "Action:"

`TurnPolicy`, with the values of `CardPlays`, 0.25 more for spending no card, less the once-per-game cost. ◆ is once per
game. A Cylon Leader's column counts his uses on either side.

| Ability | Character | Changed by | What drives it now | Human | Hidden Cylon | Your rule |
|---|---|---|---|---|---|---|
| ◆ Discharge of a Firearm | Cally | finding 4 | Human: only a player he knows to be a Cylon. Hidden Cylon: a human he can shoot without showing himself | 6% → 0% (56 → 0) | <1% → <1% (0.5 → 0.4) | |
| ◆ Coup | Gaeta | finding 8 | The title against the Admiral's trust, and the way out of the "Brig" | 6% → 27% (14 → 39) | <1% → 0% (0.1 → 0) | |
| ◆ Declare Martial Law | Saul Tigh | finding 8 | The Admiral's trust against the President's | 7% → 2% (50 → 16) | 1% → 0% (1.3 → 0) | |
| ◆ Cylon Detector | Baltar | finding 8 | A look, worth more on a suspect with a title | 4% → 22% (27 → 81) | 0% → <1% (0 → 0.2) | |
| Cult Leader | Baltar (alt.) | finding 8 | A token to a player he trusts, or from a suspect | 7% → 4% (67 → 31) | <1% → <1% (0.6 → 0.2) | |
| ◆ Broadcast | Baltar (alt.) | finding 7 | 2 of the resource at its worth now | 9% → 62% (0.8 → 1.2) | 0% → 0% (0 → 0) | |
| ◆ Blind Jump | Cain | finding 7 | 1.7 distance and the Cylon ships it escapes, less 2 civilian ships | 13% → 15% (72 → 89) | 1% → 0% (1.0 → 0) | |
| ◆ Skilled Politician | Roslin | finding 7 | The best of 4 Quorum Cards on this board | 6% → 6% (51 → 49) | <1% → 0% (0.1 → 0) | |
| ◆ CAG | Apollo | finding 7 | The best 6 viper activations | - → 50% (0 → 0.1) | - | |
| ◆ Sacrifice | Kat | finding 7 | The Cylon ships destroyed, less the civilian ones and himself to "Sickbay" | 100% → - (0.1 → 0) | - | |
| ◆ Organized | Hoshi | finding 7 | The best actions of 3 different locations | 6% → 30% (39 → 113) | 2% → <1% (1.8 → 0.1) | |
| Star Player | Anders | finding 8 | The new cards of a color he needs against the weakest he discards | 22% → 11% (5.0 → 2.0) | 5% → 0% (0.1 → 0) | |
| Treatment | Cottle | finding 8 | 2 cards for a player by trust | 9% → 10% (206 → 213) | <1% → <1% (1.3 → 1.8) | |
| ◆ Quarantine | Cottle | finding 7 | A civilian ship in space, a little | <1% → <1% (6.4 → 1.5) | 0% → 0% (0 → 0) | |
| ◆ Unconventional Tactics | Zarek | finding 7 | A resource for a population, each at its worth now | 9% → 5% (59 → 44) | <1% → 0% (0.1 → 0) | |
| ◆ Abuse Power | Zarek (alt.) | finding 7 | The best of 4 Mutiny Cards for his side | 4% → 3% (32 → 25) | 0% → 0% (0 → 0) | |
| ◆ Influential | Tory Foster | finding 7 | A look for a trusted President | 4% → <1% (33 → 9.2) | 0% → 0% (0 → 0) | |
| ◆ Attorney | Romo Lampkin | - | **Board**: frees himself above all, or a player he trusts, by the action where he goes. Pays the once-per-game cost | 30% → 30% (67 → 59) | 0% → 0% (0 → 0) | |

| Cylon Leader's ability | Character | Changed by | What drives it now | Leader | Your rule |
|---|---|---|---|---|---|
| Primacy | Cavil | finding 11 | A basestar, or raiders and a civilian ship, for his side, and "End the Chase"'s damage | 2% → 81% (2.6 → 130) | |
| ◆ Don't Trust Anyone | D'Anna Biers | finding 11 | A Super Crisis Card, on the Cylons' side | <1% → 3% (0.8 → 3.9) | |
| Visions | D'Anna Biers | finding 11 | A look, for the Motive Cards it serves, and against her Infiltration | <1% → 9% (0.7 → 5.1) | |
| ◆ Cryptic Message | Leoben Conoy | finding 11 | The hands exchanged, by trust in each | 1% → 4% (2.0 → 4.4) | |
| ◆ Resolute | Athena | finding 11 | The best action of the location | 2% → 37% (2.5 → 26) | |

### "Movement:" (Cylon Leaders)

| Ability | Character | Changed by | What drives it now | Leader | Your rule |
|---|---|---|---|---|---|
| Intimate | Caprica Six | finding 11 | The card and the color, for his side | 6% → 60% (7.0 → 73) | |
| ◆ Aggressive Tactics | Cavil | finding 11 | 2 actions | 3% → 27% (3.4 → 23) | |
| Glimpse the Face of God | Leoben Conoy | finding 11 | 0.2, a look, for the Motive Cards it serves | 10% → 38% (13 → 45) | |

### Offered when something happens

`AbilityPolicy`, but for the four on a die roll (`InterruptPolicy`) and "Escort" (`CombatPolicy`). "The use" is the
once-per-game cost.

| Ability | Character | Changed by | What drives it now | Human | Hidden Cylon | Your rule |
|---|---|---|---|---|---|---|
| ◆ Secret Destiny | Starbuck | finding 1 | An average crisis against this one, less the use | <1% → 10% (2.0 → 272) | <1% → <1% (0.1 → 8.1) | |
| ◆ Choose a Different Path | Lee Adama | finding 2 | The crisis gone, for 5 of the current player's Skill Cards, less the use | 33% → 21% (89 → 77) | 34% → 37% (17 → 22) | |
| ◆ Moral Compass | Helo | finding 7 | The better section, less the use | 12% → 9% (84 → 77) | 5% → <1% (8.2 → 0.7) | |
| ◆ Mysterious Intuition | Boomer | finding 7 | The result he picks against the expected one, less the use | 24% → 12% (262 → 208) | 26% → 1% (57 → 6.0) | |
| ◆ Command Authority | William Adama | finding 7 | 0.2 per card of the check that fits his hand, less the use | 11% → 41% (96 → 132) | 14% → 2% (24 → 2.9) | |
| ◆ Manipulative | Ellen Tigh | finding 7 | 0.5 for the turn's title, more the less its holder is trusted, less the use | 18% → 34% (86 → 120) | 21% → 7% (19 → 6.4) | |
| ◆ Blind Devotion | Chief Tyrol | finding 7 | A color the check doesn't count, by the check's stakes and how often the color comes, less the use | 11% → 13% (246 → 263) | 18% → 18% (82 → 71) | |
| ◆ Fast Learner | Dualla | finding 7 | The three cards by the need for their color, less the use. Then they go into the check by its odds (62% → 57% (151 → 158)) | 11% → 14% (244 → 276) | 19% → 12% (82 → 59) | |
| ◆ Escort | Hot Dog | finding 7 | The civilian ship's cargo against a viper, less the use | 71% → 80% (235 → 251) | 69% → 100% (52 → 55) | |
| ◆ No One Gets Left Behind | Helo (alt.) | finding 7 | 2 population for a fuel, each at its worth now, less the use | 100% → - (0.1 → 0) | - | |
| ◆ Longshot | Anders | finding 7 | The best face against the expected roll, less the use | 14% → - (0.1 → 0) | - | |
| Hotshot | Kat | - | The card's strength + 2 against the expected roll − card | 51% → 72% (2.0 → 2.4) | - → 100% (0 → 0.1) | |
| ECO Officer | Helo | - | Rerolls a result worse than the expected one | 51% → 46% (188 → 208) | 41% → 46% (11 → 13) | |
| FTL Operator | Gaeta | - | As "ECO Officer", on "FTL Control" | 62% → 58% (151 → 147) | 39% → 40% (13 → 16) | |
| Cylon Hatred | Saul Tigh | - | Always. Ignores who is accused: 31 of 138 times himself | 100% → 88% (104 → 23) | 50% → 59% (12 → 4.0) | |
| Intolerant | Cain | - | Never executes, always the "Brig" | 0% → 0% (0 → 0) | 0% → 0% (0 → 0) | |
| Friends in Low Places | Zarek | - | Easier for a prisoner he trusts, harder for a suspect | 100% → 83% (207 → 110) | 50% → 50% (11 → 8.3) | |
| Quick Fix | Cally | - | Takes out the card that hurts the check's odds most | 90% → 76% (695 → 537) | 75% → 76% (97 → 94) | |
| Necessary Steps | Zarek (alt.) | - | The Mutiny Card with the least harm to the player who draws, more so for a suspect | 100% → 100% (891 → 1075) | 100% → 100% (123 → 138) | |
| Politically Adroit | Ellen Tigh | - | A trusted player there gets her cheapest card, she draws 2. Always when one is there | 100% → 92% (263 → 212) | 100% → 68% (29 → 16) | |
| Memento | Hot Dog | - | Always | 100% → 88% (1494 → 1405) | 50% → 49% (141 → 143) | |
| Adaptable | Tory Foster | - | Always | 100% → 88% (38 → 114) | 47% → 50% (9.9 → 8.4) | |
| Recon | Boomer | - | Always. Where the card goes back reads the board | 100% → 88% (1851 → 1622) | 50% → 50% (104 → 105) | |
| Forward Thinker | Lee Adama | - | Always, the action where he stands | 100% → 87% (76 → 59) | - → 75% (0 → 0.2) | |
| Maintenance Engineer | Chief Tyrol | - | Always | 100% → 88% (5.8 → 57) | 0% → - (0 → 0) | |
| Alert Viper Pilot | Apollo | - | Always, whichever viper and area | 100% → 91% (2.2 → 2.6) | 25% → 67% (0.1 → 0.2) | |
| Dutiful | Hoshi | - | Always, and pays a random card of his hand | 100% → 100% (112 → 170) | 100% → 80% (0.1 → 0.4) | |
| Raptor Pilot | Helo (alt.) | - | Which deck he looks at is random. Where the cards go back reads the board | 100% → 100% (0.2 → 0.4) | 100% → 100% (0.2 → 0.3) | |

| Cylon Leader's ability | Character | Changed by | What drives it now | Leader | Your rule |
|---|---|---|---|---|---|
| ◆ Human Delusion | Caprica Six | finding 7 | The cards' effect on the check's odds, less the use | <1% → 1% (1.2 → 3.5) | |
| ◆ Modifications | Simon O'Neill | finding 7 | The activation that suits his side against the card's own, less the use | 11% → 22% (29 → 30) | |
| ◆ Meticulous | Aaron Doral | finding 7 | The extra action, less the use | 100% → 100% (0.5 → 0.5) | |
| For Love, a forced discard | Athena | - | 0.3 as help for the humans, so never on the Cylons' side. Ignores who discards | 19% → 27% (68 → 87) | |
| For Love, a card paid | Athena | - | Always passed | 0% → 0% (0 → 0) | |

## 9. Titles, Loyalty Cards and accusations

`TurnPolicy` for the title actions and the Personal Goal, `AccusePolicy` for the accusations, `RevealPolicy` for the
reveal.

| Play | Changed by | What drives it now | Human | Hidden Cylon | Your rule |
|---|---|---|---|---|---|
| President draws a Quorum Card | finding 5 | 0.3, less with every Quorum Card already in hand | 11% → 5% (1000 → 445) | 22% → 17% (233 → 189) | |
| "Quorum Chamber": then draw another or play one | finding 5 | Another card, or the best Quorum Card in his hand, by their worth now | 33% → 22% (20 → 125) | - → 67% (0 → 24) | |
| Admiral launches a nuke | - | 6 in 8 of the Cylon ships in the area, up to double and more when the battle goes badly, − 1.5 | 32% → 32% (1594 → 1488) | <1% → <1% (1.5 → 4.5) | |
| CAG: an unmanned viper, then another action | - | The activation + 0.4, only where the activation does something | 38% → 41% (1561 → 1432) | 4% → 3% (3.7 → 1.9) | |
| CAG passes the title | - | The activation − 0.2. Who gets it is random | 2% → 4% (198 → 404) | 1% → <1% (12 → 11) | |
| "Admiral's Quarters" | finding 3 | The most suspect player past his threshold (95%); he moves there for it | 94% → 83% (816 → 136) | 35% → 32% (146 → 89) | |
| "Airlock" | finding 3 | A suspect in the "Brig" past his threshold, or anyone he knows to be a Cylon | 70% → 1% (7.1 → 0.2) | 50% → 0% (0.4 → 0) | |
| Personal Goal | - | 2.5 or more: before almost anything else. Kept short of 7 distance while its resource is above 3 | not measured: off in these games | - | |
| Cylon reveal | - | Found out (60% exposed, card seen, accused into the "Brig", stuck there), or a power worth 4 or more | - | 25% → 24% (1088 → 1044) | |

A revealed Cylon goes where his action hurts the humans most ("Caprica", the "Cylon Fleet", the "Resurrection Ship")
and plays his worst Super Crisis Card for them. A Cylon Leader reveals a Motive Card as soon as he may.

## 10. Other choices

| Choice | Decided now by | Measured | Your rule |
|---|---|---|---|
| "A Civilian Convoy": 1 morale for 1 fuel | Human: the fuel when morale is higher. Cylon: the opposite, until he is nearly exposed | not counted | |
| How many damage tokens "Damage Galactica" takes from which pile | Human: as many as he can from Pegasus. Cylon: from Galactica, until he is nearly exposed | Rare: 3.5 → 2.1 by humans | |
| A Crossroads Card's target | What each card does to its target, by trust | "Testimony" named a Cylon 32% → 58% of the time, "Strange Music" himself 26% → 10% | |
| An effect that may free a player from the "Brig" or "Detention" | Himself, or a player he trusts | 64% → 86% (56 → 72) | |
| Which raiders "Scanned" (a Crossroads Card) takes off the board | Human: those next to civilian ships. Cylon: the others | not counted | |
| Whether to send somebody to the "Brig" where a card says "may" | Human: a player past his accusation threshold. Cylon: always a human | 88% → 75% (145 → 127), hidden Cylons 94% → 100% (42 → 47) | |
| An ally's target | Bad effects to suspects, good ones to trusted players; a Cylon the opposite | "Saul Tigh" named a Cylon 15% → too few of the time | |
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
