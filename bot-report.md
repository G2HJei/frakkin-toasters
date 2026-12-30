# Bot report

What "Steady" bots do with the game when they play each other, talking in its chat: 20,000 games, 1,000 for each player count (3 to 7) and objective (Kobol, Earth, the Ionian Nebula, New Caprica).

## Summary

- **The humans win 14.3%** (95% CI 13.8–14.8%): Kobol 21%, Earth 14%, Ionian Nebula 13%, New Caprica 9%. The best cell is Kobol with 4 players (33.8%), the worst New Caprica with 7 players (5.2%).
- **The number of Cylons weighs heavily**: 68% of the games won without one (nearly all of those with 3 or 4 players), 17% against one, 8% against two.
- **Population is what runs out.** It is the lowest resource in 54% of the losses, morale in 25%, fuel in 18%, food in 3%. Raiders destroying civilian ships give the last blow in 44% of the games lost to an empty resource. Over a whole game the options of Crisis Cards without a check take the most (29% of all resources lost).
- **The humans often agree, but late with confidence.** In 57% of the turns with a hidden Cylon all of them have the same real Cylon as top suspect, in 22% the same innocent. All of them past 60%, where they distrust him, is rarer: 5% of the cases in round 1, 29% in round 4, 33% in round 6. It ever happens to 74% of the Cylons, first in round 3.5 (turn 16) on average.
- **A hidden Cylon does pick out the other one**, better than chance: his top suspect is the other Cylon in 51% of the readings, against 21% by chance. He is less often sure: 41% ever have the other past 60%, 22% past 95%.
- **Skill checks: 54% pass, 3% partly pass, 43% fail.** A pass has 6.4 strength to spare, a fail is 9.3 short.
- **Hidden Cylons spike 32% of the checks they can**, with 6.1 strength; 25% of the spikes change the result. The humans' suspicion of the spiker goes from 47% to 70%, that of an innocent who helped in the same check moves by +0.2 points. With the cards face up it goes from 59% to 94%.
- **The "Admiral's Quarters" is rare (0.30 checks a game) and passes 42%.** Hidden Cylons call 29% of them, mostly on humans the table doesn't suspect, and those pass 10%. A human's call on a Cylon passes 52%; the target stands at 92% then.
- **A Cylon is at 79% when he is revealed**, and 76% of the reveals come when every human distrusts him already. 89% of the Cylons are revealed before the end.
- **Nukes work**: 1.6 a game, 95% of those aimed at a basestar destroy one, and 5% hit a civilian ship too.
- **The bots talk**: 68 lines a game by humans, 4 by hidden Cylons. Where a human said that he passes a check alone, and put in the cards for it, it passed in 94% of the cases. Of the humans' promises of cards 89% were kept in full, and they did what they had promised with 99% of the "Executive Orders" they asked for and got.

