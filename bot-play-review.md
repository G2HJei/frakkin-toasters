# Bot play review: action cards, interrupt cards and abilities

What the bots do today with every card and ability they may choose to play, and what drives the choice. For you to
correct: write the rule you want in the last column, strike what is wrong, and leave a row empty to keep it as it is.

**Decided by**

- **board**: weighs the position (resources, ships, odds, suspicion).
- **fixed**: a constant, the same whatever the board. The row says what it ignores.
- **none**: no policy. The bot passes, or answers at random.
- **bug**: a policy exists, but doesn't work as written.

**Human** and **Hidden Cylon** are how often the card was played when a bot could have played it: "Steady" bots, 1,000
games, 3 to 7 players, the four objectives by turns (2026-12-24, `a1072858`). A card held for three turns counts as
three chances or more, so a low share isn't "never". "-" means it never came up.

**The policies** are the classes in `core/.../bot/policy/`, asked in a fixed order; the first with an answer decides,
and
`DefaultPolicy` (pass, or random without a pass) takes what none answers. Each section names its own.

## 1. Look at these first

| #  | Finding                                                                                                                                                                                                                                                                                                                                                                                                                                                                             | Your call                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                     |
|----|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 1  | **"Secret Destiny" is never used** (<1% of 6779). `AbilityPolicy` compares a change with a whole position value. Corrected in a scratch copy, it was used 12% of the time.                                                                                                                                                                                                                                                                                                          | Correct this.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 |
| 2  | **"Choose a Different Path", "Send a Message" and "Make a Deal" miss their values.** The lookup by event name fails on names with a lone "A" (`ActionValues.byName`). The first is answered at random, the other two count as an unknown action (0.05). Their values need a look before the lookup is fixed: "Send a Message" counts as good for the humans although it damages Galactica, and "Choose a Different Path" is weighed as a new Crisis Card, not as 5 discarded cards. | Correct the lookup and review and fix the good/bad evaluations.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |
| 3  | **Accusations are no better than chance.** At the "Admiral's Quarters" human bots hit a Cylon 133 times in 501 (27%). A random unrevealed player is a Cylon as often (27%). They accuse from 65% suspicion, so the suspicion is far too sure of itself.                                                                                                                                                                                                                             | Increase the suspicion threshold by 5% steps and measure in 1000 games of each player count to see when to stop                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |
| 4  | **"Discharge of a Firearm" kills humans**: 64 of the 65 characters human bots executed with it were human. Its value is fixed and its target random.                                                                                                                                                                                                                                                                                                                                | Use the suspicion metric to decide whether to use the ability. Humans should try to execute unrevealed cylons and unrevealed cylon should try to execute a human.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                             |
| 5  | **The President hoards Quorum Cards.** Drawing one is worth 0.55, playing even the best one 0.35, so drawing wins: 976 draws against 279 plays in 1,000 games ("Popular Influence" and "Skilled Politician" included).                                                                                                                                                                                                                                                              | Increase the chance to play a quorum card based on how beneifical each card's effect is. For example getting somebody out of brig card, when there is nobody or a suspected cylon in the brig makes no sense for a human presidant. Trying to get a resource that is low is more beneficial than when its abundant. Morale is more important i ionian nebula and new caprica games, fuel in earth games.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                      |
| 6  | **Nobody moves to a damaged location to repair it.** A damaged location counts 0 as a destination, with "Repair" in hand too.                                                                                                                                                                                                                                                                                                                                                       | Humans with repair should value higher a location that is damaged that they can repair. A little less valuable if they have to discard a card to move there. Also more valuable the more locations are damaged.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |
| 7  | **Once-per-game actions cost nothing to use.** A triggered one costs 1.2 before the Sleeper Agent phase and 0.2 after it. An "Action:" one (but "Attorney") has no such cost and gets the bonus for actions without a card.                                                                                                                                                                                                                                                         | Judge the cost by each once-per-game action/ability and make it more likely to play toward the end of the game and less likely toward the start.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                              |
| 8  | **Targets are random on most fixed cards.** Every target of a title card, "Presidential Pardon", "Release Cylon Mugshots" or an "Action:" ability scores the same, so the noise picks one. Two actions of the same value have the same problem: the one with more targets wins ("Treatment" crowds out "Quarantine").                                                                                                                                                               | Review each targetting card individually and create a separate logic for each of it weighing its value on how beneficial would be for the team the bot is in.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 |
| 9  | **Cylons never put "Bait" or "Dradis Contact" into a check**: they skip cards of strength 0, whatever their ability does.                                                                                                                                                                                                                                                                                                                                                           | Dradis contact should be played by cylon bots when there already are raiders in galactica space or next to behind and they hold no other more hurting card to play. It should not be played when the fleet is about to jump (during the crisis step with advance jump prep crisis drawn). It should be more preferred to play when there are civilian ships in front of galactica.                        Humans should prefer to play it when galactica space is empty of cylon raiders to delay the pursuit or when at any cost is in effect (applies for all 0 cards). humans should not play it when there are civilians 8n front of galactica. Bait should be played by humans when there are many raiders but no civilians on the board to draw them to the civ instead of attacking galactica. It should not be played by humans when there are raiders behind galactica. For cylons its the opposite. |
| 10 | **A hidden Cylon President plays the good Quorum Cards**: "Inspirational Speech" 40% of 149, a human President 2% of 2311. All Quorum Cards are on the list of neutral actions he prefers.                                                                                                                                                                                                                                                                                          | Review quorum cards and decide which are actually neutral (by their effect) or conditionally neutral (only sometimes). Play them accordingly by cylon presidents. Human presidents should prefer to play them if the effect of the card is beneficial enough.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 |
| 11 | **A Cylon Leader on the Cylons' side never uses his "Action:" abilities**: all count as help for the humans, "Primacy" and "Don't Trust Anyone" too. On the humans' side he uses them.                                                                                                                                                                                                                                                                                              | Make cylon leaders use their abilities if it helps their motive. Jusge each motive individually.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                              |

