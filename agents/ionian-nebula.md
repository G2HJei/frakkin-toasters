# The Ionian Nebula

The Ionian Nebula Objective Card and the rules that come with it, the rulebook's green background. It is being built
by `ionian-nebula-plan.md`, phase by phase; this file describes what is built. The lobby can't pick it yet (the
`RoomPage`'s `COMING_SOON`), a sandbox can.

## The objective

- `ObjectiveCard.IONIAN_NEBULA(4, 8, 8)`: the Sleeper Agent phase at 4 distance, the final jump distance 8, and the
  Crossroads phase at 8 (`crossroadsDistance()`, null for Kobol and Earth). The phase always comes before the jump at
  8 or more, so that jump is "the next jump after the phase" (rule 15.4.2), and `JumpingTheFleetEventProcessor` and
  the fuzzer's `Endings` judge it by `finalJumpDistance()` as for Kobol.
- `StartGameEventProcessor` calls `ops.setUpIonianNebula()` (rule A3.6.2: the trauma pool and the location tokens),
  and queues `SetUpTraumaAndAlliesEvent` before the first turn (A3.10). Until the allies and the Crossroads phase
  are built, an Ionian game otherwise plays Kobol's rules.
- A Kobol or Earth game doesn't change by a byte for the Ionian Nebula: the fuzzer's digests per seed
  (`-Pdigests`, [testing.md](testing.md#random-playouts)) of 1,000 seeds per player count and objective are compared
  after every phase of the plan.

## Trauma

- `TraumaToken` (benevolent, antagonistic, disaster, with `inBox`: 18, 18 and 2) and `Trauma` (`Game.trauma`,
  `TraumaView`): the pool as counts, a bag nobody sees into, and the token on "Sickbay" and the "Brig". A player's
  tokens are `Player.trauma`. `TraumaOps` draws a random token by the counts, and `TraumaFact` names it
  (`PoolFilled`, `TokenDrawn` with the location it came from or none for the pool, `TokenRevealed`,
  `TokensDiscarded`, `TokenPlacedOnLocation`, `LocationTokenDiscarded`).
- Setup: the pool filled, a token on "Sickbay" and one on the "Brig" (A3.6.4), then `SetUpTraumaAndAlliesEvent`: each
  player from the first draws 3 (`DrawStartingTraumaEvent`: a disaster is shown, set aside and drawn again, then
  goes back).
- `DrawTraumaEvent(n, count)` draws one by one; an empty pool ends it. A disaster is shown at once and resolves
  (`TraumaDisasterEvent`, rule 4.5.3): a human (`isHuman()`, so an unrevealed Cylon and an Infiltrating Leader
  too) puts it back and is executed, and the draw stops; a Cylon draws the rest plus 2, the disaster kept aside until
  the draw is over. `DrawTraumaEventProcessor.hasTrauma` says who has trauma at all: an Ionian game, a player with a
  character.
- The turn start (rule 8.2.1): in "Sickbay" or the "Brig" `ReceiveSkillsStepEvent` queues `TakeLocationTraumaEvent`
  (the token taken, an unseen pool token placed on the same location, the token resolved as drawn) before
  `ReceiveSkillCardsEvent`, so an execution skips the draw.
- An execution (rule 7.6): a proven human discards his tokens, a Cylon keeps them, and `FinishExecutionEvent` has
  the new character draw 3.
- `DiscardTraumaEvent` (a choice of tokens, `discardExactly(n)`, offered by `DiscardTraumaEventProcessor.offer`)
  and `DiscardRandomTraumaEvent` are there for the cards that discard trauma.
- Who sees what: the owner his tokens, the others their count (`PlayerProjection.trauma`); the pool's size and the
  locations holding a token to everyone, their kind to nobody (`GameProjection.ionianNebula`). In the log a draw is
  `Hidden` with the count and the location it came from, a discard too unless it is a disaster.
- The sandbox gives a player a token from the pool (`GiveTraumaTokenEvent`, never a disaster), takes one back
  (`TakeTraumaTokenEvent`) and sets the token on "Sickbay" or the "Brig" (`SetLocationTraumaEvent`).
