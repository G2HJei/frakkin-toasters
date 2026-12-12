# The Ionian Nebula

The Ionian Nebula Objective Card and the rules that come with it, the rulebook's green background. It is being built
by `ionian-nebula-plan.md`, phase by phase; this file describes what is built. The lobby can't pick it yet (the
`RoomPage`'s `COMING_SOON`), a sandbox can.

## The objective

- `ObjectiveCard.IONIAN_NEBULA(4, 8, 8)`: the Sleeper Agent phase at 4 distance, the final jump distance 8, and the
  Crossroads phase at 8 (`crossroadsDistance()`, null for Kobol and Earth). The phase always comes before the jump at
  8 or more, so that jump is "the next jump after the phase" (rule 15.4.2), and `JumpingTheFleetEventProcessor` and
  the fuzzer's `Endings` judge it by `finalJumpDistance()` as for Kobol.
- `StartGameEventProcessor` calls `ops.setUpIonianNebula()` (rule A3.6.2), empty so far: until the trauma, the allies
  and the Crossroads phase are built, an Ionian game plays Kobol's rules.
- A Kobol or Earth game doesn't change by a byte for the Ionian Nebula: the fuzzer's digests per seed
  (`-Pdigests`, [testing.md](testing.md#random-playouts)) of 1,000 seeds per player count and objective are compared
  after every phase of the plan.