## 2. What every decision shares

All values are in one unit: **1 = one resource lost while it stands at 8**. The same loss counts more the lower the
resource, and 40 more when it ends the game.

| Knob                             | Now                                                                                                                                                                                                                                                                                            | Your value |
|----------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|------------|
| Position                         | jump track space 1, distance 1.5 (more near the end), Galactica location 1.25 for the first, rising to 3.25 for the fifth, raider 0.4, heavy raider 0.8, basestar 2.5, centurion 1, viper 0.5, raptor 0.4, nuke 1.5, a human in the "Brig" 1.5, in "Sickbay" 0.5, executed 2, a Skill Card 0.5 |            |
| Cost of playing a card           | 0.15 for strength 0 to 0.27 for strength 5, down to 30% of that at the final jump                                                                                                                                                                                                              |            |
| Free cards                       | A card the hand limit would take counts 0, the next draw included: with 5 to draw and a limit of 10, every card past the fifth is free                                                                                                                                                         |            |
| Action without a card            | 0.25 more than letting the action go. Actions that spend a card don't get it, so a card has to beat a free action by 0.25                                                                                                                                                                      |            |
| Action he moved for              | 0.3 more, 0.6 after paying a card for the move                                                                                                                                                                                                                                                 |            |
| Interrupt cards                  | played when worth 1.2 times the card, "Declare Emergency" 2 times                                                                                                                                                                                                                              |            |
| Once-per-game trigger            | costs 1.2 before the Sleeper Agent phase, 0.2 after it                                                                                                                                                                                                                                         |            |
| Hidden Cylon, actions            | a neutral action where one is listed: draws, looks, Quorum and Mutiny Cards, "Launch Scout", "Consolidate Power", "Popular Influence". Otherwise the answer about half as good as the best                                                                                                     |            |
| Hidden Cylon, optional abilities | with one use and a pass, a coin flip                                                                                                                                                                                                                                                           |            |
| Hidden Cylon, interrupt cards    | only against the humans, when it costs them 6 or more: once in 2,859 chances                                                                                                                                                                                                                   |            |
| Rolls bots aren't asked about    | "Strategic Planning", "Calculations", "ECO Officer" and "Hotshot" are passed for them on raider attacks, attacks on raiders, Cylon Fleet placement, "Launch Scout", "Main Batteries", "Pegasus CIC" and "Basestar Bridge"                                                                      |            |

## 3. Skill Cards: "Action:" and "Movement:"

`TurnPolicy`, with the values of `ActionValues`. "− card" is the cost of playing the card. A revealed Cylon plays none
of these.

