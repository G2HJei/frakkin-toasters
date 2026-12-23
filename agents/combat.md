# Combat

The attacks follow the Attack Table (rule 11.6), each split into the attack, which queues the roll with its windows,
and its result. The result processor's `rollFor` labels the roll with its kind and where it hits, read from the same
function it resolves the roll by (see [Interrupts](interrupts.md)).

- Ships nothing tells apart (`event/ship/AlikeShips`: one type in one place, the same pilot and damage; never a
  civilian ship, whose cargo is hidden) are one option of a choice, the first of them, so a choice between alike ships
  isn't asked: a raider's target, a damaged viper, the Main Batteries' viper, the nuke's basestar, "Escort"'s viper.
- `AttackViperEvent(raiderId, humanFighterId)`: a raider attacks a viper or an assault raptor, an unmanned one first,
  which the current player picks. The window after the roll takes "Evasive Maneuvers".
- `AttackGalacticaEvent(cylonShipId)`: a raider or a basestar. A hit is a `DamageBattlestarEvent`.
  `ActivateCylonBasestarEvent` queues it unless the weapons are disabled.
- Every effect that damages Galactica queues `DamageBattlestarEvent` (`FollowupUtils.damageGalactica()`), which
  decides when it runs: `one(DamageGalacticaEvent, DamagePegasusEvent)` for the current player while Pegasus is in
  play (rule 11.7.2), only Galactica once it is destroyed. The fourth damaged Pegasus location queues
  `DestroyPegasusEvent` (rule 11.7.2.4, also after the sandbox's `DamageLocationEvent`): everyone on Pegasus goes to
  "Sickbay" and `PegasusDestroyed` takes the board out of the game (`PegasusBoardView.destroyed()`). Its locations are
  then `GameView.isDestroyed`, as a destroyed Colonial One's are: no move, start (Helena Cain starts at "Command"),
  action or repair there, and the board veils them.
- A FUEL or FOOD damage token costs its resource and leaves the game (rule 11.7.2.1, `CardsRemovedFromGame`, shown in
  `GameProjection.removedDamage`), so the Galactica damage pile shrinks: "Basestar Bridge"'s draw of 2 resolves the
  last token when one is left.
- `DamageVipersEvent(count, area, chooser)` damages one fighter at a time: the player the card names picks it ("Training
  a Rookie": the CAG), otherwise the player taking an action, the current player when nobody is (rule 11.3.2.2), from
  `DamageChosenViperEvent` options, one per kind of fighter in each place. An assault raptor counts as a viper and is
  destroyed (rule 11.3.2.3), but isn't an option where the card moves the vipers to the "Damaged Vipers" box (choices.md).
- `AttackCylonShipEvent(humanFighterId, cylonShipId, roller)`: a fighter, or Galactica with "Weapons Control" (`byGalactica`),
  attacks a raider, a heavy raider or a basestar. A piloted fighter's roll gets the "Best of the Best" window. A hit on
  a basestar is a `DamageBasestarEvent`, which destroys it at 3 damage (a critical hit counts 2) and opens the "Major
  Victory" window. "Structural Damage" adds 2 to a die's roll, "Pegasus CIC"'s too, not to a "Hotshot" or a "Longshot".
  The Ionian Nebula's two alternate tokens resolve first (see [ionian-nebula.md](ionian-nebula.md#basestar-damage)).
- `ActivateViperEvent(playerNumber, ViperActivation)`: one option of rule 11.1.1. A pilot activates his own viper,
  anyone else an unmanned one. `ProtectTheFleetEvent` takes the same `ViperActivation`, for an unmanned viper, and both
  use `ActivateViperEventProcessor.isValidActivation` and `activate`, and `activations` lists every legal one of a
  fighter in space. An effect that activates "1 unmanned viper" asks for an `ActivateUnmannedViperEvent`, which a pilot
  answers too: `OfferUnmannedViperActivationEvent` for a "may" (the CAG's on "Review Camera Footage", "Command"'s
  second, Aaron Kelly's), "Training a Rookie", "Panic", Lee "Apollo" Adama's "CAG". A pilot's action (`Actions.offerAction`, also
  for the "Hangar Deck"'s extra action) offers the activation as a decision, and "Command" only when
  `canActivateUnmanned`.
- The Admiral's nuke (`LaunchNukeEvent(playerNumber, area)`, `action/title/`, rule 11.6.1: a space area, not the Title
  Card's older "a basestar") spends a nuke and rolls. `NukeResultEvent` reads the roll: an 8 destroys every ship in the
  area (a pilot goes to "Sickbay", a civilian ship costs its resources), a 7 without a basestar still destroys 3
  raiders, otherwise a `NukeBasestarEvent(playerNumber, basestarId, result)` per basestar there, which the launcher
  picks: 1-2 damage it twice, 3-6 destroy it, 7 destroy it and 3 raiders. A destroyed basestar opens the "Major
  Victory" window.
- The CAG's Title Card actions: `PassCagTitleEvent(playerNumber, activation, targetPlayerNumber)` activates an
  unmanned viper, then gives the title to another human who can hold it (before what the activation brings resolves,
  e.g. "Alert Viper Pilot"'s action), and `CagPilotActionEvent(playerNumber,
  activation)`, once a turn (`TurnLimit.CAG_PILOT_ACTION`) while piloting, activates an unmanned viper, then grants
  another action (`GrantEvent(ACTION, CAG_TITLE)`). Both check the activation like `ProtectTheFleetEvent`.
- `DestroyCenturionEvent` destroys a centurion on the Boarding Party track and opens the "Major Victory" window (the
  "Armory" result, "Authorization of Brutal Force"). `DestroyHeavyRaiderEvent` destroys a heavy raider in space.
- Every effect that places or launches a Cylon ship on the main game board goes through `AbstractOps.takeFromSupply`
  (rule 11.4.2): a ship from the supply, and when it has none left, one from the lowest-numbered Cylon space area of the
  Cylon Fleet board. Without one there either, nothing is placed. Every launch from each basestar goes through
  `Launches.fromEachBasestar`: with too few ships for two basestars in different areas, the current player picks how many
  each launches (`LaunchShipsEvent` options, rule 11.4.2.3). A ship placed on the Cylon Fleet board with none left
  in the supply moves every ship of the highest-numbered Cylon space area holding one of its type to the main board
  instead (rule 11.4.1.2, `PlaceShipOnCylonFleetBoardEvent`), and nothing when there is none.
- The raiders of an activation activate one space area at a time, in the order the current player chooses (rule 11.5):
  `ActivateRaiderAreasEvent` offers the areas left as `ActivateRaiderAreaEvent` options, without a choice for one area
  or where the order can't change what a raider does (`orderMatters`, choices.md): the first area clockwise goes, and
  the areas left are judged again. The order matters only where one area's raiders may take the last civilian ship out
  of their area while another area's may find neither a viper nor a civilian ship and would move elsewhere, or onto
  Galactica, without it (`ActivateRaiderEventProcessor.towardNearestCivilianShip`, every set of such areas emptied), or
  where "Escort" may destroy a viper of another area. It carries the raiders it activates, so Earth's "Raider Bay" activates only the 2 it placed (rule 9.10.2), and its 4
  vipers each get one `ViperActivationRoundEvent` (see [Actions](actions.md)).
  Basestars and heavy raiders activate clockwise, where the order can't change the outcome. With fewer centurions left
  than heavy raiders at the viper launch icons, the current player picks the ones that board (`HeavyRaiderBoardsEvent`
  options, one per split between the two areas, rule 13.4), and the others stay where they are. A basestar with a "Disabled
  Hangar" launches no raider or heavy raider, wherever the launch comes from (`Launches`,
  rule 11.7.3).
- While Galactica is away in New Caprica's phase (`GameView.galacticaAway()`, rule 14.4) nothing here happens: a new
  processor that places, moves, damages or destroys ships in Galactica's space areas, or centurions on the Boarding
  Party track, or that damages or repairs a location, asks it too. A queued effect returns `NONE` from `process()`
  (failing `isValid()` would be a bug), an offer is withdrawn in the `canPlay`, `canUse`, `canAct` and `isValid` it goes
  through. `GalacticaAwayTest` lists both.
  - No Cylon ship launches or activates: `GameView.cylonShipsHeld()`, "Negotiation"'s check, holds then too. The Pursuit
    track and the Cylon Fleet board stand still (`AdvancePursuitTrackEvent`, choices.md). After Galactica's return the
    track places no civilian ship (rule 14.5.4).
  - `DamageBattlestarEvent` does nothing, so every "damage Galactica" ends there, and `RepairEventProcessor.isDamaged` and
    `isAnyLocationDamaged`, which every repair of a location asks, are false.
  - No viper launches or activates (`canActivateUnmanned`, `isValidActivation`, `LaunchViperEvent`), and nobody pilots one.
    `DamageVipersEventProcessor.candidates`, which "Dogfight" and "Gas Giant" ask too, has only the "Reserves".
