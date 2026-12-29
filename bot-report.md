# Bot report

What "Steady" bots do with the game when they play each other: 200,000 games, 10,000 for each player count (3 to 7) and objective (Kobol, Earth, the Ionian Nebula, New Caprica).

## Summary

- **The humans win 12.9%** (95% CI 12.7–13.0%): Kobol 22%, Earth 10%, Ionian Nebula 13%, New Caprica 7%. The best cell is Kobol with 4 players (31.0%), the worst New Caprica with 7 players (4.1%).
- **The number of Cylons weighs heavily**: 58% of the games won without one (nearly all of those with 3 or 4 players), 15% against one, 7% against two.
- **Population is what runs out.** It is the lowest resource in 54% of the losses, morale in 25%, fuel in 18%, food in 3%. Raiders destroying civilian ships give the last blow in 42% of the games lost to an empty resource. Over a whole game the options of Crisis Cards without a check take the most (29% of all resources lost).
- **The humans often agree, but late with confidence.** In 55% of the turns with a hidden Cylon all of them have the same real Cylon as top suspect, in 24% the same innocent. All of them past 60%, where they distrust him, is rarer: 0% of the cases in round 1, 18% in round 4, 23% in round 6. It ever happens to 55% of the Cylons, first in round 4.2 (turn 19) on average.
- **A hidden Cylon does pick out the other one**, better than chance: his top suspect is the other Cylon in 48% of the readings, against 21% by chance. He is seldom sure: 27% ever have the other past 60%, 13% past 95%.
- **Skill checks: 54% pass, 3% partly pass, 43% fail.** A pass has 6.6 strength to spare, a fail is 9.0 short.
- **Hidden Cylons spike 31% of the checks they can**, with 6.6 strength; 28% of the spikes change the result. The humans' suspicion of the spiker goes from 36% to 52%, that of an innocent who helped in the same check moves by −0.7 points. With the cards face up it goes from 45% to 92%.
- **The "Admiral's Quarters" is rare (0.18 checks a game) and passes 36%.** Hidden Cylons call 52% of them, mostly on humans the table doesn't suspect, and those pass 17%. A human's call on a Cylon passes 56%; the target stands at 90% then.
- **A Cylon is at 68% when he is revealed**, and 61% of the reveals come when every human distrusts him already. 81% of the Cylons are revealed before the end.
- **Nukes work**: 1.5 a game, 95% of those aimed at a basestar destroy one, and 5% hit a civilian ship too.