| Card                          | Decided by | What drives it now                                                                                                                                                                                                                          | Human        | Hidden Cylon | Your rule |
|-------------------------------|------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|--------------|--------------|-----------|
| Executive Order               | board      | Twice the best action at the target's location (0.3 at least), by trust in him: nothing at 50% suspicion, against at more. 10% more per civilian ship in space for one at "Communications" or "Command". Ignores a move he could make first | 31% of 14207 | <1% of 2305  |           |
| State of Emergency            | fixed      | 0.2 per player − 1 food − card. Ignores what each would do, and who is a Cylon                                                                                                                                                              | <1% of 2103  | 0% of 302    |           |
| Consolidate Power             | fixed      | 0.6 − card                                                                                                                                                                                                                                  | 8% of 12732  | 27% of 1705  |           |
| Popular Influence             | fixed      | 0.6 − card. The President gets the card of the higher fixed worth (section 6); the other is played or discarded at random                                                                                                                   | 7% of 3012   | 17% of 418   | play the better one if possiblem otherwise give to president (if human bot) or discard it (if cylon bot). Evaluate the card worth per card type not random.          |
| Negotiation                   | fixed      | 0.3 − 0.75 for the basestar − card: always negative. Ignores the ships it stops                                                                                                                                                             | 0% of 1579   | 0% of 276    |           |
| Preventive Policy (Movement)  | board      | Half the worth of a point of the resource − card, so the lowest one. Ignores whether a loss is coming                                                                                                                                       | 59% of 2619  | 11% of 631   |           |
| Launch Scout                  | board      | 6 in 8 of a look (0.3, more while the next jump draws a Destination Card) − 2 in 8 of a raptor − card                                                                                                                                       | 1% of 19007  | 49% of 2084  |           |
| Scouting for Fuel             | board      | 5 in 8 of a fuel at its worth now − 3 in 8 of a raptor − card                                                                                                                                                                               | 20% of 1854  | <1% of 277   |           |
| Critical Situation (Movement) | board      | The best action where he stands − 0.6 − card, against moving                                                                                                                                                                                | 18% of 4129  | 1% of 792    |           |
| Unorthodox Plan               | board      | The best action at that location − card. A damaged location counts 0, though the card works there                                                                                                                                           | 24% of 3327  | <1% of 524   |           |
| Maximum Firepower             | board      | 4 times his best attack in his area − card. Replaces his plain attack. Ignores that there may be fewer targets                                                                                                                              | 69% of 844   | 21% of 14    |           |
| Full Throttle (either)        | board      | What his fighter brings to the area and leaves behind, and his best attack there − card. Replaces his plain attack                                                                                                                          | 59% of 665   | 56% of 16    |           |
| Combat Veteran                | board      | Twice the first activation − card. The card gives 3                                                                                                                                                                                         | 9% of 2965   | <1% of 249   |           |
| Launch Reserves               | board      | 0.15 and the shield it brings, per viper, where vipers are needed; −0.15 each otherwise − card. Ignores that each viper is activated                                                                                                        | 1% of 880    | 0% of 33     |           |
| Repair                        | board      | The damaged location (1.25 to 3.25, one of Pegasus' as Galactica's), or 0.5 per viper − card. Nothing makes him go there (finding 6)                                                                                                        | 5% of 471    | 0% of 7      |           |
| Build Nuke                    | fixed      | 1.05 − card. Ignores the nukes left and the Cylon ships in space                                                                                                                                                                            | 23% of 694   | 0% of 128    |           |
| Raptor Specialist             | fixed      | 0.4 − card. Assault raptor or raptor back: at random                                                                                                                                                                                        | 5% of 1822   | 0% of 272    |           |
| Test the Limits               | board      | A jump space − half a Galactica location (the roll damages it 5 times in 8) − card                                                                                                                                                          | 3% of 619    | 1% of 81     |           |

## 4. Interrupt cards

`InterruptPolicy`. It plays the one card worth most over its cost.

| Card               | Decided by | What drives it now                                                                                                                                                                                                    | Human        | Hidden Cylon | Your rule |
|--------------------|------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|--------------|--------------|-----------|
| Strategic Planning | board      | What +2 adds to the expected result, each result at its measured worth. Rolls not measured: a raider hit 0.4, heavy raider 0.8, basestar 0.9, fighter 0.5, Galactica 1 a step. "FTL Control": the population it saves | 68% of 8033  | 0% of 2127   |           |
| Calculations       | board      | What it changes the rolled result to, exactly, by the same worths                                                                                                                                                     | 49% of 829   | <1% of 156   |           |
| Evasive Maneuvers  | board      | After a hit: the steps the reroll at −2 is expected to save, at 0.75 each. Any piloted viper, his or another's. Never after a miss                                                                                    | 100% of 1415 | 0% of 138    |           |
| Run Interference   | board      | 0.25 per raider in his viper's area, half more with a civilian ship there                                                                                                                                             | 99% of 224   | 0% of 5      |           |
| Best of the Best   | board      | The raiders the roll destroys beyond his attack's one, more when the battle goes badly                                                                                                                                | 40% of 209   | 0% of 26     |           |
| Major Victory      | board      | Half a morale at its worth now                                                                                                                                                                                        | 100% of 218  | 0% of 1      |           |
| Declare Emergency  | board      | The better result at 2 less difficulty, or the fail "Iron Will" then prevents. Has to be worth twice the card                                                                                                         | 81% of 926   | 0% of 148    |           |
| Change of Plans    | board      | Only where the pass is worth 0.5 or less; on the "Brig" only for a prisoner he suspects                                                                                                                               | 62% of 682   | 0% of 177    |           |
| Political Prowess  | board      | The result his side wants against the expected one, by trust in the player checked                                                                                                                                    | 95% of 320   | 0% of 81     |           |

## 5. Skill checks

`SkillCheckPolicy`, with the gains of `CheckAbilities`.

### Cards before a check

A human plays a card when its gain beats its cost and what its strength would add in the check instead. One of each,
and one Reckless or "Restore Order" card at most. A Reckless card costs 0.5 more. A hidden Cylon plays only "Jury
Rigged" and "At Any Cost", to send a player he takes for human to the "Brig" or the "Airlock".