Contents: [wins](#1-how-often-the-humans-win) · [losses](#2-why-the-humans-lose) · [suspicion](#3-suspicion) · [Skill Cards](#4-skill-cards-played-for-their-text) · [Quorum Cards](#5-quorum-cards) · [Mutiny Cards](#6-mutiny-cards) · [abilities](#7-character-abilities-a-player-may-pass-on) · [nukes](#8-nukes) · [locations](#9-locations) · [skill checks](#10-skill-checks) · [sabotage](#11-sabotage-a-hidden-cylon-against-a-check) · ["Admiral's Quarters"](#12-the-admirals-quarters) · [reveals](#13-cylon-reveals) · [more](#14-more) · [talk](#15-talk)

## How it was made

- Seeds 1 to 1,000 for each of the 20 cells of player count and objective, on 2026-12-30, with the code that lets the bots talk (after `f2b3d5d7`). That is 20,000 games. The total win rate carries a standard error of 0.25 points, that of a cell one of about 1.1.
- Every seat is a "Steady" bot, humans and Cylons alike, on the lobby's default options (no Personal Goals, no Final Five, no waiting for interrupt cards) and with the recommended auto-pass settings. The bots talk; what that changes, and how they do with the options recommended for a practice game, is in [section 15](#15-talk). A total over all games weighs the 20 cells the same.
- The numbers come from the games' journals, played again fact by fact. What a bot suspected at a moment is computed again from what its seat had seen and heard by then, with the bots' own code: on 40 games it was the same as in the game itself at every pause (95,266 readings). On 200 games (seeds 1 to 10 of each cell) the unmodified arena gave the same winners, turns, distances and numbers of checks, nukes, jumps, activated locations, played cards and reveals.
- For speed the games ran on a copy of the code with caches added to the legal answers, the bots' reading of the journal and their suspicion. Of 200 whole games (seeds 1 to 10 of each cell) played with and without them every record was the same.
- Every game came to an ending. No bot fell back to a default answer.
- "Human", "hidden Cylon", "revealed Cylon" and "Cylon Leader" are what a player really was at that moment. A share of a small number of cases can be far off: the tables show the counts.
- This describes bots, not people. Where a table shows a difference between two groups of games, it doesn't show that one causes the other.

## 1. How often the humans win

Share of games the humans won, 1,000 games per cell (the standard error of a cell is about 1.1 points; of a row, column or total less).

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 22.9% | 33.8% | 14.9% | 20.8% | 15.0% | 21.5% |
| Earth | 13.7% | 21.4% | 9.3% | 16.1% | 9.0% | 13.9% |
| Ionian Nebula | 15.6% | 20.3% | 8.3% | 12.1% | 7.4% | 12.7% |
| New Caprica | 11.2% | 15.7% | 5.8% | 7.2% | 5.2% | 9.0% |
| **All** | 15.8% | 22.8% | 9.6% | 14.1% | 9.2% | **14.3%** |

With the 95% confidence interval:

|  | Games | Humans won | Cylons won | No ending | Humans' share (95% CI) |
|---|---:|---:|---:|---:|---:|
| 3 players | 4,000 | 634 | 3,366 | 0 | 15.8% (14.8–17.0) |
| 4 players | 4,000 | 912 | 3,088 | 0 | 22.8% (21.5–24.1) |
| 5 players | 4,000 | 383 | 3,617 | 0 | 9.6% (8.7–10.5) |
| 6 players | 4,000 | 562 | 3,438 | 0 | 14.1% (13.0–15.2) |
| 7 players | 4,000 | 366 | 3,634 | 0 | 9.2% (8.3–10.1) |
| Kobol | 5,000 | 1,074 | 3,926 | 0 | 21.5% (20.4–22.6) |
| Earth | 5,000 | 695 | 4,305 | 0 | 13.9% (13.0–14.9) |
| Ionian Nebula | 5,000 | 637 | 4,363 | 0 | 12.7% (11.8–13.7) |
| New Caprica | 5,000 | 451 | 4,549 | 0 | 9.0% (8.3–9.8) |
| **All** | 20,000 | 2,857 | 17,143 | 0 | 14.3% (13.8–14.8) |

### Length

Rounds played (a round is one turn per player). Turns per player fall with more players, turns in all stay about the same.

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 11.2 (34 turns) | 8.6 (34 turns) | 6.3 (32 turns) | 5.4 (33 turns) | 4.7 (33 turns) | 7.3 (33 turns) |
| Earth | 11.6 (35 turns) | 8.9 (36 turns) | 6.5 (33 turns) | 5.7 (34 turns) | 4.7 (33 turns) | 7.5 (34 turns) |
| Ionian Nebula | 10.9 (33 turns) | 8.2 (33 turns) | 6.2 (31 turns) | 5.2 (31 turns) | 4.4 (31 turns) | 7.0 (32 turns) |
| New Caprica | 12.2 (36 turns) | 9.5 (38 turns) | 7.0 (35 turns) | 6.0 (36 turns) | 5.0 (35 turns) | 7.9 (36 turns) |
| **All** | 11.5 (34 turns) | 8.8 (35 turns) | 6.5 (33 turns) | 5.6 (34 turns) | 4.7 (33 turns) | **7.4 (34 turns)** |

Won games last 8.2 rounds, lost ones 7.3. The fleet traveled 8.7 distance in won games and 6.6 in lost ones.

### By the number of Cylons

Players who held a "You Are a Cylon" card at some point, and whether a Cylon Leader played.

| Cylon players | Cylon Leader | Games | Humans won |
|---|---|---:|---:|
| 0 | no | 877 | 68.5% (65.4–71.5) |
| 1 | no | 8,421 | 16.2% (15.4–17.0) |
| 1 | yes | 622 | 21.7% (18.6–25.1) |
| 2 | no | 6,702 | 7.9% (7.3–8.6) |
| 2 | yes | 3,368 | 6.9% (6.1–7.8) |

By player count, humans' wins with that many Cylons dealt (games in brackets):

| Players | 0 Cylons | 1 Cylon | 2 Cylons | 3 Cylons |
|---|---:|---:|---:|---:|
| 3 | 67.4% (503) | 8.4% (3,497) | - | - |
| 4 | 71.0% (369) | 17.9% (3,631) | - | - |
| 5 | - | 28.1% (722) | 5.5% (3,276) | - |
| 6 | - | 37.1% (571) | 10.2% (3,426) | - |
| 7 | 0.0% (10) | 21.7% (622) | 6.9% (3,368) | - |

Cylons already there at the start (the rest are dealt in the Sleeper Agent phase):

| Cylons at the start | Games | Humans won |
|---|---:|---:|
| 0 | 7,839 | 24.3% (23.4–25.3) |
| 1 | 9,875 | 8.7% (8.2–9.3) |
| 2 | 2,286 | 3.7% (3.0–4.6) |

### Hidden to the end or revealed

| Cylon players | of them revealed | Games | Humans won |
|---|---:|---:|---:|
| 1 | 0 | 542 | 17.2% (14.2–20.6) |
| 1 | 1 | 8,501 | 16.5% (15.7–17.3) |
| 2 | 0 | 267 | 4.5% (2.6–7.7) |
| 2 | 1 | 2,268 | 7.9% (6.9–9.1) |
| 2 | 2 | 7,535 | 7.6% (7.0–8.2) |

The two rows of a pair don't compare like with like: a Cylon who stays hidden is often one whose game ended early, and one card dealt late has less time to be revealed.

### Resources at the end

|  | Fuel | Food | Morale | Population | Damaged locations | Nukes left |
|---|---:|---:|---:|---:|---:|---:|
| Humans won | 2.9 | 4.8 | 3.6 | 3.0 | 1.2 | 0.16 |
| Humans lost | 3.2 | 4.8 | 2.9 | 1.7 | 2.1 | 0.29 |

### How a game stands and what comes of it

Humans' wins by the lowest resource when the fleet first had that distance behind it. It shows where games are decided.

| Distance reached | Games that got there | Lowest 0–2 | 3–4 | 5–6 | 7 or more |
|---|---:|---:|---:|---:|---:|
| 2 | 19,905 | 0.0% (171) | 5.8% (1,649) | 14.5% (12,155) | 16.8% (5,930) |
| 4 | 18,965 | 2.3% (1,359) | 11.8% (7,246) | 18.7% (9,463) | 22.6% (897) |
| 6 | 14,708 | 10.6% (4,427) | 20.6% (7,007) | 28.6% (3,105) | 33.7% (169) |

Mean resources and distance at the start of a round, in games won / lost:

|  | Fuel | Food | Morale | Population | Distance |
|---|---:|---:|---:|---:|---:|
| Round 1 | 7.8 / 7.8 | 7.8 / 7.7 | 9.6 / 9.5 | 11.7 / 11.6 | 0.2 / 0.2 |
| Round 2 | 7.0 / 6.9 | 7.2 / 7.2 | 8.6 / 8.3 | 10.4 / 10.0 | 1.7 / 1.6 |
| Round 3 | 6.1 / 6.0 | 6.8 / 6.7 | 7.7 / 7.2 | 9.0 / 8.2 | 3.5 / 3.1 |
| Round 4 | 5.3 / 5.3 | 6.4 / 6.2 | 6.8 / 6.2 | 7.7 / 6.7 | 5.0 / 4.2 |
| Round 5 | 4.7 / 4.8 | 6.0 / 5.9 | 6.0 / 5.4 | 6.6 / 5.7 | 6.1 / 5.0 |
| Round 6 | 4.3 / 4.4 | 5.7 / 5.6 | 5.5 / 4.8 | 5.9 / 5.1 | 6.8 / 5.5 |
| Round 7–9 | 4.0 / 4.1 | 5.5 / 5.3 | 4.9 / 4.3 | 5.2 / 4.5 | 7.4 / 5.9 |
| Round 10+ | 3.6 / 3.7 | 5.1 / 4.9 | 4.0 / 3.4 | 4.1 / 3.6 | 8.1 / 6.6 |

What stood on the board at the start of a turn:

|  | Raiders | Basestars | Civilian ships in space | Vipers in space | Centurions on the track |
|---|---:|---:|---:|---:|---:|
| Round 1 | 3.53 | 0.85 | 2.36 | 1.85 | 0.03 |
| Round 2 | 3.31 | 0.64 | 3.67 | 0.96 | 0.12 |
| Round 3 | 4.29 | 0.76 | 4.20 | 0.66 | 0.27 |
| Round 4 | 5.18 | 0.81 | 3.89 | 0.64 | 0.46 |
| Round 5 | 5.65 | 0.81 | 3.44 | 0.68 | 0.61 |
| Round 6 | 5.92 | 0.82 | 3.05 | 0.71 | 0.70 |
| Round 7–9 | 6.20 | 0.86 | 2.61 | 0.78 | 0.75 |
| Round 10+ | 6.99 | 0.98 | 2.02 | 0.86 | 0.77 |

### By character

For each character: the humans' wins in games where it was played by a human, the Cylons' wins in games where it was played by a Cylon (dealt a "You Are a Cylon" card at any point). Cylon Leaders are listed apart. Characters are dealt unevenly over player counts and objectives, so a small difference may come from there. "Won by its player" counts a win for whoever held the character at the end.

| Character | Games as a human | Humans won | Games as a Cylon | Cylons won |
|---|---:|---:|---:|---:|
| Helena Cain | 2,412 | 17.8% | 903 | 89.7% |
| Sharon "Boomer" Valerii | 4,231 | 17.4% | 2,508 | 88.0% |
| William Adama | 2,324 | 16.8% | 886 | 91.3% |
| Felix Gaeta | 2,295 | 16.4% | 910 | 91.6% |
| Brendan "Hot Dog" Costanza | 4,916 | 16.3% | 2,030 | 90.4% |
| Romo Lampkin | 2,274 | 16.1% | 819 | 89.4% |
| Tom Zarek | 1,990 | 16.0% | 752 | 86.8% |
| Gaius Baltar | 1,915 | 15.9% | 1,145 | 90.3% |
| Karl "Helo" Agathon | 2,272 | 15.4% | 901 | 89.9% |
| Lee Adama | 2,137 | 15.4% | 906 | 88.7% |
| Louis Hoshi | 2,448 | 15.3% | 858 | 91.1% |
| Ellen Tigh | 2,321 | 15.3% | 839 | 88.2% |
| Tory Foster | 2,334 | 14.6% | 848 | 88.9% |
| Saul Tigh | 2,354 | 14.5% | 878 | 91.1% |
| Kara "Starbuck" Thrace | 4,741 | 14.4% | 1,960 | 91.1% |
| Tom Zarek (alternate) | 2,178 | 14.4% | 832 | 90.6% |
| Laura Roslin | 2,153 | 14.2% | 852 | 88.7% |
| Anastasia "Dee" Dualla | 5,378 | 13.4% | 2,324 | 90.5% |
| Callandra "Cally" Tyrol | 6,147 | 13.3% | 2,177 | 89.4% |
| Lee "Apollo" Adama | 129 | 13.2% | 4 | 100.0% |
| Chief Galen Tyrol | 5,902 | 12.8% | 2,233 | 89.7% |
| Gaius Baltar (alternate) | 5,027 | 12.6% | 1,891 | 87.7% |
| Sherman "Doc" Cottle | 6,014 | 11.9% | 2,130 | 89.1% |
| Samuel T. Anders | 141 | 10.6% | 9 | 77.8% |
| Karl "Helo" Agathon (alternate) | 126 | 9.5% | 14 | 92.9% |
| Louanne "Kat" Katraine | 125 | 8.0% | 1 | 100.0% |

| Cylon Leader | Games | Humans won | Leader won (his Motive Cards) |
|---|---:|---:|---:|
| D'Anna Biers | 553 | 9.0% (6.9–11.7) | 21.5% |
| Sharon "Athena" Agathon | 597 | 8.5% (6.6–11.1) | 19.4% |
| Cavil | 579 | 9.3% (7.2–12.0) | 18.5% |
| Leoben Conoy | 610 | 8.5% (6.6–11.0) | 20.3% |
| Simon O'Neil | 567 | 10.1% (7.8–12.8) | 16.0% |
| Aaron Doral | 530 | 9.6% (7.4–12.4) | 18.7% |
| Caprica Six | 564 | 9.0% (6.9–11.7) | 21.3% |

## 2. Why the humans lose

### Endings

Share of the games lost, by objective and by player count.

| Ending | Games | Kobol | Earth | Ionian Nebula | New Caprica | 3 p | 4 p | 5 p | 6 p | 7 p | All |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| Population at 0 | 6,750 | 35.4% | 43.8% | 29.2% | 48.4% | 33.3% | 35.8% | 40.8% | 40.7% | 45.3% | 39.4% |
| Morale at 0 | 2,606 | 12.3% | 12.9% | 16.2% | 18.9% | 19.9% | 12.4% | 17.6% | 12.8% | 13.1% | 15.2% |
| Fuel at 0 | 903 | 3.7% | 6.9% | 2.8% | 7.5% | 5.6% | 5.3% | 5.1% | 5.2% | 5.3% | 5.3% |
| Food at 0 | 133 | 0.7% | 0.9% | 0.7% | 0.8% | 1.0% | 0.5% | 1.0% | 0.6% | 0.8% | 0.8% |
| 6 damaged Galactica locations | 2,516 | 13.1% | 13.1% | 15.1% | 17.1% | 17.4% | 16.5% | 12.8% | 14.2% | 12.9% | 14.7% |
| Centurions at the end of the Boarding Party track | 959 | 6.3% | 6.5% | 5.0% | 4.8% | 6.0% | 6.1% | 5.5% | 5.4% | 5.1% | 5.6% |
| Kobol reached, a resource at 0 | 1,121 | 28.6% | 0.0% | 0.0% | 0.0% | 6.2% | 7.6% | 6.2% | 6.8% | 6.1% | 6.5% |
| Earth reached, a resource at 0 | 684 | 0.0% | 15.9% | 0.0% | 0.0% | 3.2% | 5.1% | 3.3% | 4.6% | 4.0% | 4.0% |
| Ionian Nebula reached, a resource at 0 | 1,354 | 0.0% | 0.0% | 31.0% | 0.0% | 6.8% | 9.8% | 7.4% | 8.8% | 7.0% | 7.9% |
| New Caprica left, a resource at 0 | 117 | 0.0% | 0.0% | 0.0% | 2.6% | 0.6% | 0.9% | 0.4% | 1.0% | 0.6% | 0.7% |

"... reached, a resource at 0" is a game the fleet carried to its last jump, but where a resource stood at 0 when the winner was decided. The lowest resource at the end of a lost game, whatever ended it:

| Lowest | Games | Share of the losses |
|---|---:|---:|
| Population | 9,291 | 54.2% |
| Morale | 4,280 | 25.0% |
| Fuel | 3,017 | 17.6% |
| Food | 555 | 3.2% |

### The last blow

What took the last of the resource, in games lost with one at 0:

| Resource | Taken by | Games | Share |
|---|---|---:|---:|
| Population | raiders destroying civilian ships | 6,296 | 44.2% |
| Morale | skill checks failed or partly passed | 2,251 | 15.8% |
| Population | skill checks failed or partly passed | 1,352 | 9.5% |
| Fuel | Destination Cards | 593 | 4.2% |
| Fuel | skill checks failed or partly passed | 356 | 2.5% |
| Morale | Crisis Cards: the option chosen, no check | 349 | 2.4% |
| Population | Crisis Cards: the option chosen, no check | 317 | 2.2% |
| Population | other | 310 | 2.2% |
| Morale | raiders destroying civilian ships | 285 | 2.0% |
| Fuel | damage tokens drawn when Galactica is attacked | 280 | 2.0% |
| Morale | executions | 264 | 1.9% |
| Morale | the Crossroads phase | 257 | 1.8% |
| Fuel | raiders destroying civilian ships | 183 | 1.3% |
| Population | occupation forces on New Caprica | 173 | 1.2% |
| Population | the Crossroads phase | 130 | 0.9% |
| Population | Destination Cards | 128 | 0.9% |
| Population | ships and players left on New Caprica | 109 | 0.8% |
| Fuel | Crisis Cards: the option chosen, no check | 93 | 0.7% |
| Food | skill checks failed or partly passed | 92 | 0.6% |
| Food | Crisis Cards: the option chosen, no check | 84 | 0.6% |
| Morale | Destination Cards | 65 | 0.5% |
| Morale | Cylons revealing themselves | 42 | 0.3% |

The cards behind it (the raiders' and the loss by "FTL Control" aside):

| Card | Games it ended | of them |
|---|---:|---|
| Fire All Missiles | 300 | population 261, fuel 23, morale 14, food 2 |
| Inbound Nukes | 175 | population 116, fuel 52, food 7 |
| The Farm | 157 | population 147, food 10 |
| Asteroid Field | 136 | fuel 83, population 50, morale 3 |
| Rebuild Trust | 133 | morale 133 |
| Bomb on Colonial 1 | 130 | morale 130 |
| Barren Planet | 110 | fuel 110 |
| Give in to Despair | 109 | morale 106, food 3 |
| Civilian Ship Nuked | 108 | population 100, fuel 5, morale 3 |
| Standoff with Pegasus | 107 | population 58, morale 49 |
| Sabotage Investigated | 92 | morale 50, fuel 36, food 6 |
| The Olympic Carrier | 81 | population 49, morale 32 |
| Unexplained Deaths | 81 | population 47, morale 34 |
| Contact Informant | 75 | population 56, morale 19 |
| Resistance Bombings | 75 | morale 43, population 32 |
| Decode Cylon Maps | 75 | morale 75 |
| Organize the Pilots | 73 | population 67, fuel 4, morale 2 |
| Lion's Head Nebula | 72 | fuel 72 |
| Bomb Threat | 69 | morale 35, population 31, fuel 3 |
| Low Supplies | 68 | morale 68 |

### Where the resources go

Lost per game, by what took them (all games, won and lost).

| Taken by | Fuel | Food | Morale | Population | All | Share |
|---|---:|---:|---:|---:|---:|---:|
| Crisis Cards: the option chosen, no check | 0.90 | 2.80 | 3.29 | 1.40 | 8.39 | 29.0% |
| raiders destroying civilian ships | 0.41 | 0.00 | 0.41 | 4.91 | 5.74 | 19.9% |
| skill checks failed or partly passed | 0.54 | 0.86 | 2.71 | 1.11 | 5.22 | 18.1% |
| Destination Cards | 4.28 | 0.00 | 0.46 | 0.39 | 5.13 | 17.8% |
| the "FTL Control" roll (jumping early) | 0.00 | 0.00 | 0.00 | 2.08 | 2.08 | 7.2% |
| damage tokens drawn when Galactica is attacked | 0.25 | 0.24 | 0.00 | 0.00 | 0.49 | 1.7% |
| executions | 0.00 | 0.00 | 0.31 | 0.00 | 0.31 | 1.1% |
| character abilities | 0.01 | 0.00 | 0.02 | 0.20 | 0.23 | 0.8% |
| Cylons revealing themselves | 0.06 | 0.04 | 0.11 | 0.00 | 0.21 | 0.7% |
| skill check abilities | 0.00 | 0.00 | 0.19 | 0.00 | 0.19 | 0.7% |
| other | 0.01 | 0.00 | 0.01 | 0.15 | 0.18 | 0.6% |
| the Crossroads phase | 0.00 | 0.00 | 0.12 | 0.06 | 0.18 | 0.6% |
| nukes | 0.01 | 0.00 | 0.01 | 0.09 | 0.11 | 0.4% |
| ships and players left on New Caprica | 0.01 | 0.00 | 0.01 | 0.08 | 0.09 | 0.3% |
| Super Crisis Cards | 0.02 | 0.02 | 0.05 | 0.00 | 0.09 | 0.3% |
| Mutiny Cards | 0.01 | 0.00 | 0.01 | 0.07 | 0.08 | 0.3% |
| occupation forces on New Caprica | 0.01 | 0.00 | 0.00 | 0.06 | 0.07 | 0.2% |
| Quorum Cards | 0.00 | 0.00 | 0.03 | 0.02 | 0.05 | 0.2% |
| allies | 0.00 | 0.00 | 0.01 | 0.01 | 0.02 | 0.1% |
| locations | 0.00 | 0.00 | 0.00 | 0.02 | 0.02 | 0.1% |
| **All** | **6.51** | **3.98** | **7.76** | **10.65** | **28.90** |  |

Gained per game:

| From | Fuel | Food | Morale | Population | All |
|---|---:|---:|---:|---:|---:|
| Destination Cards | 1.33 | 0.20 | 0.00 | 0.17 | 1.71 |
| Crisis Cards: the option chosen, no check | 0.00 | 0.32 | 0.11 | 0.04 | 0.48 |
| skill checks passed | 0.01 | 0.07 | 0.29 | 0.01 | 0.39 |
| Quorum Cards | 0.05 | 0.08 | 0.13 | 0.02 | 0.29 |
| Mutiny Cards | 0.00 | 0.13 | 0.07 | 0.00 | 0.20 |
| "Scouting for Fuel" and other rolls | 0.20 | 0.00 | 0.00 | 0.00 | 0.20 |
| "Major Victory" after a nuke | 0.00 | 0.00 | 0.08 | 0.00 | 0.08 |
| locations | 0.03 | 0.00 | 0.02 | 0.00 | 0.05 |
| character abilities | 0.02 | 0.00 | 0.01 | 0.00 | 0.03 |
| the Crossroads phase | 0.00 | 0.00 | 0.02 | 0.00 | 0.02 |
| allies | 0.01 | 0.01 | 0.01 | 0.00 | 0.02 |

The 25 cards that cost the most, in resources per game (the check's fail and partial pass together with the card's other option):

| Card | Per game | by its check | by an option | as a destination | What |
|---|---:|---:|---:|---:|---|
| Food Shortage | 0.903 | - | 0.903 | - | food 100% |
| Asteroid Field | 0.779 | - | - | 0.779 | fuel 65%, population 32%, morale 3% |
| A Civilian Convoy | 0.649 | - | - | 0.649 | fuel 77%, morale 23% |
| Deep Space | 0.578 | - | - | 0.578 | morale 51%, fuel 49% |
| Tylium Planet | 0.539 | - | - | 0.539 | fuel 100% |
| Barren Planet | 0.525 | - | - | 0.525 | fuel 100% |
| Remote Planet | 0.421 | - | - | 0.421 | fuel 100% |
| Widespread Starvation | 0.366 | - | 0.366 | - | food 64%, population 36% |
| Rescue the Fleet | 0.358 | - | 0.358 | - | population 92%, morale 8% |
| Riots Jump | 0.336 | - | 0.336 | - | fuel 26%, population 26%, food 24%, morale 24% |
| Sabotage Investigated | 0.335 | 0.335 | - | - | food 53%, morale 24%, fuel 24% |
| Riots No Jump | 0.328 | - | 0.328 | - | fuel 26%, population 26%, food 24%, morale 24% |
| Desolate Moon | 0.290 | - | - | 0.290 | fuel 100% |
| Water Shortage Basestar and Jump | 0.266 | - | 0.266 | - | food 100% |
| Cylon Raiders | 0.254 | - | - | 0.254 | fuel 100% |
| Fire All Missiles | 0.248 | 0.208 | - | - | population 72%, fuel 15%, food 8%, morale 5% |
| Food Hoarding in the Fleet | 0.244 | - | 0.244 | - | morale 58%, food 25%, population 16%, fuel 1% |
| Rescue Caprica Survivors | 0.237 | - | 0.237 | - | morale 63%, food 19%, fuel 19% |
| Labor Dispute | 0.233 | - | 0.233 | - | morale 65%, fuel 35% |
| The Black Market | 0.221 | 0.049 | 0.172 | - | food 93%, morale 7% |
| Civilian Ship Nuked | 0.218 | - | 0.218 | - | population 86%, fuel 7%, morale 7% |
| Inbound Nukes | 0.212 | 0.212 | - | - | fuel 33%, food 33%, population 33% |
| Radioactive Cloud | 0.205 | - | - | 0.205 | population 50%, fuel 50% |
| Earth in Ruins | 0.199 | 0.102 | 0.097 | - | morale 51%, food 49% |
| Hera Rescued | 0.187 | 0.033 | 0.154 | - | morale 100% |

### When and where games are lost

| Distance traveled at the loss | 0–1 | 2–3 | 4–5 | 6–7 | 8 or more |
|---|---:|---:|---:|---:|---:|
| Share of the losses | 0.5% | 4.9% | 21.9% | 37.7% | 35.0% |

| Round of the loss | 1 | 2 | 3 | 4 | 5 | 6 | 7–9 | 10+ |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Share of the losses | 0.0% | 0.3% | 2.7% | 9.1% | 15.2% | 16.2% | 32.4% | 24.0% |

### Damage and boarding

Galactica and Pegasus lose 5.34 locations a game to damage tokens. By what did it:

| Damaged by | Per game | Share |
|---|---:|---:|
| basestars and raiders attacking Galactica | 3.78 | 70.9% |
| Crisis Cards: the option chosen, no check | 0.60 | 11.2% |
| skill checks failed or partly passed | 0.25 | 4.7% |
| Cylons revealing themselves | 0.17 | 3.2% |
| Mutiny Cards | 0.13 | 2.4% |
| other Crisis Card effects | 0.13 | 2.4% |
| Super Crisis Cards | 0.12 | 2.2% |
| Destination Cards | 0.07 | 1.3% |
| locations | 0.05 | 1.0% |
| allies | 0.02 | 0.4% |
| other | 0.01 | 0.2% |

| Location damaged | Per game |
|---|---:|
| Pegasus CIC | 0.77 |
| Engine Room | 0.77 |
| Main Batteries | 0.76 |
| Airlock | 0.76 |
| Command | 0.40 |
| Armory | 0.38 |
| Weapons Control | 0.38 |
| Admiral's Quarters | 0.38 |
| FTL Control | 0.38 |
| Hangar Deck | 0.37 |

Heavy raiders put 0.82 boarding parties a game on the track, and Pegasus is destroyed in 54.3% of the games.

## 3. Suspicion

Every bot keeps an estimate per other player: the chance that he is a hidden Cylon. The readings here are taken from the seat's own memory at the start of every turn, for every human and every hidden Cylon still hidden; a revealed Cylon and a Cylon Leader aren't suspects. A human distrusts a player from about 60% (each bot's own threshold varies by 10%) and accuses him from about 95%.

### How sure the humans are, and of whom

Mean suspicion of a human bot toward a hidden Cylon and toward a fellow human, and how often it ranks a hidden Cylon above a fellow human (50% is a coin toss). "Top suspect" is the player the bot suspects the most; a tie at the top isn't one. The chance column is what naming a player at random would give.

|  | Toward a Cylon | Toward a human | Ranks the Cylon higher | Top suspect is a Cylon | is a human | tie | By chance |
|---|---:|---:|---:|---:|---:|---:|---:|
| Round 1 | 23.4% | 12.3% | 71.1% | 37.3% | 15.5% | 47.2% | 27.3% |
| Round 2 | 38.4% | 8.0% | 86.1% | 75.6% | 18.7% | 5.7% | 28.2% |
| Round 3 | 45.7% | 8.6% | 82.7% | 73.1% | 24.6% | 2.3% | 30.2% |
| Round 4 | 48.9% | 8.2% | 81.8% | 68.5% | 28.8% | 2.7% | 30.5% |
| Round 5 | 51.4% | 6.3% | 83.3% | 69.0% | 27.7% | 3.3% | 31.2% |
| Round 6 | 53.9% | 4.6% | 84.8% | 71.4% | 24.4% | 4.2% | 33.4% |
| Round 7–9 | 55.0% | 3.3% | 84.6% | 74.0% | 20.5% | 5.5% | 38.5% |
| Round 10+ | 52.2% | 2.0% | 75.9% | 68.6% | 17.0% | 14.5% | 45.9% |

Mean suspicion toward a hidden Cylon by player count, all rounds:

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 39.9% | 36.9% | 43.8% | 38.3% | 39.3% | 39.7% |
| Earth | 40.9% | 36.0% | 43.2% | 38.5% | 37.5% | 39.1% |
| Ionian Nebula | 40.3% | 35.3% | 43.1% | 38.9% | 39.0% | 39.6% |
| New Caprica | 40.9% | 36.1% | 44.2% | 40.1% | 39.8% | 40.5% |
| **All** | 40.5% | 36.1% | 43.6% | 39.0% | 38.9% | **39.7%** |

and toward a fellow human:

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 7.2% | 4.4% | 12.0% | 8.6% | 8.8% | 8.5% |
| Earth | 7.6% | 4.1% | 11.0% | 7.0% | 6.9% | 7.3% |
| Ionian Nebula | 7.2% | 4.5% | 11.3% | 8.5% | 8.8% | 8.4% |
| New Caprica | 7.0% | 4.3% | 11.2% | 8.2% | 8.6% | 8.2% |
| **All** | 7.2% | 4.3% | 11.4% | 8.1% | 8.3% | **8.1%** |

### Do all humans agree on who the Cylon is

Turns that start with at least two humans and at least one hidden Cylon. The humans agree when every one of them has the same player as his top suspect (the suspect himself, where he is a human, aside). "Most" is more than half of them. Agreeing isn't being sure: a top suspect can stand at 25%, and the bots read the same public evidence, so they also agree when they are wrong. How sure they are is in the tables below.

|  | Turns | All on the same Cylon | Most on the same Cylon | Split | Most on the same human | All on the same human | Nobody has a top suspect |
|---|---:|---:|---:|---:|---:|---:|---:|
| Round 1 | 63,744 | 33.0% | 1.0% | 9.8% | 0.5% | 15.3% | 40.3% |
| Round 2 | 59,538 | 68.7% | 2.4% | 7.5% | 0.7% | 18.4% | 2.2% |
| Round 3 | 56,354 | 66.3% | 2.6% | 5.2% | 0.4% | 25.1% | 0.5% |
| Round 4 | 45,205 | 60.2% | 3.1% | 6.6% | 0.2% | 29.3% | 0.7% |
| Round 5 | 27,170 | 59.9% | 3.0% | 9.2% | 0.1% | 27.2% | 0.7% |
| Round 6 | 13,368 | 61.6% | 3.0% | 13.1% | 0.0% | 21.5% | 0.8% |
| Round 7–9 | 9,986 | 62.0% | 2.3% | 21.8% | 0.0% | 12.4% | 1.5% |
| Round 10+ | 1,153 | 54.3% | 1.7% | 32.2% | 0.0% | 4.1% | 7.7% |
| **All** | 276,518 | **57.1%** | **2.3%** | **8.5%** | **0.4%** | **21.6%** | **10.2%** |

By the number of humans reading:

| Humans | Turns | All on the same Cylon | Most on the same Cylon | Split | Most on the same human | All on the same human | Nobody has a top suspect |
|---|---:|---:|---:|---:|---:|---:|---:|
| 2 | 30,161 | 61.8% | 0.0% | 28.9% | 0.0% | 0.0% | 9.4% |
| 3 | 71,534 | 58.0% | 3.5% | 4.6% | 0.0% | 26.3% | 7.6% |
| 4 | 114,148 | 56.7% | 2.7% | 6.8% | 0.0% | 25.1% | 8.6% |
| 5 | 60,675 | 54.5% | 1.2% | 5.9% | 1.8% | 20.0% | 16.6% |

Share of those turns with all humans on the same real Cylon:

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 61.4% | 60.1% | 55.6% | 53.8% | 55.7% | 56.4% |
| Earth | 60.1% | 62.2% | 57.1% | 59.1% | 59.3% | 59.2% |
| Ionian Nebula | 62.4% | 58.1% | 55.5% | 55.4% | 55.9% | 56.7% |
| New Caprica | 63.2% | 57.1% | 54.7% | 54.8% | 55.3% | 56.1% |
| **All** | 61.8% | 59.3% | 55.8% | 55.8% | 56.5% | **57.1%** |

How far apart the readers are: the highest minus the lowest suspicion the humans have of one and the same player, in points.

|  | Of a hidden Cylon | Of a human |
|---|---:|---:|
| Round 1 | 3.3 | 0.9 |
| Round 2 | 7.7 | 1.9 |
| Round 3 | 10.6 | 3.5 |
| Round 4 | 13.4 | 4.1 |
| Round 5 | 15.3 | 3.8 |
| Round 6 | 16.0 | 3.4 |
| Round 7–9 | 16.8 | 3.0 |
| Round 10+ | 17.6 | 2.6 |

### Agreement strong enough to act on

For a hidden Cylon at the start of a turn: how many of the humans have him past the threshold.

|  | 60%: all | most | some | none | 95%: all | most | some | none |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Round 1 | 4.9% | 0.5% | 3.3% | 91.3% | 1.2% | 0.1% | 1.3% | 97.4% |
| Round 2 | 16.3% | 1.5% | 8.4% | 73.8% | 5.3% | 0.4% | 4.1% | 90.2% |
| Round 3 | 23.8% | 2.4% | 12.0% | 61.8% | 8.9% | 0.6% | 5.8% | 84.7% |
| Round 4 | 28.7% | 2.9% | 14.8% | 53.6% | 11.4% | 0.8% | 8.5% | 79.2% |
| Round 5 | 31.0% | 3.0% | 17.9% | 48.2% | 12.8% | 1.0% | 11.5% | 74.6% |
| Round 6 | 33.1% | 3.0% | 19.2% | 44.8% | 14.3% | 1.3% | 14.6% | 69.8% |
| Round 7–9 | 32.3% | 3.0% | 21.6% | 43.1% | 14.8% | 1.3% | 17.0% | 67.0% |
| Round 10+ | 29.1% | 1.1% | 25.0% | 44.8% | 12.0% | 1.5% | 19.5% | 67.0% |

The same for an innocent human (the others' view of him): the false alarms.

|  | 60%: all | most | some | none | 95%: all | most | some | none |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Round 1 | 0.3% | 0.0% | 0.1% | 99.5% | 0.0% | 0.0% | 0.0% | 100.0% |
| Round 2 | 1.1% | 0.2% | 0.6% | 98.1% | 0.1% | 0.0% | 0.1% | 99.8% |
| Round 3 | 2.6% | 0.4% | 1.7% | 95.3% | 0.3% | 0.1% | 0.3% | 99.4% |
| Round 4 | 3.5% | 0.5% | 2.3% | 93.7% | 0.4% | 0.1% | 0.4% | 99.1% |
| Round 5 | 3.6% | 0.4% | 2.2% | 93.9% | 0.4% | 0.1% | 0.4% | 99.1% |
| Round 6 | 3.5% | 0.2% | 2.0% | 94.3% | 0.3% | 0.0% | 0.3% | 99.3% |
| Round 7–9 | 3.9% | 0.1% | 1.1% | 94.8% | 0.3% | 0.0% | 0.3% | 99.4% |
| Round 10+ | 5.9% | 0.0% | 0.6% | 93.4% | 0.9% | 0.0% | 0.0% | 99.1% |

### When a Cylon is found out

Per player who was a Cylon: whether the humans ever got there while he was hidden, the mean round and turn it first happened, and the rounds since he became a Cylon.

|  | Cylons | Share | Mean round | Mean turn | Rounds since he became one |
|---|---:|---:|---:|---:|---:|
| All humans have him as their top suspect | 24,791 | 85.0% | 2.8 | 12.1 | 0.9 |
| One human past 60% | 24,374 | 83.5% | 3.3 | 15.0 | 1.5 |
| More than half past 60% | 22,144 | 75.9% | 3.5 | 15.8 | 1.7 |
| All humans past 60% | 21,480 | 73.6% | 3.5 | 16.0 | 1.7 |
| One human past 95% (accuses) | 16,667 | 57.1% | 3.7 | 16.8 | 1.9 |
| All humans past 95% | 11,143 | 38.2% | 3.8 | 17.4 | 2.0 |

The round in which all humans first had him past 60%, over all Cylons:

| Round | 1 | 2 | 3 | 4 | 5 | 6 | 7–9 | 10+ | never |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| All past 60% | 6.3% | 14.9% | 19.3% | 15.2% | 9.2% | 4.6% | 3.7% | 0.4% | 26.4% |
| All top suspect | 25.7% | 18.1% | 15.0% | 12.2% | 7.5% | 3.7% | 2.6% | 0.2% | 15.0% |

Share of the Cylons whom all humans had past 60% at once before they were revealed or the game ended:

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 74.2% | 71.6% | 78.2% | 71.8% | 70.8% | 73.4% |
| Earth | 76.4% | 72.1% | 79.1% | 75.7% | 70.3% | 74.8% |
| Ionian Nebula | 73.7% | 67.5% | 75.5% | 70.3% | 65.6% | 70.5% |
| New Caprica | 75.1% | 70.9% | 80.7% | 76.2% | 73.0% | 75.8% |
| **All** | 74.9% | 70.5% | 78.4% | 73.5% | 69.9% | **73.6%** |

Mean turn it happened (the turn number over all players):

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 14.1 | 15.5 | 15.0 | 16.5 | 17.1 | 15.8 |
| Earth | 14.8 | 15.9 | 15.8 | 16.8 | 17.6 | 16.4 |
| Ionian Nebula | 14.4 | 15.3 | 15.0 | 16.0 | 16.5 | 15.5 |
| New Caprica | 15.1 | 15.8 | 15.6 | 16.7 | 16.9 | 16.1 |
| **All** | 14.6 | 15.6 | 15.3 | 16.5 | 17.0 | **16.0** |

### Is a suspicion right

Every reading of a human bot about another player still in play, by its size, and how often that player really was a hidden Cylon. A calibrated reader has the right column inside the range of the left one.

| Suspicion | Readings | Really a hidden Cylon |
|---|---:|---:|
| 0–10% | 5,205,234 | 2.1% |
| 10–20% | 1,686,821 | 18.6% |
| 20–40% | 863,827 | 38.0% |
| 40–60% | 321,297 | 55.3% |
| 60–80% | 170,797 | 63.1% |
| 80–95% | 105,038 | 67.8% |
| 95+% | 130,942 | 86.7% |

### What a hidden Cylon makes of the other one

With two hidden Cylons at once, neither knows the other by the rules (the bots don't either); each reads the table by the same evidence as a human, but starts lower, because he knows that one of the Cylon cards is his own. That is why his suspicion of the other stays below the humans' while his ranking is almost as good.

|  | Readings | His top suspect is the other Cylon | is a human | tie | By chance | Ranks the other Cylon above a human | Suspicion of the other Cylon | of a human | The humans' suspicion of that Cylon |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| Round 1 | 26,596 | 32.6% | 18.6% | 48.8% | 21.3% | 71.2% | 13.9% | 6.6% | 24.0% |
| Round 2 | 26,906 | 62.1% | 32.0% | 5.9% | 21.1% | 82.3% | 27.3% | 7.6% | 40.1% |
| Round 3 | 28,046 | 55.8% | 41.7% | 2.5% | 21.2% | 78.5% | 34.5% | 10.1% | 46.9% |
| Round 4 | 14,030 | 55.0% | 42.5% | 2.6% | 21.7% | 78.9% | 38.0% | 9.9% | 49.5% |
| Round 5 | 3,912 | 54.8% | 42.3% | 2.9% | 22.5% | 79.4% | 40.0% | 9.5% | 51.0% |
| Round 6 | 934 | 63.4% | 33.0% | 3.6% | 23.2% | 83.7% | 46.5% | 8.3% | 56.2% |
| Round 7–9 | 112 | 69.6% | 25.9% | 4.5% | 23.5% | 87.4% | 54.3% | 7.0% | 60.6% |

Of the 13,862 Cylons who shared the table with another hidden one, 77.8% had the other as their top suspect at some point (first in round 2.4 on average), 41.1% had him past 60% (round 3.0) and 22.1% past 95% (round 3.1).

| Players | Such Cylons | Other as top suspect at some point | past 60% | past 95% |
|---|---:|---:|---:|---:|
| 5 | 4,188 | 79.0% | 41.5% | 21.6% |
| 6 | 4,886 | 77.7% | 41.5% | 22.6% |
| 7 | 4,788 | 76.8% | 40.2% | 21.8% |

### Does a Cylon know how exposed he is

A hidden Cylon estimates how the table sees him and plays safer, or reveals, once it is high. His own estimate against the humans' real mean suspicion of him:

|  | His estimate | The humans' mean |
|---|---:|---:|
| Round 1 | 23.2% | 23.3% |
| Round 2 | 37.4% | 38.1% |
| Round 3 | 43.4% | 45.4% |
| Round 4 | 45.2% | 48.5% |
| Round 5 | 46.6% | 50.8% |
| Round 6 | 48.0% | 53.1% |
| Round 7–9 | 47.1% | 54.0% |
| Round 10+ | 41.7% | 51.9% |

## 4. Skill Cards played for their text

Per game, players play 27.73 Skill Cards for their text, and another 13.80 cards they put into checks act there by their skill check ability (the Destiny deck adds 10.25).

| How | Per game | humans | hidden Cylons | revealed Cylons | Cylon Leaders |
|---|---:|---:|---:|---:|---:|
| as an action | 11.38 | 10.47 | 0.85 | 0.000 | 0.067 |
| Movement | 1.81 | 1.79 | 0.009 | 0.000 | 0.009 |
| as an interrupt | 7.29 | 7.19 | 0.045 | 0.000 | 0.049 |
| before a check | 7.25 | 7.16 | 0.013 | 0.000 | 0.076 |
| its skill check ability | 13.80 | 8.80 | 1.49 | 2.82 | 0.69 |

### Per card

Per game: cards that reached a player's hand, cards played for their text by side, cards put into checks, and of those the abilities that acted. "Used for its text" is the plays (abilities in checks included) as a share of the cards drawn; a card can be drawn once and stay in a hand, so the rest is discards, checks and hands at the end.

**Politics**

| Card | Drawn | Played for its text | by humans | by hidden Cylons | by others | Put into checks | Acted in a check | Used for its text |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Investigative Committee | 8.80 | 2.47 | 2.45 | - | 0.024 | 4.59 | - | 28.1% |
| Force Their Hand | 2.84 | - | - | - | - | 1.01 | 0.91 | 32.0% |
| Support the People | 2.54 | 0.90 | 0.89 | - | 0.010 | 0.77 | - | 35.5% |
| Preventive Policy | 3.72 | 0.85 | 0.85 | - | 0.007 | 2.19 | - | 22.9% |
| Consolidate Power | 17.50 | 0.63 | 0.50 | 0.13 | 0.003 | 8.20 | - | 3.6% |
| Political Prowess | 1.23 | 0.27 | 0.23 | 0.033 | 0.004 | 0.80 | - | 21.9% |
| Red Tape | 4.00 | - | - | - | - | 0.31 | 0.27 | 6.7% |
| Negotiation | 1.25 | 0.15 | 0.080 | 0.071 | 0.000 | 0.91 | - | 12.1% |
| Popular Influence | 2.43 | 0.12 | 0.082 | 0.037 | 0.001 | 1.70 | - | 4.9% |

**Leadership**

| Card | Drawn | Played for its text | by humans | by hidden Cylons | by others | Put into checks | Acted in a check | Used for its text |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Executive Order | 17.82 | 7.20 | 7.15 | 0.009 | 0.050 | 5.32 | - | 40.4% |
| Iron Will | 3.89 | - | - | - | - | 1.41 | 1.29 | 33.1% |
| All Hands on Deck | 2.62 | - | - | - | - | 0.99 | 0.94 | 35.8% |
| At Any Cost | 3.67 | 0.54 | 0.53 | 0.004 | 0.006 | 2.32 | - | 14.7% |
| Change of Plans | 1.28 | 0.40 | 0.39 | 0.011 | 0.004 | 0.69 | - | 31.5% |
| Declare Emergency | 8.55 | 0.39 | 0.38 | 0.000 | 0.004 | 6.02 | - | 4.6% |
| Restore Order | 2.47 | 0.38 | 0.38 | - | 0.003 | 1.45 | - | 15.5% |
| Major Victory | 2.52 | 0.20 | 0.20 | - | 0.000 | 1.11 | - | 7.9% |
| State of Emergency | 1.21 | 0.001 | 0.000 | 0.000 | 0.000 | 0.99 | - | 0.1% |

**Tactics**

| Card | Drawn | Played for its text | by humans | by hidden Cylons | by others | Put into checks | Acted in a check | Used for its text |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Strategic Planning | 9.60 | 3.93 | 3.92 | - | 0.018 | 4.22 | - | 41.0% |
| Quick Thinking | 2.76 | - | - | - | - | 1.41 | 1.34 | 48.7% |
| Launch Scout | 18.72 | 1.05 | 0.46 | 0.59 | 0.001 | 9.62 | - | 5.6% |
| Trust Instincts | 4.07 | - | - | - | - | 1.01 | 0.93 | 22.8% |
| Critical Situation | 3.95 | 0.77 | 0.76 | 0.004 | 0.002 | 2.50 | - | 19.4% |
| Guts and Initiative | 2.76 | 0.72 | 0.72 | - | 0.003 | 0.95 | - | 26.1% |
| Unorthodox Plan | 2.64 | 0.37 | 0.36 | 0.004 | 0.001 | 1.73 | - | 13.9% |
| Scouting for Fuel | 1.33 | 0.29 | 0.29 | 0.001 | 0.001 | 0.88 | - | 21.6% |
| A Second Chance | 1.32 | 0.041 | 0.040 | - | 0.001 | 1.06 | - | 3.1% |

**Piloting**

| Card | Drawn | Played for its text | by humans | by hidden Cylons | by others | Put into checks | Acted in a check | Used for its text |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Evasive Maneuvers | 8.87 | 1.38 | 1.37 | - | 0.009 | 1.83 | - | 15.5% |
| Protect the Fleet | 1.91 | - | - | - | - | 0.49 | 0.47 | 24.4% |
| Full Throttle | 1.26 | 0.42 | 0.41 | 0.006 | 0.001 | 0.13 | - | 33.0% |
| Maximum Firepower | 4.29 | 0.34 | 0.34 | 0.001 | 0.000 | 2.09 | - | 8.0% |
| Combat Veteran | 1.26 | 0.34 | 0.33 | 0.003 | 0.001 | 0.48 | - | 26.8% |
| Run Interference | 1.86 | 0.26 | 0.26 | - | 0.000 | 0.87 | - | 14.2% |
| Launch Reserves | 0.64 | 0.12 | 0.12 | 0.000 | 0.000 | 0.32 | - | 19.4% |
| Dogfight | 1.27 | - | - | - | - | 0.09 | 0.091 | 7.2% |
| Best of the Best | 0.62 | 0.088 | 0.088 | - | 0.000 | 0.35 | - | 14.2% |

**Engineering**

| Card | Drawn | Played for its text | by humans | by hidden Cylons | by others | Put into checks | Acted in a check | Used for its text |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Scientific Research | 4.85 | 1.43 | 1.41 | - | 0.019 | 2.30 | - | 29.6% |
| Establish Network | 2.04 | - | - | - | - | 1.07 | 0.99 | 48.8% |
| Jury Rigged | 1.37 | 0.76 | 0.74 | 0.009 | 0.010 | 0.24 | - | 55.5% |
| Install Upgrades | 1.36 | - | - | - | - | 0.53 | 0.51 | 37.5% |
| Calculations | 2.06 | 0.37 | 0.36 | 0.001 | 0.008 | 1.17 | - | 17.8% |
| Repair | 9.55 | 0.35 | 0.34 | 0.000 | 0.006 | 3.38 | - | 3.7% |
| Build Nuke | 0.68 | 0.079 | 0.078 | 0.000 | 0.001 | 0.47 | - | 11.7% |
| Raptor Specialist | 1.36 | 0.068 | 0.067 | - | 0.000 | 0.85 | - | 5.0% |
| Test the Limits | 0.68 | 0.047 | 0.046 | 0.000 | 0.000 | 0.47 | - | 6.8% |

**Treachery**

| Card | Drawn | Played for its text | by humans | by hidden Cylons | by others | Put into checks | Acted in a check | Used for its text |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Dradis Contact | 5.48 | - | - | - | - | 2.17 | 1.66 | 30.3% |
| Bait | 5.16 | - | - | - | - | 1.42 | 1.09 | 21.1% |
| A Better Machine | 3.93 | - | - | - | - | 1.03 | 0.87 | 22.2% |
| Personal Vices | 3.67 | - | - | - | - | 0.99 | 0.84 | 23.0% |
| Exploit a Weakness | 2.96 | - | - | - | - | 0.96 | 0.83 | 28.1% |
| Violent Outbursts | 2.90 | - | - | - | - | 0.88 | 0.78 | 26.9% |

### What the interrupts were played on

The 25 most frequent moments, per game:

| Card | Moment | Per game |
|---|---|---:|
| Evasive Maneuvers | after a viper is attacked: Raider Attack | 1.38 |
| Strategic Planning | before the roll: FTL Control | 0.85 |
| Strategic Planning | before the roll: Nuke | 0.82 |
| Change of Plans | after a check is passed | 0.40 |
| Declare Emergency | after a check is totaled | 0.39 |
| Strategic Planning | before the roll: Armory | 0.34 |
| Political Prowess | instead of a check | 0.27 |
| Run Interference | before raiders activate | 0.26 |
| Strategic Planning | before the roll: Attack on Basestar | 0.20 |
| Strategic Planning | before the roll: Tylium Planet | 0.16 |
| Major Victory | after a basestar or centurion is destroyed: Nuke | 0.14 |
| Strategic Planning | before the roll: Scout for Fuel | 0.13 |
| Strategic Planning | before the roll: Attack on Heavy Raider | 0.086 |
| Best of the Best | before a piloted viper attacks: Attack on Raider | 0.084 |
| Strategic Planning | before the roll: Inspirational Speech | 0.078 |
| Calculations | after the roll: Basestar Attack | 0.073 |
| Strategic Planning | before the roll: Starvation in Dogsville | 0.068 |
| Strategic Planning | before the roll: Crippled Raider | 0.063 |
| Calculations | after the "FTL Control" roll: FTL Control | 0.058 |
| Strategic Planning | before a piloted viper attacks: Attack on Basestar | 0.058 |
| Strategic Planning | before the roll: Religious Turmoil | 0.056 |
| Calculations | after the roll: Nuke | 0.055 |
| Strategic Planning | before the roll: Send Survey Team | 0.054 |
| Strategic Planning | before the roll: An Ambitious Operation | 0.052 |
| Strategic Planning | before the roll: Set a Trap | 0.050 |

"Executive Order", by who plays it and on whom, per game:

| Played by | on a human | on a hidden Cylon | on a Cylon Leader |
|---|---:|---:|---:|
| humans | 7.03 | 0.098 | 0.015 |
| hidden Cylons | 0.008 | 0.001 | 0.000 |
| Cylon Leaders | 0.049 | 0.001 | 0.000 |

Skill Cards played for their text (abilities in checks aside) per game:

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 25.6 | 29.9 | 24.9 | 28.4 | 27.1 | 27.2 |
| Earth | 24.5 | 29.5 | 24.7 | 31.0 | 29.3 | 27.8 |
| Ionian Nebula | 24.9 | 28.4 | 24.5 | 28.1 | 25.5 | 26.3 |
| New Caprica | 28.4 | 33.0 | 27.0 | 31.5 | 28.6 | 29.7 |
| **All** | 25.8 | 30.2 | 25.3 | 29.8 | 27.6 | **27.7** |

## 5. Quorum Cards

Players play 1.19 Quorum Cards a game: 1.10 by humans, 0.09 by hidden Cylons holding the office and 0.001 by Cylon Leaders. 3.00 come into the President's hand in a game, those of the start included, so 39.6% of them are played.

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 1.64 | 1.29 | 1.07 | 0.98 | 0.98 | 1.19 |
| Earth | 1.14 | 0.83 | 0.70 | 0.59 | 0.62 | 0.78 |
| Ionian Nebula | 1.76 | 1.38 | 1.13 | 1.06 | 1.05 | 1.28 |
| New Caprica | 1.98 | 1.68 | 1.41 | 1.33 | 1.13 | 1.50 |
| **All** | 1.63 | 1.30 | 1.08 | 0.99 | 0.95 | **1.19** |

Targets are given for the cards that name a player.

| Card | Played | Per 100 games | by humans | by hidden Cylons | by Cylon Leaders | Target a human | Target a hidden Cylon | Target other |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Inspirational Speech | 4,652 | 23.3 | 21.9 | 1.4 | 0.0 | - | - | - |
| Authorization of Brutal Force | 1,999 | 10.0 | 9.8 | 0.2 | 0.0 | - | - | - |
| Food Rationing | 1,896 | 9.5 | 8.9 | 0.6 | 0.0 | - | - | - |
| Resources for Galactica | 1,696 | 8.5 | 8.3 | 0.1 | 0.0 | - | - | - |
| Assign Chief of Staff | 1,659 | 8.3 | 7.6 | 0.7 | 0.0 | - | - | - |
| Assign Vice President | 1,610 | 8.1 | 7.2 | 0.9 | 0.0 | - | - | - |
| Assign Arbitrator | 1,561 | 7.8 | 7.1 | 0.7 | 0.0 | - | - | - |
| Assign Mission Specialist | 1,510 | 7.5 | 6.8 | 0.7 | 0.0 | - | - | - |
| Unsavory Connections | 1,453 | 7.3 | 7.1 | 0.2 | 0.0 | - | - | - |
| Accept Prophecy | 1,036 | 5.2 | 5.1 | 0.1 | 0.0 | - | - | - |
| Presidential Pardon | 938 | 4.7 | 4.7 | 0.0 | 0.0 | 96% | 4% | 0% |
| Consult the Oracle | 878 | 4.4 | 2.8 | 1.6 | 0.0 | - | - | - |
| Presidential Order | 557 | 2.8 | 2.7 | 0.1 | 0.0 | 98% | 2% | 0% |
| Establish Dogsville | 434 | 2.2 | 2.1 | 0.1 | 0.0 | - | - | - |
| Eulogy | 428 | 2.1 | 2.1 | 0.0 | 0.0 | - | - | - |
| Arrest Order | 349 | 1.7 | 1.4 | 0.4 | 0.0 | 36% | 64% | 1% |
| Civilian Self Defense | 313 | 1.6 | 1.5 | 0.0 | 0.0 | - | - | - |
| Enact Production Quotas | 218 | 1.1 | 1.0 | 0.1 | 0.0 | - | - | - |
| Resignation | 212 | 1.1 | 0.0 | 1.1 | 0.0 | - | - | - |
| Probation | 188 | 0.9 | 0.7 | 0.3 | 0.0 | - | - | - |
| Release Cylon Mugshots | 86 | 0.4 | 0.4 | 0.0 | 0.0 | 40% | 60% | 0% |
| Encourage Mutiny | 80 | 0.4 | 0.4 | 0.0 | 0.0 | 91% | 9% | 0% |
| Execute Prisoner | 10 | 0.1 | 0.1 | 0.0 | 0.0 | 50% | 50% | 0% |

## 6. Mutiny Cards

9.37 are drawn a game (7.90 by humans, 1.34 by hidden Cylons, 0.14 by Cylon Leaders) and 2.12 played: 22.7%. The others go when a second one is drawn or the holder is sent to the "Brig" for it (3.17), when a Cylon is revealed (0.74) or a player executed (0.35), or are still held at the end.

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 1.97 | 2.48 | 1.60 | 2.23 | 2.22 | 2.10 |
| Earth | 1.78 | 2.34 | 1.54 | 2.02 | 1.92 | 1.92 |
| Ionian Nebula | 1.70 | 2.41 | 1.51 | 2.12 | 2.02 | 1.95 |
| New Caprica | 2.15 | 3.23 | 1.88 | 2.76 | 2.60 | 2.52 |
| **All** | 1.90 | 2.62 | 1.63 | 2.28 | 2.19 | **2.12** |

| Card | Played | Per 100 games | by humans | by hidden Cylons | by Cylon Leaders | Target a human | Target a hidden Cylon |
|---|---:|---:|---:|---:|---:|---:|---:|
| Clipped Wings | 4,024 | 20.1 | 18.7 | 1.3 | 0.1 | - | - |
| Make a Deal | 3,917 | 19.6 | 18.0 | 1.5 | 0.1 | 95% | 4% |
| Selfish Act | 3,861 | 19.3 | 16.3 | 2.9 | 0.1 | - | - |
| Controversial Speech | 3,397 | 17.0 | 14.2 | 2.8 | 0.1 | - | - |
| Ruined Reputation | 2,299 | 11.5 | 7.9 | 3.5 | 0.1 | 67% | 33% |
| Set the Agenda | 2,237 | 11.2 | 8.9 | 2.2 | 0.1 | - | - |
| Weapons Armed | 2,193 | 11.0 | 8.1 | 2.7 | 0.1 | - | - |
| Betrayal of Trust | 2,177 | 10.9 | 7.7 | 3.1 | 0.1 | - | - |
| Bait and Switch | 1,997 | 10.0 | 6.5 | 3.4 | 0.1 | - | - |
| Feed the People | 1,915 | 9.6 | 6.8 | 2.7 | 0.1 | - | - |
| Unauthorized Usage | 1,909 | 9.5 | 7.2 | 2.2 | 0.1 | - | - |
| Send a Message | 1,614 | 8.1 | 5.1 | 2.8 | 0.2 | - | - |
| Panic | 1,396 | 7.0 | 4.0 | 2.9 | 0.1 | - | - |
| Blackmail | 1,365 | 6.8 | 5.0 | 1.8 | 0.1 | - | - |
| Violent Protest | 1,301 | 6.5 | 3.4 | 3.0 | 0.1 | - | - |
| The Strong Survive | 1,271 | 6.4 | 2.9 | 3.3 | 0.1 | - | - |
| Impeachment | 1,225 | 6.1 | 4.0 | 2.2 | 0.0 | - | - |
| Scavenging for Parts | 1,103 | 5.5 | 2.5 | 2.9 | 0.2 | - | - |
| Assume Command | 977 | 4.9 | 3.2 | 1.7 | 0.0 | - | - |
| Peaceful Resistance | 806 | 4.0 | 0.9 | 3.0 | 0.2 | - | - |
| Armed Resistance | 779 | 3.9 | 0.6 | 3.2 | 0.1 | - | - |
| Necessary Risk | 713 | 3.6 | 0.3 | 2.9 | 0.3 | - | - |

What made a player draw one:

| Source | Per game | Share |
|---|---:|---:|
| "Personal Vices" in a check | 2.00 | 21.4% |
| "Exploit a Weakness" in a check | 1.85 | 19.7% |
| the option chosen of a Crisis Card | 1.24 | 13.3% |
| the Prepare for Jump step | 1.17 | 12.5% |
| "Bait" or "Dradis Contact" discarded | 0.68 | 7.3% |
| other | 0.41 | 4.4% |
| another Mutiny Card | 0.40 | 4.2% |
| a skill check's result | 0.38 | 4.0% |
| a location | 0.35 | 3.8% |
| the Mutineer card | 0.33 | 3.5% |
| a Destination Card | 0.28 | 3.0% |
| "Force Their Hand" in a check | 0.11 | 1.2% |
| an execution | 0.08 | 0.8% |
| a Super Crisis Card | 0.02 | 0.2% |
| a character ability | 0.02 | 0.2% |
| a Cylon's reveal | 0.02 | 0.2% |
| another Crisis Card effect | 0.02 | 0.2% |

## 7. Character abilities a player may pass on

Only the abilities a player chooses to use: actions, Movement abilities and the optional triggers. Drawbacks and abilities that act by themselves aren't listed. "Chances" are the turns in which the rules let the bot use the ability at a decision where it could also not (a turn counts once), "Used" the share of those turns it did. An ability on a die roll or an attack that the lobby's default auto-pass settings pass on without asking has only the chances the bot was asked for.

| Ability | Character | Kind | Used per game | Used per game with the chance | Chances (turns) | Used | humans | hidden Cylons |
|---|---|---|---:|---:|---:|---:|---:|---:|
| Recon | Sharon "Boomer" Valerii | Trigger | 1.95 | 5.19 | 38,929 | 100.0% | 100.0% | 100.0% |
| Memento | Brendan "Hot Dog" Costanza | Trigger | 1.68 | 4.63 | 33,646 | 100.0% | 100.0% | 100.0% |
| Quick Fix | Callandra "Cally" Tyrol | Trigger | 0.85 | 2.33 | 16,934 | 95.2% | 94.8% | 99.1% |
| Fast Learner | Anastasia "Dee" Dualla | Trigger | 0.47 | 1.18 | 45,980 | 13.4% | 13.8% | 11.4% |
| Blind Devotion | Chief Galen Tyrol | Trigger | 0.31 | 0.79 | 47,872 | 13.1% | 12.7% | 15.8% |
| Escort | Brendan "Hot Dog" Costanza | Trigger | 0.28 | 0.99 | 6,402 | 88.1% | 86.5% | 99.9% |
| Secret Destiny | Kara "Starbuck" Thrace | Trigger | 0.26 | 0.76 | 71,602 | 7.4% | 8.9% | 0.4% |
| ECO Officer | Karl "Helo" Agathon | Trigger | 0.20 | 1.51 | 7,367 | 55.4% | 56.0% | 44.8% |
| Politically Adroit | Ellen Tigh | Trigger | 0.20 | 1.86 | 4,271 | 94.8% | 97.1% | 72.3% |
| Mysterious Intuition | Sharon "Boomer" Valerii | Trigger | 0.19 | 0.49 | 45,452 | 8.4% | 9.9% | 0.6% |
| Friends in Low Places | Tom Zarek | Trigger | 0.19 | 2.50 | 3,726 | 100.0% | 100.0% | 100.0% |
| FTL Operator | Felix Gaeta | Trigger | 0.16 | 1.14 | 5,517 | 58.4% | 60.9% | 36.7% |
| Forward Thinker | Lee Adama | Trigger | 0.16 | 1.79 | 3,105 | 100.0% | 100.0% | - |
| Adaptable | Tory Foster | Trigger | 0.15 | 1.96 | 2,800 | 100.0% | 100.0% | 100.0% |
| Treatment | Sherman "Doc" Cottle | Action | 0.14 | 0.32 | 45,354 | 5.9% | 6.5% | 0.5% |
| Primacy | Cavil | Action | 0.13 | 4.56 | 2,453 | 79.5% | - | - |
| Dutiful | Louis Hoshi | Trigger | 0.13 | 1.57 | 2,573 | 99.5% | 99.5% | - |
| Organized | Louis Hoshi | Action | 0.13 | 0.85 | 6,454 | 39.1% | 49.7% | 0.0% |
| Command Authority | William Adama | Trigger | 0.12 | 0.85 | 8,576 | 28.8% | 41.0% | 1.3% |
| Manipulative | Ellen Tigh | Trigger | 0.12 | 0.77 | 9,168 | 25.9% | 29.7% | 7.0% |
| For Love | Sharon "Athena" Agathon | Trigger | 0.094 | 3.14 | 8,728 | 21.5% | - | - |
| Choose a Different Path | Lee Adama | Trigger | 0.091 | 0.64 | 8,515 | 21.4% | 19.5% | 36.8% |
| Blind Jump | Helena Cain | Action | 0.084 | 0.54 | 13,335 | 12.7% | 14.6% | 0.0% |
| Moral Compass | Karl "Helo" Agathon | Trigger | 0.075 | 0.48 | 17,731 | 8.4% | 9.8% | 0.4% |
| Intimate | Caprica Six | Movement | 0.067 | 2.39 | 2,377 | 56.6% | - | - |
| Attorney | Romo Lampkin | Action | 0.065 | 0.57 | 4,223 | 30.9% | 36.5% | 0.0% |
| Cylon Detector | Gaius Baltar | Action | 0.061 | 0.39 | 12,604 | 9.7% | 12.4% | 0.0% |
| Maintenance Engineer | Chief Galen Tyrol | Trigger | 0.054 | 1.13 | 1,077 | 100.0% | 100.0% | - |
| Glimpse the Face of God | Leoben Conoy | Movement | 0.053 | 1.72 | 2,605 | 40.3% | - | - |
| Cylon Hatred | Saul Tigh | Trigger | 0.044 | 1.32 | 882 | 100.0% | 100.0% | 100.0% |
| Skilled Politician | Laura Roslin | Action | 0.036 | 0.23 | 19,886 | 3.6% | 4.1% | 0.0% |
| Unconventional Tactics | Tom Zarek | Action | 0.032 | 0.22 | 17,224 | 3.7% | 4.2% | 0.1% |
| Modifications | Simon O'Neil | Trigger | 0.029 | 1.01 | 2,450 | 23.5% | - | - |
| Coup | Felix Gaeta | Action | 0.028 | 0.36 | 3,682 | 15.0% | 17.1% | 0.6% |
| Resolute | Sharon "Athena" Agathon | Action | 0.026 | 0.87 | 1,473 | 34.8% | - | - |
| Aggressive Tactics | Cavil | Movement | 0.022 | 0.77 | 1,753 | 25.4% | - | - |
| Abuse Power | Tom Zarek (alternate) | Action | 0.017 | 0.11 | 20,501 | 1.6% | 1.8% | 0.0% |
| Cult Leader | Gaius Baltar (alternate) | Action | 0.012 | 0.04 | 14,981 | 1.5% | 1.6% | 0.4% |
| Declare Martial Law | Saul Tigh | Action | 0.008 | 0.05 | 19,299 | 0.8% | 0.9% | 0.1% |
| Cryptic Message | Leoben Conoy | Action | 0.006 | 0.19 | 2,382 | 4.9% | - | - |
| Influential | Tory Foster | Action | 0.005 | 0.03 | 22,622 | 0.4% | 0.5% | 0.0% |
| Visions | D'Anna Biers | Action | 0.003 | 0.19 | 1,214 | 5.5% | - | - |
| Don't Trust Anyone | D'Anna Biers | Action | 0.003 | 0.12 | 2,298 | 2.9% | - | - |
| Human Delusion | Caprica Six | Trigger | 0.003 | 0.12 | 6,586 | 1.0% | - | - |
| Alert Viper Pilot | Lee "Apollo" Adama | Trigger | 0.002 | 1.41 | 45 | 100.0% | 100.0% | - |
| Hotshot | Louanne "Kat" Katraine | Trigger | 0.002 | 1.00 | 56 | 66.1% | 66.1% | - |
| Star Player | Samuel T. Anders | Action | 0.002 | 0.45 | 327 | 11.6% | 12.1% | - |
| Discharge of a Firearm | Callandra "Cally" Tyrol | Action | 0.000 | 0.00 | 16,840 | 0.0% | 0.0% | 0.7% |
| Intolerant | Helena Cain | Trigger | 0.000 | 0.00 | 262 | 0.0% | 0.0% | 0.0% |
| Quarantine | Sherman "Doc" Cottle | Action | 0.000 | 0.00 | 38,050 | 0.0% | 0.0% | 0.0% |

"Used per game with the chance" counts uses by a player who had the chance at least once in that game.

Almost never used (under 3% of their chances): "Intolerant" (0.0% of 262), "Quarantine" (0.0% of 38,050), "Discharge of a Firearm" (0.0% of 16,840), "Influential" (0.4% of 22,622), "Declare Martial Law" (0.8% of 19,299), "Human Delusion" (1.0% of 6,586), "Cult Leader" (1.5% of 14,981), "Abuse Power" (1.6% of 20,501), "Don't Trust Anyone" (2.9% of 2,298).

Whom the abilities that name a player were used on, as a share of the uses:

| Ability | Uses | a human | a hidden Cylon | a revealed Cylon | a Cylon Leader |
|---|---:|---:|---:|---:|---:|
| Politically Adroit | 4,049 | 94.6% | 4.1% | 0.0% | 1.2% |
| Treatment | 2,892 | 97.8% | 2.0% | 0.0% | 0.2% |
| Intimate | 1,345 | 46.8% | 7.7% | 45.5% | 0.0% |
| Cylon Detector | 1,223 | 64.4% | 35.6% | 0.0% | 0.0% |
| Attorney | 726 | 96.3% | 3.6% | 0.0% | 0.1% |
| Cult Leader | 232 | 90.1% | 5.6% | 0.0% | 4.3% |
| Cryptic Message | 116 | 82.8% | 14.7% | 2.6% | 0.0% |
| Visions | 67 | 50.7% | 49.3% | 0.0% | 0.0% |

## 8. Nukes

1.59 nukes are launched a game: 1.49 by the Admiral's action and 0.10 by the Mutiny Card "Unauthorized Usage". Humans launched 98.2%, hidden Cylons 1.7%.

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 1.73 | 1.73 | 1.50 | 1.52 | 1.49 | 1.59 |
| Earth | 1.69 | 1.70 | 1.45 | 1.51 | 1.41 | 1.55 |
| Ionian Nebula | 1.75 | 1.74 | 1.55 | 1.53 | 1.44 | 1.60 |
| New Caprica | 1.78 | 1.73 | 1.52 | 1.53 | 1.45 | 1.60 |
| **All** | 1.74 | 1.72 | 1.50 | 1.52 | 1.45 | **1.59** |

| Launched in a game | Games | Humans won |
|---|---:|---:|
| 0 | 1,540 | 6.9% (5.8–8.3) |
| 1 | 5,913 | 12.6% (11.8–13.5) |
| 2 | 11,807 | 15.5% (14.9–16.2) |
| 3 | 738 | 23.2% (20.3–26.3) |
| 4 or more | 2 | 50.0% (9.5–90.5) |

More nukes go with more wins partly because a longer game has time for both.

### By the roll

| Roll | Nukes | Share | Basestars destroyed | Damage tokens on a basestar | Raiders | Heavy raiders | Civilian ships | Vipers |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| 1 | 1,737 | 5.5% | 0.48 | 1.87 | 0.07 | 0.00 | 0.00 | 0.00 |
| 2 | 1,394 | 4.4% | 0.48 | 1.81 | 0.07 | 0.00 | 0.00 | 0.00 |
| 3 | 4,264 | 13.4% | 0.96 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 4 | 3,961 | 12.5% | 0.96 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 5 | 3,934 | 12.4% | 0.96 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 6 | 3,167 | 10.0% | 0.96 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 7 | 4,834 | 15.2% | 0.97 | 0.00 | 1.69 | 0.00 | 0.00 | 0.00 |
| 8 | 8,458 | 26.6% | 1.14 | 0.00 | 2.66 | 0.49 | 0.23 | 0.05 |

Mean per nuke with that roll. A fair die gives 12.5% to each; the bots play "Strategic Planning" on the roll (+2), so the high rolls are more frequent.

### Effect

|  | All | The Admiral's action | "Unauthorized Usage" |
|---|---:|---:|---:|
| Nukes | 31,749 | 29,840 | 1,909 |
| Aimed at an area with a basestar | 96.1% | 97.8% | 69.3% |
| ... which destroyed at least one basestar | 95.2% | 95.3% | 93.9% |
| ... which put damage tokens on one (destroyed after that or not) | 9.7% | 9.6% | 12.0% |
| Hit nothing | 2.9% | 1.5% | 24.6% |
| Basestars destroyed / there | 0.96 / 1.14 | 0.98 / 1.16 | 0.68 / 0.82 |
| Raiders destroyed / there | 0.97 / 2.67 | 0.99 / 2.71 | 0.69 / 2.00 |
| Heavy raiders destroyed / there | 0.13 / 0.48 | 0.13 / 0.49 | 0.08 / 0.36 |
| Civilian ships destroyed / there | 0.06 / 0.24 | 0.06 / 0.22 | 0.13 / 0.56 |
| Vipers destroyed / there | 0.01 / 0.05 | 0.01 / 0.05 | 0.02 / 0.10 |
| Nukes that destroyed a civilian ship | 5.0% | 4.8% | 7.5% |
| Population lost per nuke | 0.059 | 0.055 | 0.129 |

Nukes account for 92.2% of the basestars and 30.0% of the raiders destroyed by nukes and attacks together. A "Major Victory" on the basestar a nuke destroyed brings 0.082 morale a game.

When a nuke is launched there are 1.4 basestars and 7.3 raiders in space on average.

| Round | 1 | 2 | 3 | 4 | 5 | 6 | 7–9 | 10+ |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Share of the nukes | 10.0% | 16.3% | 22.1% | 19.1% | 13.5% | 8.3% | 8.8% | 2.0% |

Nuke tokens: 0.08 a game are gained ("Build Nuke" and others), 0.19 are lost unused to cards that discard one, and 0.27 are left at the end. 21.5% of the lost games end with a nuke unused.

## 9. Locations

Every activation of a location, by whoever's action it was (also one given by "Executive Order"). 29.95 a game.

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 27.8 | 30.2 | 27.9 | 29.6 | 29.5 | 29.0 |
| Earth | 30.6 | 34.0 | 30.4 | 34.0 | 32.3 | 32.3 |
| Ionian Nebula | 26.3 | 28.3 | 26.5 | 27.9 | 27.2 | 27.2 |
| New Caprica | 30.2 | 33.3 | 30.1 | 31.8 | 30.6 | 31.2 |
| **All** | 28.8 | 31.5 | 28.7 | 30.8 | 29.9 | **29.9** |

Per game, and per 100 turns of a player of that side (which makes the sides comparable):

| Location | Per game | humans | hidden Cylons | revealed Cylons | Cylon Leaders | per 100 turns: humans | hidden Cylons |
|---|---:|---:|---:|---:|---:|---:|---:|
| Command | 5.28 | 5.23 | 0.011 | - | 0.036 | 20.8 | 0.3 |
| Hangar Deck | 2.42 | 2.41 | 0.002 | - | 0.008 | 9.6 | 0.1 |
| President's Office | 2.31 | 2.02 | 0.28 | - | 0.005 | 8.0 | 9.0 |
| Cylon Fleet | 2.22 | - | - | 2.02 | 0.21 | 0.0 | 0.0 |
| Brig | 2.07 | 2.00 | 0.016 | - | 0.057 | 7.9 | 0.5 |
| FTL Control | 1.88 | 1.86 | 0.000 | - | 0.017 | 7.4 | 0.0 |
| Caprica | 1.81 | - | - | 1.65 | 0.15 | 0.0 | 0.0 |
| Engine Room | 1.48 | 1.48 | 0.000 | - | 0.004 | 5.9 | 0.0 |
| Communications | 1.37 | 1.33 | 0.016 | - | 0.018 | 5.3 | 0.5 |
| Tactical Plot | 1.28 | 1.26 | 0.023 | - | 0.001 | 5.0 | 0.7 |
| Captain's Cabin | 1.25 | 1.22 | 0.014 | - | 0.014 | 4.8 | 0.5 |
| Armory | 1.20 | 1.19 | 0.000 | - | 0.010 | 4.7 | 0.0 |
| Weapons Control | 0.98 | 0.97 | 0.002 | - | 0.005 | 3.9 | 0.0 |
| Quorum Chamber | 0.86 | 0.83 | 0.027 | - | - | 3.3 | 0.9 |
| Shipyard | 0.68 | 0.65 | 0.001 | 0.025 | 0.004 | 2.6 | 0.0 |
| Research Lab | 0.58 | 0.15 | 0.43 | - | 0.001 | 0.6 | 13.6 |
| Main Batteries | 0.52 | 0.52 | 0.000 | - | 0.003 | 2.1 | 0.0 |
| Admiral's Quarters | 0.34 | 0.24 | 0.094 | - | 0.004 | 1.0 | 3.0 |
| Detention | 0.32 | 0.31 | 0.000 | - | 0.008 | 1.2 | 0.0 |
| Bridge | 0.29 | 0.29 | - | - | 0.002 | 1.1 | 0.0 |
| Press Room | 0.18 | 0.18 | 0.000 | - | 0.003 | 0.7 | 0.0 |
| Breeder's Canyon | 0.16 | 0.001 | 0.000 | 0.16 | 0.003 | 0.0 | 0.0 |
| Occupation Authority | 0.16 | 0.078 | - | 0.073 | 0.004 | 0.3 | 0.0 |
| Administration | 0.12 | 0.079 | 0.000 | - | 0.041 | 0.3 | 0.0 |
| Pegasus CIC | 0.12 | 0.12 | 0.001 | - | 0.000 | 0.5 | 0.0 |
| Human Fleet | 0.063 | - | - | 0.001 | 0.062 | 0.0 | 0.0 |
| Resurrection Ship | 0.022 | - | - | 0.017 | 0.004 | 0.0 | 0.0 |
| Resistance HQ | 0.005 | 0.000 | 0.000 | - | 0.005 | 0.0 | 0.0 |

Under 2 uses in 1,000 games: "Hub Destroyed" (12), "Airlock" (1).

By objective, the locations whose use differs or that belong to an objective, per game:

| Location | Kobol | Earth | Ionian Nebula | New Caprica |
|---|---:|---:|---:|---:|
| Command | 5.87 | 4.34 | 5.48 | 5.41 |
| President's Office | 2.83 | 1.06 | 2.75 | 2.60 |
| Brig | 2.42 | 2.37 | 1.83 | 1.67 |
| Caprica | 2.03 | 2.05 | 1.73 | 1.42 |
| Engine Room | 1.82 | 0.57 | 1.77 | 1.77 |
| Tactical Plot | 0.00 | 5.12 | 0.00 | 0.00 |
| Captain's Cabin | 0.00 | 4.99 | 0.00 | 0.00 |
| Weapons Control | 1.13 | 0.31 | 1.19 | 1.28 |
| Quorum Chamber | 1.00 | 0.42 | 1.07 | 0.95 |
| Shipyard | 0.00 | 0.00 | 0.00 | 2.72 |
| Research Lab | 0.67 | 0.33 | 0.66 | 0.66 |
| Main Batteries | 0.62 | 0.27 | 0.58 | 0.62 |
| Detention | 0.00 | 0.00 | 0.00 | 1.26 |
| Bridge | 0.00 | 1.16 | 0.00 | 0.00 |
| Breeder's Canyon | 0.00 | 0.00 | 0.00 | 0.65 |
| Occupation Authority | 0.00 | 0.00 | 0.00 | 0.62 |
| Pegasus CIC | 0.14 | 0.02 | 0.15 | 0.17 |

Whom the locations that name a player were used on:

| Location | Used by | Uses | on a human | on a hidden Cylon | on a revealed Cylon | on a Cylon Leader |
|---|---|---:|---:|---:|---:|---:|
| Admiral's Quarters | humans | 4,795 | 14% | 86% | 0% | 0% |
| Press Room | humans | 3,573 | 18% | 82% | 0% | 0% |
| Admiral's Quarters | hidden Cylons | 1,883 | 91% | 9% | 0% | 0% |
| Resistance HQ | Cylon Leaders | 94 | 100% | 0% | 0% | 0% |
| Admiral's Quarters | Cylon Leaders | 80 | 21% | 79% | 0% | 0% |
| Press Room | Cylon Leaders | 50 | 52% | 48% | 0% | 0% |

## 10. Skill checks

15.49 checks a game are totaled. 0.46 more are decided without cards ("Political Prowess"); they aren't counted below. The margin is the total strength minus the difficulty: 0 or more passes. "Partial pass" exists only on cards that print a second, lower number.

### Results

| Check | Per game | Pass | Partial pass | Fail | Mean difficulty | Mean strength | Passed by | Partly passed: short of a pass by | Failed by |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| **All** | 15.49 | 54.3% | 2.7% | 43.0% | 10.0 | 9.4 | +6.4 | 3.1 | 9.3 |
| Crisis Cards | 12.19 | 57.6% | 3.3% | 39.1% | 10.1 | 10.2 | +6.5 | 3.0 | 9.0 |
| Super Crisis Cards | 0.55 | 16.8% | 3.3% | 79.9% | 18.1 | 6.2 | +5.4 | 4.1 | 15.9 |
| "Brig" | 1.85 | 48.1% | 0.0% | 51.9% | 6.4 | 4.8 | +4.6 | - | 7.3 |
| "Admiral's Quarters" | 0.30 | 41.9% | 0.0% | 58.1% | 6.0 | 4.1 | +6.8 | - | 8.2 |
| "Airlock" | 0.00 | 100.0% | 0.0% | 0.0% | 8.0 | 8.0 | +0.0 | - | - |
| "Resistance HQ" | 0.01 | 44.7% | 0.0% | 55.3% | 6.9 | 6.4 | +5.5 | - | 5.4 |
| "Detention" | 0.30 | 36.5% | 0.0% | 63.5% | 8.6 | 4.7 | +5.1 | - | 9.0 |
| Mission Cards | 0.29 | 57.4% | 0.0% | 42.6% | 23.0 | 24.2 | +11.8 | - | 13.3 |

Of the 64,513 checks with a partial number, 55.6% pass, 12.9% partly pass and 31.5% fail.

Pass rate:

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 47.9% | 58.6% | 51.3% | 58.0% | 52.4% | 53.8% |
| Earth | 46.3% | 58.9% | 52.5% | 65.0% | 60.1% | 56.6% |
| Ionian Nebula | 48.1% | 59.3% | 52.1% | 60.1% | 54.7% | 54.9% |
| New Caprica | 46.5% | 56.8% | 48.4% | 56.9% | 51.3% | 52.1% |
| **All** | 47.2% | 58.3% | 51.0% | 60.0% | 54.5% | **54.3%** |

Fail rate:

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 49.2% | 38.6% | 46.2% | 39.6% | 45.2% | 43.6% |
| Earth | 51.1% | 38.9% | 45.1% | 33.1% | 37.9% | 41.2% |
| Ionian Nebula | 48.7% | 37.8% | 45.0% | 37.4% | 42.6% | 42.2% |
| New Caprica | 50.0% | 40.1% | 48.6% | 40.3% | 46.0% | 44.8% |
| **All** | 49.8% | 38.9% | 46.3% | 37.6% | 43.0% | **43.0%** |

### By how much

| Margin | **All** | Crisis Cards | Super Crisis Cards | "Brig" | "Admiral's Quarters" | "Detention" | Mission Cards |
|---|---:|---:|---:|---:|---:|---:|---:|
| Short by 11 or more | 15.7% | 14.1% | 60.2% | 10.7% | 16.4% | 23.0% | 23.7% |
| 7–10 | 12.0% | 11.2% | 11.2% | 16.2% | 17.3% | 19.1% | 6.6% |
| 4–6 | 9.9% | 9.1% | 6.7% | 15.6% | 13.4% | 13.9% | 5.8% |
| 3 | 3.5% | 3.3% | 2.4% | 5.3% | 4.3% | 4.3% | 2.1% |
| 2 | 2.3% | 2.4% | 1.4% | 2.2% | 3.3% | 1.8% | 2.3% |
| 1 | 2.3% | 2.4% | 1.2% | 1.9% | 3.4% | 1.5% | 2.2% |
| Exactly met | 6.1% | 6.1% | 2.5% | 8.2% | 4.3% | 5.9% | 2.4% |
| Over by 1–2 | 10.4% | 10.6% | 3.9% | 12.7% | 7.6% | 8.5% | 5.3% |
| 3–4 | 7.8% | 8.2% | 2.6% | 7.5% | 5.9% | 5.1% | 6.3% |
| 5–7 | 11.0% | 11.8% | 3.2% | 8.9% | 8.2% | 7.2% | 10.2% |
| 8–12 | 12.2% | 13.5% | 2.8% | 7.7% | 9.3% | 6.8% | 12.2% |
| 13 or more | 6.9% | 7.5% | 1.7% | 3.0% | 6.6% | 3.0% | 21.1% |

10.1% of the checks not passed were short by 1 or 2, and 30.5% of those passed had 2 or less to spare.

### By stakes, difficulty and round

Stakes are the bots' own estimate of what a fail costs against a pass, in resources at 8 (a level where a loss isn't urgent yet; the lower a resource, the more it weighs).

| Stakes | Checks | Pass | Partial pass | Fail |
|---|---:|---:|---:|---:|
| under 1 | 31,682 | 38.8% | 2.1% | 59.1% |
| 1 to 3 | 172,974 | 59.1% | 2.5% | 38.5% |
| 3 to 10 | 94,197 | 52.4% | 3.3% | 44.3% |
| 10 or more | 11,045 | 39.7% | 2.9% | 57.4% |

| Difficulty | Checks | Pass | Partial pass | Fail |
|---|---:|---:|---:|---:|
| 7 or less | 84,663 | 56.2% | 0.0% | 43.8% |
| 8–9 | 76,979 | 51.1% | 1.0% | 47.9% |
| 10–11 | 52,491 | 61.9% | 2.8% | 35.3% |
| 12–13 | 59,100 | 55.9% | 6.9% | 37.2% |
| 14 or more | 36,665 | 43.2% | 5.5% | 51.3% |

| Round | Checks | Pass | Partial pass | Fail |
|---|---:|---:|---:|---:|
| 1 | 44,640 | 62.3% | 3.4% | 34.2% |
| 2 | 44,335 | 66.0% | 2.5% | 31.4% |
| 3 | 44,170 | 60.8% | 2.3% | 36.8% |
| 4 | 42,228 | 53.4% | 2.4% | 44.2% |
| 5 | 36,386 | 48.7% | 2.6% | 48.8% |
| 6 | 28,421 | 47.1% | 2.6% | 50.3% |
| 7–9 | 46,228 | 45.4% | 2.8% | 51.8% |
| 10+ | 23,490 | 40.9% | 2.7% | 56.4% |

### Who puts in what

Mean per player and check, in Crisis Card checks: cards, strength for and against, and how many of the player's cards in hand could have helped.

|  | Puts cards in | Cards | Strength for | Strength against | Cards in hand | Strength in hand that helps |
|---|---:|---:|---:|---:|---:|---:|
| a human | 55.2% | 1.35 | 3.39 | 0.01 | 5.70 | 6.19 |
| a hidden Cylon | 48.9% | 0.92 | 0.66 | 1.59 | 7.18 | 9.61 |
| a revealed Cylon | 66.2% | 0.66 | 0.01 | 2.02 | 3.92 | 3.31 |
| a Cylon Leader | 46.2% | 0.56 | 0.33 | 1.02 | 4.32 | 3.49 |
| the Destiny deck | - | 1.99 | 1.74 | 2.57 | - | - |

The Destiny deck alone changed the result of 11.8% of the checks: 7.2% for the worse, 4.7% for the better.

### Could a check that wasn't passed have been

The humans' matching cards left in hand against what the check was short of (what they hold back is wanted for other uses, or the check wasn't worth it to them):

| Check | Not passed | Strength held back by the humans (mean) | They could have passed it |
|---|---:|---:|---:|
| Crisis Cards | 103,428 | 7.2 | 33.3% |
| Super Crisis Cards | 9,128 | 6.2 | 14.0% |
| "Brig" | 19,238 | 6.8 | 43.0% |
| "Admiral's Quarters" | 3,538 | 8.2 | 42.1% |
| "Resistance HQ" | 57 | 23.2 | 87.7% |
| "Detention" | 3,790 | 2.2 | 10.4% |
| Mission Cards | 2,467 | 12.3 | 35.9% |

| Short by | Checks | They could have passed it |
|---|---:|---:|
| 1–2 | 14,269 | 65.5% |
| 3–4 | 21,711 | 50.8% |
| 5–8 | 39,351 | 34.9% |
| 9 or more | 66,315 | 19.2% |

### Cards before the check

A card played before a check goes with these results (it isn't their cause alone: the bots play them on checks they care for).

| Card | Checks | Pass | Partial pass | Fail |
|---|---:|---:|---:|---:|
| Investigative Committee | 49,374 | 65.4% | 2.0% | 32.6% |
| Scientific Research | 28,674 | 79.3% | 1.7% | 19.0% |
| Support the People | 18,020 | 63.1% | 2.8% | 34.1% |
| Jury Rigged | 15,158 | 72.2% | 0.5% | 27.4% |
| Guts and Initiative | 14,408 | 89.9% | 1.3% | 8.8% |
| At Any Cost | 10,821 | 79.5% | 1.4% | 19.1% |
| Restore Order | 7,681 | 58.6% | 1.4% | 40.0% |
| A Second Chance | 814 | 78.4% | 3.2% | 18.4% |

"Declare Emergency" (−2 difficulty, played after the total) came into 0.39 checks a game, and turned a miss into a pass in 91.8% of them. "Change of Plans" and the like replaced 0.39 passes a game, "Iron Will" softened 0.24 fails.

### The checks most often failed, and most often passed

| Check | Times | Pass | Partial pass | Fail | Mean margin |
|---|---:|---:|---:|---:|---:|
| Detector Sabotage | 3,407 | 6.6% | 0.0% | 93.4% | −8.1 |
| Fire All Missiles | 2,009 | 7.9% | 0.0% | 92.1% | −18.2 |
| Guilt by Collusion | 3,448 | 11.3% | 0.0% | 88.7% | −7.8 |
| Inbound Nukes | 1,736 | 15.7% | 0.0% | 84.3% | −9.9 |
| Cylon Intruders | 1,731 | 11.1% | 6.9% | 82.0% | −12.8 |
| Quorum in Uproar | 3,575 | 19.2% | 0.0% | 80.8% | −6.2 |
| Attack on the Colony | 213 | 23.9% | 0.0% | 76.1% | −7.2 |
| Haunted by the Past | 3,734 | 25.0% | 0.0% | 75.0% | −7.1 |
| The Farm | 1,814 | 12.1% | 13.2% | 74.8% | −11.5 |
| Fleet Mobilization | 1,851 | 25.8% | 0.0% | 74.2% | −12.0 |
| Bomb on Colonial 1 | 1,829 | 28.4% | 0.0% | 71.6% | −6.6 |
| Familiar Face | 369 | 28.5% | 0.0% | 71.5% | −4.9 |
| The Passage | 499 | 32.5% | 0.0% | 67.5% | −4.4 |
| Guilty Conscience | 3,664 | 34.1% | 0.0% | 65.9% | −3.5 |
| Detention | 5,967 | 36.5% | 0.0% | 63.5% | −3.9 |

| Check | Times | Pass | Partial pass | Fail | Mean margin |
|---|---:|---:|---:|---:|---:|
| Incitement to Mutiny | 3,755 | 70.8% | 14.7% | 14.5% | +2.8 |
| Intra-Atmos Entry | 1,271 | 66.4% | 18.8% | 14.8% | +1.8 |
| Review Galactica's Log | 3,370 | 61.1% | 24.1% | 14.8% | +0.5 |
| Medical Breakthrough | 3,281 | 67.2% | 15.9% | 16.8% | +2.5 |
| Unexpected Reunion | 3,504 | 80.7% | 0.0% | 19.3% | +4.2 |
| The Olympic Carrier | 3,591 | 71.2% | 8.9% | 19.9% | +2.5 |
| Reactor Critical | 3,414 | 78.9% | 0.0% | 21.1% | +3.8 |
| Hidden Identity | 3,488 | 77.3% | 0.0% | 22.7% | +4.6 |
| Resistance | 3,810 | 70.6% | 6.5% | 22.9% | +2.6 |
| Hangar Accident | 3,581 | 69.8% | 6.6% | 23.6% | +2.1 |
| Secret Meetings | 2,541 | 76.3% | 0.0% | 23.7% | +3.4 |
| Cylon Accusation | 3,385 | 76.1% | 0.0% | 23.9% | +3.6 |
| Prison Labor | 3,395 | 75.6% | 0.0% | 24.4% | +3.9 |
| Elections Loom | 3,877 | 66.7% | 8.4% | 24.9% | +1.5 |
| Unfair Bias | 4,080 | 74.4% | 0.0% | 25.6% | +3.5 |

## 11. Sabotage: a hidden Cylon against a check

A check is spiked when a hidden Cylon puts in strength that counts against it. Revealed Cylons and Cylon Leaders aren't meant here. Counted are the checks where at least one hidden Cylon could take part.

### How often, by how much, to what effect

| Check | Checks with a hidden Cylon | Spiked | Strength against (mean) | Cards against (mean) | Spiked: pass | partial | fail | Not spiked: pass | fail | Result changed by the spike |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| **All** | 125,820 | 32.3% | 6.1 | 1.9 | 41.1% | 3.5% | 55.4% | 58.4% | 39.3% | 25.1% |
| Crisis Cards | 105,753 | 31.3% | 6.0 | 1.9 | 41.2% | 4.2% | 54.6% | 60.3% | 37.1% | 25.5% |
| Super Crisis Cards | 2,161 | 28.4% | 7.1 | 2.1 | 16.8% | 3.7% | 79.5% | 13.1% | 85.3% | 26.9% |
| "Brig" | 8,264 | 32.4% | 6.3 | 2.0 | 35.4% | 0.0% | 64.6% | 55.2% | 44.8% | 23.2% |
| "Admiral's Quarters" | 5,878 | 51.6% | 6.9 | 2.3 | 42.4% | 0.0% | 57.6% | 38.8% | 61.2% | 24.4% |
| "Resistance HQ" | 37 | 5.4% | 1.5 | 1.0 | 50.0% | 0.0% | 50.0% | 48.6% | 51.4% | 0.0% |
| "Detention" | 452 | 38.1% | 7.2 | 2.2 | 25.0% | 0.0% | 75.0% | 35.4% | 64.6% | 22.1% |
| Mission Cards | 3,275 | 28.6% | 6.3 | 1.7 | 69.4% | 0.0% | 30.6% | 66.0% | 34.0% | 16.9% |

"Result changed" compares with the same check without the strength the hidden Cylons put against it. By what it turned into what:

| Without the spike | With it | Checks | Share of the spiked checks |
|---|---|---:|---:|
| pass | fail | 8,022 | 19.8% |
| partial pass | fail | 1,096 | 2.7% |
| pass | partial pass | 1,070 | 2.6% |

Share of the checks with a hidden Cylon that are spiked:

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 34.1% | 32.7% | 33.3% | 32.3% | 32.0% | 32.7% |
| Earth | 32.7% | 31.6% | 32.1% | 30.1% | 27.2% | 30.3% |
| Ionian Nebula | 34.0% | 33.5% | 33.3% | 32.2% | 30.9% | 32.5% |
| New Caprica | 33.6% | 32.9% | 33.8% | 33.7% | 33.5% | 33.6% |
| **All** | 33.6% | 32.6% | 33.1% | 32.1% | 30.9% | **32.3%** |

Spiked checks per game / of them with a changed result:

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 1.1 / 0.34 | 1.3 / 0.36 | 2.3 / 0.57 | 2.6 / 0.62 | 2.6 / 0.60 | 2.0 / 0.50 |
| Earth | 1.2 / 0.38 | 1.4 / 0.38 | 2.5 / 0.60 | 2.6 / 0.61 | 2.3 / 0.53 | 2.0 / 0.50 |
| Ionian Nebula | 1.1 / 0.36 | 1.4 / 0.38 | 2.3 / 0.58 | 2.5 / 0.57 | 2.3 / 0.52 | 1.9 / 0.48 |
| New Caprica | 1.2 / 0.37 | 1.5 / 0.40 | 2.6 / 0.69 | 2.9 / 0.71 | 2.9 / 0.63 | 2.2 / 0.56 |
| **All** | 1.2 / 0.36 | 1.4 / 0.38 | 2.4 / 0.61 | 2.7 / 0.63 | 2.5 / 0.57 | **2.0 / 0.51** |

| Strength against | Spiked checks | Share | Result changed | Failed |
|---|---:|---:|---:|---:|
| 1–2 | 6,082 | 15.0% | 5.9% | 43.8% |
| 3–4 | 11,504 | 28.3% | 16.0% | 49.4% |
| 5–6 | 9,183 | 22.6% | 25.8% | 54.5% |
| 7 or more | 13,812 | 34.0% | 40.7% | 66.1% |

| Stakes | Checks with a hidden Cylon | Spiked | Result changed (of the spiked) |
|---|---:|---:|---:|
| under 1 | 19,091 | 28.8% | 22.1% |
| 1 to 3 | 72,702 | 29.2% | 25.6% |
| 3 to 10 | 32,193 | 39.9% | 25.5% |
| 10 or more | 1,834 | 55.0% | 24.7% |

| Round | Checks with a hidden Cylon | Spiked | Result changed (of the spiked) |
|---|---:|---:|---:|
| 1 | 28,878 | 23.8% | 23.5% |
| 2 | 27,113 | 30.2% | 24.1% |
| 3 | 25,882 | 34.0% | 24.4% |
| 4 | 20,634 | 35.9% | 25.3% |
| 5 | 12,256 | 38.4% | 26.4% |
| 6 | 6,033 | 40.3% | 27.6% |
| 7–9 | 4,509 | 42.4% | 30.2% |
| 10+ | 515 | 43.9% | 32.7% |

### What a hidden Cylon does in a check

Per hidden Cylon and check. "Both" put in strength for and against; a card of no strength either way counts as "without effect". An open check is one played face up ("Investigative Committee").

| Check | Times | Against only | Both | For only | Without effect | No card |
|---|---:|---:|---:|---:|---:|---:|
| **All** | 149,323 | 27.9% | 1.2% | 7.0% | 12.9% | 51.1% |
| Face down | 117,513 | 31.2% | 1.1% | 4.2% | 11.6% | 51.9% |
| Open ("Investigative Committee") | 31,810 | 15.5% | 1.4% | 17.4% | 17.5% | 48.1% |
| Crisis Cards | 125,519 | 27.2% | 1.2% | 7.5% | 13.1% | 51.1% |
| Super Crisis Cards | 2,162 | 27.7% | 0.7% | 1.4% | 13.3% | 56.9% |
| "Brig" | 9,422 | 27.7% | 1.7% | 6.0% | 13.3% | 51.4% |
| "Admiral's Quarters" | 7,515 | 41.8% | 1.3% | 5.6% | 10.3% | 41.0% |
| "Resistance HQ" | 47 | 2.1% | 2.1% | 25.5% | 8.5% | 61.7% |
| "Detention" | 477 | 34.0% | 2.5% | 2.7% | 8.4% | 52.4% |
| Mission Cards | 4,181 | 23.1% | 0.7% | 1.5% | 10.3% | 64.4% |

| Stakes | Times | Against only | Both | For only | Without effect | No card |
|---|---:|---:|---:|---:|---:|---:|
| under 1 | 23,174 | 24.2% | 1.0% | 5.7% | 14.1% | 55.0% |
| 1 to 3 | 86,253 | 25.2% | 1.2% | 8.4% | 12.8% | 52.4% |
| 3 to 10 | 37,886 | 35.0% | 1.3% | 5.0% | 12.4% | 46.3% |
| 10 or more | 2,010 | 51.7% | 1.0% | 1.2% | 8.1% | 38.1% |

A hidden Cylon's help carried 1.3% of the checks nobody spiked: without his cards the result would have been worse.

For comparison, a human puts strength against a check in 0.25% of his chances.

### Does the humans' suspicion rise

The mean suspicion the human bots have of a player right before a check and right after its result, by what that player did in it. The human rows are the control: innocents in the same checks. "Up by 5 or more" is the share of cases where the mean rose at least 5 points; "New over 60%" the share of the human readers whose suspicion crossed the line at which they distrust.

|  | Cases | Before | After | Change (points) | Rose | Up by 5 or more | Fell | New over 60% |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| A hidden Cylon who put strength against | 43,340 | 46.5% | 69.9% | +23.4 | 78.0% | 63.4% | 11.9% | 31.4% |
| A hidden Cylon who put cards in, none against | 29,695 | 34.6% | 39.6% | +5.0 | 57.0% | 31.7% | 34.8% | 8.0% |
| A hidden Cylon who put none in | 76,214 | 35.8% | 38.3% | +2.5 | 47.1% | 16.0% | 24.7% | 4.6% |
| A human who put cards into a spiked check | 98,751 | 11.7% | 11.9% | +0.2 | 34.3% | 14.4% | 46.5% | - |
| A human who put none into a spiked check | 47,686 | 11.8% | 7.5% | −4.3 | 8.1% | 2.0% | 65.1% | - |
| A human who put cards into a check not spiked | 152,368 | 12.5% | 11.3% | −1.2 | 24.6% | 7.1% | 54.9% | - |
| A human who put none into it | 167,645 | 12.5% | 11.4% | −1.1 | 21.7% | 3.1% | 31.9% | - |

The spiker by the size of the spike, the result, and whether his cards were seen:

|  | Cases | Before | After | Change (points) | Rose | Up by 5 or more | Fell | New over 60% |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| 1–2 strength against | 7,040 | 41.4% | 59.3% | +17.9 | 75.3% | 57.3% | 13.1% | 22.5% |
| 3–4 | 13,208 | 43.5% | 62.3% | +18.8 | 75.5% | 57.6% | 13.7% | 25.1% |
| 5–6 | 10,160 | 44.8% | 66.7% | +21.9 | 77.8% | 61.6% | 12.4% | 29.4% |
| 7 or more | 12,932 | 53.8% | 86.0% | +32.2 | 82.0% | 74.0% | 8.9% | 44.5% |
| The check passed anyway | 17,459 | 46.1% | 66.8% | +20.8 | 78.0% | 60.6% | 12.2% | 28.2% |
| partly passed | 1,508 | 40.0% | 61.7% | +21.7 | 80.4% | 64.4% | 11.5% | 28.6% |
| failed | 24,373 | 47.2% | 72.6% | +25.4 | 77.8% | 65.3% | 11.7% | 34.0% |
| The spike changed the result | 11,385 | 45.8% | 72.0% | +26.2 | 80.0% | 67.5% | 11.9% | 35.7% |
| it didn't | 31,955 | 46.8% | 69.2% | +22.4 | 77.2% | 61.9% | 11.8% | 29.9% |
| Face down | 37,956 | 44.7% | 66.5% | +21.8 | 77.2% | 62.2% | 13.4% | 29.3% |
| Open ("Investigative Committee") | 5,384 | 59.4% | 93.9% | +34.5 | 83.1% | 71.8% | 1.3% | 45.1% |

| Spiked checks in a game | 0 | 1 | 2 | 3–4 | 5–6 | 7 or more |
|---|---:|---:|---:|---:|---:|---:|
| Share of the games | 17.2% | 27.8% | 23.0% | 23.5% | 6.4% | 2.0% |

## 12. The "Admiral's Quarters"

The check that sends a player to the "Brig" (difficulty 7, Leadership and Tactics count for it). It is called 0.34 times a game, 0.033 of them decided by "Political Prowess" without a check. The numbers below are the 6,094 checks.

**41.9% pass** (95% CI 40.7–43.2%).

Pass rate (checks in brackets):

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 29.8% (104) | 31.7% (202) | 45.9% (442) | 49.5% (434) | 41.7% (412) | 43.0% (1,594) |
| Earth | 21.6% (153) | 37.6% (170) | 41.0% (385) | 55.1% (392) | 46.5% (346) | 43.7% (1,446) |
| Ionian Nebula | 25.2% (115) | 39.2% (148) | 42.9% (410) | 44.9% (457) | 45.2% (332) | 42.3% (1,462) |
| New Caprica | 20.7% (121) | 31.9% (166) | 34.3% (466) | 47.1% (429) | 44.1% (410) | 39.0% (1,592) |
| **All** | 23.9% (493) | 34.8% (686) | 40.9% (1,703) | 48.9% (1,712) | 44.3% (1,500) | **41.9% (6,094)** |

### Who calls it on whom

| Called by | On | Checks | Share | Pass | Humans' mean suspicion of the target | ... where it passed | ... where it failed |
|---|---|---:|---:|---:|---:|---:|---:|
| a human | a hidden Cylon | 3,714 | 60.9% | 51.7% | 91.6% | 92.8% | 90.3% |
| a human | a human | 569 | 9.3% | 72.1% | 91.8% | 92.6% | 89.9% |
| a hidden Cylon | a hidden Cylon | 163 | 2.7% | 23.9% | 57.7% | 75.2% | 52.2% |
| a hidden Cylon | a human | 1,581 | 25.9% | 9.8% | 8.9% | 15.7% | 8.2% |
| a Cylon Leader | a hidden Cylon | 53 | 0.9% | 41.5% | 88.9% | 94.9% | 84.7% |
| a Cylon Leader | a human | 13 | 0.2% | 84.6% | 91.5% | 94.1% | 77.1% |

64.5% of the checks are on a real hidden Cylon, and 77.5% of those that pass. A human who calls it is right 86.7% of the time.

### The suspicion of the target

What the humans (the target aside) thought of the target when the check was called.

|  | Checks | Mean | Lowest reader | Highest reader | Readers past 60% |
|---|---:|---:|---:|---:|---:|
| All | 6,094 | 69.2% | 66.1% | 73.9% | 68.7% |
| Passed | 2,556 | 87.9% | 84.8% | 92.4% | 90.6% |
| Failed | 3,538 | 55.8% | 52.6% | 60.6% | 52.9% |
| The target is a hidden Cylon | 3,930 | 90.2% | 86.3% | 96.3% | 91.4% |
| The target is a human | 2,163 | 31.2% | 29.4% | 33.3% | 27.5% |

| Humans' mean suspicion | Checks | Pass | The target is a hidden Cylon |
|---|---:|---:|---:|
| 0–10% | 1,194 | 9.1% | 1.4% |
| 10–20% | 212 | 7.5% | 13.2% |
| 20–40% | 196 | 14.8% | 35.7% |
| 40–60% | 235 | 28.5% | 65.1% |
| 60–80% | 404 | 43.8% | 87.9% |
| 80–95% | 1,033 | 60.7% | 77.9% |
| over 95% | 2,820 | 54.3% | 88.7% |

A human who calls it is himself 97.0% sure where the target is a Cylon. How many of the other humans had the target past 60%:

| Other humans past 60% | Checks | Pass |
|---|---:|---:|
| all | 3,835 | 56.6% |
| some | 92 | 45.7% |
| none | 344 | 32.6% |

(Only the checks a human called: a hidden Cylon isn't one of the readers.)

### Why it passes or fails

|  | Passed | Failed |
|---|---:|---:|
| Total strength | 12.5 | −2.0 |
| Difficulty in force | 5.7 | 6.3 |
| Margin | +6.8 | −8.2 |
| Humans in the check | 3.9 | 3.6 |

Strength put in, for minus against, per player of that part in the check:

|  | Passed | Failed | Puts cards in (all) | Strength for (all) | against (all) | Strength in hand that helps (all) |
|---|---:|---:|---:|---:|---:|---:|
| The player who called it | +6.9 | +2.4 | 67.4% | 4.3 | 0.1 | 8.4 |
| Each other human | +2.7 | +0.7 | 38.2% | 1.6 | 0.0 | 3.5 |
| The target | −2.4 | −3.3 | 55.4% | 0.2 | 3.1 | 6.7 |
| Each other hidden Cylon | +0.9 | −1.2 | 40.2% | 0.8 | 1.0 | 7.8 |
| Each revealed Cylon | −0.6 | −0.9 | 47.7% | 0.3 | 1.1 | 2.6 |
| The Cylon Leader | −0.1 | −0.4 | 34.3% | 0.3 | 0.6 | 2.0 |
| The Destiny deck | +0.1 | −2.4 | - | - | - | - |

What the other humans put in, by their own suspicion of the target:

| Own suspicion | Players | Strength for | against | Strength in hand that helps | Put in of it |
|---|---:|---:|---:|---:|---:|
| 0–10% | 3,151 | 0.0 | 0.0 | 3.8 | 1% |
| 10–20% | 657 | 0.1 | 0.0 | 4.2 | 3% |
| 20–40% | 641 | 0.1 | 0.0 | 3.5 | 4% |
| 40–60% | 761 | 0.6 | 0.0 | 3.9 | 14% |
| 60–80% | 802 | 2.3 | 0.0 | 3.9 | 61% |
| 80–95% | 2,334 | 2.7 | 0.0 | 3.7 | 71% |
| over 95% | 7,651 | 2.2 | 0.0 | 3.1 | 71% |
| certain | 207 | 2.5 | 0.0 | 3.9 | 64% |

Much depends on the other humans. One who is past 60% puts in 2.3 strength, one below 40% 0.1, though both hold about the same (3.3 and 3.8). The bots hardly help against a player they don't distrust themselves, so a call the table doesn't share fails for lack of help more than by cards against it.

| What happened | Checks | Pass |
|---|---:|---:|
| "Jury Rigged" played before it | 478 | 54.4% |
| "At Any Cost" played before it | 179 | 53.6% |
| "Scientific Research" played before it | 698 | 84.0% |
| "Guts and Initiative" played before it | 202 | 75.7% |
| "Investigative Committee" played before it | 1,312 | 58.5% |
| "Declare Emergency" played on the total | 45 | 100.0% |
| The target put strength against it | 2,826 | 43.2% |
| Another hidden Cylon put strength against it | 413 | 33.9% |

In 35.7% of the failed ones the humans other than the target still held enough matching strength to pass it.

| Round | 1 | 2 | 3 | 4 | 5 | 6 | 7–9 | 10+ |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Checks | 434 | 1,253 | 1,639 | 1,313 | 761 | 396 | 270 | 28 |
| Pass | 55.1% | 44.0% | 44.1% | 39.5% | 38.0% | 36.4% | 30.7% | 35.7% |

57.1% of all Cylons had at least one human past 95% while still hidden. A human put 20.4% of those to a vote at the "Admiral's Quarters" or the "Airlock"; 92.9% revealed themselves (before or after it) or were revealed by the end.

Of the hidden Cylons it sent to the "Brig", 94.1% revealed themselves later in the game, after 0.5 rounds on average.

The other checks on a player:

| Location | Checks | Pass | Target a hidden Cylon | Humans' mean suspicion |
|---|---:|---:|---:|---:|
| Resistance HQ | 103 | 44.7% | 2.9% | 10.5% |

## 13. Cylon reveals

1.29 reveals a game: 96.4% by choice, 3.4% by execution, 0.3% by elimination after the Trial. 88.5% of the Cylons are revealed before the end.

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 0.83 | 0.84 | 1.60 | 1.61 | 1.54 | 1.28 |
| Earth | 0.82 | 0.84 | 1.56 | 1.61 | 1.50 | 1.27 |
| Ionian Nebula | 0.86 | 0.87 | 1.60 | 1.64 | 1.51 | 1.30 |
| New Caprica | 0.83 | 0.87 | 1.66 | 1.67 | 1.56 | 1.32 |
| **All** | 0.83 | 0.86 | 1.61 | 1.63 | 1.53 | **1.29** |

On average a reveal comes in round 3.9, 2.1 rounds after the player became a Cylon, at 4.3 distance.

### The humans' suspicion at the reveal

The mean over the humans, of the player who is revealed, right before it. "All past 60%" is the share of the reveals where every human distrusted him already, "One past 95%" where at least one was ready to accuse him.

|  | Reveals | Mean suspicion | Lowest reader | Highest reader | All past 60% | One past 95% |
|---|---:|---:|---:|---:|---:|---:|
| **All** | 25,773 | 78.6% | 74.9% | 83.9% | 75.9% | 58.4% |
| By choice | 24,904 | 79.4% | 75.7% | 84.5% | 77.3% | 59.3% |
| By execution | 869 | 55.6% | 50.2% | 64.3% | 37.1% | 32.7% |
| Outside the "Brig" | 16,832 | 81.0% | 77.4% | 86.0% | 81.6% | 61.7% |
| In the "Brig" or "Detention" | 8,941 | 74.0% | 70.0% | 79.9% | 65.2% | 52.1% |

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 80.6% | 76.5% | 81.4% | 77.7% | 76.7% | 78.6% |
| Earth | 80.6% | 75.8% | 82.3% | 79.5% | 76.6% | 79.2% |
| Ionian Nebula | 78.8% | 75.2% | 80.7% | 76.9% | 74.3% | 77.3% |
| New Caprica | 80.0% | 75.4% | 82.2% | 79.1% | 77.7% | 79.2% |
| **All** | 80.0% | 75.7% | 81.7% | 78.3% | 76.4% | **78.6%** |

By the reason the bot gave:

|  | Reveals | Mean suspicion | Lowest reader | Highest reader | All past 60% | One past 95% |
|---|---:|---:|---:|---:|---:|---:|
| exposed: the table suspects him too much | 15,352 | 86.2% | 82.9% | 90.7% | 90.1% | 67.6% |
| an accusation is about to send him to the "Brig" | 3,028 | 86.4% | 83.7% | 90.6% | 82.3% | 77.9% |
| already spent a turn in the "Brig" | 2,792 | 55.0% | 49.7% | 62.9% | 37.1% | 24.9% |
| in the "Brig" with no way out of it | 2,434 | 79.5% | 75.5% | 85.0% | 74.2% | 50.2% |
| the reveal's power costs the humans enough | 1,205 | 32.2% | 26.8% | 40.7% | 2.6% | 4.6% |
| executed | 869 | 55.6% | 50.2% | 64.3% | 37.1% | 32.7% |
| the reveal wins the game now | 93 | 62.3% | 55.5% | 72.5% | 45.2% | 46.2% |

By round:

|  | Reveals | Mean suspicion | Lowest reader | Highest reader | All past 60% | One past 95% |
|---|---:|---:|---:|---:|---:|---:|
| Round 1 | 846 | 71.8% | 68.3% | 78.2% | 73.5% | 49.8% |
| Round 2 | 4,235 | 78.2% | 75.2% | 82.8% | 78.5% | 59.4% |
| Round 3 | 6,430 | 77.9% | 74.6% | 82.7% | 75.6% | 56.0% |
| Round 4 | 6,202 | 78.9% | 75.1% | 84.3% | 75.8% | 57.4% |
| Round 5 | 4,003 | 79.1% | 75.0% | 85.0% | 75.2% | 58.9% |
| Round 6 | 2,140 | 79.9% | 75.4% | 85.7% | 75.0% | 63.1% |
| Round 7–9 | 1,730 | 81.1% | 76.4% | 86.6% | 74.9% | 64.8% |
| Round 10+ | 187 | 81.5% | 76.1% | 86.8% | 75.9% | 66.8% |

| Mean suspicion at the reveal | 0–10% | 10–20% | 20–40% | 40–60% | 60–80% | 80–95% | over 95% | certain |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Share of the reveals | 3.2% | 2.7% | 5.9% | 7.2% | 18.2% | 20.4% | 42.4% | 0.0% |

He was the top suspect of 87.8% of the humans, and of all of them in 85.3% of the reveals.

### Which card, and the titles

| Loyalty Card | Reveals | Share |
|---|---:|---:|
| Damage Galactica | 3,876 | 15.0% |
| Send to the "Brig" | 3,797 | 14.7% |
| Send to "Sickbay" | 3,693 | 14.3% |
| Reduce Morale | 3,693 | 14.3% |
| Decrease the Jump Track | 3,664 | 14.2% |
| Draw Treachery Cards | 3,601 | 13.9% |
| Place a Centurion | 3,515 | 13.6% |

At the reveal he was the President in 18.5%, the Admiral in 17.8% and the CAG in 19.4% of the cases.

## 14. More

### Titles

Who holds a title at the start of a turn, over the turns where at least one Cylon is hidden. The hidden Cylons are 23.6% of the players who could hold one in those turns.

| Title | a human | a hidden Cylon | nobody or another |
|---|---:|---:|---:|
| President | 73.8% | 26.2% | 0.0% |
| Admiral | 74.7% | 25.3% | 0.0% |
| CAG | 73.6% | 26.4% | 0.0% |

### The "Brig"

3.36 times a game a player is sent to the "Brig" (or New Caprica's "Detention"): 2.81 a human, 0.50 a hidden Cylon. A human spends 13.9% of the game there, a hidden Cylon 11.0%.

| Sent by | Per game | a human | a hidden Cylon | a Cylon Leader |
|---|---:|---:|---:|---:|
| a second Mutiny Card in hand | 2.24 | 2.03 | 0.17 | 0.040 |
| a skill check's result ("Admiral's Quarters" included) | 0.31 | 0.16 | 0.15 | 0.003 |
| the option chosen of a Crisis Card | 0.29 | 0.23 | 0.044 | 0.012 |
| "Sleeper Agent" of "Boomer", in the Sleeper Agent phase | 0.28 | 0.19 | 0.091 | 0.000 |
| a revealed Cylon's power | 0.11 | 0.11 | 0.005 | 0.000 |
| a Mutiny Card | 0.052 | 0.034 | 0.018 | 0.000 |
| an ally | 0.034 | 0.027 | 0.006 | 0.001 |
| a Quorum Card | 0.023 | 0.023 | 0.000 | 0.000 |
| "Arrest Order" | 0.018 | 0.006 | 0.011 | 0.000 |
| other | 0.005 | 0.005 | 0.000 | 0.000 |

### Executions

| Executed by | Per 100 games | a human | a hidden Cylon |
|---|---:|---:|---:|
| a trauma disaster | 15.9 | 14.1 | 1.8 |
| "Emotionally Fragile" of "Dee" | 11.6 | 10.7 | 0.8 |
| a Crisis Card | 11.3 | 10.2 | 1.1 |
| left on New Caprica | 3.2 | 2.9 | 0.2 |
| a Super Crisis Card | 2.8 | 2.5 | 0.2 |
| the Crossroads phase | 1.3 | 1.2 | 0.1 |
| "Resistance HQ" | 0.2 | 0.2 | 0.0 |
| "Discharge of a Firearm" | 0.0 | 0.0 | 0.0 |
| an ally | 0.0 | 0.0 | 0.0 |

### Jumps

3.52 jumps a game: 46.8% at the end of the Jump Preparation track, 50.8% early from "FTL Control" (which cost 2.08 population a game), 2.4% by "Blind Jump".

| Admiral who chose | Destinations | Mean distance |
|---|---:|---:|
| a human | 62,068 | 1.85 |
| a hidden Cylon | 6,706 | 1.87 |

| Destination | Per game |
|---|---:|
| Tylium Planet | 0.55 |
| Remote Planet | 0.43 |
| Deep Space | 0.29 |
| Barren Planet | 0.26 |
| Asteroid Field | 0.25 |
| Cylon Refinery | 0.18 |
| Binary Star | 0.18 |
| Ragnar Anchorage | 0.17 |
| A Civilian Convoy | 0.17 |
| Gas Giant | 0.16 |
| Icy Moon | 0.15 |
| Cylon Raiders | 0.13 |
| Radioactive Cloud | 0.10 |
| Gas Cloud | 0.10 |
| Desolate Moon | 0.10 |
| Algae Planet | 0.09 |
| Cylon Ambush | 0.07 |
| Dying Star | 0.07 |
| Derelict Basestar | 0.03 |
| Lion's Head Nebula | 0.02 |

### The options of the Crisis Cards

A Crisis Card with two options goes by the current player, the Admiral or the President. Where one of the two is a skill check, how often it was taken. The humans avoid it on purpose: their policy takes the option without the check unless that one costs about 2 resources or more, because a check also costs the table about 4 Skill Cards (`agents/bots.md`, "Policies").

| Card | Chosen by a human | took the check | Chosen by a hidden Cylon | took the check |
|---|---:|---:|---:|---:|
| **All 45 cards** | 118,390 | 17.1% | 12,246 | 54.0% |
| The Black Market | 3,493 | 8% | 397 | 56% |
| Crippled Raider | 3,456 | 5% | 374 | 35% |
| Admiral Grilled | 3,425 | 20% | 360 | 36% |
| Consult the Prisoner | 3,339 | 4% | 350 | 85% |
| Network Computers | 3,306 | 35% | 333 | 34% |
| Keep Tabs on Visitor | 3,283 | 5% | 335 | 65% |
| Mysterious Message | 3,282 | 7% | 370 | 72% |
| Send Survey Team | 3,249 | 10% | 370 | 32% |
| Hera Rescued | 3,242 | 10% | 327 | 68% |
| Water Sabotaged | 3,203 | 7% | 363 | 67% |
| Forced Water Mining | 3,125 | 8% | 355 | 52% |
| The Passage | 3,121 | 4% | 349 | 38% |
| Religious Turmoil | 3,118 | 19% | 319 | 43% |
| Set a Trap | 3,074 | 4% | 360 | 71% |
| Scouting for Water | 3,063 | 16% | 343 | 49% |
| Informing the Public | 3,051 | 17% | 361 | 61% |
| Colonial Day | 3,048 | 14% | 311 | 61% |
| Code Blue | 3,018 | 3% | 340 | 57% |
| Unsettling Stories | 3,017 | 21% | 339 | 28% |
| Earth in Ruins | 2,984 | 41% | 350 | 58% |
| Analyze Enemy Fighter | 2,974 | 9% | 341 | 63% |
| Scouting for Fuel | 2,972 | 6% | 329 | 62% |
| Reunite the Fleet | 2,922 | 5% | 325 | 69% |
| Bomb Threat | 2,918 | 12% | 300 | 69% |
| Enemy of My Enemy | 2,915 | 55% | 318 | 54% |
| A Traitor Accused | 2,905 | 4% | 334 | 69% |
| Mysterious Guide | 2,891 | 18% | 310 | 52% |
| A Desperate Pact | 2,828 | 34% | 326 | 66% |
| Raptor Malfunction | 2,827 | 4% | 299 | 58% |
| Galactica Falling Apart | 2,810 | 7% | 313 | 65% |

The cards where a hidden Cylon chooses most unlike a human (at least 50 choices of each), with the share that took the top option:

| Card | Top option: humans | hidden Cylons | Difference (points) | The check is |
|---|---:|---:|---:|---|
| Secret Meetings | 98.5% | 11.5% | −87 | the top one |
| Consult the Prisoner | 4.2% | 84.9% | +81 | the top one |
| Training a Rookie | 99.9% | 23.5% | −76 | none |
| Set a Trap | 4.1% | 70.8% | +67 | the top one |
| An Ambitious Operation | 0.5% | 67.1% | +67 | none |
| Mysterious Message | 6.9% | 72.2% | +65 | the top one |
| A Traitor Accused | 3.8% | 68.6% | +65 | the top one |
| Reunite the Fleet | 4.7% | 68.9% | +64 | the top one |
| Water Sabotaged | 6.8% | 67.5% | +61 | the top one |
| Détente | 98.9% | 38.5% | −60 | none |
| Keep Tabs on Visitor | 5.2% | 65.4% | +60 | the top one |
| Keeping Hera Hidden | 82.2% | 24.0% | −58 | none |
| Sleep Deprivation | 94.7% | 36.7% | −58 | none |
| Hera Rescued | 10.5% | 68.2% | +58 | the top one |
| Galactica Falling Apart | 7.4% | 64.9% | +57 | the top one |

### Super Crisis Cards

0.78 a game: "Fire All Missiles" 0.10, "Fleet Mobilization" 0.093, "Bomb on Colonial 1" 0.091, "The Farm" 0.091, "Inbound Nukes" 0.087, "Cylon Intruders" 0.087, "Fighting Blind" 0.083, "Demand Peace" Manifesto 0.080, "Psychological Warfare" 0.072.

### What belongs to one objective

**Earth.** 1.16 Mission Cards are resolved a game, 57.4% of them passed.

| Mission | Resolved | Passed |
|---|---:|---:|
| The Search for Home | 4,422 | 64.6% |
| Rescue Hera | 222 | 37.8% |
| The Red Stripes | 213 | 40.4% |
| Attack on the Colony | 213 | 23.9% |
| Cylon Civil War | 188 | 0.5% |
| Needs of the People | 186 | 46.2% |
| Destroy the Hub | 182 | 52.2% |
| Digging Up the Past | 171 | 40.4% |

**Ionian Nebula.** The Crossroads phase is reached in 45.5% of the games; 0.25 players a game are eliminated there. Per 100 games, trauma disasters execute 56.2 humans and 7.2 hidden Cylons, the Crossroads phase 4.9 and 0.5. The phase itself takes 0.71 resources a game.

**New Caprica.** The fleet settles on New Caprica in 64.5% of the games, and Galactica returns in 79.0% of those; the humans win 14.0% of the games that get there. The occupation forces take 0.44 resources in such a game, the ships and players left behind 0.57. 18.1 humans per 100 such games are left behind and executed.

## 15. Talk

Since 2026-12-30 the bots talk in the game's chat: before a skill check, about "Executive Orders" and die rolls, and about a Loyalty Card they saw ([agents/bots.md](agents/bots.md#talk)). All the games above are games with talk.

### What they say

| Lines a game | humans | hidden Cylons |
|---|---:|---:|
| "I'll add 1 high, 2 mid, 1 low" | 27.0 | 0.07 |
| "I'm playing 1 high, 1 mid", as the cards go in | 12.0 | 2.8 |
| "Let's save our cards" | 3.4 | 0.6 |
| "I can solo pass this" | 4.7 | 0.2 |
| "I'll play {card}", before a check | 1.2 | 0.000 |
| "Give me an Executive Order" | 16.6 | 0.6 |
| "Can somebody play Strategic Planning on my roll?" | 2.5 | 0.000 |
| "I'll play Strategic Planning" | 0.6 | 0.000 |
| "{character} is a Cylon", "is human" | 0.2 | 0.03 |
| "I'm human" | 0.003 | 0.04 |
| **All** | **68.1** | **4.3** |

A hidden Cylon's lines about a check are lies, except where he means to help it. Lines by player count and objective, all players together:

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 50.8 | 69.7 | 66.8 | 80.0 | 75.6 | 68.6 |
| Earth | 56.7 | 79.4 | 76.2 | 95.0 | 87.3 | 78.9 |
| Ionian Nebula | 47.5 | 64.1 | 62.7 | 75.9 | 68.9 | 63.8 |
| New Caprica | 58.8 | 81.6 | 75.4 | 92.4 | 83.5 | 78.3 |
| **All** | 53.5 | 73.7 | 70.3 | 85.8 | 78.8 | **72.4** |

### What came of it

| What was said and done | Times | The check passed | partly passed | failed |
|---|---:|---:|---:|---:|
| A human's solo, enough cards put in | 57,452 | 94.3% | 1.1% | 4.6% |
| A human's solo, too few put in | 1,017 | 77.3% | 2.0% | 20.7% |
| A Cylon's solo, enough put in | 33 | 97.0% | 0.0% | 3.0% |
| A Cylon's solo, too few put in | 3,400 | 26.4% | 2.9% | 70.7% |
| A human's promised cards, all put in | 463,670 | 62.7% | 3.7% | 33.6% |
| A human's promised cards, some left out | 56,929 | 52.9% | 0.6% | 46.5% |
| A Cylon's promised cards, all put in | 162 | 61.7% | 0.6% | 37.7% |
| A Cylon's promised cards, some left out | 1,159 | 45.6% | 4.3% | 50.0% |
| The cards a human said he plays, truly | 239,598 | 61.9% | 2.5% | 35.6% |
| The cards a human said he plays, falsely | 52 | 40.4% | 1.9% | 57.7% |
| The cards a Cylon said he plays, truly | 16,024 | 53.0% | 2.5% | 44.5% |
| The cards a Cylon said he plays, falsely | 39,424 | 41.9% | 3.8% | 54.3% |

30,659 solos asked for a card nobody played, and 1,531 came after another one's. A human leaves promised cards out where enough is in already, where someone else passes the check alone, or where it can't be passed anymore. What he says he plays is true as he says it: in the few false cases a card or an ability after his changed how one of his counts.

| "Executive Orders" given to a player who asked | Times | kept his promise | broke it | couldn't keep it | had promised nothing |
|---|---:|---:|---:|---:|---:|
| A human | 100,056 | 99.3% | 0.6% | 0.0% | 0.1% |
| A hidden Cylon | 154 | 37.7% | 62.3% | 0.0% | 0.0% |

| What a player said another one is | a Cylon, rightly | a Cylon, wrongly | human, rightly | human, wrongly |
|---|---:|---:|---:|---:|
| A human | 847 | 0 | 2,731 | 152 |
| A hidden Cylon | 8 | 57 | 451 | 57 |

A human says what he saw. Where he wrongly called a player human, the Cylon card was another one of that player's Loyalty Cards.

### The same games in silence

The same seeds played once more with silent bots, everything else the same: 20,000 games each. A change is given with its standard error.

| Humans won | Silent | With talk | Change |
|---|---:|---:|---:|
| Kobol | 21.5% | 21.5% | +0.0 ± 0.7 |
| Earth | 13.4% | 13.9% | +0.5 ± 0.6 |
| Ionian Nebula | 12.2% | 12.7% | +0.5 ± 0.6 |
| New Caprica | 6.5% | 9.0% | +2.5 ± 0.5 |
| 3 players | 14.8% | 15.8% | +1.1 ± 0.6 |
| 4 players | 20.6% | 22.8% | +2.2 ± 0.8 |
| 5 players | 8.8% | 9.6% | +0.7 ± 0.6 |
| 6 players | 13.9% | 14.1% | +0.1 ± 0.7 |
| 7 players | 8.8% | 9.2% | +0.3 ± 0.6 |
| **All** | 13.4% | 14.3% | +0.9 ± 0.3 |

|  | Silent | With talk |
|---|---:|---:|
| Rounds a game | 7.3 | 7.4 |
| Skill checks a game | 15.4 | 15.5 |
| ... passed | 48.5% | 54.3% |
| ... partly passed | 3.2% | 2.7% |
| ... failed | 48.2% | 43.0% |
| The humans' cards in a check | 4.67 | 4.86 |
| ... that changed nothing | 67.0% | 63.8% |
| Results the hidden Cylons' cards changed | 6.6% | 3.8% |
| Checks a hidden Cylon put strength against, of those he could | 45.3% | 32.3% |
| "Executive Orders" by a human, a game | 5.62 | 7.15 |
| ... for a hidden Cylon | 2.0% | 1.4% |
| Suspicion of a hidden Cylon, rounds 4 to 6 | 49.4% | 50.3% |
| ... of a human | 7.3% | 6.7% |
| A human's top suspect is a hidden Cylon, rounds 4 to 6 | 71.2% | 69.1% |
| Cylons all humans had past 60% while hidden | 67.6% | 73.6% |
| Cylons revealed before the end | 86.0% | 88.5% |
| ... in round | 4.1 | 3.9 |
| "Admiral's Quarters" checks a game | 0.24 | 0.30 |
| ... passed | 30.8% | 41.9% |

### What each line brings

These are other games than those above: with the options recommended for a practice game (more resources at the start, no Cylon Leader but in the 7-player games, which can't do without one). A run is 20,000 of them, 1,000 for each player count and objective. The first run is silent. Each further one adds a line, or something the bots make of the lines, to the run before, on the same seeds: so a change is measured on pairs of games, and is given with its standard error.

| Added | Humans won | Against silence | Against the step before |
|---|---:|---:|---:|
| none: the bots are silent | 21.6% |  |  |
| 0. the bug fixes of the silent play found on the way | 21.9% | +0.3 ± 0.3 | +0.3 ± 0.3 |
| 1. "I can solo pass this", and "I'll play {card}" for it | 22.0% | +0.4 ± 0.3 | +0.1 ± 0.3 |
| 2. "I'll add {cards}" | 22.9% | +1.3 ± 0.3 | +0.9 ± 0.3 |
| 3. "Let's save our cards: we can't pass this" | 23.2% | +1.6 ± 0.3 | +0.3 ± 0.2 |
| 4. "Let's save our cards: failing this costs little" | 23.5% | +1.8 ± 0.4 | +0.3 ± 0.3 |
| 5. the lines weigh as evidence | 23.5% | +1.8 ± 0.4 | +0.0 ± 0.3 |
| 6. hidden Cylons lie about checks | 23.2% | +1.5 ± 0.3 | −0.3 ± 0.2 |
| 7. "Give me an Executive Order" | 24.1% | +2.5 ± 0.4 | +1.0 ± 0.3 |
| 8. "Can somebody play Strategic Planning on my roll?" | 23.9% | +2.3 ± 0.4 | −0.2 ± 0.1 |
| 9. "{character} is a Cylon", "is human" | 23.9% | +2.2 ± 0.4 | −0.1 ± 0.1 |
| 10. "I'm human" | 23.9% | +2.2 ± 0.4 | +0.0 ± 0.0 |
| 11. "I'm playing {cards}" | 23.6% | +1.9 ± 0.4 | −0.3 ± 0.3 |

With all lines the humans win 2 points more than in silence: 1.7 ± 0.4 of them by the talk, the rest by the bug fixes. Played again on seeds that nothing was tuned on (20,001 to 21,000), the same code won 4,709 of 20,000 games with all lines and 4,450 in silence, which is 1.3 ± 0.4 points more, again most of it at New Caprica (+4.0) and with 4 players (+3.5). Two steps bring most of it, about a point each: the cards promised for a check, and the "Executive Orders" asked for. The two "save our cards" lines may bring half a point together (+0.6 ± 0.3). Every other step is within two standard errors of no change: the solos, what the lines say of who said them, the hidden Cylons' lies, the asks for "Strategic Planning", the claims, "I'm playing {cards}", and the denials, which come once in 20 games and never changed who won.

By objective and by player count, against silence. New Caprica gains the most, most of it from the "Executive Orders" asked for, and so do 4 players; 7 players gain nothing.

| Added | Kobol | Earth | Ionian Nebula | New Caprica | 3 players | 4 players | 5 players | 6 players | 7 players |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| silence, humans won | 27.8% | 21.0% | 19.5% | 18.2% | 21.9% | 30.3% | 15.7% | 24.1% | 16.3% |
| 0. the bug fixes of the silent play found on the way | +0.5 ± 0.7 | +0.0 ± 0.7 | +0.6 ± 0.7 | +0.0 ± 0.7 | +0.7 ± 0.7 | −0.1 ± 0.9 | +0.2 ± 0.7 | +0.8 ± 0.8 | −0.3 ± 0.7 |
| 1. "I can solo pass this", and "I'll play {card}" for it | +0.1 ± 0.7 | −0.9 ± 0.7 | +0.4 ± 0.7 | +1.9 ± 0.7 | +2.0 ± 0.7 | +0.9 ± 0.9 | +0.1 ± 0.7 | −0.5 ± 0.8 | −0.7 ± 0.7 |
| 2. "I'll add {cards}" | +1.0 ± 0.7 | +0.7 ± 0.7 | +1.9 ± 0.7 | +1.6 ± 0.7 | +1.6 ± 0.8 | +2.7 ± 0.9 | +0.6 ± 0.7 | +1.1 ± 0.8 | +0.5 ± 0.7 |
| 3. "Let's save our cards: we can't pass this" | +1.5 ± 0.7 | +0.5 ± 0.7 | +1.8 ± 0.7 | +2.4 ± 0.7 | +1.8 ± 0.8 | +3.3 ± 0.9 | +1.2 ± 0.7 | +0.8 ± 0.8 | +0.8 ± 0.7 |
| 4. "Let's save our cards: failing this costs little" | +1.8 ± 0.7 | +1.3 ± 0.7 | +1.7 ± 0.7 | +2.5 ± 0.7 | +2.4 ± 0.8 | +3.6 ± 0.9 | +0.9 ± 0.7 | +1.7 ± 0.8 | +0.7 ± 0.7 |
| 5. the lines weigh as evidence | +2.7 ± 0.7 | +1.3 ± 0.7 | +1.7 ± 0.7 | +1.6 ± 0.7 | +2.5 ± 0.8 | +3.5 ± 0.9 | +1.3 ± 0.7 | +0.8 ± 0.8 | +1.2 ± 0.7 |
| 6. hidden Cylons lie about checks | +2.3 ± 0.7 | +0.6 ± 0.7 | +1.3 ± 0.7 | +1.8 ± 0.7 | +2.2 ± 0.8 | +3.8 ± 0.9 | +1.6 ± 0.7 | −0.3 ± 0.8 | +0.4 ± 0.7 |
| 7. "Give me an Executive Order" | +1.9 ± 0.7 | +1.7 ± 0.7 | +1.3 ± 0.7 | +5.0 ± 0.7 | +2.5 ± 0.8 | +5.0 ± 0.9 | +1.4 ± 0.7 | +2.5 ± 0.8 | +1.1 ± 0.7 |
| 8. "Can somebody play Strategic Planning on my roll?" | +1.2 ± 0.7 | +1.5 ± 0.7 | +1.0 ± 0.7 | +5.4 ± 0.7 | +2.6 ± 0.8 | +5.3 ± 0.9 | +1.1 ± 0.7 | +1.8 ± 0.8 | +0.4 ± 0.7 |
| 9. "{character} is a Cylon", "is human" | +1.5 ± 0.7 | +1.3 ± 0.7 | +0.3 ± 0.7 | +5.8 ± 0.7 | +2.7 ± 0.8 | +5.4 ± 0.9 | +1.1 ± 0.7 | +1.7 ± 0.8 | +0.3 ± 0.7 |
| 10. "I'm human" | +1.5 ± 0.7 | +1.3 ± 0.7 | +0.3 ± 0.7 | +5.8 ± 0.7 | +2.7 ± 0.8 | +5.4 ± 0.9 | +1.1 ± 0.7 | +1.7 ± 0.8 | +0.3 ± 0.7 |
| 11. "I'm playing {cards}" | +1.5 ± 0.8 | +0.7 ± 0.7 | +0.5 ± 0.7 | +5.0 ± 0.7 | +2.6 ± 0.8 | +4.2 ± 0.9 | +1.4 ± 0.7 | +1.4 ± 0.9 | +0.1 ± 0.7 |

The humans' wins in each cell, for the runs numbered above. A cell is 1,000 games, with a standard error of 1.0 to 1.6 points, so a single one says little.

| Objective, players | Silence | 0 | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 | 11 |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| Kobol, 3 | 28.6% | 30.7% | 31.9% | 30.1% | 31.3% | 32.0% | 32.7% | 32.2% | 31.7% | 32.2% | 33.0% | 33.0% | 33.3% |
| Kobol, 4 | 40.5% | 40.5% | 39.4% | 40.6% | 41.5% | 40.5% | 43.7% | 43.3% | 43.8% | 43.3% | 42.9% | 42.9% | 42.4% |
| Kobol, 5 | 20.5% | 19.9% | 19.6% | 20.1% | 20.8% | 21.5% | 21.8% | 23.4% | 22.6% | 22.1% | 21.9% | 21.9% | 22.1% |
| Kobol, 6 | 29.0% | 31.8% | 28.2% | 31.0% | 31.1% | 33.1% | 30.6% | 29.0% | 29.4% | 27.6% | 28.3% | 28.3% | 28.6% |
| Kobol, 7 | 20.4% | 18.4% | 20.2% | 22.1% | 21.9% | 21.1% | 23.9% | 22.7% | 21.1% | 19.9% | 20.4% | 20.4% | 20.0% |
| Earth, 3 | 18.9% | 18.5% | 20.7% | 18.6% | 19.2% | 20.4% | 20.9% | 19.9% | 19.0% | 18.7% | 18.4% | 18.4% | 18.4% |
| Earth, 4 | 28.0% | 27.4% | 27.0% | 29.8% | 29.9% | 31.7% | 32.1% | 32.0% | 31.8% | 32.5% | 33.0% | 33.0% | 32.7% |
| Earth, 5 | 15.3% | 16.1% | 14.6% | 15.5% | 17.3% | 15.8% | 15.9% | 15.8% | 16.7% | 16.3% | 15.9% | 15.9% | 16.3% |
| Earth, 6 | 24.3% | 26.4% | 22.5% | 27.1% | 24.9% | 26.2% | 24.1% | 23.2% | 26.9% | 26.4% | 26.3% | 26.3% | 26.5% |
| Earth, 7 | 18.3% | 16.6% | 15.3% | 17.5% | 16.2% | 17.2% | 18.4% | 16.9% | 19.1% | 18.2% | 17.5% | 17.5% | 14.6% |
| Ionian Nebula, 3 | 21.5% | 20.5% | 20.8% | 23.2% | 22.8% | 22.3% | 21.1% | 21.7% | 22.3% | 22.3% | 21.5% | 21.5% | 22.9% |
| Ionian Nebula, 4 | 28.2% | 28.9% | 30.4% | 32.3% | 32.2% | 32.4% | 31.4% | 31.4% | 29.6% | 29.2% | 28.7% | 28.7% | 28.0% |
| Ionian Nebula, 5 | 14.2% | 14.2% | 12.8% | 15.9% | 15.0% | 14.4% | 15.1% | 14.3% | 13.3% | 13.1% | 12.8% | 12.8% | 13.8% |
| Ionian Nebula, 6 | 20.6% | 20.4% | 22.7% | 21.0% | 21.5% | 21.7% | 23.5% | 23.2% | 25.4% | 25.2% | 23.5% | 23.5% | 21.2% |
| Ionian Nebula, 7 | 13.2% | 16.6% | 13.0% | 14.6% | 15.0% | 15.5% | 15.3% | 13.8% | 13.8% | 13.0% | 12.9% | 12.9% | 14.5% |
| New Caprica, 3 | 18.8% | 21.0% | 22.5% | 22.3% | 21.7% | 22.7% | 23.3% | 22.9% | 24.9% | 25.2% | 25.6% | 25.6% | 23.8% |
| New Caprica, 4 | 24.3% | 24.0% | 27.6% | 29.1% | 30.6% | 30.9% | 27.6% | 29.4% | 35.7% | 37.4% | 38.0% | 38.0% | 34.6% |
| New Caprica, 5 | 12.7% | 13.4% | 16.3% | 13.5% | 14.4% | 14.5% | 15.0% | 15.4% | 15.6% | 15.8% | 16.4% | 16.4% | 16.0% |
| New Caprica, 6 | 22.3% | 20.6% | 20.6% | 21.3% | 21.7% | 21.8% | 21.0% | 19.6% | 24.4% | 24.1% | 24.7% | 24.7% | 25.5% |
| New Caprica, 7 | 13.1% | 12.3% | 13.7% | 13.0% | 14.9% | 14.0% | 12.3% | 13.0% | 15.5% | 15.7% | 15.5% | 15.5% | 16.1% |

What the lines change beyond the wins. The humans' cards changed nothing where the check failed, or passed without them too. The stakes are what a pass is worth to the humans more than a fail, so their share says whether they pass the checks that matter. The arena didn't count the two empty cells yet when it played the silent run. "I'm playing {cards}" makes for better checks (more pass, and hidden Cylons flip fewer) and wins no more games. That may be because it shows the humans who sabotages: an exposed Cylon then reveals sooner, and a revealed one does more harm than a hidden one. In an earlier trial of 500 games, humans who knew every Cylon won 7.6 ± 2.1 points less.

| Added | Lines a game: humans | Hidden Cylons | Checks passed | Partly | Cards that changed nothing | Checks flipped by hidden Cylons | Stakes the humans won | Cylons never revealed | Exposed Cylons reveal in round | Suspicion of Cylons / of humans, rounds 4 to 6 |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| silence | 0.0 | 0.0 | 46.9% | 3.3% |  | 5.3% |  | 12% | 4.1 | 0.46 / 0.07 |
| 0. the bug fixes of the silent play found on the way | 0.0 | 0.0 | 47.3% | 3.3% | 67% | 6.3% | 44.5% | 12% | 4.0 | 0.47 / 0.07 |
| 1. "I can solo pass this", and "I'll play {card}" for it | 6.0 | 0.0 | 49.3% | 3.0% | 65% | 5.7% | 46.1% | 12% | 4.0 | 0.48 / 0.07 |
| 2. "I'll add {cards}" | 33.2 | 0.0 | 51.2% | 2.9% | 66% | 5.7% | 47.1% | 13% | 4.1 | 0.47 / 0.08 |
| 3. "Let's save our cards: we can't pass this" | 35.8 | 0.0 | 51.4% | 2.9% | 65% | 5.7% | 47.5% | 13% | 4.1 | 0.47 / 0.08 |
| 4. "Let's save our cards: failing this costs little" | 36.7 | 0.0 | 51.3% | 2.8% | 65% | 5.6% | 47.7% | 14% | 4.2 | 0.47 / 0.08 |
| 5. the lines weigh as evidence | 36.7 | 0.0 | 52.2% | 2.7% | 65% | 4.5% | 48.3% | 11% | 4.0 | 0.46 / 0.07 |
| 6. hidden Cylons lie about checks | 36.8 | 0.7 | 52.1% | 2.7% | 65% | 4.3% | 48.3% | 9% | 4.0 | 0.49 / 0.07 |
| 7. "Give me an Executive Order" | 53.3 | 1.3 | 52.8% | 2.8% | 64% | 4.2% | 48.6% | 9% | 4.0 | 0.49 / 0.06 |
| 8. "Can somebody play Strategic Planning on my roll?" | 56.3 | 1.3 | 52.8% | 2.8% | 64% | 4.2% | 48.7% | 9% | 4.0 | 0.49 / 0.06 |
| 9. "{character} is a Cylon", "is human" | 56.4 | 1.3 | 52.8% | 2.8% | 64% | 4.2% | 48.6% | 9% | 4.0 | 0.48 / 0.06 |
| 10. "I'm human" | 56.4 | 1.4 | 52.8% | 2.8% | 64% | 4.2% | 48.6% | 9% | 4.0 | 0.48 / 0.06 |
| 11. "I'm playing {cards}" | 68.7 | 4.2 | 53.2% | 2.7% | 64% | 3.7% | 49.1% | 10% | 3.8 | 0.46 / 0.07 |
