# Skill checks

## Skill Check Sequence

Each step of `skill-check.drawio` is an event, and each step's processor queues the next one, so a step decides from
the state at that moment what follows.

- A location action or a Crisis Card (`ResolveCrisisCardEventProcessor`, `ChooseCrisisSectionEventProcessor`) calls
  `ops.skillCheck().start(type)` and returns
  `FollowupUtils.beforeSkillCheckFollowups(game)`: "Mysterious Intuition" for a Crisis Card's check when Boomer can
  use it, the interrupt window of "Political Prowess" for a location check, then `MakeSkillCheckEvent`. That skips the
  check when one of them decided it, and otherwise offers what changes the difficulty (the Arbitrator, "Cylon Hatred",
  "Friends in Low Places") and "Fast Learner", whose cards Dee may play next, and asks every
  human at once for the cards played before the check (`FollowupUtils.playCardsBeforeSkillCheck`: a set of decisions from
  the player to the left of the current player, see [Engine](engine.md#engine); revealed Cylons can't use Skill Cards'
  abilities, rule 6.1.2.3).
  `PlayCardsBeforeSkillCheckEventProcessor.canPlay` offers a card only where it does something: not "Scientific
  Research" in a check that names Engineering, nor "At Any Cost" at the "Airlock". An answer only lays its cards face
  down, which lie by seat whoever answered first, and
  `RevealCardsBeforeSkillCheckEvent` settles the conflicts between them (rule 13.3).
  `PlayCardsBeforeSkillCheckEvent` is a `SecretEvent`: the engine passes for a player without such a card, so the
  others see only that someone decides (`Waiting` with the `MakeSkillCheckEvent` topic), and nothing of the answers
  until `RevealCardsBeforeSkillCheckEvent` names who played which card.
- "Political Prowess", "Declare Emergency" and "Change of Plans" are interrupt windows (`BeforeSkillCheckMade` before
  a location's check is made, `AfterStrengthTotaled` when "Declare Emergency" changes the outcome, `AfterSkillCheckPassed`
  on a pass), see [Interrupts](interrupts.md): every holder who can play the card is asked at once, in secret. The
  first card played closes the window, or in a game that waits for everyone's the current player keeps one of a type
  (rule 13.3, each is once per check), and the close resolves it. "Political Prowess"' player then chooses the result
  (a choice of `PoliticalProwessEvent(n, pass)`), "Declare Emergency" lowers the difficulty, and "Change of Plans"
  replaces the pass result and has each human draw 2 Skill Cards. The others see
  only that someone may play the card, and the card once the window closes, never a pass. Beside Helena Cain's
  "Intolerant", which changes the same pass, its player keeps the card in play or takes it back, and the current player
  orders the two: the later one happens (`KeepChangeOfPlansEvent`, `TakeBackChangeOfPlansEvent`,
  `OrderChangeOfPlansEvent`, FFG in the BoardGameGeek FAQ). Taken back, it leaves the pass to the other holders, who are
  asked again.
- `RevealCardsBeforeSkillCheckEvent` (and a tiebreak), `ResolveCardsBeforeSkillCheckEvent` (Support the People, the
  Chief of Staff, the Destiny cards, the cards played into the check, then "Blind Devotion"),
  `ShuffleAndDivideCardsEvent` ("Human Delusion", then "Quick Fix" once the cards are revealed, the abilities unless
  "Restore Order" was played, the "consequence" when a card with the ability icon was played in, a Reckless check's
  Treachery cards), `TotalSkillCheckStrengthEvent` (Declare Emergency), `DetermineSkillCheckResultEvent`, "A Second
  Chance"'s miracle token, the "Change of Plans" window, the result, "Install Upgrades"' draw,
  `OfferCommandAuthorityEvent` (queued only when someone has "Command Authority" and its token), and
  `EndSkillCheckEvent` last. It is the BoardGameGeek FAQ's sequence (`SkillCheckSequenceTest`) but for two steps: a Reckless
  check's Treachery cards come after the "consequence" (rule 10.3.1 step 5), and nobody plays more cards before the check
  once "Support the People" drew ([choices.md](../choices.md)), nor may a player it lets draw choose his cards for the
  check ahead until he has drawn (`GameEngine.cardsAhead`). The character abilities in a check are under [Character Abilities](character-abilities.md).
- A card put into the check goes face down onto its pile of cards, even an empty one ("Guts and Initiative" skips the
  Destiny cards), until `ShuffleAndDivideCardsEvent` records `SkillCheckFact.CardsDivided`
  (`SkillCheckView.cardsDivided()`). A card added after that goes face up onto its pile, e.g. "Force Their Hand".
  The cards of one play go on together, the first on top: "Probation" looks at the top, the cards its holder just put in.
- `SkillCheckView.pileOf(card, oneStrengthCountsPositive)` names the pile: the matching one for the colors the check
  names and for those that `countsPositive(color)` (Engineering after Scientific Research, Treachery after At Any Cost,
  Politics for the Chief of Staff), for a card of strength 1 when `GameView.oneStrengthCountsPositive()` ("Inspirational
  Leader"), and for a card of strength 0 once `zeroStrengthAddsOne()` (All Hands on Deck). An ability resolved after the
  shuffle can change a card's pile: All Hands on Deck moves the cards of strength 0 to the matching pile, Establish
  Network a doubled Engineering 1 of "Inspirational Leader" back to the non-matching one. The ops record each move as
  `CardRemoved` and `CardsPlaced`, under the cards there (the log says it "moves to the matching pile").
- The current player resolves the abilities one at a time, in his order (rule 10.4.2).
  `DetermineSkillCheckAbilitiesOrderEvent` offers the ones left as a `OneOf` of `ResolveSkillCheckAbilityEvent`s and
  queues itself after the pick. It reads the cards in the check each time, so an ability whose card was removed first
  doesn't resolve, and the cards "Force Their Hand" and "Trust Instincts" add are offered with the ones left (the
  event's own list is only what the reveal showed). While the order can't matter nobody is asked:
  `SkillCheckAbilityOrder` gives the first ability left in its fixed order, judged again after each one. A new ability
  goes into that order, and into the conditions there when it changes what another one does ([choices.md](../choices.md)).
  The cards from the shuffle and "Human Delusion"'s count (`ResolveRevealedCardsEvent`). `ResolveSkillCheckAbilityEvent`
  records `AbilityResolved`, once per check. Iron Will, Install Upgrades, All Hands on Deck and Establish Network act
  through that record. "Install Upgrades" draws nothing on a partial pass, and "Red Tape" and "Quick Thinking" read the
  strength printed on a card, not the one Establish Network doubled (FFG in the BoardGameGeek FAQ).
- "Investigative Committee" is played before the check. `SkillCheckView.investigated()` is true once the revealed
  cards played before it hold one (they stay with the check until it ends). `PlayCardsIntoSkillCheckEventProcessor`
  then records `SkillCheckFact.CardsShown(playerNumber, cards)` after the cards go into the pile like any other, so
  everyone learns who played what (`SkillCheckProjection.shownCards`, the turn panel's "Face up" rows until the
  shuffle, then the portraits in the piles; its `cards` are only the face-down ones). The Destiny cards are dealt face down before anyone plays.
- `EndSkillCheckEvent` runs after everything the result queued: it discards the cards of the check, the ones played
  before it too, and records `SkillCheckEnded`, which clears `GameView.activeSkillCheck()`.
- `DetermineSkillCheckResultEventProcessor.difficulty(game)` is the difficulty so far: Declare Emergency, Jury Rigged,
  4 less at the "Airlock" on a character in the "Brig", and what the Quorum Cards in play changed
  (`SkillCheckView.difficultyAdjustment()`, `SkillCheckFact.DifficultyAdjusted`). Declare Emergency is offered and
  accepted only when it changes the outcome (`declareEmergencyChangesOutcome`): the check passes at 2 less, or Iron
  Will then prevents a fail it wouldn't otherwise.
- `TotalSkillCheckStrengthEventProcessor.strength(game)` is the strength so far: the matching pile less the
  non-matching one, the non-matching cards that count positive (only in a check divided before those went to the
  matching pile) and All Hands on Deck. The total records it, and the projection
  shows it to everyone from the shuffle on (`SkillCheckProjection.strength`, the total once it is recorded), so the
  table never sums the piles itself. Before the shuffle the `strength` is `shownStrength(game)`, what the cards put in
  face up add up to on the piles they will go on, `null` while there are none.
- The projection also carries what the table draws the strength against: the card's `colors`, the `difficulty` and
  `DetermineSkillCheckResultEventProcessor.partialPass(game, beforeKnown)` (the printed partial pass, `null` once the
  difficulty came down to it), and the `standing`: `result(game, strength, beforeKnown)`, the result the strength gets
  as things stand, then the result. The table colors the strength by it and never compares the numbers itself. A
  "Jury Rigged" played before the check lowers the difficulty a viewer sees only once the cards before it are revealed
  (`beforeKnown`): until then it would tell what a face down card is.
- The engine's other marks and effects come from the same statics the check runs on: Iron Will's
  `failPreventedFrom(game, beforeKnown)` (4 under the difficulty) and `moraleLostAtOrBelow(game)` (0), A Second Chance's
  `miracleFrom(game)` (4 over the printed difficulty), and the `effects` (`SkillCheckEffect`):
  `SkillCheckView.countsPositive(color)` for Scientific Research and At Any Cost,
  `ShuffleAndDivideCardsEventProcessor.reckless(game)` and `abilitiesNotResolved(game)` (Restore Order),
  `GameView.oneStrengthCountsPositive()` ("Inspirational Leader", from the start of the check),
  `SkillCheckView.zeroStrengthAddsOne()` (All Hands on Deck) and `engineeringDoubled()` (Establish Network). What
  comes from the cards played before the check (the miracle, the first four effects) shows once they are revealed.
- The Quorum Cards in play act in a check (see [Quorum Cards](quorum-and-mutiny-cards.md#quorum-cards)): "Accept Prophecy" as the
  "Admiral's Quarters" is activated, the Arbitrator (`UseArbitratorEvent`) after "Political Prowess", the Chief of Staff (`UseChiefOfStaffEvent`,
  `SkillCheckView.politicsCountPositive()`) before any card goes in, and "Probation" (`UseProbationEvent`, a
  `CardsLookedAt` only the President sees) after its holder put cards in, which are then the top of the pile. It
  isn't offered when they all go in face up: in an investigated check, or the single card "Logic-Bound" shows.
- The game board skill checks are the "Admiral's Quarters", the "Brig" and the "Airlock" (rule 10.3.3), and on New
  Caprica's board "Resistance HQ" and "Detention" ([new-caprica.md](new-caprica.md#the-boards-actions)). The Daybreak
  "Administration" has no skill check: it draws a Mutiny Card, and `ReplaceMutinousPresidentEvent` then lets the
  player choose a new President if the President holds one, or pass, which keeps him. With "Accept Prophecy" in play the President is first
  asked whether to discard it and keep the title (`DefendPresidencyEvent`), and while a Vice President isn't President
  he takes the title without a choice. `SkillCheckView.targetPlayerNumber()` is the character the location check is
  about, the player himself at the "Brig" and "Detention".

## Mission Cards

A Mission Card (Earth only) is a `SkillCheckType` named `MISSION_*` (`isMission()`), started by the "Bridge" (see
[Demetrius](jump-and-endgame.md#demetrius-and-the-missions)). Its check is the sequence above with less in it: no
ability that touches a skill check or a Crisis Card applies (rule 9.9.3.1), skill check abilities don't resolve (rule
9.9.3.2), and the limits on how many cards a player puts in stay (rule 9.9.3). `GameView.onMission()` is the test, and
the existing gates use it. Every hook of the sequence, with the seven rule 9.9.3.1 names marked *:

| Hook | On a mission | Where |
|---|---|---|
| Skill Cards before the check: Investigative Committee*, Support the People*, Restore Order*, Reckless, A Second Chance and the rest | off: nobody is asked, the reveal comes next | `FollowupUtils.playCardsBeforeSkillCheck`, `PlayCardsBeforeSkillCheckEventProcessor.isValid` |
| Chief of Staff (Quorum Card in play) | off | `UseChiefOfStaffEventProcessor.canUse` |
| Political Prowess, Arbitrator, Accept Prophecy | never asked: only on a location's check | `triggeredByLocation()`, the "Admiral's Quarters" |
| Command Authority*, Blind Devotion*, Fast Learner, Quick Fix, Human Delusion, Intolerant, Cylon Hatred, Friends in Low Places | off | `CharacterAbilities.canAffectSkillCheck` |
| Mysterious Intuition and the Crisis Card abilities | off: a mission is no Crisis Card | `onCrisisCard()`, `canAffectSkillCheck` |
| Card-count limits: Vanity, Calculating, Misguided, Impulsive, the "Brig", "Detention", a Cylon player, an Infiltrating Cylon Leader | stay | `CharacterAbilities.limitContributions` |
| Probation (Quorum Card in play) | off | `PlayCardsIntoSkillCheckEventProcessor.probation`, `UseProbationEventProcessor` |
| Skill check abilities (rule 10.4.2): Strategic Planning, Iron Will, Scientific Research and the rest | off | `ShuffleAndDivideCardsEventProcessor.abilitiesNotResolved` |
| Declare Emergency* | off | `DetermineSkillCheckResultEventProcessor.declareEmergencyChangesOutcome` |
| Change of Plans | off: the window after a pass doesn't open | `DetermineSkillCheckResultEventProcessor`, `PlayInterruptCardEventProcessor` |
| For Love* | never comes up: no mission's effects force a discard | `ForcedDiscards` |

## Skill Check Results

`DetermineSkillCheckResultEventProcessor` queues a `ResolveSkillCheckResultEvent` after the Change of Plans decisions.
Its processor returns `NONE` when Change of Plans replaced the pass result or Iron Will prevented the fail result.
Otherwise it asks `SkillCheckResultFollowups` (in `event/skillcheck`) for the pass, partial pass or fail followup of
the active `SkillCheckType`, as printed on the card. The helper resolves the players (current player, President,
Admiral, the character chosen by a location action via `SkillCheckView.targetPlayerNumber()`) and board state at that
moment. Its pass and fail switches list every type, so a new `SkillCheckType` doesn't compile until it's mapped.

- An effect shared by 2 or more skill checks uses a generic event: an existing one when it fits (e.g.
  `DamageGalacticaEvent`, `SendToSickbayEvent`), otherwise one in its area package (e.g. `LoseResourceEvent`).
- An effect unique to one skill check uses a specialized event in `event/skillcheck/result`, named after the skill
  check and result (e.g. `CrashLandingFailEvent`), with the card text in its comment.
- A Mission Card's result is `mission(outcome, effects)`: `MissionResolvedEvent` first, which records the outcome (the
  "Bridge"'s plate) and counts a passed distance at once, then the effects. A failed distance mission ends with
  `TurnMissionFaceDownEvent`. The choices inside them are the current player's (`choices.md`), e.g. the repair of
  "Needs of the People" (`NeedsOfThePeoplePassEvent`, asked only while a location is damaged).
- A revealed Cylon ignores the penalties (rule 6.1.2.1), a discard too (`discardUnlessCylon`, see
  [Crisis Cards](crisis-cards.md)). The current player is one when he resolves a Crisis Card at "Caprica", so his
  penalties go through `currentPlayerDiscards`, `onCurrentPlayer` and `sendTo`, and "each player" ones through `eachPlayer`. A
  result event that targets him checks it too, e.g. `DefendingAPrisonerFailResultEventProcessor` queues no execution.
  `SendToBrigEvent` and `SendToSickbayEvent` check it when they run, for a player revealed after they were queued, e.g.
  by "Emotionally Fragile" on the same fail's morale loss.
- A fail that loses morale and then names someone (the Admiral, the characters in "Command", each player) queues
  `ResolveSkillCheckFailRestEvent` after the loss, whose followup is `failRest`: the loss may execute Dee, and the rest
  is about the title holder and the characters after that.