| Card                           | Decided by | What drives it now                                                                | Human       | Hidden Cylon | Your rule |
|--------------------------------|------------|-----------------------------------------------------------------------------------|-------------|--------------|-----------|
| Investigative Committee        | board      | The sabotage it prevents: no Cylon puts a card against the check in sight         | 41% of 8454 | 0% of 2269   |           |
| Scientific Research            | board      | The odds with Engineering counting, his own share included                        | 85% of 3370 | 0% of 1242   |           |
| At Any Cost (Reckless)         | board      | The odds with Treachery counting, all of his own included                         | 3% of 7217  | 2% of 1188   |           |
| Jury Rigged (Reckless)         | board      | The odds at 4 less difficulty                                                     | 15% of 2436 | 6% of 418    |           |
| Guts and Initiative (Reckless) | board      | The odds without the Destiny cards                                                | 15% of 3710 | 0% of 743    |           |
| Support the People (Reckless)  | board      | 0.6 per trusted human with 4 cards or less, less for suspects                     | 25% of 3025 | 0% of 772    |           |
| Restore Order                  | board      | 0.4 for each player, by his suspicion. Ignores the humans' own abilities it stops | 67% of 2552 | 0% of 777    |           |
| A Second Chance                | board      | The odds of 4 over the difficulty × 0.6, for a trusted current player             | 20% of 1736 | 0% of 506    |           |

### Cards of strength 0 put in for their ability

Cards with strength go in by the check's odds against their cost, and aren't listed. Cylons put in no card of
strength 0.
"Exploit a Weakness", "A Better Machine", "Personal Vices" and "Violent Outbursts" (3 to 5) go in for their strength
too:
nobody weighs what their ability does.

| Card              | Decided by | What drives it now                                                          | Human       | Hidden Cylon | Your rule |
|-------------------|------------|-----------------------------------------------------------------------------|-------------|--------------|-----------|
| Iron Will         | board      | The fail it prevents within 4, against the morale lost at 0 or less         | 20% of 5335 | 0% of 1326   |           |
| All Hands on Deck | board      | His own strength 0 cards in the check as 1 each. Ignores the others'        | 35% of 2798 | 0% of 714    |           |
| Trust Instincts   | board      | Two more Destiny cards at their average                                     | 24% of 5366 | 0% of 1144   |           |
| Establish Network | board      | His own Engineering strength in the check again. Ignores the others'        | 23% of 3996 | 0% of 1411   |           |
| Install Upgrades  | board      | 0.3 per card drawn, by trust in the current player                          | 61% of 823  | 0% of 389    |           |
| Protect the Fleet | board      | 0.4 where vipers have work, else 0.1, with 3 Piloting strength in, by trust | 23% of 1914 | 0% of 278    |           |
| Quick Thinking    | fixed      | 0.15 by trust in the current player                                         | 43% of 3218 | 0% of 1182   |           |
| Red Tape          | none       | Left out on purpose: "costs the humans as often as it helps"                | 0% of 5531  | 0% of 1013   |           |
| Dogfight          | none       | Left out on purpose, as "Red Tape"                                          | 0% of 1861  | 0% of 222    |           |
| Force Their Hand  | none       | Left out on purpose, as "Red Tape"                                          | 0% of 4033  | 0% of 706    |           |
| Bait              | none       | Never put in, nor by a revealed Cylon (0% of 3126)                          | 0% of 13236 | 0% of 1543   |           |
| Dradis Contact    | none       | Never put in, nor by a revealed Cylon (0% of 3151)                          | 0% of 12542 | 0% of 1530   |           |

Once such an ability resolves, the choice it asks for reads the board: the card "Dogfight" and "Quick Thinking" take
out, the card "Force Their Hand" puts in or the Mutiny Card instead, and the human who draws "Exploit a Weakness"'s
Mutiny Card. The order several abilities resolve in is random.

## 6. Quorum Cards

`TurnPolicy`, with the constants of `CardValues.quorum`; the last two rows are `AccusePolicy`'s. Each card's worth is a
constant, less 0.15 for keeping it, and none gets the 0.25 of an action without a card. Drawing a
Quorum Card is worth 0.55. "At random" means every target scores the same.