Contents: [wins](#1-how-often-the-humans-win) · [losses](#2-why-the-humans-lose) · [suspicion](#3-suspicion) · [Skill Cards](#4-skill-cards-played-for-their-text) · [Quorum Cards](#5-quorum-cards) · [Mutiny Cards](#6-mutiny-cards) · [abilities](#7-character-abilities-a-player-may-pass-on) · [nukes](#8-nukes) · [locations](#9-locations) · [skill checks](#10-skill-checks) · [sabotage](#11-sabotage-a-hidden-cylon-against-a-check) · ["Admiral's Quarters"](#12-the-admirals-quarters) · [reveals](#13-cylon-reveals) · [more](#14-more)

## How it was made

- Seeds 1 to 10,000 for each of the 20 cells of player count and objective, on 2026-12-28 and 29 at `1bbe0ea6`. That is 200,000 games. The total win rate carries a standard error of 0.07 points, that of a cell one of about 0.3.
- Every seat is a "Steady" bot, humans and Cylons alike, on the lobby's default options (no Personal Goals, no Final Five, no waiting for interrupt cards) and with the recommended auto-pass settings. A total over all games weighs the 20 cells the same.
- The numbers come from the games' journals, played again fact by fact. What a bot suspected at a moment is computed again from what its seat had seen by then, with the bots' own code. On 200 games (seeds 1 to 10 of each cell) the unmodified arena gave the same winners, turns, distances and numbers of checks, nukes, jumps, activated locations, played cards and reveals.
- For speed the games ran on a copy of the code with caches added to the legal answers, the bots' reading of the journal and their suspicion. Of 1,250 whole games (five cells, 250 seeds each) played with and without them every record was the same.
- 199,998 games came to an ending. The other 2 (Ionian Nebula, 3 players, seeds 8474 and 9910) stopped on an error of the engine, with the unmodified code too: the last human had lost the presidency, nobody was next in line, and "Violent Protest" sent the President there wasn't to "Sickbay". They count as games without a winner. No bot fell back to a default answer.
- "Human", "hidden Cylon", "revealed Cylon" and "Cylon Leader" are what a player really was at that moment. A share of a small number of cases can be far off: the tables show the counts.
- This describes bots, not people. Where a table shows a difference between two groups of games, it doesn't show that one causes the other.

## 1. How often the humans win

Share of games the humans won, 10,000 games per cell (the standard error of a cell is about 0.3 points; of a row, column or total less).

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 23.0% | 31.0% | 16.0% | 23.7% | 15.4% | 21.8% |
| Earth | 10.4% | 14.8% | 6.4% | 10.2% | 6.3% | 9.6% |
| Ionian Nebula | 13.6% | 18.9% | 9.0% | 13.4% | 8.2% | 12.6% |
| New Caprica | 9.4% | 11.5% | 4.7% | 7.3% | 4.1% | 7.4% |
| **All** | 14.1% | 19.0% | 9.0% | 13.7% | 8.5% | **12.9%** |

With the 95% confidence interval:

|  | Games | Humans won | Cylons won | No ending | Humans' share (95% CI) |
|---|---:|---:|---:|---:|---:|
| 3 players | 40,000 | 5,634 | 34,364 | 2 | 14.1% (13.7–14.4) |
| 4 players | 40,000 | 7,614 | 32,386 | 0 | 19.0% (18.7–19.4) |
| 5 players | 40,000 | 3,612 | 36,388 | 0 | 9.0% (8.8–9.3) |
| 6 players | 40,000 | 5,461 | 34,539 | 0 | 13.7% (13.3–14.0) |
| 7 players | 40,000 | 3,398 | 36,602 | 0 | 8.5% (8.2–8.8) |
| Kobol | 50,000 | 10,912 | 39,088 | 0 | 21.8% (21.5–22.2) |
| Earth | 50,000 | 4,801 | 45,199 | 0 | 9.6% (9.3–9.9) |
| Ionian Nebula | 50,000 | 6,307 | 43,691 | 2 | 12.6% (12.3–12.9) |
| New Caprica | 50,000 | 3,699 | 46,301 | 0 | 7.4% (7.2–7.6) |
| **All** | 200,000 | 25,719 | 174,279 | 2 | 12.9% (12.7–13.0) |

### Length

Rounds played (a round is one turn per player). Turns per player fall with more players, turns in all stay about the same.

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 11.2 (34 turns) | 8.5 (34 turns) | 6.2 (31 turns) | 5.3 (32 turns) | 4.5 (32 turns) | 7.1 (32 turns) |
| Earth | 12.4 (37 turns) | 9.6 (38 turns) | 6.8 (34 turns) | 5.9 (35 turns) | 5.0 (35 turns) | 7.9 (36 turns) |
| Ionian Nebula | 10.7 (32 turns) | 8.0 (32 turns) | 6.0 (30 turns) | 5.0 (30 turns) | 4.3 (30 turns) | 6.8 (31 turns) |
| New Caprica | 12.1 (36 turns) | 9.2 (37 turns) | 6.8 (34 turns) | 5.8 (35 turns) | 4.9 (34 turns) | 7.8 (35 turns) |
| **All** | 11.6 (35 turns) | 8.8 (35 turns) | 6.5 (32 turns) | 5.5 (33 turns) | 4.7 (33 turns) | **7.4 (34 turns)** |

Won games last 8.1 rounds, lost ones 7.3. The fleet traveled 8.6 distance in won games and 6.7 in lost ones.

### By the number of Cylons

Players who held a "You Are a Cylon" card at some point, and whether a Cylon Leader played.

| Cylon players | Cylon Leader | Games | Humans won |
|---|---|---:|---:|
| 0 | no | 8,744 | 58.7% (57.7–59.7) |
| 0 | yes | 123 | 0.8% (0.1–4.5) |
| 1 | no | 84,590 | 14.3% (14.1–14.5) |
| 1 | yes | 6,462 | 19.9% (19.0–20.9) |
| 2 | no | 66,666 | 7.6% (7.4–7.8) |
| 2 | yes | 33,415 | 6.3% (6.1–6.6) |

By player count, humans' wins with that many Cylons dealt (games in brackets):

| Players | 0 Cylons | 1 Cylon | 2 Cylons | 3 Cylons |
|---|---:|---:|---:|---:|
| 3 | 58.9% (5,060) | 7.6% (34,940) | - | - |
| 4 | 59.8% (3,587) | 15.0% (36,413) | - | - |
| 5 | 18.0% (50) | 26.1% (7,355) | 5.2% (32,595) | - |
| 6 | 2.1% (47) | 35.0% (5,882) | 10.0% (34,071) | - |
| 7 | 0.8% (123) | 19.9% (6,462) | 6.3% (33,415) | - |

Cylons already there at the start (the rest are dealt in the Sleeper Agent phase):

| Cylons at the start | Games | Humans won |
|---|---:|---:|
| 0 | 79,118 | 20.7% (20.5–21.0) |
| 1 | 98,650 | 8.6% (8.4–8.8) |
| 2 | 22,232 | 3.6% (3.4–3.9) |

### Hidden to the end or revealed

| Cylon players | of them revealed | Games | Humans won |
|---|---:|---:|---:|
| 1 | 0 | 10,276 | 15.7% (15.1–16.5) |
| 1 | 1 | 80,776 | 14.6% (14.3–14.8) |
| 2 | 0 | 6,578 | 7.1% (6.5–7.8) |
| 2 | 1 | 32,964 | 7.6% (7.3–7.9) |
| 2 | 2 | 60,539 | 7.0% (6.8–7.2) |

The two rows of a pair don't compare like with like: a Cylon who stays hidden is often one whose game ended early, and one card dealt late has less time to be revealed.

### Resources at the end

|  | Fuel | Food | Morale | Population | Damaged locations | Nukes left |
|---|---:|---:|---:|---:|---:|---:|
| Humans won | 2.9 | 4.9 | 3.5 | 2.9 | 1.2 | 0.21 |
| Humans lost | 3.1 | 5.0 | 2.9 | 1.7 | 2.0 | 0.35 |

### How a game stands and what comes of it

Humans' wins by the lowest resource when the fleet first had that distance behind it. It shows where games are decided.

| Distance reached | Games that got there | Lowest 0–2 | 3–4 | 5–6 | 7 or more |
|---|---:|---:|---:|---:|---:|
| 2 | 199,452 | 0.5% (1,101) | 5.8% (14,296) | 12.7% (120,803) | 15.1% (63,252) |
| 4 | 192,003 | 2.6% (13,301) | 10.7% (71,362) | 16.1% (97,273) | 20.5% (10,067) |
| 6 | 149,281 | 8.8% (47,735) | 18.7% (75,012) | 28.1% (25,781) | 34.9% (753) |

Mean resources and distance at the start of a round, in games won / lost:

|  | Fuel | Food | Morale | Population | Distance |
|---|---:|---:|---:|---:|---:|
| Round 1 | 7.8 / 7.8 | 7.8 / 7.8 | 9.6 / 9.5 | 11.7 / 11.6 | 0.2 / 0.2 |
| Round 2 | 6.9 / 6.9 | 7.3 / 7.2 | 8.5 / 8.3 | 10.3 / 9.9 | 1.9 / 1.7 |
| Round 3 | 5.9 / 5.9 | 6.8 / 6.8 | 7.6 / 7.2 | 8.9 / 8.1 | 3.7 / 3.3 |
| Round 4 | 5.1 / 5.2 | 6.4 / 6.3 | 6.7 / 6.2 | 7.5 / 6.6 | 5.2 / 4.4 |
| Round 5 | 4.6 / 4.7 | 6.0 / 5.9 | 5.9 / 5.4 | 6.5 / 5.6 | 6.1 / 5.1 |
| Round 6 | 4.3 / 4.4 | 5.8 / 5.7 | 5.4 / 4.8 | 5.8 / 5.0 | 6.7 / 5.6 |
| Round 7–9 | 4.0 / 4.1 | 5.5 / 5.4 | 4.8 / 4.2 | 5.1 / 4.5 | 7.3 / 6.0 |
| Round 10+ | 3.6 / 3.7 | 5.0 / 4.9 | 3.9 / 3.4 | 4.1 / 3.7 | 8.1 / 6.6 |

What stood on the board at the start of a turn:

|  | Raiders | Basestars | Civilian ships in space | Vipers in space | Centurions on the track |
|---|---:|---:|---:|---:|---:|
| Round 1 | 3.41 | 0.86 | 2.21 | 1.78 | 0.03 |
| Round 2 | 3.23 | 0.67 | 3.50 | 0.78 | 0.11 |
| Round 3 | 4.31 | 0.81 | 4.08 | 0.53 | 0.24 |
| Round 4 | 5.22 | 0.85 | 3.83 | 0.55 | 0.42 |
| Round 5 | 5.71 | 0.85 | 3.41 | 0.60 | 0.58 |
| Round 6 | 6.03 | 0.86 | 3.08 | 0.66 | 0.68 |
| Round 7–9 | 6.24 | 0.88 | 2.70 | 0.72 | 0.74 |
| Round 10+ | 6.61 | 0.94 | 2.13 | 0.78 | 0.75 |

### By character

For each character: the humans' wins in games where it was played by a human, the Cylons' wins in games where it was played by a Cylon (dealt a "You Are a Cylon" card at any point). Cylon Leaders are listed apart. Characters are dealt unevenly over player counts and objectives, so a small difference may come from there. "Won by its player" counts a win for whoever held the character at the end.

| Character | Games as a human | Humans won | Games as a Cylon | Cylons won |
|---|---:|---:|---:|---:|
| Sharon "Boomer" Valerii | 42,228 | 16.0% | 25,757 | 90.5% |
| Helena Cain | 23,778 | 15.7% | 8,921 | 91.0% |
| William Adama | 23,305 | 15.2% | 8,923 | 91.7% |
| Brendan "Hot Dog" Costanza | 48,049 | 15.0% | 20,014 | 91.6% |
| Felix Gaeta | 23,451 | 14.5% | 8,996 | 91.9% |
| Karl "Helo" Agathon | 23,359 | 14.4% | 8,880 | 91.4% |
| Gaius Baltar | 18,965 | 14.3% | 11,004 | 90.0% |
| Lee Adama | 22,155 | 13.9% | 8,649 | 88.7% |
| Romo Lampkin | 22,558 | 13.9% | 8,441 | 90.1% |
| Tom Zarek | 20,569 | 13.7% | 7,672 | 88.1% |
| Louis Hoshi | 23,854 | 13.6% | 8,858 | 91.8% |
| Ellen Tigh | 22,791 | 13.6% | 8,325 | 89.8% |
| Kara "Starbuck" Thrace | 47,956 | 13.5% | 19,897 | 92.0% |
| Tory Foster | 22,565 | 13.3% | 8,451 | 88.9% |
| Saul Tigh | 23,588 | 13.3% | 8,883 | 91.9% |
| Tom Zarek (alternate) | 21,447 | 12.5% | 8,128 | 91.7% |
| Anastasia "Dee" Dualla | 54,396 | 12.3% | 22,978 | 90.2% |
| Laura Roslin | 22,342 | 12.3% | 8,266 | 89.1% |
| Callandra "Cally" Tyrol | 60,135 | 12.0% | 22,059 | 89.8% |
| Chief Galen Tyrol | 59,664 | 11.8% | 22,142 | 90.2% |
| Gaius Baltar (alternate) | 50,101 | 11.5% | 18,357 | 88.9% |
| Sherman "Doc" Cottle | 60,101 | 11.2% | 21,714 | 90.0% |
| Lee "Apollo" Adama | 1,225 | 11.2% | 83 | 91.6% |
| Louanne "Kat" Katraine | 1,230 | 11.1% | 81 | 91.4% |
| Samuel T. Anders | 1,233 | 10.5% | 85 | 87.1% |
| Karl "Helo" Agathon (alternate) | 1,163 | 10.4% | 103 | 86.4% |

| Cylon Leader | Games | Humans won | Leader won (his Motive Cards) |
|---|---:|---:|---:|
| D'Anna Biers | 5,727 | 8.3% (7.6–9.0) | 23.1% |
| Sharon "Athena" Agathon | 5,677 | 9.8% (9.0–10.6) | 23.6% |
| Cavil | 5,816 | 9.2% (8.5–10.0) | 19.8% |
| Leoben Conoy | 5,660 | 8.6% (7.9–9.3) | 21.0% |
| Simon O'Neil | 5,674 | 8.1% (7.4–8.8) | 20.9% |
| Aaron Doral | 5,788 | 7.3% (6.6–8.0) | 21.0% |
| Caprica Six | 5,658 | 8.3% (7.6–9.1) | 20.8% |

## 2. Why the humans lose

### Endings

Share of the games lost, by objective and by player count.

| Ending | Games | Kobol | Earth | Ionian Nebula | New Caprica | 3 p | 4 p | 5 p | 6 p | 7 p | All |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| Population at 0 | 69,755 | 36.6% | 43.9% | 30.2% | 48.4% | 32.9% | 36.2% | 42.6% | 41.3% | 46.4% | 40.0% |
| Morale at 0 | 26,379 | 12.0% | 14.7% | 15.9% | 17.4% | 21.0% | 13.4% | 16.1% | 11.9% | 13.3% | 15.1% |
| Fuel at 0 | 9,979 | 3.6% | 7.3% | 3.0% | 8.5% | 6.0% | 5.4% | 6.1% | 5.8% | 5.4% | 5.7% |
| Food at 0 | 1,617 | 0.8% | 1.2% | 0.7% | 0.9% | 1.1% | 0.7% | 1.0% | 0.9% | 0.9% | 0.9% |
| 6 damaged Galactica locations | 23,713 | 11.5% | 12.5% | 13.8% | 16.4% | 16.3% | 15.6% | 11.9% | 12.7% | 11.9% | 13.6% |
| Centurions at the end of the Boarding Party track | 9,070 | 5.8% | 6.7% | 4.3% | 4.1% | 5.8% | 5.7% | 5.2% | 4.9% | 4.5% | 5.2% |
| Kobol reached, a resource at 0 | 11,546 | 29.5% | 0.0% | 0.0% | 0.0% | 6.1% | 7.4% | 6.2% | 7.2% | 6.2% | 6.6% |
| Earth reached, a resource at 0 | 6,201 | 0.0% | 13.7% | 0.0% | 0.0% | 3.1% | 4.9% | 2.8% | 4.4% | 2.8% | 3.6% |
| Ionian Nebula reached, a resource at 0 | 14,029 | 0.0% | 0.0% | 32.1% | 0.0% | 6.8% | 9.5% | 7.3% | 9.3% | 7.5% | 8.0% |
| New Caprica left, a resource at 0 | 1,990 | 0.0% | 0.0% | 0.0% | 4.3% | 0.8% | 1.2% | 1.0% | 1.7% | 1.0% | 1.1% |
| No end: an error of the engine | 2 | 0.0% | 0.0% | 0.0% | 0.0% | 0.0% | 0.0% | 0.0% | 0.0% | 0.0% | 0.0% |

"... reached, a resource at 0" is a game the fleet carried to its last jump, but where a resource stood at 0 when the winner was decided. The lowest resource at the end of a lost game, whatever ended it:

| Lowest | Games | Share of the losses |
|---|---:|---:|
| Population | 94,449 | 54.2% |
| Morale | 43,569 | 25.0% |
| Fuel | 31,003 | 17.8% |
| Food | 5,260 | 3.0% |

### The last blow

What took the last of the resource, in games lost with one at 0:

| Resource | Taken by | Games | Share |
|---|---|---:|---:|
| Population | raiders destroying civilian ships | 62,787 | 42.4% |
| Morale | skill checks failed or partly passed | 22,640 | 15.3% |
| Population | skill checks failed or partly passed | 13,987 | 9.4% |
| Fuel | Destination Cards | 6,682 | 4.5% |
| Fuel | skill checks failed or partly passed | 3,954 | 2.7% |
| Population | Crisis Cards: the option chosen, no check | 3,839 | 2.6% |
| Morale | Crisis Cards: the option chosen, no check | 3,614 | 2.4% |
| Population | other | 3,505 | 2.4% |
| Morale | executions | 3,041 | 2.1% |
| Morale | raiders destroying civilian ships | 2,885 | 1.9% |
| Fuel | damage tokens drawn when Galactica is attacked | 2,723 | 1.8% |
| Morale | the Crossroads phase | 2,696 | 1.8% |
| Fuel | raiders destroying civilian ships | 1,966 | 1.3% |
| Population | ships and players left on New Caprica | 1,944 | 1.3% |
| Population | occupation forces on New Caprica | 1,915 | 1.3% |
| Population | Destination Cards | 1,512 | 1.0% |
| Population | the Crossroads phase | 1,442 | 1.0% |
| Fuel | Crisis Cards: the option chosen, no check | 1,310 | 0.9% |
| Food | Crisis Cards: the option chosen, no check | 958 | 0.6% |
| Food | skill checks failed or partly passed | 875 | 0.6% |
| Morale | Cylons revealing themselves | 643 | 0.4% |
| Morale | Destination Cards | 560 | 0.4% |

The cards behind it (the raiders' and the loss by "FTL Control" aside):

| Card | Games it ended | of them |
|---|---:|---|
| Fire All Missiles | 2,656 | population 2,356, fuel 217, morale 74, food 9 |
| Inbound Nukes | 1,600 | population 928, fuel 603, food 69 |
| Bomb on Colonial 1 | 1,582 | morale 1,582 |
| Asteroid Field | 1,527 | fuel 819, population 658, morale 50 |
| Standoff with Pegasus | 1,234 | population 743, morale 491 |
| Civilian Ship Nuked | 1,192 | population 1,110, fuel 48, morale 34 |
| The Farm | 1,190 | population 1,123, food 67 |
| Barren Planet | 1,189 | fuel 1,189 |
| Give in to Despair | 1,109 | morale 1,103, food 6 |
| Rebuild Trust | 989 | morale 989 |
| Sabotage Investigated | 905 | morale 461, fuel 364, food 80 |
| Unexplained Deaths | 859 | population 450, morale 409 |
| Contact Informant | 859 | population 661, morale 198 |
| Bomb Threat | 854 | population 437, morale 407, fuel 10 |
| The Olympic Carrier | 841 | population 566, morale 275 |
| Lion's Head Nebula | 804 | fuel 804 |
| Colonial Day | 712 | morale 712 |
| Hera Rescued | 689 | morale 689 |
| Unidentified Ship | 684 | population 684 |
| Meet Liaison Officer | 658 | fuel 658 |

### Where the resources go

Lost per game, by what took them (all games, won and lost).

| Taken by | Fuel | Food | Morale | Population | All | Share |
|---|---:|---:|---:|---:|---:|---:|
| Crisis Cards: the option chosen, no check | 0.90 | 2.78 | 3.35 | 1.39 | 8.42 | 28.9% |
| raiders destroying civilian ships | 0.39 | 0.00 | 0.40 | 4.76 | 5.55 | 19.1% |
| skill checks failed or partly passed | 0.52 | 0.87 | 2.80 | 1.13 | 5.32 | 18.3% |
| Destination Cards | 4.42 | 0.00 | 0.47 | 0.42 | 5.31 | 18.3% |
| the "FTL Control" roll (jumping early) | 0.00 | 0.00 | 0.00 | 2.23 | 2.23 | 7.6% |
| damage tokens drawn when Galactica is attacked | 0.24 | 0.24 | 0.00 | 0.00 | 0.47 | 1.6% |
| executions | 0.00 | 0.00 | 0.31 | 0.00 | 0.31 | 1.1% |
| character abilities | 0.02 | 0.00 | 0.02 | 0.23 | 0.26 | 0.9% |
| Cylons revealing themselves | 0.06 | 0.04 | 0.10 | 0.00 | 0.20 | 0.7% |
| other | 0.01 | 0.00 | 0.01 | 0.15 | 0.18 | 0.6% |
| the Crossroads phase | 0.00 | 0.00 | 0.12 | 0.06 | 0.18 | 0.6% |
| skill check abilities | 0.00 | 0.00 | 0.12 | 0.00 | 0.12 | 0.4% |
| ships and players left on New Caprica | 0.01 | 0.00 | 0.01 | 0.10 | 0.12 | 0.4% |
| nukes | 0.01 | 0.00 | 0.01 | 0.09 | 0.10 | 0.3% |
| Mutiny Cards | 0.01 | 0.01 | 0.01 | 0.07 | 0.09 | 0.3% |
| Super Crisis Cards | 0.02 | 0.01 | 0.04 | 0.00 | 0.07 | 0.2% |
| occupation forces on New Caprica | 0.00 | 0.00 | 0.00 | 0.06 | 0.07 | 0.2% |
| Quorum Cards | 0.00 | 0.00 | 0.03 | 0.02 | 0.05 | 0.2% |
| allies | 0.00 | 0.00 | 0.01 | 0.01 | 0.02 | 0.1% |
| **All** | **6.61** | **3.96** | **7.81** | **10.72** | **29.10** |  |

Gained per game:

| From | Fuel | Food | Morale | Population | All |
|---|---:|---:|---:|---:|---:|
| Destination Cards | 1.32 | 0.21 | 0.00 | 0.17 | 1.71 |
| Crisis Cards: the option chosen, no check | 0.00 | 0.31 | 0.12 | 0.05 | 0.48 |
| skill checks passed | 0.01 | 0.12 | 0.29 | 0.01 | 0.43 |
| Quorum Cards | 0.06 | 0.08 | 0.14 | 0.02 | 0.31 |
| Mutiny Cards | 0.00 | 0.17 | 0.09 | 0.00 | 0.26 |
| "Scouting for Fuel" and other rolls | 0.23 | 0.00 | 0.00 | 0.00 | 0.23 |
| "Major Victory" after a nuke | 0.00 | 0.00 | 0.09 | 0.00 | 0.09 |
| locations | 0.03 | 0.00 | 0.02 | 0.00 | 0.05 |
| character abilities | 0.03 | 0.01 | 0.01 | 0.00 | 0.05 |
| the Crossroads phase | 0.00 | 0.00 | 0.02 | 0.00 | 0.02 |
| allies | 0.01 | 0.01 | 0.00 | 0.00 | 0.02 |

The 25 cards that cost the most, in resources per game (the check's fail and partial pass together with the card's other option):

| Card | Per game | by its check | by an option | as a destination | What |
|---|---:|---:|---:|---:|---|
| Food Shortage | 0.889 | - | 0.889 | - | food 100% |
| Asteroid Field | 0.831 | - | - | 0.831 | fuel 66%, population 32%, morale 3% |
| A Civilian Convoy | 0.645 | - | - | 0.645 | fuel 78%, morale 22% |
| Deep Space | 0.597 | - | - | 0.597 | morale 50%, fuel 50% |
| Barren Planet | 0.568 | - | - | 0.568 | fuel 100% |
| Tylium Planet | 0.549 | - | - | 0.549 | fuel 100% |
| Remote Planet | 0.433 | - | - | 0.433 | fuel 100% |
| Riots Jump | 0.361 | - | 0.361 | - | fuel 26%, population 25%, food 25%, morale 24% |
| Rescue the Fleet | 0.342 | - | 0.342 | - | population 93%, morale 7% |
| Widespread Starvation | 0.338 | - | 0.338 | - | food 65%, population 35% |
| Riots No Jump | 0.329 | - | 0.329 | - | fuel 25%, population 25%, food 25%, morale 25% |
| Sabotage Investigated | 0.310 | 0.310 | - | - | food 52%, morale 24%, fuel 24% |
| Desolate Moon | 0.279 | - | - | 0.279 | fuel 100% |
| Water Shortage Basestar and Jump | 0.263 | - | 0.263 | - | food 100% |
| Cylon Raiders | 0.257 | - | - | 0.257 | fuel 100% |
| Food Hoarding in the Fleet | 0.256 | - | 0.256 | - | morale 56%, food 28%, population 15%, fuel 1% |
| Labor Dispute | 0.231 | - | 0.231 | - | morale 64%, fuel 36% |
| Rescue Caprica Survivors | 0.228 | - | 0.228 | - | morale 60%, food 20%, fuel 20% |
| Civilian Ship Nuked | 0.226 | - | 0.226 | - | population 86%, morale 7%, fuel 7% |
| Radioactive Cloud | 0.215 | - | - | 0.215 | population 50%, fuel 50% |
| Earth in Ruins | 0.203 | 0.098 | 0.105 | - | food 52%, morale 48% |
| The Black Market | 0.200 | 0.046 | 0.153 | - | food 92%, morale 8% |
| Inbound Nukes | 0.195 | 0.195 | - | - | fuel 33%, food 33%, population 33% |
| Fire All Missiles | 0.193 | 0.162 | - | - | population 72%, fuel 14%, food 7%, morale 6% |
| Cylon Refinery | 0.189 | - | - | 0.189 | fuel 100% |

### When and where games are lost

| Distance traveled at the loss | 0–1 | 2–3 | 4–5 | 6–7 | 8 or more |
|---|---:|---:|---:|---:|---:|
| Share of the losses | 0.3% | 3.7% | 21.2% | 40.5% | 34.3% |

| Round of the loss | 1 | 2 | 3 | 4 | 5 | 6 | 7–9 | 10+ |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Share of the losses | 0.0% | 0.3% | 3.1% | 9.5% | 15.2% | 16.0% | 31.6% | 24.2% |

### Damage and boarding

Galactica and Pegasus lose 5.37 locations a game to damage tokens. By what did it:

| Damaged by | Per game | Share |
|---|---:|---:|
| basestars and raiders attacking Galactica | 3.76 | 70.0% |
| Crisis Cards: the option chosen, no check | 0.62 | 11.5% |
| skill checks failed or partly passed | 0.30 | 5.6% |
| Mutiny Cards | 0.16 | 2.9% |
| Cylons revealing themselves | 0.15 | 2.9% |
| other Crisis Card effects | 0.13 | 2.5% |
| Super Crisis Cards | 0.10 | 1.9% |
| Destination Cards | 0.07 | 1.2% |
| locations | 0.04 | 0.8% |
| allies | 0.02 | 0.4% |
| other | 0.02 | 0.4% |

| Location damaged | Per game |
|---|---:|
| Pegasus CIC | 0.79 |
| Airlock | 0.79 |
| Main Batteries | 0.79 |
| Engine Room | 0.78 |
| Command | 0.38 |
| Armory | 0.38 |
| Weapons Control | 0.37 |
| Hangar Deck | 0.36 |
| Admiral's Quarters | 0.36 |
| FTL Control | 0.36 |

Heavy raiders put 0.81 boarding parties a game on the track, and Pegasus is destroyed in 57.6% of the games.

## 3. Suspicion

Every bot keeps an estimate per other player: the chance that he is a hidden Cylon. The readings here are taken from the seat's own memory at the start of every turn, for every human and every hidden Cylon still hidden; a revealed Cylon and a Cylon Leader aren't suspects. A human distrusts a player from about 60% (each bot's own threshold varies by 10%) and accuses him from about 95%.

### How sure the humans are, and of whom

Mean suspicion of a human bot toward a hidden Cylon and toward a fellow human, and how often it ranks a hidden Cylon above a fellow human (50% is a coin toss). "Top suspect" is the player the bot suspects the most; a tie at the top isn't one. The chance column is what naming a player at random would give.

|  | Toward a Cylon | Toward a human | Ranks the Cylon higher | Top suspect is a Cylon | is a human | tie | By chance |
|---|---:|---:|---:|---:|---:|---:|---:|
| Round 1 | 17.8% | 12.6% | 65.1% | 25.0% | 23.3% | 51.7% | 27.3% |
| Round 2 | 26.5% | 8.8% | 81.0% | 62.9% | 29.6% | 7.5% | 28.7% |
| Round 3 | 36.8% | 9.6% | 82.3% | 71.6% | 26.3% | 2.1% | 31.1% |
| Round 4 | 41.6% | 8.6% | 84.0% | 72.7% | 25.7% | 1.5% | 31.2% |
| Round 5 | 43.6% | 6.1% | 86.3% | 75.0% | 23.5% | 1.5% | 31.4% |
| Round 6 | 44.9% | 4.2% | 87.9% | 77.8% | 20.7% | 1.6% | 32.8% |
| Round 7–9 | 45.7% | 2.6% | 88.3% | 80.8% | 17.3% | 1.9% | 36.8% |
| Round 10+ | 46.1% | 1.0% | 87.4% | 84.3% | 11.6% | 4.1% | 44.9% |

Mean suspicion toward a hidden Cylon by player count, all rounds:

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 34.9% | 29.4% | 38.0% | 32.3% | 32.2% | 33.4% |
| Earth | 36.1% | 29.4% | 37.0% | 28.9% | 29.0% | 31.0% |
| Ionian Nebula | 34.3% | 28.5% | 37.2% | 31.3% | 31.4% | 32.5% |
| New Caprica | 35.0% | 29.7% | 38.5% | 33.1% | 33.2% | 34.0% |
| **All** | 35.1% | 29.3% | 37.7% | 31.4% | 31.4% | **32.7%** |

and toward a fellow human:

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 7.1% | 4.8% | 12.0% | 9.0% | 9.6% | 9.0% |
| Earth | 7.2% | 4.3% | 10.5% | 6.6% | 6.8% | 7.0% |
| Ionian Nebula | 7.6% | 5.0% | 12.0% | 9.1% | 9.6% | 9.1% |
| New Caprica | 7.0% | 4.7% | 11.6% | 8.7% | 9.4% | 8.7% |
| **All** | 7.2% | 4.7% | 11.5% | 8.3% | 8.8% | **8.4%** |

### Do all humans agree on who the Cylon is

Turns that start with at least two humans and at least one hidden Cylon. The humans agree when every one of them has the same player as his top suspect (the suspect himself, where he is a human, aside). "Most" is more than half of them. Agreeing isn't being sure: a top suspect can stand at 25%, and the bots read the same public evidence, so they also agree when they are wrong. How sure they are is in the tables below.

|  | Turns | All on the same Cylon | Most on the same Cylon | Split | Most on the same human | All on the same human | Nobody has a top suspect |
|---|---:|---:|---:|---:|---:|---:|---:|
| Round 1 | 638,421 | 20.4% | 1.1% | 13.0% | 1.0% | 21.8% | 42.8% |
| Round 2 | 653,758 | 54.0% | 3.1% | 10.5% | 1.5% | 28.5% | 2.5% |
| Round 3 | 687,369 | 63.8% | 3.1% | 5.4% | 0.6% | 26.8% | 0.3% |
| Round 4 | 590,316 | 64.9% | 2.9% | 5.2% | 0.3% | 26.5% | 0.2% |
| Round 5 | 382,397 | 66.9% | 2.9% | 6.2% | 0.1% | 23.5% | 0.3% |
| Round 6 | 202,083 | 69.3% | 2.8% | 8.1% | 0.1% | 19.3% | 0.4% |
| Round 7–9 | 166,557 | 72.0% | 2.3% | 12.9% | 0.0% | 12.0% | 0.7% |
| Round 10+ | 20,304 | 76.8% | 0.9% | 16.6% | 0.0% | 2.9% | 2.7% |
| **All** | 3,341,205 | **54.9%** | **2.6%** | **8.5%** | **0.7%** | **24.4%** | **8.9%** |

By the number of humans reading:

| Humans | Turns | All on the same Cylon | Most on the same Cylon | Split | Most on the same human | All on the same human | Nobody has a top suspect |
|---|---:|---:|---:|---:|---:|---:|---:|
| 2 | 375,814 | 64.8% | 0.0% | 27.3% | 0.0% | 0.0% | 7.9% |
| 3 | 890,385 | 59.0% | 4.0% | 4.1% | 0.0% | 26.3% | 6.5% |
| 4 | 1,371,951 | 56.1% | 2.7% | 7.0% | 0.0% | 27.0% | 7.1% |
| 5 | 703,055 | 42.2% | 1.9% | 7.1% | 3.1% | 29.9% | 15.8% |

Share of those turns with all humans on the same real Cylon:

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 64.9% | 57.8% | 53.3% | 51.8% | 50.2% | 54.0% |
| Earth | 65.3% | 58.7% | 55.5% | 57.1% | 56.4% | 57.7% |
| Ionian Nebula | 64.2% | 56.5% | 53.2% | 51.2% | 49.9% | 53.5% |
| New Caprica | 64.3% | 57.3% | 53.9% | 52.0% | 50.9% | 54.2% |
| **All** | 64.7% | 57.6% | 54.0% | 53.1% | 51.9% | **54.9%** |

How far apart the readers are: the highest minus the lowest suspicion the humans have of one and the same player, in points.

|  | Of a hidden Cylon | Of a human |
|---|---:|---:|
| Round 1 | 1.8 | 0.8 |
| Round 2 | 5.3 | 1.7 |
| Round 3 | 8.3 | 2.7 |
| Round 4 | 10.4 | 2.9 |
| Round 5 | 11.8 | 2.6 |
| Round 6 | 12.4 | 2.2 |
| Round 7–9 | 12.1 | 1.8 |
| Round 10+ | 11.5 | 1.1 |

### Agreement strong enough to act on

For a hidden Cylon at the start of a turn: how many of the humans have him past the threshold.

|  | 60%: all | most | some | none | 95%: all | most | some | none |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Round 1 | 0.4% | 0.0% | 0.7% | 98.9% | 0.2% | 0.0% | 0.6% | 99.2% |
| Round 2 | 3.8% | 0.6% | 3.8% | 91.8% | 1.4% | 0.0% | 1.4% | 97.3% |
| Round 3 | 11.5% | 1.9% | 9.0% | 77.5% | 3.1% | 0.1% | 1.5% | 95.3% |
| Round 4 | 17.9% | 2.6% | 12.6% | 66.9% | 4.9% | 0.2% | 2.1% | 92.8% |
| Round 5 | 21.3% | 2.8% | 14.4% | 61.5% | 6.5% | 0.3% | 2.8% | 90.4% |
| Round 6 | 23.3% | 2.9% | 15.1% | 58.7% | 7.6% | 0.4% | 3.4% | 88.6% |
| Round 7–9 | 24.7% | 2.8% | 14.8% | 57.7% | 8.1% | 0.4% | 3.6% | 87.8% |
| Round 10+ | 26.1% | 1.7% | 15.0% | 57.2% | 8.3% | 0.4% | 4.2% | 87.1% |

The same for an innocent human (the others' view of him): the false alarms.

|  | 60%: all | most | some | none | 95%: all | most | some | none |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Round 1 | 0.0% | 0.0% | 0.0% | 100.0% | 0.0% | 0.0% | 0.0% | 100.0% |
| Round 2 | 0.3% | 0.1% | 0.3% | 99.3% | 0.0% | 0.0% | 0.0% | 100.0% |
| Round 3 | 1.1% | 0.3% | 1.1% | 97.5% | 0.0% | 0.0% | 0.0% | 100.0% |
| Round 4 | 1.6% | 0.3% | 1.3% | 96.9% | 0.0% | 0.0% | 0.0% | 100.0% |
| Round 5 | 1.7% | 0.2% | 1.1% | 97.0% | 0.0% | 0.0% | 0.0% | 99.9% |
| Round 6 | 1.7% | 0.1% | 0.9% | 97.2% | 0.0% | 0.0% | 0.0% | 99.9% |
| Round 7–9 | 1.9% | 0.1% | 0.6% | 97.5% | 0.1% | 0.0% | 0.0% | 99.9% |
| Round 10+ | 2.3% | 0.0% | 0.1% | 97.6% | 0.1% | 0.0% | 0.0% | 99.8% |

### When a Cylon is found out

Per player who was a Cylon: whether the humans ever got there while he was hidden, the mean round and turn it first happened, and the rounds since he became a Cylon.

|  | Cylons | Share | Mean round | Mean turn | Rounds since he became one |
|---|---:|---:|---:|---:|---:|
| All humans have him as their top suspect | 239,213 | 82.1% | 3.0 | 13.3 | 1.2 |
| One human past 60% | 202,619 | 69.6% | 3.9 | 17.6 | 2.2 |
| More than half past 60% | 169,267 | 58.1% | 4.2 | 18.9 | 2.5 |
| All humans past 60% | 160,555 | 55.1% | 4.2 | 19.1 | 2.5 |
| One human past 95% (accuses) | 89,815 | 30.8% | 4.3 | 19.3 | 2.6 |
| All humans past 95% | 63,500 | 21.8% | 4.4 | 19.9 | 2.6 |

The round in which all humans first had him past 60%, over all Cylons:

| Round | 1 | 2 | 3 | 4 | 5 | 6 | 7–9 | 10+ | never |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| All past 60% | 0.6% | 5.7% | 14.8% | 14.4% | 9.3% | 5.0% | 4.7% | 0.7% | 44.9% |
| All top suspect | 16.8% | 20.3% | 17.2% | 13.3% | 7.6% | 3.7% | 2.9% | 0.3% | 17.9% |

Share of the Cylons whom all humans had past 60% at once before they were revealed or the game ended:

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 62.9% | 49.6% | 64.4% | 51.4% | 48.1% | 55.0% |
| Earth | 63.7% | 50.8% | 67.5% | 53.3% | 50.7% | 57.1% |
| Ionian Nebula | 59.0% | 45.3% | 60.8% | 47.0% | 43.9% | 50.9% |
| New Caprica | 62.2% | 51.2% | 66.3% | 55.3% | 52.5% | 57.6% |
| **All** | 61.9% | 49.2% | 64.7% | 51.7% | 48.8% | **55.1%** |

Mean turn it happened (the turn number over all players):

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 17.1 | 18.9 | 17.8 | 19.3 | 20.0 | 18.7 |
| Earth | 18.3 | 20.4 | 18.8 | 20.4 | 20.8 | 19.7 |
| Ionian Nebula | 16.9 | 18.6 | 17.4 | 18.9 | 19.5 | 18.3 |
| New Caprica | 18.0 | 20.0 | 18.4 | 20.7 | 21.1 | 19.7 |
| **All** | 17.6 | 19.5 | 18.1 | 19.9 | 20.4 | **19.1** |

### Is a suspicion right

Every reading of a human bot about another player still in play, by its size, and how often that player really was a hidden Cylon. A calibrated reader has the right column inside the range of the left one.

| Suspicion | Readings | Really a hidden Cylon |
|---|---:|---:|
| 0–10% | 49,596,978 | 3.2% |
| 10–20% | 19,676,117 | 23.1% |
| 20–40% | 11,102,147 | 39.8% |
| 40–60% | 3,914,104 | 60.6% |
| 60–80% | 1,567,741 | 71.8% |
| 80–95% | 553,642 | 83.3% |
| 95+% | 553,859 | 97.9% |

### What a hidden Cylon makes of the other one

With two hidden Cylons at once, neither knows the other by the rules (the bots don't either); each reads the table by the same evidence as a human, but starts lower, because he knows that one of the Cylon cards is his own. That is why his suspicion of the other stays below the humans' while his ranking is almost as good.

|  | Readings | His top suspect is the other Cylon | is a human | tie | By chance | Ranks the other Cylon above a human | Suspicion of the other Cylon | of a human | The humans' suspicion of that Cylon |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| Round 1 | 266,794 | 20.6% | 25.3% | 54.1% | 21.3% | 65.3% | 9.8% | 6.7% | 18.5% |
| Round 2 | 356,178 | 50.5% | 41.4% | 8.1% | 21.1% | 78.0% | 18.4% | 8.1% | 30.4% |
| Round 3 | 438,904 | 54.7% | 42.7% | 2.6% | 21.2% | 79.0% | 26.8% | 9.8% | 40.6% |
| Round 4 | 252,478 | 57.7% | 40.3% | 2.0% | 21.6% | 81.3% | 31.3% | 9.0% | 45.3% |
| Round 5 | 82,780 | 60.3% | 37.3% | 2.4% | 22.2% | 83.2% | 33.0% | 7.8% | 47.3% |
| Round 6 | 19,180 | 62.2% | 34.2% | 3.6% | 22.7% | 84.4% | 32.4% | 6.5% | 47.4% |
| Round 7–9 | 4,598 | 63.6% | 31.5% | 4.8% | 23.0% | 85.3% | 29.8% | 5.2% | 46.3% |

Of the 160,624 Cylons who shared the table with another hidden one, 75.0% had the other as their top suspect at some point (first in round 2.7 on average), 26.8% had him past 60% (round 3.5) and 13.0% past 95% (round 3.4).

| Players | Such Cylons | Other as top suspect at some point | past 60% | past 95% |
|---|---:|---:|---:|---:|
| 5 | 49,630 | 77.7% | 30.2% | 13.1% |
| 6 | 56,050 | 74.6% | 26.0% | 14.0% |
| 7 | 54,944 | 73.0% | 24.5% | 12.1% |

### Does a Cylon know how exposed he is

A hidden Cylon estimates how the table sees him and plays safer, or reveals, once it is high. His own estimate against the humans' real mean suspicion of him:

|  | His estimate | The humans' mean |
|---|---:|---:|
| Round 1 | 18.3% | 17.8% |
| Round 2 | 26.9% | 26.5% |
| Round 3 | 35.6% | 36.6% |
| Round 4 | 39.0% | 41.4% |
| Round 5 | 40.1% | 43.5% |
| Round 6 | 40.5% | 44.9% |
| Round 7–9 | 39.9% | 45.6% |
| Round 10+ | 37.8% | 45.5% |

## 4. Skill Cards played for their text

Per game, players play 30.17 Skill Cards for their text, and another 13.35 cards they put into checks act there by their skill check ability (the Destiny deck adds 9.49).

| How | Per game | humans | hidden Cylons | revealed Cylons | Cylon Leaders |
|---|---:|---:|---:|---:|---:|
| as an action | 11.52 | 10.33 | 1.14 | 0.000 | 0.053 |
| Movement | 1.84 | 1.83 | 0.009 | 0.000 | 0.008 |
| as an interrupt | 7.69 | 7.60 | 0.038 | 0.000 | 0.044 |
| before a check | 9.12 | 9.04 | 0.014 | 0.000 | 0.071 |
| its skill check ability | 13.35 | 9.47 | 1.08 | 2.12 | 0.69 |

### Per card

Per game: cards that reached a player's hand, cards played for their text by side, cards put into checks, and of those the abilities that acted. "Used for its text" is the plays (abilities in checks included) as a share of the cards drawn; a card can be drawn once and stay in a hand, so the rest is discards, checks and hands at the end.

**Politics**

| Card | Drawn | Played for its text | by humans | by hidden Cylons | by others | Put into checks | Acted in a check | Used for its text |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Investigative Committee | 8.42 | 3.53 | 3.50 | - | 0.022 | 3.47 | - | 41.9% |
| Consolidate Power | 16.47 | 0.98 | 0.80 | 0.18 | 0.003 | 7.93 | - | 6.0% |
| Force Their Hand | 2.55 | - | - | - | - | 0.99 | 0.93 | 36.3% |
| Support the People | 2.37 | 0.88 | 0.88 | - | 0.007 | 0.73 | - | 37.4% |
| Preventive Policy | 3.51 | 0.86 | 0.86 | - | 0.005 | 2.07 | - | 24.5% |
| Red Tape | 3.67 | - | - | - | - | 0.28 | 0.26 | 7.2% |
| Political Prowess | 1.16 | 0.23 | 0.20 | 0.025 | 0.003 | 0.77 | - | 19.8% |
| Popular Influence | 2.30 | 0.18 | 0.15 | 0.032 | 0.000 | 1.57 | - | 7.8% |
| Negotiation | 1.16 | 0.16 | 0.088 | 0.076 | 0.001 | 0.81 | - | 14.2% |

**Leadership**

| Card | Drawn | Played for its text | by humans | by hidden Cylons | by others | Put into checks | Acted in a check | Used for its text |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Executive Order | 18.72 | 6.21 | 6.16 | 0.017 | 0.038 | 6.90 | - | 33.2% |
| Iron Will | 4.15 | - | - | - | - | 1.36 | 1.25 | 30.1% |
| All Hands on Deck | 2.78 | - | - | - | - | 1.02 | 0.97 | 34.9% |
| Restore Order | 2.67 | 0.81 | 0.81 | - | 0.004 | 1.28 | - | 30.5% |
| At Any Cost | 3.86 | 0.50 | 0.49 | 0.005 | 0.004 | 2.45 | - | 13.0% |
| Declare Emergency | 8.90 | 0.48 | 0.47 | 0.000 | 0.003 | 6.20 | - | 5.4% |
| Change of Plans | 1.36 | 0.47 | 0.45 | 0.012 | 0.004 | 0.69 | - | 34.5% |
| Major Victory | 2.65 | 0.19 | 0.19 | - | 0.000 | 1.20 | - | 7.3% |
| State of Emergency | 1.27 | 0.004 | 0.003 | 0.001 | 0.000 | 1.02 | - | 0.3% |

**Tactics**

| Card | Drawn | Played for its text | by humans | by hidden Cylons | by others | Put into checks | Acted in a check | Used for its text |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Strategic Planning | 9.97 | 4.29 | 4.27 | - | 0.019 | 4.15 | - | 43.0% |
| Launch Scout | 19.43 | 1.55 | 0.72 | 0.82 | 0.001 | 9.57 | - | 7.9% |
| Quick Thinking | 2.86 | - | - | - | - | 1.41 | 1.35 | 47.1% |
| Trust Instincts | 4.24 | - | - | - | - | 1.03 | 0.95 | 22.5% |
| Critical Situation | 4.15 | 0.80 | 0.79 | 0.004 | 0.003 | 2.59 | - | 19.2% |
| Guts and Initiative | 2.82 | 0.50 | 0.50 | - | 0.003 | 1.13 | - | 17.8% |
| Unorthodox Plan | 2.74 | 0.48 | 0.48 | 0.005 | 0.001 | 1.69 | - | 17.6% |
| Scouting for Fuel | 1.38 | 0.33 | 0.33 | 0.002 | 0.001 | 0.86 | - | 24.2% |
| A Second Chance | 1.37 | 0.11 | 0.11 | - | 0.001 | 1.02 | - | 7.8% |

**Piloting**

| Card | Drawn | Played for its text | by humans | by hidden Cylons | by others | Put into checks | Acted in a check | Used for its text |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Evasive Maneuvers | 9.42 | 1.31 | 1.30 | - | 0.008 | 1.87 | - | 13.9% |
| Protect the Fleet | 2.04 | - | - | - | - | 0.52 | 0.50 | 24.6% |
| Full Throttle | 1.36 | 0.39 | 0.38 | 0.005 | 0.000 | 0.16 | - | 28.6% |
| Maximum Firepower | 4.52 | 0.35 | 0.35 | 0.001 | 0.000 | 2.10 | - | 7.8% |
| Combat Veteran | 1.32 | 0.34 | 0.34 | 0.003 | 0.001 | 0.48 | - | 25.7% |
| Run Interference | 1.96 | 0.22 | 0.22 | - | 0.000 | 0.90 | - | 11.4% |
| Launch Reserves | 0.65 | 0.11 | 0.11 | 0.001 | 0.000 | 0.32 | - | 17.5% |
| Dogfight | 1.36 | - | - | - | - | 0.09 | 0.089 | 6.6% |
| Best of the Best | 0.65 | 0.087 | 0.087 | - | 0.000 | 0.36 | - | 13.3% |

**Engineering**

| Card | Drawn | Played for its text | by humans | by hidden Cylons | by others | Put into checks | Acted in a check | Used for its text |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Scientific Research | 5.10 | 2.06 | 2.04 | - | 0.021 | 1.90 | - | 40.4% |
| Establish Network | 2.16 | - | - | - | - | 0.97 | 0.91 | 42.1% |
| Jury Rigged | 1.46 | 0.72 | 0.71 | 0.009 | 0.008 | 0.30 | - | 49.5% |
| Install Upgrades | 1.46 | - | - | - | - | 0.54 | 0.52 | 35.8% |
| Calculations | 2.18 | 0.41 | 0.40 | 0.001 | 0.008 | 1.15 | - | 18.7% |
| Repair | 10.21 | 0.36 | 0.35 | 0.000 | 0.005 | 3.63 | - | 3.5% |
| Raptor Specialist | 1.44 | 0.11 | 0.11 | - | 0.000 | 0.83 | - | 7.3% |
| Build Nuke | 0.72 | 0.084 | 0.083 | 0.000 | 0.001 | 0.48 | - | 11.7% |
| Test the Limits | 0.72 | 0.062 | 0.061 | 0.001 | 0.000 | 0.46 | - | 8.6% |

**Treachery**

| Card | Drawn | Played for its text | by humans | by hidden Cylons | by others | Put into checks | Acted in a check | Used for its text |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Dradis Contact | 5.29 | - | - | - | - | 2.17 | 1.63 | 30.9% |
| Bait | 4.96 | - | - | - | - | 1.35 | 1.02 | 20.5% |
| A Better Machine | 3.71 | - | - | - | - | 0.94 | 0.77 | 20.8% |
| Personal Vices | 3.49 | - | - | - | - | 0.91 | 0.75 | 21.5% |
| Exploit a Weakness | 2.79 | - | - | - | - | 0.89 | 0.74 | 26.5% |
| Violent Outbursts | 2.77 | - | - | - | - | 0.82 | 0.70 | 25.4% |

### What the interrupts were played on

The 25 most frequent moments, per game:

| Card | Moment | Per game |
|---|---|---:|
| Evasive Maneuvers | after a viper is attacked: Raider Attack | 1.31 |
| Strategic Planning | before the roll: FTL Control | 0.95 |
| Strategic Planning | before the roll: Nuke | 0.78 |
| Declare Emergency | after a check is totaled | 0.48 |
| Change of Plans | after a check is passed | 0.47 |
| Strategic Planning | before the roll: Armory | 0.36 |
| Political Prowess | instead of a check | 0.23 |
| Run Interference | before raiders activate | 0.22 |
| Strategic Planning | before the roll: Attack on Basestar | 0.19 |
| Strategic Planning | before the roll: Tylium Planet | 0.16 |
| Strategic Planning | before the roll: Scout for Fuel | 0.16 |
| Major Victory | after a basestar or centurion is destroyed: Nuke | 0.14 |
| Strategic Planning | before the roll: Attack on Heavy Raider | 0.13 |
| Strategic Planning | before a piloted viper attacks: Attack on Basestar | 0.098 |
| Strategic Planning | before the roll: Inspirational Speech | 0.094 |
| Calculations | after the roll: Basestar Attack | 0.085 |
| Best of the Best | before a piloted viper attacks: Attack on Raider | 0.080 |
| Strategic Planning | before the roll: Starvation in Dogsville | 0.071 |
| Strategic Planning | before a piloted viper attacks: Attack on Heavy Raider | 0.068 |
| Calculations | after the "FTL Control" roll: FTL Control | 0.064 |
| Strategic Planning | before the roll: Crippled Raider | 0.060 |
| Strategic Planning | before the roll: Religious Turmoil | 0.056 |
| Strategic Planning | before the roll: An Ambitious Operation | 0.056 |
| Strategic Planning | before the roll: Send Survey Team | 0.055 |
| Strategic Planning | before the roll: One Last Cocktail | 0.055 |

"Executive Order", by who plays it and on whom, per game:

| Played by | on a human | on a hidden Cylon | on a Cylon Leader |
|---|---:|---:|---:|
| humans | 6.00 | 0.14 | 0.020 |
| hidden Cylons | 0.016 | 0.001 | 0.000 |
| Cylon Leaders | 0.037 | 0.001 | 0.000 |

Skill Cards played for their text (abilities in checks aside) per game:

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 27.6 | 30.8 | 25.6 | 29.5 | 27.3 | 28.2 |
| Earth | 30.8 | 36.8 | 31.3 | 40.7 | 38.5 | 35.6 |
| Ionian Nebula | 25.7 | 28.7 | 24.5 | 28.0 | 25.7 | 26.5 |
| New Caprica | 29.0 | 33.0 | 27.9 | 32.6 | 29.4 | 30.4 |
| **All** | 28.3 | 32.4 | 27.3 | 32.7 | 30.2 | **30.2** |

## 5. Quorum Cards

Players play 1.24 Quorum Cards a game: 1.13 by humans, 0.11 by hidden Cylons holding the office and 0.001 by Cylon Leaders. 3.07 come into the President's hand in a game, those of the start included, so 40.4% of them are played.

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 1.88 | 1.40 | 1.08 | 0.93 | 0.86 | 1.23 |
| Earth | 1.92 | 1.28 | 0.93 | 0.73 | 0.71 | 1.12 |
| Ionian Nebula | 1.85 | 1.38 | 1.10 | 0.95 | 0.89 | 1.23 |
| New Caprica | 2.04 | 1.53 | 1.27 | 1.11 | 0.98 | 1.39 |
| **All** | 1.92 | 1.40 | 1.10 | 0.93 | 0.86 | **1.24** |

Targets are given for the cards that name a player.

| Card | Played | Per 100 games | by humans | by hidden Cylons | by Cylon Leaders | Target a human | Target a hidden Cylon | Target other |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Inspirational Speech | 50,007 | 25.0 | 23.4 | 1.6 | 0.0 | - | - | - |
| Authorization of Brutal Force | 22,855 | 11.4 | 11.3 | 0.1 | 0.0 | - | - | - |
| Food Rationing | 19,743 | 9.9 | 9.1 | 0.8 | 0.0 | - | - | - |
| Assign Vice President | 17,913 | 9.0 | 7.9 | 1.0 | 0.0 | - | - | - |
| Assign Mission Specialist | 17,834 | 8.9 | 7.8 | 1.1 | 0.0 | - | - | - |
| Assign Chief of Staff | 17,664 | 8.8 | 7.8 | 1.1 | 0.0 | - | - | - |
| Assign Arbitrator | 17,517 | 8.8 | 7.8 | 1.0 | 0.0 | - | - | - |
| Resources for Galactica | 16,596 | 8.3 | 8.2 | 0.1 | 0.0 | - | - | - |
| Unsavory Connections | 16,259 | 8.1 | 7.8 | 0.4 | 0.0 | - | - | - |
| Presidential Pardon | 10,119 | 5.1 | 5.0 | 0.0 | 0.0 | 95% | 4% | 0% |
| Accept Prophecy | 8,498 | 4.2 | 4.2 | 0.1 | 0.0 | - | - | - |
| Consult the Oracle | 7,415 | 3.7 | 2.1 | 1.6 | 0.0 | - | - | - |
| Presidential Order | 4,764 | 2.4 | 2.2 | 0.2 | 0.0 | 99% | 1% | 0% |
| Establish Dogsville | 4,382 | 2.2 | 2.2 | 0.0 | 0.0 | - | - | - |
| Eulogy | 4,124 | 2.1 | 2.1 | 0.0 | 0.0 | - | - | - |
| Civilian Self Defense | 2,835 | 1.4 | 1.4 | 0.1 | 0.0 | - | - | - |
| Resignation | 2,748 | 1.4 | 0.0 | 1.4 | 0.0 | - | - | - |
| Arrest Order | 2,300 | 1.1 | 0.8 | 0.4 | 0.0 | 39% | 59% | 2% |
| Enact Production Quotas | 2,247 | 1.1 | 1.0 | 0.1 | 0.0 | - | - | - |
| Probation | 1,447 | 0.7 | 0.4 | 0.3 | 0.0 | - | - | - |
| Release Cylon Mugshots | 547 | 0.3 | 0.2 | 0.0 | 0.0 | 49% | 51% | 0% |
| Encourage Mutiny | 513 | 0.3 | 0.2 | 0.0 | 0.0 | 95% | 5% | 0% |
| Execute Prisoner | 65 | 0.0 | 0.0 | 0.0 | 0.0 | 68% | 32% | 0% |

## 6. Mutiny Cards

9.02 are drawn a game (7.32 by humans, 1.56 by hidden Cylons, 0.14 by Cylon Leaders) and 2.55 played: 28.3%. The others go when a second one is drawn or the holder is sent to the "Brig" for it (2.62), when a Cylon is revealed (0.66) or a player executed (0.33), or are still held at the end.

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 2.14 | 3.22 | 1.85 | 2.53 | 2.60 | 2.47 |
| Earth | 2.45 | 3.56 | 2.05 | 2.73 | 2.71 | 2.70 |
| Ionian Nebula | 1.89 | 2.91 | 1.69 | 2.40 | 2.34 | 2.25 |
| New Caprica | 2.30 | 3.55 | 2.10 | 3.07 | 2.95 | 2.79 |
| **All** | 2.19 | 3.31 | 1.92 | 2.68 | 2.65 | **2.55** |

| Card | Played | Per 100 games | by humans | by hidden Cylons | by Cylon Leaders | Target a human | Target a hidden Cylon |
|---|---:|---:|---:|---:|---:|---:|---:|
| Selfish Act | 45,542 | 22.8 | 18.5 | 4.1 | 0.2 | - | - |
| Clipped Wings | 41,378 | 20.7 | 18.6 | 2.0 | 0.1 | - | - |
| Controversial Speech | 40,942 | 20.5 | 16.5 | 3.8 | 0.1 | - | - |
| Make a Deal | 39,231 | 19.6 | 17.5 | 1.9 | 0.2 | 94% | 4% |
| Set the Agenda | 28,670 | 14.3 | 11.1 | 3.2 | 0.1 | - | - |
| Betrayal of Trust | 28,287 | 14.1 | 10.1 | 4.0 | 0.1 | - | - |
| Ruined Reputation | 26,085 | 13.0 | 8.5 | 4.4 | 0.1 | 67% | 33% |
| Weapons Armed | 25,475 | 12.7 | 8.9 | 3.8 | 0.1 | - | - |
| Bait and Switch | 25,054 | 12.5 | 8.5 | 3.9 | 0.1 | - | - |
| Feed the People | 24,736 | 12.4 | 8.4 | 3.9 | 0.1 | - | - |
| Unauthorized Usage | 22,232 | 11.1 | 8.1 | 2.8 | 0.2 | - | - |
| Panic | 19,047 | 9.5 | 5.5 | 3.9 | 0.1 | - | - |
| Blackmail | 18,925 | 9.5 | 6.6 | 2.8 | 0.1 | - | - |
| Violent Protest | 18,686 | 9.3 | 4.8 | 4.3 | 0.2 | - | - |
| Send a Message | 18,630 | 9.3 | 5.4 | 3.8 | 0.2 | - | - |
| Impeachment | 16,398 | 8.2 | 5.3 | 2.9 | 0.0 | - | - |
| Scavenging for Parts | 14,731 | 7.4 | 3.3 | 3.8 | 0.2 | - | - |
| The Strong Survive | 14,697 | 7.3 | 3.0 | 4.2 | 0.2 | - | - |
| Assume Command | 12,746 | 6.4 | 3.8 | 2.5 | 0.0 | - | - |
| Armed Resistance | 10,358 | 5.2 | 1.0 | 4.1 | 0.1 | - | - |
| Peaceful Resistance | 9,314 | 4.7 | 0.8 | 3.7 | 0.2 | - | - |
| Necessary Risk | 9,228 | 4.6 | 0.4 | 3.9 | 0.3 | - | - |

What made a player draw one:

| Source | Per game | Share |
|---|---:|---:|
| "Personal Vices" in a check | 1.82 | 20.2% |
| "Exploit a Weakness" in a check | 1.68 | 18.7% |
| the option chosen of a Crisis Card | 1.27 | 14.1% |
| the Prepare for Jump step | 1.17 | 13.0% |
| "Bait" or "Dradis Contact" discarded | 0.73 | 8.1% |
| another Mutiny Card | 0.43 | 4.8% |
| other | 0.42 | 4.7% |
| a skill check's result | 0.39 | 4.3% |
| the Mutineer card | 0.33 | 3.6% |
| a Destination Card | 0.28 | 3.1% |
| a location | 0.23 | 2.6% |
| "Force Their Hand" in a check | 0.10 | 1.1% |
| an execution | 0.08 | 0.8% |
| a character ability | 0.03 | 0.3% |
| another Crisis Card effect | 0.02 | 0.2% |
| a Cylon's reveal | 0.02 | 0.2% |
| a Super Crisis Card | 0.02 | 0.2% |

## 7. Character abilities a player may pass on

Only the abilities a player chooses to use: actions, Movement abilities and the optional triggers. Drawbacks and abilities that act by themselves aren't listed. "Chances" are the turns in which the rules let the bot use the ability at a decision where it could also not (a turn counts once), "Used" the share of those turns it did. An ability on a die roll or an attack that the lobby's default auto-pass settings pass on without asking has only the chances the bot was asked for.

| Ability | Character | Kind | Used per game | Used per game with the chance | Chances (turns) | Used | humans | hidden Cylons |
|---|---|---|---:|---:|---:|---:|---:|---:|
| Recon | Sharon "Boomer" Valerii | Trigger | 1.98 | 5.37 | 396,092 | 100.0% | 100.0% | 100.0% |
| Memento | Brendan "Hot Dog" Costanza | Trigger | 1.72 | 4.72 | 343,935 | 100.0% | 100.0% | 100.0% |
| Quick Fix | Callandra "Cally" Tyrol | Trigger | 0.83 | 2.26 | 163,749 | 97.5% | 97.1% | 99.9% |
| Fast Learner | Anastasia "Dee" Dualla | Trigger | 0.51 | 1.26 | 468,353 | 14.3% | 14.7% | 12.4% |
| Blind Devotion | Chief Galen Tyrol | Trigger | 0.34 | 0.84 | 483,471 | 13.9% | 13.2% | 17.8% |
| Escort | Brendan "Hot Dog" Costanza | Trigger | 0.29 | 1.01 | 65,921 | 89.2% | 87.3% | 99.9% |
| Treatment | Sherman "Doc" Cottle | Action | 0.28 | 0.63 | 454,557 | 10.9% | 12.4% | 0.9% |
| Secret Destiny | Kara "Starbuck" Thrace | Trigger | 0.28 | 0.79 | 752,029 | 7.4% | 9.5% | 0.5% |
| ECO Officer | Karl "Helo" Agathon | Trigger | 0.23 | 1.59 | 82,082 | 54.9% | 55.5% | 46.8% |
| Mysterious Intuition | Sharon "Boomer" Valerii | Trigger | 0.20 | 0.53 | 445,562 | 9.2% | 11.1% | 0.8% |
| Politically Adroit | Ellen Tigh | Trigger | 0.20 | 1.88 | 43,403 | 93.6% | 96.7% | 69.4% |
| FTL Operator | Felix Gaeta | Trigger | 0.18 | 1.19 | 61,218 | 58.0% | 61.0% | 38.0% |
| Friends in Low Places | Tom Zarek | Trigger | 0.15 | 2.11 | 29,767 | 100.0% | 100.0% | 100.0% |
| Adaptable | Tory Foster | Trigger | 0.15 | 1.66 | 29,303 | 100.0% | 100.0% | 100.0% |
| Dutiful | Louis Hoshi | Trigger | 0.14 | 1.64 | 28,284 | 99.3% | 99.4% | 79.8% |
| Command Authority | William Adama | Trigger | 0.13 | 0.91 | 95,679 | 28.2% | 42.5% | 2.0% |
| Primacy | Cavil | Action | 0.13 | 4.39 | 24,183 | 78.1% | - | - |
| Organized | Louis Hoshi | Action | 0.13 | 0.84 | 87,277 | 28.8% | 37.0% | 0.0% |
| Forward Thinker | Lee Adama | Trigger | 0.13 | 1.65 | 25,229 | 100.0% | 100.0% | 100.0% |
| Manipulative | Ellen Tigh | Trigger | 0.12 | 0.81 | 94,039 | 26.3% | 30.5% | 7.9% |
| Choose a Different Path | Lee Adama | Trigger | 0.10 | 0.68 | 89,384 | 22.5% | 20.3% | 38.5% |
| Blind Jump | Helena Cain | Action | 0.094 | 0.60 | 109,309 | 17.2% | 21.2% | 0.0% |
| For Love | Sharon "Athena" Agathon | Trigger | 0.090 | 3.18 | 83,975 | 21.5% | - | - |
| Moral Compass | Karl "Helo" Agathon | Trigger | 0.078 | 0.49 | 196,181 | 8.0% | 9.6% | 0.3% |
| Cylon Detector | Gaius Baltar | Action | 0.070 | 0.46 | 118,482 | 11.9% | 16.0% | 0.1% |
| Intimate | Caprica Six | Movement | 0.069 | 2.45 | 23,953 | 57.8% | - | - |
| Maintenance Engineer | Chief Galen Tyrol | Trigger | 0.067 | 1.19 | 13,433 | 100.0% | 100.0% | - |
| Attorney | Romo Lampkin | Action | 0.064 | 0.56 | 42,109 | 30.6% | 39.0% | 0.1% |
| Skilled Politician | Laura Roslin | Action | 0.051 | 0.32 | 186,799 | 5.5% | 6.4% | 0.0% |
| Glimpse the Face of God | Leoben Conoy | Movement | 0.046 | 1.62 | 23,923 | 38.4% | - | - |
| Unconventional Tactics | Tom Zarek | Action | 0.046 | 0.31 | 170,619 | 5.4% | 6.3% | 0.0% |
| Cult Leader | Gaius Baltar (alternate) | Action | 0.034 | 0.12 | 157,768 | 3.9% | 4.3% | 0.6% |
| Coup | Felix Gaeta | Action | 0.034 | 0.44 | 35,732 | 19.1% | 22.3% | 0.0% |
| Modifications | Simon O'Neil | Trigger | 0.029 | 1.03 | 26,116 | 22.5% | - | - |
| Cylon Hatred | Saul Tigh | Trigger | 0.026 | 1.23 | 5,105 | 100.0% | 100.0% | 100.0% |
| Resolute | Sharon "Athena" Agathon | Action | 0.025 | 0.89 | 13,496 | 37.2% | - | - |
| Abuse Power | Tom Zarek (alternate) | Action | 0.025 | 0.16 | 185,303 | 2.7% | 3.1% | 0.0% |
| Aggressive Tactics | Cavil | Movement | 0.023 | 0.78 | 17,228 | 26.5% | - | - |
| Influential | Tory Foster | Action | 0.012 | 0.07 | 213,394 | 1.1% | 1.2% | 0.1% |
| Declare Martial Law | Saul Tigh | Action | 0.010 | 0.06 | 190,203 | 1.0% | 1.2% | 0.0% |
| Cryptic Message | Leoben Conoy | Action | 0.006 | 0.21 | 22,443 | 5.2% | - | - |
| Visions | D'Anna Biers | Action | 0.004 | 0.24 | 12,280 | 7.1% | - | - |
| Don't Trust Anyone | D'Anna Biers | Action | 0.004 | 0.13 | 23,620 | 3.2% | - | - |
| Human Delusion | Caprica Six | Trigger | 0.003 | 0.12 | 64,609 | 1.0% | - | - |
| Alert Viper Pilot | Lee "Apollo" Adama | Trigger | 0.003 | 1.39 | 526 | 100.0% | 100.0% | 100.0% |
| Star Player | Samuel T. Anders | Action | 0.002 | 0.63 | 2,596 | 16.1% | 16.7% | 0.9% |
| Hotshot | Louanne "Kat" Katraine | Trigger | 0.002 | 0.89 | 578 | 57.3% | 57.2% | - |
| Discharge of a Firearm | Callandra "Cally" Tyrol | Action | 0.001 | 0.00 | 176,531 | 0.1% | 0.0% | 1.5% |
| Broadcast | Gaius Baltar (alternate) | Action | 0.001 | 0.85 | 211 | 55.9% | 60.9% | - |
| Quarantine | Sherman "Doc" Cottle | Action | 0.000 | 0.00 | 383,395 | 0.0% | 0.0% | 0.0% |
| Intolerant | Helena Cain | Trigger | 0.000 | 0.00 | 1,248 | 0.0% | 0.0% | 0.0% |

"Used per game with the chance" counts uses by a player who had the chance at least once in that game.

Almost never used (under 3% of their chances): "Intolerant" (0.0% of 1,248), "Quarantine" (0.0% of 383,395), "Discharge of a Firearm" (0.1% of 176,531), "Declare Martial Law" (1.0% of 190,203), "Human Delusion" (1.0% of 64,609), "Influential" (1.1% of 213,394), "Abuse Power" (2.7% of 185,303).

Whom the abilities that name a player were used on, as a share of the uses:

| Ability | Uses | a human | a hidden Cylon | a revealed Cylon | a Cylon Leader |
|---|---:|---:|---:|---:|---:|
| Treatment | 56,342 | 96.8% | 3.1% | 0.0% | 0.2% |
| Politically Adroit | 40,622 | 92.8% | 6.2% | 0.0% | 1.0% |
| Cylon Detector | 14,044 | 65.2% | 34.8% | 0.0% | 0.0% |
| Intimate | 13,851 | 55.8% | 5.1% | 39.2% | 0.0% |
| Attorney | 7,398 | 94.8% | 5.0% | 0.0% | 0.2% |
| Cult Leader | 6,886 | 92.9% | 4.7% | 0.0% | 2.3% |
| Cryptic Message | 1,163 | 77.9% | 19.1% | 3.0% | 0.0% |
| Visions | 877 | 53.9% | 46.1% | 0.0% | 0.0% |
| Discharge of a Firearm | 225 | 93.3% | 6.2% | 0.0% | 0.4% |

## 8. Nukes

1.51 nukes are launched a game: 1.39 by the Admiral's action and 0.11 by the Mutiny Card "Unauthorized Usage". Humans launched 97.6%, hidden Cylons 2.3%.

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 1.73 | 1.67 | 1.42 | 1.39 | 1.31 | 1.50 |
| Earth | 1.73 | 1.70 | 1.44 | 1.42 | 1.35 | 1.53 |
| Ionian Nebula | 1.71 | 1.66 | 1.42 | 1.38 | 1.30 | 1.50 |
| New Caprica | 1.70 | 1.67 | 1.41 | 1.39 | 1.31 | 1.49 |
| **All** | 1.72 | 1.68 | 1.42 | 1.40 | 1.32 | **1.51** |

| Launched in a game | Games | Humans won |
|---|---:|---:|
| 0 | 20,534 | 7.7% (7.4–8.1) |
| 1 | 64,987 | 11.9% (11.7–12.1) |
| 2 | 107,314 | 14.0% (13.8–14.3) |
| 3 | 7,090 | 18.4% (17.5–19.3) |
| 4 or more | 75 | 22.7% (14.7–33.3) |

More nukes go with more wins partly because a longer game has time for both.

### By the roll

| Roll | Nukes | Share | Basestars destroyed | Damage tokens on a basestar | Raiders | Heavy raiders | Civilian ships | Vipers |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| 1 | 15,858 | 5.3% | 0.45 | 1.80 | 0.06 | 0.00 | 0.00 | 0.00 |
| 2 | 13,215 | 4.4% | 0.45 | 1.77 | 0.06 | 0.00 | 0.00 | 0.00 |
| 3 | 40,500 | 13.4% | 0.95 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 4 | 37,087 | 12.3% | 0.95 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 5 | 37,307 | 12.4% | 0.95 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 6 | 29,241 | 9.7% | 0.94 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 7 | 46,004 | 15.3% | 0.96 | 0.00 | 1.67 | 0.00 | 0.00 | 0.00 |
| 8 | 81,973 | 27.2% | 1.14 | 0.00 | 2.71 | 0.49 | 0.21 | 0.04 |

Mean per nuke with that roll. A fair die gives 12.5% to each; the bots play "Strategic Planning" on the roll (+2), so the high rolls are more frequent.

### Effect

|  | All | The Admiral's action | "Unauthorized Usage" |
|---|---:|---:|---:|
| Nukes | 301,185 | 278,952 | 22,233 |
| Aimed at an area with a basestar | 94.7% | 96.9% | 66.9% |
| ... which destroyed at least one basestar | 95.3% | 95.3% | 94.5% |
| ... which put damage tokens on one (destroyed after that or not) | 9.3% | 9.2% | 10.7% |
| Hit nothing | 3.9% | 2.1% | 25.8% |
| Basestars destroyed / there | 0.95 / 1.14 | 0.98 / 1.17 | 0.66 / 0.79 |
| Raiders destroyed / there | 1.00 / 2.69 | 1.02 / 2.74 | 0.69 / 1.97 |
| Heavy raiders destroyed / there | 0.13 / 0.49 | 0.14 / 0.50 | 0.09 / 0.34 |
| Civilian ships destroyed / there | 0.06 / 0.23 | 0.05 / 0.20 | 0.14 / 0.58 |
| Vipers destroyed / there | 0.01 / 0.05 | 0.01 / 0.04 | 0.02 / 0.09 |
| Nukes that destroyed a civilian ship | 4.9% | 4.6% | 8.3% |
| Population lost per nuke | 0.057 | 0.051 | 0.140 |

Nukes account for 94.7% of the basestars and 30.6% of the raiders destroyed by nukes and attacks together. A "Major Victory" on the basestar a nuke destroyed brings 0.085 morale a game.

When a nuke is launched there are 1.4 basestars and 7.2 raiders in space on average.

| Round | 1 | 2 | 3 | 4 | 5 | 6 | 7–9 | 10+ |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Share of the nukes | 9.0% | 14.6% | 21.6% | 19.1% | 13.8% | 8.9% | 10.3% | 2.7% |

Nuke tokens: 0.08 a game are gained ("Build Nuke" and others), 0.20 are lost unused to cards that discard one, and 0.34 are left at the end. 26.0% of the lost games end with a nuke unused.

## 9. Locations

Every activation of a location, by whoever's action it was (also one given by "Executive Order"). 27.43 a game.

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 25.8 | 27.9 | 25.1 | 26.5 | 26.2 | 26.3 |
| Earth | 27.5 | 31.9 | 28.8 | 33.3 | 31.9 | 30.7 |
| Ionian Nebula | 24.2 | 25.6 | 23.8 | 24.7 | 24.3 | 24.5 |
| New Caprica | 28.0 | 30.0 | 27.1 | 28.6 | 27.5 | 28.2 |
| **All** | 26.4 | 28.8 | 26.2 | 28.3 | 27.5 | **27.4** |

Per game, and per 100 turns of a player of that side (which makes the sides comparable):

| Location | Per game | humans | hidden Cylons | revealed Cylons | Cylon Leaders | per 100 turns: humans | hidden Cylons |
|---|---:|---:|---:|---:|---:|---:|---:|
| Command | 5.58 | 5.52 | 0.016 | - | 0.036 | 22.1 | 0.4 |
| Hangar Deck | 2.24 | 2.23 | 0.002 | - | 0.007 | 8.9 | 0.1 |
| FTL Control | 2.01 | 2.00 | 0.001 | - | 0.016 | 8.0 | 0.0 |
| Engine Room | 1.82 | 1.82 | 0.001 | - | 0.003 | 7.3 | 0.0 |
| Cylon Fleet | 1.81 | - | - | 1.60 | 0.21 | 0.0 | 0.0 |
| Communications | 1.74 | 1.69 | 0.026 | - | 0.019 | 6.8 | 0.7 |
| Captain's Cabin | 1.65 | 1.55 | 0.082 | - | 0.022 | 6.2 | 2.1 |
| President's Office | 1.61 | 1.30 | 0.30 | - | 0.006 | 5.2 | 7.7 |
| Caprica | 1.52 | - | - | 1.36 | 0.16 | 0.0 | 0.0 |
| Brig | 1.50 | 1.44 | 0.011 | - | 0.052 | 5.7 | 0.3 |
| Armory | 1.16 | 1.15 | 0.001 | - | 0.010 | 4.6 | 0.0 |
| Research Lab | 0.84 | 0.16 | 0.67 | - | 0.001 | 0.7 | 17.2 |
| Weapons Control | 0.73 | 0.73 | 0.002 | - | 0.005 | 2.9 | 0.0 |
| Shipyard | 0.65 | 0.62 | 0.002 | 0.020 | 0.005 | 2.5 | 0.0 |
| Quorum Chamber | 0.58 | 0.55 | 0.032 | - | - | 2.2 | 0.8 |
| Bridge | 0.49 | 0.48 | 0.000 | - | 0.002 | 1.9 | 0.0 |
| Main Batteries | 0.31 | 0.31 | 0.000 | - | 0.002 | 1.2 | 0.0 |
| Detention | 0.30 | 0.29 | 0.000 | - | 0.007 | 1.2 | 0.0 |
| Admiral's Quarters | 0.20 | 0.095 | 0.10 | - | 0.001 | 0.4 | 2.6 |
| Breeder's Canyon | 0.14 | 0.002 | 0.000 | 0.14 | 0.003 | 0.0 | 0.0 |
| Occupation Authority | 0.12 | 0.048 | - | 0.068 | 0.004 | 0.2 | 0.0 |
| Press Room | 0.094 | 0.092 | 0.000 | - | 0.002 | 0.4 | 0.0 |
| Pegasus CIC | 0.086 | 0.085 | 0.001 | - | 0.000 | 0.3 | 0.0 |
| Administration | 0.085 | 0.045 | 0.000 | - | 0.040 | 0.2 | 0.0 |
| Human Fleet | 0.063 | - | - | - | 0.063 | 0.0 | 0.0 |
| Tactical Plot | 0.050 | 0.000 | 0.049 | - | - | 0.0 | 1.3 |
| Resurrection Ship | 0.030 | - | - | 0.025 | 0.004 | 0.0 | 0.0 |
| Hub Destroyed | 0.013 | - | - | 0.013 | 0.000 | 0.0 | 0.0 |
| Resistance HQ | 0.005 | 0.001 | - | - | 0.005 | 0.0 | 0.0 |

Under 2 uses in 1,000 games: "Hybrid Tank" (12), "Airlock" (24).

By objective, the locations whose use differs or that belong to an objective, per game:

| Location | Kobol | Earth | Ionian Nebula | New Caprica |
|---|---:|---:|---:|---:|
| Engine Room | 2.19 | 0.98 | 2.11 | 2.02 |
| Captain's Cabin | 0.00 | 6.62 | 0.00 | 0.00 |
| President's Office | 2.09 | 0.48 | 2.02 | 1.84 |
| Caprica | 1.68 | 1.88 | 1.38 | 1.14 |
| Brig | 1.71 | 1.87 | 1.26 | 1.18 |
| Armory | 1.22 | 1.47 | 1.03 | 0.93 |
| Research Lab | 0.91 | 0.64 | 0.90 | 0.89 |
| Weapons Control | 0.82 | 0.41 | 0.83 | 0.89 |
| Shipyard | 0.00 | 0.00 | 0.00 | 2.60 |
| Quorum Chamber | 0.71 | 0.28 | 0.71 | 0.64 |
| Bridge | 0.00 | 1.95 | 0.00 | 0.00 |
| Main Batteries | 0.36 | 0.15 | 0.36 | 0.38 |
| Detention | 0.00 | 0.00 | 0.00 | 1.20 |
| Breeder's Canyon | 0.00 | 0.00 | 0.00 | 0.58 |
| Occupation Authority | 0.00 | 0.00 | 0.00 | 0.48 |
| Pegasus CIC | 0.11 | 0.01 | 0.10 | 0.12 |
| Tactical Plot | 0.00 | 0.20 | 0.00 | 0.00 |

Whom the locations that name a player were used on:

| Location | Used by | Uses | on a human | on a hidden Cylon | on a revealed Cylon | on a Cylon Leader |
|---|---|---:|---:|---:|---:|---:|
| Admiral's Quarters | hidden Cylons | 20,080 | 88% | 12% | 0% | 0% |
| Admiral's Quarters | humans | 18,967 | 4% | 96% | 0% | 0% |
| Press Room | humans | 18,398 | 13% | 87% | 0% | 0% |
| Resistance HQ | Cylon Leaders | 932 | 95% | 5% | 0% | 0% |
| Press Room | Cylon Leaders | 344 | 67% | 33% | 0% | 0% |
| Admiral's Quarters | Cylon Leaders | 235 | 4% | 96% | 0% | 0% |
| Resistance HQ | humans | 119 | 29% | 19% | 48% | 4% |
| Press Room | hidden Cylons | 25 | 48% | 40% | 0% | 12% |
| Airlock | humans | 24 | 83% | 17% | 0% | 0% |

## 10. Skill checks

14.95 checks a game are totaled. 0.43 more are decided without cards ("Political Prowess"); they aren't counted below. The margin is the total strength minus the difficulty: 0 or more passes. "Partial pass" exists only on cards that print a second, lower number.

### Results

| Check | Per game | Pass | Partial pass | Fail | Mean difficulty | Mean strength | Passed by | Partly passed: short of a pass by | Failed by |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| **All** | 14.95 | 54.2% | 3.0% | 42.8% | 10.2 | 9.8 | +6.6 | 3.1 | 9.0 |
| Crisis Cards | 12.22 | 56.7% | 3.5% | 39.7% | 10.1 | 10.3 | +6.7 | 3.1 | 8.7 |
| Super Crisis Cards | 0.47 | 15.9% | 3.6% | 80.6% | 18.1 | 7.3 | +4.4 | 4.0 | 14.1 |
| "Brig" | 1.31 | 54.3% | 0.0% | 45.7% | 6.4 | 5.8 | +5.3 | - | 7.6 |
| "Admiral's Quarters" | 0.18 | 36.0% | 0.0% | 64.0% | 6.1 | 3.3 | +6.9 | - | 8.3 |
| "Airlock" | 0.00 | 4.8% | 0.0% | 95.2% | 11.8 | 3.0 | +2.0 | - | 9.4 |
| "Resistance HQ" | 0.00 | 40.9% | 0.0% | 59.1% | 7.0 | 5.9 | +5.8 | - | 5.8 |
| "Detention" | 0.28 | 38.2% | 0.0% | 61.8% | 8.5 | 4.8 | +5.1 | - | 9.1 |
| Mission Cards | 0.49 | 43.3% | 0.0% | 56.7% | 17.8 | 14.7 | +7.8 | - | 11.4 |

Of the 635,012 checks with a partial number, 54.5% pass, 14.1% partly pass and 31.4% fail.

Pass rate:

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 45.1% | 56.4% | 51.6% | 59.9% | 54.4% | 53.6% |
| Earth | 42.7% | 57.4% | 55.1% | 68.3% | 63.7% | 57.3% |
| Ionian Nebula | 45.3% | 56.4% | 52.1% | 60.9% | 55.6% | 54.1% |
| New Caprica | 43.8% | 53.9% | 50.0% | 58.0% | 52.6% | 51.7% |
| **All** | 44.1% | 56.0% | 52.2% | 61.9% | 56.7% | **54.2%** |

Fail rate:

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 51.5% | 40.5% | 45.4% | 37.4% | 42.8% | 43.4% |
| Earth | 54.5% | 40.1% | 42.6% | 29.8% | 34.3% | 40.3% |
| Ionian Nebula | 51.2% | 40.4% | 44.9% | 36.3% | 41.4% | 42.8% |
| New Caprica | 52.3% | 42.2% | 46.7% | 38.6% | 44.1% | 44.7% |
| **All** | 52.5% | 40.8% | 44.9% | 35.4% | 40.5% | **42.8%** |

### By how much

| Margin | **All** | Crisis Cards | Super Crisis Cards | "Brig" | "Admiral's Quarters" | "Detention" | Mission Cards |
|---|---:|---:|---:|---:|---:|---:|---:|
| Short by 11 or more | 14.7% | 12.9% | 54.3% | 10.3% | 18.4% | 22.4% | 28.8% |
| 7–10 | 11.8% | 11.2% | 14.3% | 14.2% | 20.2% | 18.7% | 10.6% |
| 4–6 | 10.6% | 10.3% | 9.3% | 13.4% | 14.9% | 13.7% | 8.3% |
| 3 | 3.9% | 3.9% | 3.0% | 4.6% | 4.0% | 4.1% | 3.0% |
| 2 | 2.4% | 2.5% | 1.7% | 1.6% | 3.4% | 1.5% | 2.9% |
| 1 | 2.4% | 2.5% | 1.6% | 1.5% | 3.0% | 1.3% | 3.0% |
| Exactly met | 5.8% | 5.8% | 2.9% | 8.0% | 3.8% | 6.5% | 3.1% |
| Over by 1–2 | 10.2% | 10.4% | 4.5% | 12.5% | 6.2% | 9.5% | 6.4% |
| 3–4 | 8.2% | 8.6% | 2.7% | 8.5% | 5.6% | 5.6% | 6.1% |
| 5–7 | 10.6% | 11.2% | 2.7% | 10.3% | 7.0% | 6.6% | 8.5% |
| 8–12 | 11.4% | 12.1% | 2.0% | 9.9% | 7.5% | 6.4% | 10.5% |
| 13 or more | 7.9% | 8.6% | 1.1% | 5.1% | 5.9% | 3.7% | 8.7% |

10.5% of the checks not passed were short by 1 or 2, and 29.6% of those passed had 2 or less to spare.

### By stakes, difficulty and round

Stakes are the bots' own estimate of what a fail costs against a pass, in resources at 8 (a level where a loss isn't urgent yet; the lower a resource, the more it weighs).

| Stakes | Checks | Pass | Partial pass | Fail |
|---|---:|---:|---:|---:|
| under 1 | 309,708 | 44.4% | 2.3% | 53.3% |
| 1 to 3 | 1,623,717 | 60.0% | 2.7% | 37.3% |
| 3 to 10 | 945,413 | 49.6% | 3.7% | 46.7% |
| 10 or more | 110,340 | 35.6% | 3.6% | 60.9% |

| Difficulty | Checks | Pass | Partial pass | Fail |
|---|---:|---:|---:|---:|
| 7 or less | 724,276 | 60.2% | 0.0% | 39.8% |
| 8–9 | 756,483 | 52.6% | 1.0% | 46.4% |
| 10–11 | 518,168 | 59.3% | 3.3% | 37.5% |
| 12–13 | 593,237 | 54.0% | 7.3% | 38.7% |
| 14 or more | 397,014 | 40.1% | 5.6% | 54.3% |

| Round | Checks | Pass | Partial pass | Fail |
|---|---:|---:|---:|---:|
| 1 | 454,452 | 61.9% | 3.2% | 34.9% |
| 2 | 450,553 | 65.9% | 2.8% | 31.3% |
| 3 | 435,172 | 61.1% | 2.7% | 36.2% |
| 4 | 404,462 | 53.7% | 2.8% | 43.4% |
| 5 | 342,574 | 48.2% | 3.1% | 48.7% |
| 6 | 260,759 | 45.6% | 3.1% | 51.3% |
| 7–9 | 416,475 | 43.9% | 3.3% | 52.8% |
| 10+ | 224,731 | 40.9% | 3.2% | 55.9% |

### Who puts in what

Mean per player and check, in Crisis Card checks: cards, strength for and against, and how many of the player's cards in hand could have helped.

|  | Puts cards in | Cards | Strength for | Strength against | Cards in hand | Strength in hand that helps |
|---|---:|---:|---:|---:|---:|---:|
| a human | 64.1% | 1.30 | 3.13 | 0.00 | 5.77 | 6.33 |
| a hidden Cylon | 66.6% | 1.39 | 2.09 | 1.66 | 6.67 | 7.77 |
| a revealed Cylon | 66.4% | 0.66 | 0.00 | 2.01 | 3.87 | 2.97 |
| a Cylon Leader | 52.8% | 0.65 | 0.44 | 1.12 | 4.23 | 3.28 |
| the Destiny deck | - | 2.04 | 1.85 | 2.57 | - | - |

The Destiny deck alone changed the result of 13.6% of the checks: 8.1% for the worse, 5.4% for the better.

### Could a check that wasn't passed have been

The humans' matching cards left in hand against what the check was short of (what they hold back is wanted for other uses, or the check wasn't worth it to them):

| Check | Not passed | Strength held back by the humans (mean) | They could have passed it |
|---|---:|---:|---:|
| Crisis Cards | 1,056,756 | 8.8 | 43.4% |
| Super Crisis Cards | 78,670 | 6.7 | 21.4% |
| "Brig" | 119,718 | 9.7 | 58.0% |
| "Admiral's Quarters" | 22,769 | 12.0 | 58.2% |
| "Airlock" | 20 | 19.0 | 85.0% |
| "Resistance HQ" | 572 | 24.5 | 94.8% |
| "Detention" | 34,920 | 3.2 | 15.4% |
| Mission Cards | 55,220 | 14.0 | 47.5% |

| Short by | Checks | They could have passed it |
|---|---:|---:|
| 1–2 | 144,355 | 78.3% |
| 3–4 | 230,820 | 67.2% |
| 5–8 | 390,727 | 48.0% |
| 9 or more | 602,743 | 22.4% |

### Cards before the check

A card played before a check goes with these results (it isn't their cause alone: the bots play them on checks they care for).

| Card | Checks | Pass | Partial pass | Fail |
|---|---:|---:|---:|---:|
| Investigative Committee | 705,230 | 68.0% | 2.0% | 30.0% |
| Scientific Research | 412,318 | 68.9% | 2.7% | 28.4% |
| Support the People | 176,932 | 66.9% | 2.8% | 30.3% |
| Restore Order | 162,953 | 59.9% | 1.3% | 38.8% |
| Jury Rigged | 144,971 | 69.8% | 0.4% | 29.8% |
| Guts and Initiative | 100,404 | 62.0% | 3.2% | 34.8% |
| At Any Cost | 99,993 | 82.5% | 1.5% | 16.0% |
| A Second Chance | 21,407 | 81.7% | 2.5% | 15.9% |

"Declare Emergency" (−2 difficulty, played after the total) came into 0.48 checks a game, and turned a miss into a pass in 92.7% of them. "Change of Plans" and the like replaced 0.46 passes a game, "Iron Will" softened 0.23 fails.

### The checks most often failed, and most often passed

| Check | Times | Pass | Partial pass | Fail | Mean margin |
|---|---:|---:|---:|---:|---:|
| Cylon Civil War | 12,072 | 8.7% | 0.0% | 91.3% | −13.5 |
| Fire All Missiles | 16,197 | 10.2% | 0.0% | 89.8% | −15.8 |
| Fleet Mobilization | 16,577 | 17.5% | 0.0% | 82.5% | −10.1 |
| Inbound Nukes | 16,559 | 19.3% | 0.0% | 80.7% | −8.7 |
| Guilt by Collusion | 35,300 | 20.6% | 0.0% | 79.4% | −5.8 |
| Cylon Intruders | 15,405 | 13.1% | 8.0% | 78.8% | −11.6 |
| Bomb on Colonial 1 | 13,646 | 22.8% | 0.0% | 77.2% | −7.3 |
| The Farm | 15,145 | 13.2% | 13.8% | 73.0% | −11.0 |
| Detector Sabotage | 35,259 | 27.6% | 0.0% | 72.4% | −3.8 |
| Familiar Face | 4,404 | 30.5% | 0.0% | 69.5% | −4.4 |
| The Passage | 4,622 | 33.3% | 0.0% | 66.7% | −5.3 |
| Attack on the Colony | 11,909 | 34.1% | 0.0% | 65.9% | −5.4 |
| Haunted by the Past | 36,160 | 35.5% | 0.0% | 64.5% | −4.1 |
| Admiral's Quarters | 35,579 | 36.0% | 0.0% | 64.0% | −2.8 |
| Cylon Genocide | 4,421 | 36.3% | 0.0% | 63.7% | −4.6 |

| Check | Times | Pass | Partial pass | Fail | Mean margin |
|---|---:|---:|---:|---:|---:|
| Review Galactica's Log | 36,547 | 62.0% | 25.5% | 12.5% | +1.5 |
| Incitement to Mutiny | 36,663 | 67.4% | 18.3% | 14.3% | +2.3 |
| Medical Breakthrough | 34,898 | 62.6% | 19.0% | 18.4% | +1.6 |
| Prisoner Revolt | 35,477 | 59.1% | 17.0% | 23.9% | +0.7 |
| The Olympic Carrier | 36,264 | 65.2% | 9.5% | 25.3% | +1.7 |
| Elections Loom | 37,092 | 66.0% | 8.3% | 25.7% | +2.4 |
| Cylon Accusation | 33,050 | 74.1% | 0.0% | 25.9% | +3.9 |
| Resistance | 37,814 | 65.2% | 8.8% | 26.0% | +1.8 |
| Security Breach | 33,906 | 73.4% | 0.0% | 26.6% | +3.6 |
| Hangar Accident | 35,364 | 64.4% | 8.9% | 26.7% | +1.1 |
| Unexpected Reunion | 34,368 | 72.5% | 0.0% | 27.5% | +3.1 |
| An Offer of Peace | 34,667 | 55.7% | 16.8% | 27.5% | +0.1 |
| Intra-Atmos Entry | 12,709 | 40.1% | 31.9% | 28.0% | −2.5 |
| Consult the Prisoner | 5,398 | 71.5% | 0.0% | 28.5% | +5.2 |
| Resistance Bombings | 12,143 | 41.4% | 29.9% | 28.7% | −1.3 |

## 11. Sabotage: a hidden Cylon against a check

A check is spiked when a hidden Cylon puts in strength that counts against it. Revealed Cylons and Cylon Leaders aren't meant here. Counted are the checks where at least one hidden Cylon could take part.

### How often, by how much, to what effect

| Check | Checks with a hidden Cylon | Spiked | Strength against (mean) | Cards against (mean) | Spiked: pass | partial | fail | Not spiked: pass | fail | Result changed by the spike |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| **All** | 1,502,244 | 31.4% | 6.6 | 2.0 | 38.0% | 3.6% | 58.5% | 62.2% | 35.1% | 27.8% |
| Crisis Cards | 1,297,087 | 30.9% | 6.6 | 2.0 | 38.5% | 4.1% | 57.4% | 64.1% | 32.9% | 28.4% |
| Super Crisis Cards | 23,061 | 38.4% | 6.5 | 2.1 | 16.9% | 4.1% | 79.0% | 16.1% | 81.0% | 22.5% |
| "Brig" | 91,420 | 27.8% | 6.6 | 2.0 | 38.8% | 0.0% | 61.2% | 65.0% | 35.0% | 22.8% |
| "Admiral's Quarters" | 35,320 | 33.5% | 7.0 | 2.5 | 40.6% | 0.0% | 59.4% | 33.6% | 66.4% | 23.6% |
| "Resistance HQ" | 502 | 3.0% | 2.6 | 1.4 | 53.3% | 0.0% | 46.7% | 49.7% | 50.3% | 13.3% |
| "Detention" | 7,803 | 31.4% | 6.5 | 2.0 | 27.9% | 0.0% | 72.1% | 52.8% | 47.2% | 18.3% |
| Mission Cards | 47,045 | 46.8% | 7.5 | 2.2 | 35.4% | 0.0% | 64.6% | 44.2% | 55.8% | 28.5% |

"Result changed" compares with the same check without the strength the hidden Cylons put against it. By what it turned into what:

| Without the spike | With it | Checks | Share of the spiked checks |
|---|---|---:|---:|
| pass | fail | 103,358 | 21.9% |
| partial pass | fail | 14,560 | 3.1% |
| pass | partial pass | 13,158 | 2.8% |

Share of the checks with a hidden Cylon that are spiked:

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 31.9% | 33.0% | 32.2% | 30.9% | 28.4% | 30.9% |
| Earth | 30.9% | 35.5% | 34.0% | 30.8% | 27.5% | 31.4% |
| Ionian Nebula | 31.1% | 32.9% | 31.7% | 30.8% | 28.2% | 30.7% |
| New Caprica | 31.3% | 33.8% | 33.4% | 33.2% | 29.9% | 32.3% |
| **All** | 31.3% | 33.9% | 32.9% | 31.4% | 28.5% | **31.4%** |

Spiked checks per game / of them with a changed result:

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 1.3 / 0.41 | 1.6 / 0.49 | 2.6 / 0.72 | 2.9 / 0.75 | 2.6 / 0.64 | 2.2 / 0.60 |
| Earth | 1.5 / 0.47 | 2.1 / 0.66 | 3.2 / 0.91 | 3.4 / 0.89 | 2.9 / 0.72 | 2.6 / 0.73 |
| Ionian Nebula | 1.2 / 0.40 | 1.6 / 0.48 | 2.5 / 0.70 | 2.7 / 0.73 | 2.4 / 0.59 | 2.1 / 0.58 |
| New Caprica | 1.4 / 0.46 | 1.9 / 0.59 | 2.9 / 0.81 | 3.4 / 0.93 | 3.0 / 0.75 | 2.5 / 0.71 |
| **All** | 1.3 / 0.44 | 1.8 / 0.56 | 2.8 / 0.78 | 3.1 / 0.82 | 2.7 / 0.68 | **2.4 / 0.66** |

| Strength against | Spiked checks | Share | Result changed | Failed |
|---|---:|---:|---:|---:|
| 1–2 | 60,103 | 12.8% | 6.0% | 40.8% |
| 3–4 | 134,213 | 28.5% | 16.9% | 48.8% |
| 5–6 | 106,971 | 22.7% | 26.5% | 55.2% |
| 7 or more | 169,856 | 36.1% | 45.0% | 74.4% |

| Stakes | Checks with a hidden Cylon | Spiked | Result changed (of the spiked) |
|---|---:|---:|---:|
| under 1 | 196,281 | 14.6% | 23.3% |
| 1 to 3 | 858,891 | 25.7% | 26.4% |
| 3 to 10 | 421,672 | 48.4% | 29.7% |
| 10 or more | 25,400 | 68.4% | 32.0% |

| Round | Checks with a hidden Cylon | Spiked | Result changed (of the spiked) |
|---|---:|---:|---:|
| 1 | 295,171 | 16.2% | 25.4% |
| 2 | 301,835 | 26.9% | 27.3% |
| 3 | 307,703 | 33.3% | 27.4% |
| 4 | 260,705 | 37.2% | 27.7% |
| 5 | 168,099 | 40.3% | 28.5% |
| 6 | 87,804 | 42.7% | 28.9% |
| 7–9 | 72,063 | 45.8% | 31.0% |
| 10+ | 8,864 | 48.8% | 34.3% |

### What a hidden Cylon does in a check

Per hidden Cylon and check. "Both" put in strength for and against; a card of no strength either way counts as "without effect". An open check is one played face up ("Investigative Committee").

| Check | Times | Against only | Both | For only | Without effect | No card |
|---|---:|---:|---:|---:|---:|---:|
| **All** | 1,827,390 | 25.6% | 2.1% | 32.6% | 5.5% | 34.3% |
| Face down | 1,310,106 | 31.1% | 2.3% | 22.8% | 5.9% | 37.9% |
| Open ("Investigative Committee") | 517,284 | 11.6% | 1.6% | 57.4% | 4.4% | 25.0% |
| Crisis Cards | 1,583,204 | 25.1% | 2.1% | 33.8% | 5.6% | 33.4% |
| Super Crisis Cards | 23,071 | 36.6% | 1.8% | 9.5% | 6.3% | 45.8% |
| "Brig" | 108,086 | 21.8% | 2.2% | 32.4% | 6.3% | 37.2% |
| "Admiral's Quarters" | 47,939 | 23.5% | 2.4% | 20.9% | 5.2% | 48.1% |
| "Resistance HQ" | 622 | 1.0% | 1.4% | 54.7% | 2.9% | 40.0% |
| "Detention" | 8,416 | 27.4% | 2.1% | 27.7% | 6.9% | 35.9% |
| Mission Cards | 56,046 | 42.0% | 2.6% | 19.0% | 0.0% | 36.5% |

| Stakes | Times | Against only | Both | For only | Without effect | No card |
|---|---:|---:|---:|---:|---:|---:|
| under 1 | 243,513 | 10.9% | 1.3% | 39.3% | 3.6% | 44.9% |
| 1 to 3 | 1,046,752 | 20.5% | 1.9% | 37.8% | 5.1% | 34.7% |
| 3 to 10 | 508,549 | 40.8% | 2.9% | 20.3% | 7.1% | 28.8% |
| 10 or more | 28,576 | 64.4% | 1.9% | 1.8% | 5.3% | 26.6% |

A hidden Cylon's help carried 14.6% of the checks nobody spiked: without his cards the result would have been worse.

For comparison, a human puts strength against a check in 0.12% of his chances.

### Does the humans' suspicion rise

The mean suspicion the human bots have of a player right before a check and right after its result, by what that player did in it. The human rows are the control: innocents in the same checks. "Up by 5 or more" is the share of cases where the mean rose at least 5 points; "New over 60%" the share of the human readers whose suspicion crossed the line at which they distrust.

|  | Cases | Before | After | Change (points) | Rose | Up by 5 or more | Fell | New over 60% |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| A hidden Cylon who put strength against | 505,008 | 36.3% | 51.6% | +15.3 | 84.2% | 58.9% | 9.6% | 20.4% |
| A hidden Cylon who put cards in, none against | 695,052 | 29.3% | 29.0% | −0.3 | 37.6% | 12.5% | 55.3% | 2.3% |
| A hidden Cylon who put none in | 625,884 | 32.8% | 34.7% | +1.9 | 51.2% | 18.0% | 21.8% | 3.1% |
| A human who put cards into a spiked check | 1,189,286 | 11.3% | 10.7% | −0.7 | 40.0% | 11.2% | 39.6% | - |
| A human who put none into a spiked check | 492,854 | 11.4% | 8.9% | −2.5 | 17.4% | 3.3% | 59.6% | - |
| A human who put cards into a check not spiked | 2,199,535 | 11.3% | 10.1% | −1.2 | 25.8% | 4.9% | 48.7% | - |
| A human who put none into it | 1,673,417 | 11.5% | 10.7% | −0.8 | 30.9% | 5.4% | 30.5% | - |

The spiker by the size of the spike, the result, and whether his cards were seen:

|  | Cases | Before | After | Change (points) | Rose | Up by 5 or more | Fell | New over 60% |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| 1–2 strength against | 70,001 | 35.9% | 43.3% | +7.4 | 76.8% | 41.3% | 14.9% | 10.0% |
| 3–4 | 153,735 | 35.6% | 44.9% | +9.3 | 79.2% | 45.0% | 13.7% | 12.3% |
| 5–6 | 118,793 | 34.9% | 46.7% | +11.8 | 83.0% | 54.0% | 10.9% | 15.2% |
| 7 or more | 162,479 | 38.0% | 65.1% | +27.1 | 92.8% | 83.4% | 2.6% | 36.8% |
| The check passed anyway | 185,946 | 36.1% | 48.6% | +12.6 | 80.1% | 46.8% | 12.4% | 17.1% |
| partly passed | 17,821 | 33.5% | 43.9% | +10.4 | 83.8% | 52.0% | 10.4% | 12.7% |
| failed | 301,241 | 36.6% | 53.9% | +17.3 | 86.7% | 66.8% | 7.9% | 23.0% |
| The spike changed the result | 147,408 | 35.8% | 53.0% | +17.2 | 86.9% | 66.2% | 8.2% | 22.9% |
| it didn't | 357,600 | 36.5% | 51.0% | +14.5 | 83.0% | 55.9% | 10.2% | 19.4% |
| Face down | 436,876 | 34.9% | 45.3% | +10.4 | 82.9% | 54.3% | 11.0% | 13.3% |
| Open ("Investigative Committee") | 68,132 | 45.2% | 92.0% | +46.7 | 92.1% | 88.7% | 0.9% | 64.6% |

| Spiked checks in a game | 0 | 1 | 2 | 3–4 | 5–6 | 7 or more |
|---|---:|---:|---:|---:|---:|---:|
| Share of the games | 16.6% | 21.4% | 21.0% | 27.8% | 10.3% | 2.9% |

## 12. The "Admiral's Quarters"

The check that sends a player to the "Brig" (difficulty 7, Leadership and Tactics count for it). It is called 0.20 times a game, 0.018 of them decided by "Political Prowess" without a check. The numbers below are the 35,579 checks.

**36.0% pass** (95% CI 35.5–36.5%).

Pass rate (checks in brackets):

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 14.1% (834) | 25.2% (1,065) | 33.4% (3,053) | 39.1% (2,631) | 36.6% (2,180) | 33.1% (9,763) |
| Earth | 17.2% (810) | 30.8% (974) | 39.6% (2,690) | 52.8% (2,233) | 51.0% (1,965) | 42.5% (8,672) |
| Ionian Nebula | 16.0% (825) | 26.8% (971) | 31.9% (2,707) | 38.5% (2,246) | 38.5% (1,914) | 33.0% (8,663) |
| New Caprica | 15.2% (729) | 25.4% (967) | 35.5% (2,613) | 43.3% (2,168) | 40.7% (2,004) | 35.8% (8,481) |
| **All** | 15.6% (3,198) | 27.0% (3,977) | 35.0% (11,063) | 43.2% (9,278) | 41.6% (8,063) | **36.0% (35,579)** |

### Who calls it on whom

| Called by | On | Checks | Share | Pass | Humans' mean suspicion of the target | ... where it passed | ... where it failed |
|---|---|---:|---:|---:|---:|---:|---:|
| a human | a hidden Cylon | 16,022 | 45.0% | 55.5% | 90.4% | 92.8% | 87.3% |
| a human | a human | 674 | 1.9% | 59.3% | 77.3% | 89.1% | 60.1% |
| a human | a Cylon Leader | 9 | 0.0% | 66.7% | 73.1% | 72.8% | 73.6% |
| a hidden Cylon | a hidden Cylon | 2,167 | 6.1% | 28.0% | 47.5% | 65.6% | 40.5% |
| a hidden Cylon | a human | 16,508 | 46.4% | 16.8% | 9.4% | 15.4% | 8.2% |
| a Cylon Leader | a hidden Cylon | 192 | 0.5% | 63.0% | 97.5% | 97.5% | 97.6% |
| a Cylon Leader | a human | 7 | 0.0% | 71.4% | 89.3% | 90.0% | 87.6% |

51.7% of the checks are on a real hidden Cylon, and 75.1% of those that pass. A human who calls it is right 96.0% of the time.

### The suspicion of the target

What the humans (the target aside) thought of the target when the check was called.

|  | Checks | Mean | Lowest reader | Highest reader | Readers past 60% |
|---|---:|---:|---:|---:|---:|
| All | 35,578 | 50.0% | 47.5% | 54.1% | 45.5% |
| Passed | 12,810 | 74.6% | 72.2% | 78.9% | 73.2% |
| Failed | 22,768 | 36.1% | 33.6% | 40.2% | 29.9% |
| The target is a hidden Cylon | 18,381 | 85.4% | 81.5% | 92.4% | 84.0% |
| The target is a human | 17,188 | 12.1% | 11.1% | 13.3% | 4.3% |

| Humans' mean suspicion | Checks | Pass | The target is a hidden Cylon |
|---|---:|---:|---:|
| 0–10% | 11,840 | 13.2% | 1.7% |
| 10–20% | 2,495 | 18.4% | 10.4% |
| 20–40% | 3,097 | 23.6% | 35.8% |
| 40–60% | 2,041 | 32.7% | 70.0% |
| 60–80% | 1,284 | 52.0% | 86.8% |
| 80–95% | 3,397 | 57.9% | 89.3% |
| over 95% | 11,423 | 59.1% | 98.3% |

A human who calls it is himself 97.3% sure where the target is a Cylon. How many of the other humans had the target past 60%:

| Other humans past 60% | Checks | Pass |
|---|---:|---:|
| all | 14,439 | 59.1% |
| some | 247 | 60.3% |
| none | 1,989 | 30.2% |

(Only the checks a human called: a hidden Cylon isn't one of the readers.)

### Why it passes or fails

|  | Passed | Failed |
|---|---:|---:|
| Total strength | 12.6 | −2.0 |
| Difficulty in force | 5.6 | 6.3 |
| Margin | +6.9 | −8.3 |
| Humans in the check | 3.8 | 3.5 |

Strength put in, for minus against, per player of that part in the check:

|  | Passed | Failed | Puts cards in (all) | Strength for (all) | against (all) | Strength in hand that helps (all) |
|---|---:|---:|---:|---:|---:|---:|
| The player who called it | +5.0 | +1.2 | 46.0% | 2.6 | 0.1 | 8.2 |
| Each other human | +2.4 | +0.5 | 33.0% | 1.2 | 0.0 | 4.2 |
| The target | −1.1 | −2.2 | 42.1% | 0.3 | 2.1 | 5.0 |
| Each other hidden Cylon | +4.1 | +0.5 | 60.6% | 2.7 | 0.6 | 5.4 |
| Each revealed Cylon | −0.8 | −0.5 | 38.8% | 0.2 | 0.8 | 2.3 |
| The Cylon Leader | +0.0 | −0.1 | 31.5% | 0.3 | 0.4 | 2.2 |
| The Destiny deck | +0.2 | −2.2 | - | - | - | - |

What the other humans put in, by their own suspicion of the target:

| Own suspicion | Players | Strength for | against | Strength in hand that helps | Put in of it |
|---|---:|---:|---:|---:|---:|
| 0–10% | 29,173 | 0.0 | 0.0 | 4.4 | 1% |
| 10–20% | 8,378 | 0.0 | 0.0 | 4.3 | 1% |
| 20–40% | 9,109 | 0.1 | 0.0 | 4.4 | 2% |
| 40–60% | 4,929 | 0.8 | 0.0 | 4.4 | 19% |
| 60–80% | 2,810 | 2.5 | 0.0 | 4.2 | 61% |
| 80–95% | 7,658 | 2.7 | 0.0 | 4.1 | 67% |
| over 95% | 31,479 | 2.5 | 0.0 | 3.8 | 65% |
| certain | 747 | 2.5 | 0.0 | 3.5 | 72% |

Much depends on the other humans. One who is past 60% puts in 2.6 strength, one below 40% 0.0, though both hold about the same (3.9 and 4.4). The bots hardly help against a player they don't distrust themselves, so a call the table doesn't share fails for lack of help more than by cards against it.

| What happened | Checks | Pass |
|---|---:|---:|
| "Jury Rigged" played before it | 2,837 | 60.2% |
| "At Any Cost" played before it | 1,861 | 56.7% |
| "Scientific Research" played before it | 4,856 | 74.4% |
| "Guts and Initiative" played before it | 1,323 | 68.8% |
| "Investigative Committee" played before it | 6,358 | 62.3% |
| "Declare Emergency" played on the total | 253 | 100.0% |
| The target put strength against it | 10,534 | 41.1% |
| Another hidden Cylon put strength against it | 1,873 | 34.4% |

In 48.7% of the failed ones the humans other than the target still held enough matching strength to pass it.

| Round | 1 | 2 | 3 | 4 | 5 | 6 | 7–9 | 10+ |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Checks | 613 | 4,627 | 9,481 | 9,383 | 5,858 | 3,076 | 2,344 | 197 |
| Pass | 57.3% | 37.2% | 38.7% | 36.0% | 33.3% | 32.6% | 29.3% | 28.4% |

30.8% of all Cylons had at least one human past 95% while still hidden. A human put 16.2% of those to a vote at the "Admiral's Quarters" or the "Airlock"; 92.6% revealed themselves (before or after it) or were revealed by the end.

Of the hidden Cylons it sent to the "Brig", 89.9% revealed themselves later in the game, after 0.5 rounds on average.

The other checks on a player:

| Location | Checks | Pass | Target a hidden Cylon | Humans' mean suspicion |
|---|---:|---:|---:|---:|
| Airlock | 21 | 4.8% | 19.0% | 14.9% |
| Resistance HQ | 968 | 40.9% | 6.4% | 12.0% |

## 13. Cylon reveals

1.17 reveals a game: 94.3% by choice, 5.2% by execution, 0.4% by elimination after the Trial. 80.6% of the Cylons are revealed before the end.

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 0.80 | 0.80 | 1.47 | 1.39 | 1.29 | 1.15 |
| Earth | 0.81 | 0.81 | 1.49 | 1.41 | 1.32 | 1.17 |
| Ionian Nebula | 0.82 | 0.81 | 1.49 | 1.42 | 1.31 | 1.17 |
| New Caprica | 0.81 | 0.82 | 1.53 | 1.49 | 1.38 | 1.21 |
| **All** | 0.81 | 0.81 | 1.50 | 1.43 | 1.33 | **1.17** |

On average a reveal comes in round 4.4, 2.6 rounds after the player became a Cylon, at 4.9 distance.

### The humans' suspicion at the reveal

The mean over the humans, of the player who is revealed, right before it. "All past 60%" is the share of the reveals where every human distrusted him already, "One past 95%" where at least one was ready to accuse him.

|  | Reveals | Mean suspicion | Lowest reader | Highest reader | All past 60% | One past 95% |
|---|---:|---:|---:|---:|---:|---:|
| **All** | 233,792 | 68.4% | 64.4% | 74.3% | 61.0% | 35.2% |
| By choice | 221,517 | 69.6% | 65.7% | 75.5% | 63.1% | 36.5% |
| By execution | 12,275 | 45.9% | 41.4% | 52.7% | 24.0% | 11.8% |
| Outside the "Brig" | 147,778 | 72.0% | 67.9% | 78.2% | 68.5% | 39.5% |
| In the "Brig" or "Detention" | 86,014 | 62.2% | 58.4% | 67.5% | 48.2% | 27.8% |

| Objective | 3 players | 4 players | 5 players | 6 players | 7 players | All |
|---|---:|---:|---:|---:|---:|---:|
| Kobol | 72.3% | 63.8% | 73.9% | 67.1% | 64.8% | 68.6% |
| Earth | 72.5% | 64.1% | 74.9% | 67.9% | 66.3% | 69.4% |
| Ionian Nebula | 70.4% | 61.4% | 71.9% | 64.2% | 62.4% | 66.2% |
| New Caprica | 71.5% | 64.3% | 74.0% | 68.3% | 66.8% | 69.3% |
| **All** | 71.7% | 63.4% | 73.7% | 66.9% | 65.1% | **68.4%** |

By the reason the bot gave:

|  | Reveals | Mean suspicion | Lowest reader | Highest reader | All past 60% | One past 95% |
|---|---:|---:|---:|---:|---:|---:|
| exposed: the table suspects him too much | 122,943 | 81.0% | 77.0% | 87.1% | 83.4% | 48.5% |
| in the "Brig" with no way out of it | 32,016 | 65.5% | 61.5% | 70.8% | 51.7% | 22.1% |
| already spent a turn in the "Brig" | 27,523 | 45.8% | 41.9% | 51.5% | 26.0% | 11.0% |
| the reveal's power costs the humans enough | 18,898 | 32.6% | 28.4% | 38.6% | 2.7% | 0.2% |
| an accusation is about to send him to the "Brig" | 18,755 | 75.6% | 72.6% | 80.3% | 66.3% | 56.9% |
| executed | 12,275 | 45.9% | 41.4% | 52.7% | 24.0% | 11.8% |
| the reveal wins the game now | 1,382 | 56.3% | 51.6% | 63.3% | 41.2% | 23.2% |

By round:

|  | Reveals | Mean suspicion | Lowest reader | Highest reader | All past 60% | One past 95% |
|---|---:|---:|---:|---:|---:|---:|
| Round 1 | 2,584 | 44.0% | 36.6% | 61.4% | 25.9% | 48.8% |
| Round 2 | 18,979 | 57.8% | 53.1% | 67.1% | 43.5% | 41.4% |
| Round 3 | 53,600 | 65.8% | 62.1% | 71.6% | 56.2% | 32.0% |
| Round 4 | 63,412 | 69.4% | 65.6% | 74.8% | 62.9% | 32.7% |
| Round 5 | 45,024 | 70.8% | 66.9% | 76.3% | 65.1% | 35.2% |
| Round 6 | 24,861 | 72.2% | 68.1% | 77.5% | 67.0% | 37.9% |
| Round 7–9 | 22,299 | 73.5% | 69.5% | 78.2% | 69.6% | 38.9% |
| Round 10+ | 3,033 | 75.3% | 71.4% | 79.4% | 73.2% | 43.4% |

| Mean suspicion at the reveal | 0–10% | 10–20% | 20–40% | 40–60% | 60–80% | 80–95% | over 95% | certain |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Share of the reveals | 3.6% | 4.5% | 11.7% | 13.5% | 23.8% | 16.5% | 26.3% | 0.0% |

He was the top suspect of 84.1% of the humans, and of all of them in 81.4% of the reveals.

### Which card, and the titles

| Loyalty Card | Reveals | Share |
|---|---:|---:|
| Damage Galactica | 37,617 | 16.0% |
| Send to the "Brig" | 35,202 | 15.0% |
| Reduce Morale | 33,369 | 14.2% |
| Place a Centurion | 32,323 | 13.8% |
| Send to "Sickbay" | 32,241 | 13.7% |
| Decrease the Jump Track | 32,186 | 13.7% |
| Draw Treachery Cards | 31,880 | 13.6% |

At the reveal he was the President in 19.6%, the Admiral in 18.2% and the CAG in 20.9% of the cases.

## 14. More

### Titles

Who holds a title at the start of a turn, over the turns where at least one Cylon is hidden. The hidden Cylons are 24.2% of the players who could hold one in those turns.

| Title | a human | a hidden Cylon | nobody or another |
|---|---:|---:|---:|
| President | 73.4% | 26.6% | 0.0% |
| Admiral | 72.8% | 27.2% | 0.0% |
| CAG | 70.2% | 29.8% | 0.0% |

### The "Brig"

3.09 times a game a player is sent to the "Brig" (or New Caprica's "Detention"): 2.54 a human, 0.49 a hidden Cylon. A human spends 13.5% of the game there, a hidden Cylon 8.8%.

| Sent by | Per game | a human | a hidden Cylon | a Cylon Leader |
|---|---:|---:|---:|---:|
| a second Mutiny Card in hand | 1.99 | 1.74 | 0.21 | 0.042 |
| the option chosen of a Crisis Card | 0.32 | 0.25 | 0.059 | 0.011 |
| "Sleeper Agent" of "Boomer", in the Sleeper Agent phase | 0.29 | 0.19 | 0.10 | 0.000 |
| a skill check's result ("Admiral's Quarters" included) | 0.25 | 0.17 | 0.082 | 0.003 |
| a revealed Cylon's power | 0.10 | 0.099 | 0.005 | 0.000 |
| a Mutiny Card | 0.060 | 0.040 | 0.020 | 0.000 |
| an ally | 0.031 | 0.025 | 0.006 | 0.001 |
| a Quorum Card | 0.017 | 0.017 | 0.000 | 0.000 |
| "Arrest Order" | 0.012 | 0.005 | 0.007 | 0.000 |
| other | 0.005 | 0.005 | 0.000 | 0.000 |

### Executions

| Executed by | Per 100 games | a human | a hidden Cylon |
|---|---:|---:|---:|
| a trauma disaster | 17.0 | 14.7 | 2.3 |
| "Emotionally Fragile" of "Dee" | 12.4 | 11.0 | 1.4 |
| a Crisis Card | 11.0 | 9.6 | 1.4 |
| left on New Caprica | 4.0 | 3.5 | 0.5 |
| a Super Crisis Card | 2.1 | 1.8 | 0.3 |
| the Crossroads phase | 1.3 | 1.2 | 0.1 |
| "Resistance HQ" | 0.2 | 0.2 | 0.0 |
| "Discharge of a Firearm" | 0.1 | 0.1 | 0.0 |
| "Execute Prisoner" | 0.0 | 0.0 | 0.0 |
| an ally | 0.0 | 0.0 | 0.0 |

### Jumps

3.63 jumps a game: 44.0% at the end of the Jump Preparation track, 53.4% early from "FTL Control" (which cost 2.23 population a game), 2.6% by "Blind Jump".

| Admiral who chose | Destinations | Mean distance |
|---|---:|---:|
| a human | 609,590 | 1.86 |
| a hidden Cylon | 96,880 | 1.86 |

| Destination | Per game |
|---|---:|
| Tylium Planet | 0.56 |
| Remote Planet | 0.44 |
| Deep Space | 0.30 |
| Barren Planet | 0.29 |
| Asteroid Field | 0.26 |
| Cylon Refinery | 0.19 |
| Ragnar Anchorage | 0.18 |
| A Civilian Convoy | 0.17 |
| Binary Star | 0.17 |
| Icy Moon | 0.17 |
| Gas Giant | 0.15 |
| Cylon Raiders | 0.13 |
| Gas Cloud | 0.11 |
| Radioactive Cloud | 0.11 |
| Algae Planet | 0.10 |
| Desolate Moon | 0.09 |
| Cylon Ambush | 0.08 |
| Dying Star | 0.07 |
| Derelict Basestar | 0.04 |
| Lion's Head Nebula | 0.02 |

### The options of the Crisis Cards

A Crisis Card with two options goes by the current player, the Admiral or the President. Where one of the two is a skill check, how often it was taken. The humans avoid it on purpose: their policy takes the option without the check unless that one costs about 2 resources or more, because a check also costs the table about 4 Skill Cards (`agents/bots.md`, "Policies").

| Card | Chosen by a human | took the check | Chosen by a hidden Cylon | took the check |
|---|---:|---:|---:|---:|
| **All 45 cards** | 1,174,959 | 16.7% | 168,224 | 53.8% |
| Network Computers | 31,956 | 35% | 4,531 | 36% |
| One Last Cocktail | 31,460 | 12% | 4,873 | 66% |
| Raptor Malfunction | 31,027 | 4% | 4,681 | 62% |
| Forced Water Mining | 30,732 | 13% | 4,698 | 56% |
| Crippled Raider | 30,704 | 5% | 4,502 | 38% |
| Informing the Public | 30,702 | 14% | 4,545 | 63% |
| Mysterious Message | 30,692 | 7% | 4,621 | 68% |
| Hera Rescued | 30,689 | 7% | 4,663 | 63% |
| The Black Market | 30,660 | 8% | 4,643 | 52% |
| Send Survey Team | 30,647 | 10% | 4,556 | 29% |
| Admiral Grilled | 30,633 | 19% | 4,628 | 36% |
| Water Sabotaged | 30,575 | 8% | 4,637 | 65% |
| Religious Turmoil | 30,537 | 17% | 4,576 | 50% |
| Unsettling Stories | 30,533 | 20% | 4,580 | 27% |
| Bomb Threat | 30,330 | 13% | 4,379 | 68% |
| Consult the Prisoner | 30,288 | 4% | 4,615 | 81% |
| Code Blue | 30,254 | 3% | 4,464 | 52% |
| A Traitor Accused | 30,107 | 4% | 4,433 | 79% |
| The Passage | 30,104 | 4% | 4,491 | 36% |
| Colonial Day | 30,060 | 10% | 4,506 | 65% |
| Earth in Ruins | 30,033 | 38% | 4,581 | 56% |
| Familiar Face | 29,860 | 7% | 4,426 | 43% |
| Keep Tabs on Visitor | 29,849 | 5% | 4,543 | 62% |
| Analyze Enemy Fighter | 29,805 | 7% | 4,503 | 67% |
| Scouting for Water | 29,662 | 13% | 4,567 | 54% |
| Secret Meetings | 29,469 | 98% | 4,288 | 11% |
| Cylon Genocide | 29,278 | 5% | 4,499 | 22% |
| Galactica Falling Apart | 29,232 | 7% | 4,396 | 58% |
| Scouting for Fuel | 29,145 | 4% | 4,232 | 68% |
| A Desperate Pact | 29,025 | 32% | 4,707 | 59% |

The cards where a hidden Cylon chooses most unlike a human (at least 50 choices of each), with the share that took the top option:

| Card | Top option: humans | hidden Cylons | Difference (points) | The check is |
|---|---:|---:|---:|---|
| Hiding Underground | 99.1% | 4.1% | −95 | the top one |
| Secret Meetings | 98.5% | 10.8% | −88 | the top one |
| Consult the Prisoner | 4.1% | 80.6% | +77 | the top one |
| Brutal Treatment | 87.4% | 11.7% | −76 | the top one |
| Training a Rookie | 99.9% | 24.5% | −75 | none |
| A Traitor Accused | 3.6% | 78.5% | +75 | the top one |
| Set a Trap | 3.4% | 73.9% | +70 | the top one |
| An Ambitious Operation | 0.7% | 65.0% | +64 | none |
| Scouting for Fuel | 4.5% | 68.2% | +64 | the top one |
| Reunite the Fleet | 3.7% | 67.1% | +63 | the top one |
| Mysterious Message | 6.7% | 68.1% | +61 | the top one |
| Analyze Enemy Fighter | 6.5% | 66.7% | +60 | the top one |
| Fulfiller of Prophecy | 4.5% | 63.8% | +59 | the top one |
| Raptor Malfunction | 4.3% | 62.3% | +58 | the top one |
| Détente | 98.9% | 41.1% | −58 | none |

### Super Crisis Cards

0.67 a game: "Fleet Mobilization" 0.083, "Inbound Nukes" 0.083, "Fire All Missiles" 0.083, "Cylon Intruders" 0.077, "The Farm" 0.076, "Demand Peace" Manifesto 0.069, "Bomb on Colonial 1" 0.068, "Fighting Blind" 0.068, "Psychological Warfare" 0.060.

### What belongs to one objective

**Earth.** 1.95 Mission Cards are resolved a game, 43.3% of them passed.

| Mission | Resolved | Passed |
|---|---:|---:|
| The Search for Home | 12,863 | 50.9% |
| Digging Up the Past | 12,549 | 50.1% |
| Rescue Hera | 12,148 | 48.5% |
| Cylon Civil War | 12,072 | 8.7% |
| Needs of the People | 12,063 | 47.9% |
| The Red Stripes | 11,971 | 43.3% |
| Attack on the Colony | 11,909 | 34.1% |
| Destroy the Hub | 11,866 | 62.4% |

**Ionian Nebula.** The Crossroads phase is reached in 46.2% of the games; 0.25 players a game are eliminated there. Per 100 games, trauma disasters execute 58.6 humans and 9.3 hidden Cylons, the Crossroads phase 4.7 and 0.6. The phase itself takes 0.73 resources a game.

**New Caprica.** The fleet settles on New Caprica in 66.8% of the games, and Galactica returns in 77.9% of those; the humans win 11.1% of the games that get there. The occupation forces take 0.39 resources in such a game, the ships and players left behind 0.72. 20.8 humans per 100 such games are left behind and executed.