| Card                          | Decided by | Worth | Ignores                                                                | Human       | Hidden Cylon | Your rule |
|-------------------------------|------------|-------|------------------------------------------------------------------------|-------------|--------------|-----------|
| Inspirational Speech          | fixed      | 0.35  | the morale                                                             | 2% of 2311  | 40% of 149   |           |
| Eulogy                        | fixed      | 0.35  | the morale                                                             | 2% of 113   | 29% of 7     |           |
| Food Rationing                | fixed      | 0.25  | the food                                                               | <1% of 1103 | 28% of 68    |           |
| Enact Production Quotas       | fixed      | 0.15  | food and morale                                                        | 2% of 491   | 21% of 39    |           |
| Establish Dogsville           | fixed      | 0.05  | population and morale                                                  | 1% of 804   | 0% of 77     |           |
| Unsavory Connections          | fixed      | 0.05  | the resources: which one it gains is random                            | 2% of 606   | 9% of 35     |           |
| Authorization of Brutal Force | fixed      | 0.35  | the ships: raiders, a heavy raider or a centurion at random            | <1% of 883  | 33% of 60    |           |
| Civilian Self Defense         | fixed      | 0.15  | the ships and their cargo, target at random                            | 2% of 306   | 12% of 32    |           |
| Resources for Galactica       | fixed      | 0.25  | the damage: what it repairs is random                                  | 2% of 624   | 21% of 47    |           |
| Accept Prophecy               | fixed      | 0.15  |                                                                        | <1% of 1007 | 17% of 81    |           |
| Consult the Oracle            | fixed      | 0.15  | the deck, and the 2 Destiny cards discarded are random                 | <1% of 763  | 15% of 48    |           |
| Release Cylon Mugshots        | fixed      | 0.25  | the suspicion, target at random                                        | 2% of 508   | 31% of 42    |           |
| Assign Vice President         | fixed      | 0.35  | the suspicion, holder at random                                        | 1% of 642   | 46% of 26    |           |
| Assign Mission Specialist     | fixed      | 0.35  | the suspicion, holder at random                                        | <1% of 608  | 38% of 48    |           |
| Assign Arbitrator             | fixed      | 0.35  | the suspicion, holder at random                                        | <1% of 553  | 52% of 21    |           |
| ... used by its holder        | none       |       | always passed                                                          | 0% of 13    | -            |           |
| Assign Chief of Staff         | fixed      | 0.35  | the suspicion, holder at random                                        | 3% of 465   | 43% of 21    |           |
| ... used by its holder        | none       |       | always passed                                                          | 0% of 54    | 0% of 20     |           |
| Probation                     | fixed      | 0.05  | the suspicion, holder at random                                        | 1% of 658   | 0% of 43     |           |
| ... used by the President     | none       |       | always passed                                                          | 0% of 34    | -            |           |
| Presidential Order            | fixed      | 0.05  | who holds the titles, target at random                                 | 4% of 532   | 4% of 69     |           |
| Presidential Pardon           | fixed      | −0.05 | who is in the "Brig"                                                   | <1% of 372  | 0% of 37     |           |
| Encourage Mutiny              | fixed      | −0.05 | the Admiral, target at random                                          | <1% of 360  | 0% of 49     |           |
| Resignation                   | fixed      | −0.45 | who becomes President, by trust once played                            | 2% of 732   | 3% of 88     |           |
| Arrest Order                  | board      |       | the most suspect player past 65%, first of all his actions (finding 3) | 5% of 1034  | 4% of 100    |           |
| Execute Prisoner              | board      |       | only a player he knows to be a Cylon                                   | <1% of 343  | 0% of 23     |           |

## 7. Mutiny Cards

`TurnPolicy`, with the constants of `CardValues.mutinyHarm`. Playing one is worth 0.6 (it frees him from the "Brig" the
next one brings) less a fixed harm. None looks at the board
or at whether he already holds as many as he may, and where a card has a target it is random. A revealed Cylon holds
none.

| Card                 | Decided by | Worth                                                             | Human       | Hidden Cylon | Your rule |
|----------------------|------------|-------------------------------------------------------------------|-------------|--------------|-----------|
| Weapons Armed        | fixed      | 0.9, whatever the basestars launch                                | 22% of 765  | 9% of 91     |           |
| Send a Message       | bug        | 0.05 (finding 2; written as 0.9, without the damage to Galactica) | <1% of 1408 | 4% of 113    |           |
| The Strong Survive   | fixed      | 0.6, a civilian ship for a jump space                             | 12% of 1066 | 20% of 79    |           |
| Scavenging for Parts | fixed      | 0.6, without the damage to Galactica                              | 14% of 661  | 28% of 67    |           |
| Make a Deal          | bug        | 0.05 (finding 2; written as 0.4)                                  | 1% of 673   | 5% of 58     |           |
| Set the Agenda       | fixed      | 0.4. The cards it leaves the President are random                 | 7% of 680   | 57% of 47    |           |
| Selfish Act          | fixed      | 0.4                                                               | 5% of 1012  | 35% of 57    |           |
| Panic                | fixed      | 0.4                                                               | 6% of 812   | 51% of 35    |           |
| Betrayal of Trust    | fixed      | 0.4                                                               | 4% of 957   | 42% of 74    |           |
| Assume Command       | fixed      | 0.2, whoever is Admiral                                           | <1% of 273  | 41% of 34    |           |
| Impeachment          | fixed      | 0.2, whoever is President                                         | <1% of 464  | 26% of 38    |           |
| Blackmail            | fixed      | 0.2                                                               | 2% of 442   | 30% of 33    |           |
| Ruined Reputation    | fixed      | 0.2, target at random                                             | 2% of 1159  | 39% of 72    |           |
| Violent Protest      | fixed      | 0.2                                                               | 2% of 711   | 33% of 51    |           |
| Unauthorized Usage   | fixed      | 0.2, whatever the nuke hits                                       | 3% of 313   | 26% of 39    |           |
| Armed Resistance     | fixed      | 0                                                                 | 1% of 713   | 4% of 71     |           |
| Peaceful Resistance  | fixed      | 0                                                                 | <1% of 750  | 5% of 94     |           |
| Controversial Speech | fixed      | 0                                                                 | 1% of 577   | 3% of 73     |           |
| Necessary Risk       | fixed      | 0, whatever the food                                              | 2% of 627   | 9% of 75     |           |
| Feed the People      | fixed      | −0.4, whatever the food                                           | 2% of 438   | 0% of 106    |           |
| Bait and Switch      | fixed      | −0.4                                                              | 1% of 583   | 0% of 107    |           |
| Clipped Wings        | fixed      | −0.4                                                              | <1% of 435  | 0% of 61     |           |

## 8. Character abilities

### "Action:"

`TurnPolicy`, with `ActionValues`. Except "Attorney", each is worth 0.55 whatever the board: a flat 0.3, and 0.25 for
spending no card. The use is taken as
soon as nothing else is worth more, with a random target or choice. ◆ is once per game. A Cylon Leader's column counts
his uses on either side (finding 11).

| Ability                  | Character     | What it ignores, and what is random                                                                                 | Human       | Hidden Cylon | Your rule |
|--------------------------|---------------|---------------------------------------------------------------------------------------------------------------------|-------------|--------------|-----------|
| ◆ Discharge of a Firearm | Cally         | Who dies: 64 of 65 were human. She even moves to others for it                                                      | 6% of 861   | 0% of 87     |           |
| ◆ Coup                   | Gaeta         | Who is Admiral, and that it leaves the "Brig"                                                                       | 9% of 198   | 0% of 16     |           |
| ◆ Declare Martial Law    | Saul Tigh     | Who is Admiral and who President                                                                                    | 7% of 810   | 2% of 116    |           |
| ◆ Cylon Detector         | Baltar        | The suspicion, target at random                                                                                     | 3% of 763   | 0% of 174    |           |
| Cult Leader              | Baltar (alt.) | Whether to give or take a miracle token, and whose: random. He moves to others for it                               | 7% of 1032  | 2% of 111    |           |
| ◆ Broadcast              | Baltar (alt.) | The resources: random                                                                                               | 0% of 13    | -            |           |
| ◆ Blind Jump             | Cain          | The distance, the 2 civilian ships lost and the Cylon ships it escapes                                              | 14% of 488  | 1% of 97     |           |
| ◆ Skilled Politician     | Roslin        | Which of the 4 cards she plays is random                                                                            | 6% of 915   | 0% of 119    |           |
| ◆ CAG                    | Apollo        | The ships to attack                                                                                                 | -           | -            |           |
| ◆ Sacrifice              | Kat           | The ships, chosen at random                                                                                         | -           | -            |           |
| ◆ Organized              | Hoshi         | The 3 locations are random. Their actions read the board                                                            | 7% of 590   | 3% of 103    |           |
| Star Player              | Anders        | His hand: cards and color are random                                                                                | 0% of 10    | -            |           |
| Treatment                | Cottle        | Who gets the 2 cards, and which 2: random                                                                           | 8% of 2255  | <1% of 310   |           |
| ◆ Quarantine             | Cottle        | Ties with "Treatment", which nearly always wins. The ship is random                                                 | <1% of 1882 | 0% of 288    |           |
| ◆ Unconventional Tactics | Zarek         | The population, and the resource gained is random                                                                   | 9% of 574   | 0% of 140    |           |
| ◆ Abuse Power            | Zarek (alt.)  | The Mutiny Card is random                                                                                           | 6% of 799   | 0% of 117    |           |
| ◆ Influential            | Tory Foster   | The order she leaves the Quorum Cards in is random                                                                  | 3% of 913   | 0% of 114    |           |
| ◆ Attorney               | Romo Lampkin  | **Board**: frees himself above all, or a player he trusts, by the action where he goes. Pays the once-per-game cost | 25% of 270  | 0% of 78     |           |

| Cylon Leader's ability | Character    | What it ignores, and what is random                                                            | Leader     | Your rule |
|------------------------|--------------|------------------------------------------------------------------------------------------------|------------|-----------|
| Primacy                | Cavil        | Counted as help for the humans. The basestar, and the raiders with a civilian ship, are random | 7% of 135  |           |
| ◆ Don't Trust Anyone   | D'Anna Biers | Counted as help for the humans                                                                 | 2% of 123  |           |
| Visions                | D'Anna Biers | That it ends her Infiltration. Target at random                                                | 3% of 70   |           |
| ◆ Cryptic Message      | Leoben Conoy | Both hands. Target at random                                                                   | <1% of 118 |           |
| ◆ Resolute             | Athena       | The location is random. Its action reads the board                                             | 3% of 130  |           |

### "Movement:" (Cylon Leaders)

Worth 0.05 more than staying, whatever they do, so any good move beats them.

| Ability                 | Character    | What it ignores, and what is random                   | Leader    | Your rule |
|-------------------------|--------------|-------------------------------------------------------|-----------|-----------|
| Intimate                | Caprica Six  | Whose card, and which color he draws                  | 6% of 105 |           |
| ◆ Aggressive Tactics    | Cavil        | That it gives two actions                             | 7% of 102 |           |
| Glimpse the Face of God | Leoben Conoy | The cards he puts back on the Destiny deck are random | 5% of 117 |           |

### Offered when something happens

`AbilityPolicy`, but for the four on a die roll (`InterruptPolicy`) and "Escort" (`CombatPolicy`). A ◆ use pays 1.2
before the Sleeper Agent phase and 0.2 after it.

| Ability                   | Character     | Decided by | What drives it now                                                                                                                 | Human        | Hidden Cylon | Your rule |
|---------------------------|---------------|------------|------------------------------------------------------------------------------------------------------------------------------------|--------------|--------------|-----------|
| ◆ Secret Destiny          | Starbuck      | bug        | Meant: when the crisis is worse than an average one (−0.8). Never true (finding 1)                                                 | <1% of 6779  | 0% of 1217   |           |
| ◆ Choose a Different Path | Lee Adama     | bug        | A random answer: either section, or the ability (finding 2)                                                                        | 39% of 218   | 34% of 65    |           |
| ◆ Moral Compass           | Helo          | board      | When the other section is better by more than the cost                                                                             | 12% of 754   | 7% of 114    |           |
| ◆ Mysterious Intuition    | Boomer        | board      | A pass or a fail against what the check is expected to bring                                                                       | 27% of 869   | 22% of 190   |           |
| ◆ Command Authority       | William Adama | fixed      | 0.6, so only after the Sleeper Agent phase, then at the first check. Ignores which cards he takes                                  | 11% of 942   | 15% of 135   |           |
| ◆ Manipulative            | Ellen Tigh    | fixed      | 0.6, as above. Which title is random                                                                                               | 19% of 437   | 21% of 90    |           |
| ◆ Blind Devotion          | Chief Tyrol   | fixed      | 0.4 for a color the check doesn't count, −0.4 for one it does. Ignores the stakes and how likely the color is                      | 11% of 2249  | 16% of 446   |           |
| ◆ Fast Learner            | Dualla        | board      | The three cards by the need for their color. Then the cards go in by the check's odds (62% of 222). Ignores the check when drawing | 10% of 2197  | 20% of 390   |           |
| ◆ Escort                  | Hot Dog       | board      | The civilian ship's cargo against a viper and 0.6. The Sleeper Agent cost doesn't apply                                            | 74% of 349   | 65% of 83    |           |
| ◆ No One Gets Left Behind | Helo (alt.)   | fixed      | 0.6. Ignores the fuel it costs and the population it gains                                                                         | -            | -            |           |
| ◆ Longshot                | Anders        | board      | The best face against the expected roll, − 0.6                                                                                     | -            | -            |           |
| Hotshot                   | Kat           | board      | The card's strength + 2 against the expected roll − card                                                                           | 100% of 1    | -            |           |
| ECO Officer               | Helo          | board      | Rerolls a result worse than the expected one                                                                                       | 49% of 404   | 41% of 17    |           |
| FTL Operator              | Gaeta         | board      | As "ECO Officer", on "FTL Control"                                                                                                 | 61% of 222   | 50% of 24    |           |
| Cylon Hatred              | Saul Tigh     | fixed      | Always. Ignores who is accused: 31 of 138 times himself                                                                            | 100% of 120  | 50% of 30    |           |
| Intolerant                | Cain          | none       | Never executes, always the "Brig"                                                                                                  | 0% of 38     | 0% of 4      |           |
| Friends in Low Places     | Zarek         | board      | Easier for a prisoner he trusts, harder for a suspect                                                                              | 100% of 206  | 68% of 40    |           |
| Quick Fix                 | Cally         | board      | Takes out the card that hurts the check's odds most                                                                                | 91% of 799   | 73% of 131   |           |
| Necessary Steps           | Zarek (alt.)  | fixed      | The Mutiny Card with the least harm to the player who draws, more so for a suspect                                                 | 100% of 940  | 100% of 125  |           |
| Politically Adroit        | Ellen Tigh    | board      | A trusted player there gets her cheapest card, she draws 2. Always when one is there                                               | 100% of 269  | 100% of 22   |           |
| Memento                   | Hot Dog       | fixed      | Always                                                                                                                             | 100% of 1641 | 54% of 265   |           |
| Adaptable                 | Tory Foster   | fixed      | Always                                                                                                                             | 100% of 33   | 50% of 24    |           |
| Recon                     | Boomer        | fixed      | Always. Where the card goes back reads the board                                                                                   | 100% of 1772 | 38% of 162   |           |
| Forward Thinker           | Lee Adama     | fixed      | Always, the action where he stands                                                                                                 | 100% of 61   | -            |           |
| Maintenance Engineer      | Chief Tyrol   | fixed      | Always                                                                                                                             | 100% of 7    | -            |           |
| Alert Viper Pilot         | Apollo        | fixed      | Always, whichever viper and area                                                                                                   | 100% of 6    | -            |           |
| Dutiful                   | Hoshi         | fixed      | Always, and pays a random card of his hand                                                                                         | 100% of 98   | -            |           |
| Raptor Pilot              | Helo (alt.)   | fixed      | Which deck he looks at is random. Where the cards go back reads the board                                                          | -            | -            |           |

| Cylon Leader's ability     | Character     | Decided by | What drives it now                                                             | Leader     | Your rule |
|----------------------------|---------------|------------|--------------------------------------------------------------------------------|------------|-----------|
| ◆ Human Delusion           | Caprica Six   | board      | The cards' effect on the check's odds, seldom worth the 1.2                    | 0% of 338  |           |
| ◆ Modifications            | Simon O'Neill | board      | The activation that suits his side against the card's own                      | 10% of 321 |           |
| ◆ Meticulous               | Aaron Doral   | fixed      | 0.6                                                                            | 100% of 1  |           |
| For Love, a forced discard | Athena        | fixed      | 0.3 as help for the humans, so never on the Cylons' side. Ignores who discards | 20% of 382 |           |
| For Love, a card paid      | Athena        | none       | Always passed                                                                  | 0% of 268  |           |

"Efficient" and "Delusional Intuition" ask nothing. The abilities missing here are the ones without a choice to use them
or
not (the drawbacks and the constant ones); what they make a player discard or put in is chosen as for any other card.
"Religious Visions" takes the better Crisis Card (a Cylon the worse).

## 9. Titles, Loyalty Cards and accusations

`TurnPolicy` for the title actions and the Personal Goal, `AccusePolicy` for the accusations, `RevealPolicy` for the
reveal.

| Play                                            | Decided by | What drives it now                                                                                   | Human                            | Hidden Cylon | Your rule |
|-------------------------------------------------|------------|------------------------------------------------------------------------------------------------------|----------------------------------|--------------|-----------|
| President draws a Quorum Card                   | fixed      | 0.55. Ignores the hand                                                                               | 10% of 9519                      | 20% of 1061  |           |
| "Quorum Chamber": then draw another or play one | none       | Random: draw, play or stop                                                                           | 34% of 64                        | -            |           |
| Admiral launches a nuke                         | board      | 6 in 8 of the Cylon ships in the area, up to double and more when the battle goes badly, − 1.5       | 33% of 4929                      | <1% of 733   |           |
| CAG: an unmanned viper, then another action     | board      | The activation + 0.4, only where the activation does something                                       | 39% of 4034                      | 2% of 84     |           |
| CAG passes the title                            | board      | The activation − 0.2. Who gets it is random                                                          | 2% of 10823                      | <1% of 1079  |           |
| "Admiral's Quarters"                            | board      | The most suspect player from 65%, before any other action, and he moves there for it (finding 3)     | 95% of 882                       | 33% of 430   |           |
| "Airlock"                                       | board      | A suspect in the "Brig", or anyone from 85%                                                          | 75% of 12                        | 50% of 2     |           |
| Personal Goal                                   | board      | 2.5 or more: before almost anything else. Kept short of 7 distance while its resource is above 3     | not measured: off in these games | -            |           |
| Cylon reveal                                    | board      | Found out (60% exposed, card seen, accused into the "Brig", stuck there), or a power worth 4 or more | -                                | 27% of 4145  |           |

A revealed Cylon goes where his action hurts the humans most ("Caprica", the "Cylon Fleet", the "Resurrection Ship")
and plays his worst Super Crisis Card for them. A Cylon Leader reveals a Motive Card as soon as he may.

## 10. Other choices nobody decides

`DefaultPolicy`, at random. Not cards or abilities themselves, but the bots meet them often.

| Choice                                                                    | Times in 1,000 games | Your rule |
|---------------------------------------------------------------------------|----------------------|-----------|
| "A Civilian Convoy": 1 morale for 1 fuel                                  | 233                  |           |
| The setup location, where there is a choice                               | 176                  |           |
| How many damage tokens a Cylon's "Damage Galactica" takes from which pile | 110                  |           |
| A Crossroads Card's target, but "The Opera House"'s                       | 109                  |           |
| An effect that may free a player from the "Brig" or "Detention"           | 91                   |           |
| Which raiders "Scanned" (a Crossroads Card) takes off the board           | 68                   |           |
| How a launch splits over two basestars when the supply runs short         | 50                   |           |
| Whether to send somebody to the "Brig" where a card says "may"            | 45                   |           |
| An ally's target                                                          | 43                   |           |
| Which basestar takes the damage of a Crossroads Card                      | 40                   |           |
| Where the Battle of the Ionian Nebula places its ships                    | 41                   |           |
| How many of an area's ships collateral damage takes                       | 34                   |           |
| Who becomes President, where a card asks                                  | 33                   |           |
