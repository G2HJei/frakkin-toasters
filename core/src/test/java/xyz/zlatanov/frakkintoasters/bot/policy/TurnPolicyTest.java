package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import java.util.List;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.EngineRoomEvent;
import xyz.zlatanov.frakkintoasters.event.ActivateViperEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.location.colonialone.PresidentsOfficeEvent;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.ViperActivation;
import xyz.zlatanov.frakkintoasters.engine.journal.Journal;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.action.GrantEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.AttorneyEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.ConsolidatePowerEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.ExecutiveOrderEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.FullThrottleEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.MaximumFirepowerEvent;
import xyz.zlatanov.frakkintoasters.event.location.colonialone.AdministrationEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.ArmoryEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.BrigEvent;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.event.location.galactica.CommandEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.FTLControlEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.HangarDeckEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.WeaponsControlEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealPersonalGoalEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.LaunchViperEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.ship.AssaultRaptor;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.ship.ViperMarkVII;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.ScavengingForPartsEvent;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.MUST_LAUNCH_IN_VIPER;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.NOT_CYLON_SELF_DESTRUCTION;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.NOT_CYLON_USE_CAUTION;
import static xyz.zlatanov.frakkintoasters.state.character.Character.FELIX_GAETA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.HELENA_CAIN;
import static xyz.zlatanov.frakkintoasters.state.character.Character.KARA_STARBUCK_THRACE;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LAURA_ROSLIN;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LEE_APOLLO_ADAMA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.TOM_ZAREK;

class TurnPolicyTest extends PolicyHarness {

    private static final int GAETA  = 1;
    private static final int ROSLIN = 2;
    private static final int APOLLO = 4;

    private final TurnPolicy policy = new TurnPolicy();

    private BotMove move(Situation situation) {
        val proposal = policy.propose(situation).getFirst();
        assertTrue(Bot.listed(situation, proposal.move()), proposal.toString());
        return proposal.move();
    }

    // One space before the jump the roll risks 1 population, against the crises the track would still take.
    @Test
    void aHumanJumpsEarlyFromFtlControl() {
        moveTo(FTL_CONTROL, FELIX_GAETA);
        for (int space = 0; space < 4; space++) {
            galacticaBoard.advanceJumpPreparation();
        }

        assertEquals(new BotMove.Submit(new FTLControlEvent(GAETA)), move(decide(GAETA, ActionEvent.class)));
    }

    // At Kobol's 8 distance the next jump wins, unless the roll's 3 population take the last of it first (rule 16.1).
    @Test
    void theFinalJumpWaitsWhileItsRollMayTakeTheLastPopulation() {
        moveTo(FTL_CONTROL, FELIX_GAETA);
        game.reachDestination(DestinationCard.ASTEROID_FIELD);
        game.reachDestination(DestinationCard.CYLON_AMBUSH);
        game.reachDestination(DestinationCard.BARREN_PLANET);
        for (int space = 0; space < 3; space++) {
            galacticaBoard.advanceJumpPreparation();
        }
        galacticaBoard.decreasePopulation(galacticaBoard.population() - 4);
        assertEquals(new BotMove.Submit(new FTLControlEvent(GAETA)), move(decide(GAETA, ActionEvent.class)));

        galacticaBoard.decreasePopulation(1);
        assertNotEquals(new BotMove.Submit(new FTLControlEvent(GAETA)), move(decide(GAETA, ActionEvent.class)));
    }

    // The "Engine Room" already waits for this turn's next Crisis Card: a second activation adds nothing.
    @Test
    void theEngineRoomIsNotActivatedTwiceInATurn() {
        moveTo(ENGINE_ROOM, FELIX_GAETA);
        raiderAt(GALACTICA_SPACE_1);
        val first = new SkillCard(1, SkillCardType.LAUNCH_SCOUT);
        val second = new SkillCard(1, SkillCardType.REPAIR);
        hand(GAETA, first, second, new SkillCard(3, SkillCardType.CONSOLIDATE_POWER));
        val room = new EngineRoomEvent(GAETA, first, second);
        assertFalse(Double.isNaN(value(GAETA, room)));

        game.turn().activateEngineRoom();

        assertTrue(Double.isNaN(value(GAETA, room)));
    }

    // No Cylon ship around Galactica, nobody suspected and the Sleeper Agent phase to come: the two cards are worth
    // more kept for the checks than the jump track's space is now.
    @Test
    void theEngineRoomIsWorthLessInACalmGame() {
        moveTo(ENGINE_ROOM, FELIX_GAETA);
        val first = new SkillCard(1, SkillCardType.LAUNCH_SCOUT);
        val second = new SkillCard(1, SkillCardType.REPAIR);
        hand(GAETA, first, second, new SkillCard(3, SkillCardType.CONSOLIDATE_POWER));
        val room = new EngineRoomEvent(GAETA, first, second);
        val calm = value(GAETA, room);

        raiderAt(GALACTICA_SPACE_1);

        assertTrue(calm < value(GAETA, room), calm + " against " + value(GAETA, room));
    }

    // A raider next to a civilian ship destroys it when it activates; the other one only attacks Galactica.
    @Test
    void weaponsControlShootsTheRaiderThatThreatensACivilianShip() {
        moveTo(WEAPONS_CONTROL, FELIX_GAETA);
        val threat = raiderAt(GALACTICA_SPACE_1);
        civilianShipAt(GALACTICA_SPACE_1);
        raiderAt(GALACTICA_SPACE_4);

        assertEquals(new BotMove.Submit(new WeaponsControlEvent(GAETA, threat.id(), false)),
                move(decide(GAETA, ActionEvent.class)));
    }

    @Test
    void theMoveGoesWhereTheBestActionIs() {
        raiderAt(GALACTICA_SPACE_1);
        civilianShipAt(GALACTICA_SPACE_1);

        assertEquals(new BotMove.Submit(new MoveEvent(GAETA, WEAPONS_CONTROL, null)), move(decide(GAETA, MoveEvent.class)));
    }

    // A move to Colonial One costs a card: a human pays with his Treachery, which counts only against the checks,
    // rather than a weaker card of his own colors.
    @Test
    void aHumanPaysForAMoveWithHisTreachery() {
        val treachery = new SkillCard(3, SkillCardType.PERSONAL_VICES);
        val scout = new SkillCard(1, SkillCardType.LAUNCH_SCOUT);
        hand(GAETA, treachery, scout);

        assertTrue(value(GAETA, new MoveEvent(GAETA, PRESS_ROOM, treachery))
                > value(GAETA, new MoveEvent(GAETA, PRESS_ROOM, scout)));
    }

    // The "President's Office" draws 2 Politics Skill Cards for anyone there, not only the President: a move there
    // carries them.
    @Test
    void thePresidentsOfficeIsWorthItsDrawsToAnyone() {
        val situation = decide(GAETA, ActionEvent.class);
        val values = new ActionValues(situation, new Outcomes(situation));

        val draws = values.of(new PresidentsOfficeEvent(GAETA));
        assertTrue(draws > 0);
        assertTrue(values.location(PRESIDENTS_OFFICE) >= draws - 1e-9);
    }

    // Where a human goes to shoot the raider, a hidden Cylon moves to a draw: his cover without the help.
    @Test
    void aHiddenCylonMovesToANeutralAction() {
        raiderAt(GALACTICA_SPACE_1);
        civilianShipAt(GALACTICA_SPACE_1);
        hiddenCylon(GAETA);

        val situation = decide(GAETA, MoveEvent.class);
        val move = (BotMove.Submit) move(situation);
        assertTrue(neutral(situation, move.event()), move.event().toString());
    }

    // "Use Caution" holds once the fleet jumped 1 distance: kept to the end, it would cost the humans a population,
    // and at 3 that is too much to risk.
    @Test
    void aHumanRevealsHisPersonalGoalAsSoonAsHeCan() {
        moveTo(WEAPONS_CONTROL, FELIX_GAETA);
        raiderAt(GALACTICA_SPACE_1);
        player(GAETA).loyaltyCards().addOnTop(NOT_CYLON_USE_CAUTION);
        game.reachDestination(DestinationCard.ICY_MOON);
        galacticaBoard.decreasePopulation(galacticaBoard.population() - 3);

        val move = move(decide(GAETA, ActionEvent.class));
        assertTrue(move instanceof BotMove.Submit(RevealPersonalGoalEvent goal) && goal.card() == NOT_CYLON_USE_CAUTION,
                move.toString());
    }

    // Revealed short of 7 distance, a goal draws a new Loyalty Card: with the population above 3 he keeps it until then.
    @Test
    void aHumanKeepsHisPersonalGoalShortOf7DistanceWhileItsResourceIsSafe() {
        player(GAETA).loyaltyCards().addOnTop(NOT_CYLON_USE_CAUTION);
        game.reachDestination(DestinationCard.ICY_MOON);
        assertFalse(move(decide(GAETA, ActionEvent.class)) instanceof BotMove.Submit(RevealPersonalGoalEvent ignored));

        game.reachDestination(DestinationCard.ASTEROID_FIELD);
        game.reachDestination(DestinationCard.CYLON_AMBUSH);
        val move = move(decide(GAETA, ActionEvent.class));
        assertTrue(move instanceof BotMove.Submit(RevealPersonalGoalEvent goal) && goal.card() == NOT_CYLON_USE_CAUTION,
                move.toString());
    }

    @Test
    void aHiddenCylonKeepsHisPersonalGoal() {
        hiddenCylon(GAETA);
        player(GAETA).loyaltyCards().addOnTop(NOT_CYLON_USE_CAUTION);
        game.reachDestination(DestinationCard.ICY_MOON);

        assertFalse(move(decide(GAETA, ActionEvent.class)) instanceof BotMove.Submit(RevealPersonalGoalEvent ignored));
    }

    // "Self Destruction" holds in "Sickbay": moving out first would lose it.
    @Test
    void aHumanStaysInSickbayToRevealSelfDestruction() {
        moveTo(SICKBAY, FELIX_GAETA);
        raiderAt(GALACTICA_SPACE_1);
        civilianShipAt(GALACTICA_SPACE_1);
        val movement = choose(GAETA, new PlayerDecisionEvent<>(GAETA, MoveEvent.class), new NoOpEvent(GAETA));
        assertTrue(move(movement) instanceof BotMove.Choose(int option, var ignored) && option == 0);

        player(GAETA).loyaltyCards().addOnTop(NOT_CYLON_SELF_DESTRUCTION);

        assertEquals(new BotMove.Choose(1, null),
                move(choose(GAETA, new PlayerDecisionEvent<>(GAETA, MoveEvent.class), new NoOpEvent(GAETA))));
    }

    // Nobody holds a card for the "Brig"'s check, but a fail costs nothing: he tries it rather than let the action go.
    // His "Coup" would take him out first, so it is spent.
    @Test
    void aHumanInTheBrigTriesItsCheckRatherThanLetTheActionGo() {
        moveTo(BRIG, FELIX_GAETA);
        game.player(GAETA).exhaustMiracleToken();

        assertEquals(new BotMove.Choose(0, new BrigEvent(GAETA)),
                move(choose(GAETA, new PlayerDecisionEvent<>(GAETA, ActionEvent.class), new NoOpEvent(GAETA))));
    }

    // A granted movement or action: staying lets the action go.
    @Test
    void aGrantedMovementOrActionIsNotLetGo() {
        moveTo(RESEARCH_LAB, FELIX_GAETA);

        assertNotEquals(2, ((BotMove.Choose) move(choose(GAETA, new PlayerDecisionEvent<>(GAETA, ActionEvent.class),
                new PlayerDecisionEvent<>(GAETA, MoveEvent.class), new NoOpEvent(GAETA)))).option());
    }

    // Three raiders beside a civilian ship with the population low: a viper holds off two, the third destroys it, so
    // shooting one saves less than sending the ship back to the deck.
    @Test
    void aViperEscortsTheCivilianShipTheRaidersWouldReach() {
        galacticaBoard.decreasePopulation(galacticaBoard.population() - 4);
        val viper = viperAt(GALACTICA_SPACE_1);
        val ship = civilianShipAt(GALACTICA_SPACE_1);
        for (int raider = 0; raider < 3; raider++) {
            raiderAt(GALACTICA_SPACE_1);
        }

        assertEquals(new BotMove.Submit(new ActivateViperEvent(GAETA, ViperActivation.escort(viper.id(), ship.id()))),
                move(decide(GAETA, ActivateViperEvent.class)));
    }

    // At "Communications" Gaeta moves the civilian ships from the raiders: an "Executive Order" for him counts more with
    // more of them in danger.
    @Test
    void anExecutiveOrderCountsMoreForTheHumanAtCommunicationsWithMoreCivilianShipsInDanger() {
        moveTo(COMMUNICATIONS, FELIX_GAETA);
        val order = new ExecutiveOrderEvent(ROSLIN, new SkillCard(1, SkillCardType.EXECUTIVE_ORDER), GAETA);
        civilianShipAt(GALACTICA_SPACE_1);
        raiderAt(GALACTICA_SPACE_1);
        val one = value(ROSLIN, order);
        civilianShipAt(GALACTICA_SPACE_1);
        civilianShipAt(GALACTICA_SPACE_1);
        raiderAt(GALACTICA_SPACE_1);
        raiderAt(GALACTICA_SPACE_1);

        assertTrue(value(ROSLIN, order) > one, one + " against " + value(ROSLIN, order));
    }

    // In a battle an "Executive Order" goes to one who flies: the pilot in the "Hangar Deck", not one who is elsewhere.
    @Test
    void anExecutiveOrderInABattleCountsMoreForThePilotInTheHangarDeck() {
        val order = new ExecutiveOrderEvent(ROSLIN, new SkillCard(1, SkillCardType.EXECUTIVE_ORDER), APOLLO);
        for (int raider = 0; raider < 5; raider++) {
            raiderAt(GALACTICA_SPACE_1);
        }
        val pilot = value(ROSLIN, order);
        moveTo(RESEARCH_LAB, LEE_APOLLO_ADAMA);

        assertTrue(pilot > value(ROSLIN, order), pilot + " against " + value(ROSLIN, order));
    }

    // He draws his cards and not 1 at his turn once he is out of "Sickbay".
    @Test
    void anExecutiveOrderTakesATrustedPlayerOutOfSickbay() {
        val order = new ExecutiveOrderEvent(ROSLIN, new SkillCard(1, SkillCardType.EXECUTIVE_ORDER), APOLLO);
        moveTo(ADMINISTRATION, LEE_APOLLO_ADAMA);
        val idle = value(ROSLIN, order);
        moveTo(SICKBAY, LEE_APOLLO_ADAMA);
        assertTrue(value(ROSLIN, order) > idle + 0.5, value(ROSLIN, order) + " against " + idle);

        hiddenCylon(APOLLO);
        looksAt(ROSLIN, APOLLO);
        assertTrue(value(ROSLIN, order) < 0, "" + value(ROSLIN, order));
    }

    // Its action takes two of his Skill Cards: without them he would let both actions go.
    @Test
    void anExecutiveOrderCountsTheEngineRoomOnlyForWhoHoldsItsTwoCards() {
        looksAt(ROSLIN, APOLLO);
        moveTo(ENGINE_ROOM, LEE_APOLLO_ADAMA);
        raiderAt(GALACTICA_SPACE_1);
        val order = new ExecutiveOrderEvent(ROSLIN, new SkillCard(1, SkillCardType.EXECUTIVE_ORDER), APOLLO);
        hand(APOLLO, new SkillCard(1, SkillCardType.REPAIR));
        assertEquals(0, location(ROSLIN, ENGINE_ROOM, APOLLO));
        val one = value(ROSLIN, order);

        hand(APOLLO, new SkillCard(1, SkillCardType.REPAIR));
        assertTrue(value(ROSLIN, order) > one, one + " against " + value(ROSLIN, order));
    }

    // Once the fleet has jumped, his second action finds the jump track at its start.
    @Test
    void anExecutiveOrderCountsTheJumpOnce() {
        looksAt(ROSLIN, APOLLO);
        moveTo(FTL_CONTROL, LEE_APOLLO_ADAMA);
        for (int space = 0; space < 4; space++) {
            galacticaBoard.advanceJumpPreparation();
        }
        raiderAt(GALACTICA_SPACE_1);
        val order = new ExecutiveOrderEvent(ROSLIN, new SkillCard(1, SkillCardType.EXECUTIVE_ORDER), APOLLO);
        val jump = location(ROSLIN, FTL_CONTROL, APOLLO);
        val ordered = value(ROSLIN, order);
        raiderAt(GALACTICA_SPACE_1);

        assertTrue(location(ROSLIN, FTL_CONTROL, APOLLO) > jump);
        assertEquals(location(ROSLIN, FTL_CONTROL, APOLLO) - jump, value(ROSLIN, order) - ordered, 0.01);
    }

    // "Bent on Revenge", "Convicted Criminal" and "Terminal Illness".
    @Test
    void anExecutiveOrderCountsNoLocationHisSheetKeepsHimFrom() {
        for (int space = 0; space < 4; space++) {
            galacticaBoard.advanceJumpPreparation();
        }
        assertTrue(location(GAETA, FTL_CONTROL, APOLLO) > 0);
        plays(APOLLO, HELENA_CAIN);
        assertEquals(0, location(GAETA, FTL_CONTROL, APOLLO));

        plays(APOLLO, TOM_ZAREK);
        assertTrue(location(GAETA, RESEARCH_LAB, APOLLO) > 0);
        moveTo(RESEARCH_LAB, FELIX_GAETA);
        assertEquals(0, location(GAETA, RESEARCH_LAB, APOLLO));

        hand(ROSLIN, new SkillCard(1, SkillCardType.CONSOLIDATE_POWER));
        assertEquals(0, location(GAETA, PRESIDENTS_OFFICE, ROSLIN));
        hand(ROSLIN, new SkillCard(1, SkillCardType.CONSOLIDATE_POWER));
        assertTrue(location(GAETA, PRESIDENTS_OFFICE, ROSLIN) > 0);
    }

    private void plays(int player, Character character) {
        player(player).removeCharacter();
        player(player).character(character);
        moveTo(ADMINISTRATION, character);
    }

    // what its action is worth to the seat with the other player at it
    private double location(int seat, Location location, int other) {
        val situation = decide(seat, ActionEvent.class);
        return new ActionValues(situation, new Outcomes(situation)).location(location, situation.player(other));
    }

    @Test
    void whoIsOrderedOutOfSickbayMovesThoughHeCouldActThere() {
        hand(APOLLO, new SkillCard(1, SkillCardType.CONSOLIDATE_POWER));

        assertEquals(1, orderedOption(LEE_APOLLO_ADAMA, ARMORY));
        assertEquals(0, orderedOption(LEE_APOLLO_ADAMA, SICKBAY));
    }

    // "Scavenging for Parts" takes a civilian ship back to its deck.
    @Test
    void aHumanScavengesTheCivilianShipInMostDanger() {
        val safe = civilianShipAt(GALACTICA_SPACE_4);
        val threatened = civilianShipAt(GALACTICA_SPACE_1);
        for (int raider = 0; raider < 3; raider++) {
            raiderAt(GALACTICA_SPACE_1);
        }

        assertTrue(Double.isNaN(value(GAETA, new ScavengingForPartsEvent(GAETA, safe.id()))));
        assertFalse(Double.isNaN(value(GAETA, new ScavengingForPartsEvent(GAETA, threatened.id()))));
    }

    // On another player's turn he acts on an "Executive Order", for the civilian ships before anything else.
    @Test
    void theTargetOfAnExecutiveOrderCountsWhatGuardsTheCivilianShipsMore() {
        civilianShipAt(GALACTICA_SPACE_2);
        raiderAt(GALACTICA_SPACE_2);
        moveTo(COMMUNICATIONS, LEE_APOLLO_ADAMA);
        moveTo(ARMORY, FELIX_GAETA);
        val command = new CommandEvent(APOLLO);
        viperAt(GALACTICA_SPACE_2);
        val ordered = value(APOLLO, command);
        game.turn().currentPlayerNumber(APOLLO);

        assertTrue(ordered > value(APOLLO, command), ordered + " against " + value(APOLLO, command));
    }

    @Test
    void twoActionsAreBetterThanAMoveAndOne() {
        hand(GAETA, new SkillCard(1, SkillCardType.CONSOLIDATE_POWER));

        assertEquals(1, orderedOption(FELIX_GAETA, COMMAND));
    }

    // Where nothing is worth an action he moves first.
    @Test
    void whoHasNoActionWhereHeStandsMovesFirst() {
        assertEquals(0, orderedOption(LEE_APOLLO_ADAMA, SICKBAY));
    }

    // which option of an "Executive Order" its target takes: 0 to move and act, 1 to act twice
    private int orderedOption(Character target, Location at) {
        moveTo(at, target);
        val seat = target == FELIX_GAETA ? GAETA : APOLLO;
        val act = new Followup.Single(new GrantEvent(seat, GrantEvent.Grant.ACTION, GrantEvent.GrantedBy.EXECUTIVE_ORDER));
        val move = new Followup.Single(new GrantEvent(seat, GrantEvent.Grant.MOVE, GrantEvent.GrantedBy.EXECUTIVE_ORDER));
        return ((BotMove.Choose) policy.propose(chooseOf(seat, new Followup.AllOf(List.of(move, act)),
                new Followup.AllOf(List.of(act, act)))).getFirst().move()).option();
    }

    // Apollo launches from the "Hangar Deck" to escort the civilian ship the raiders are next to.
    @Test
    void aPilotLaunchesForTheCivilianShipsInDanger() {
        civilianShipAt(GALACTICA_SPACE_2);
        raiderAt(GALACTICA_SPACE_1);

        assertEquals(new BotMove.Submit(new HangarDeckEvent(APOLLO)), move(decide(APOLLO, ActionEvent.class)));
    }

    // Raiders destroy an assault raptor only on a 7 or 8, and it hits a basestar twice as often as a viper.
    @Test
    void aPilotLaunchesInAnAssaultRaptor() {
        raiderAt(GALACTICA_SPACE_1);

        val move = move(decide(APOLLO, LaunchViperEvent.class, MUST_LAUNCH_IN_VIPER));

        assertTrue(move instanceof BotMove.Submit(LaunchViperEvent launch)
                && launch.shipType() == ShipType.ASSAULT_RAPTOR, move.toString());
    }

    // Without an assault raptor in the "Reserves" a pilot launches in a Mark II, leaving the Mark VII to the unmanned
    // launches.
    @Test
    void aPilotLaunchesInAMarkIIRatherThanAMarkVII() {
        raiderAt(GALACTICA_SPACE_1);
        galacticaBoard.addToReserves(new ViperMarkVII(90));
        while (galacticaBoard.removeFromReserves(AssaultRaptor.class).isPresent()) {
            // all of them
        }

        val move = move(decide(APOLLO, LaunchViperEvent.class, MUST_LAUNCH_IN_VIPER));

        assertTrue(move instanceof BotMove.Submit(LaunchViperEvent launch) && launch.shipType() == ShipType.VIPER,
                move.toString());
    }

    // An unmanned launch takes a Mark VII first, then a Mark II, before an assault raptor.
    @Test
    void anUnmannedLaunchTakesAMarkVIIThenAMarkII() {
        civilianShipAt(GALACTICA_SPACE_1);
        raiderAt(GALACTICA_SPACE_1);
        galacticaBoard.addToReserves(new ViperMarkVII(90));
        assertEquals(ShipType.VIPER_MARK_VII, launchedType(move(choose(GAETA,
                new PlayerDecisionEvent<>(GAETA, ActivateViperEvent.class), new NoOpEvent(GAETA)))));

        galacticaBoard.removeFromReserves(ViperMarkVII.class).orElseThrow();
        assertEquals(ShipType.VIPER, launchedType(move(choose(GAETA,
                new PlayerDecisionEvent<>(GAETA, ActivateViperEvent.class), new NoOpEvent(GAETA)))));
    }

    private static ShipType launchedType(BotMove move) {
        return move instanceof BotMove.Choose(int ignored, ActivateViperEvent viper)
                && viper.activation().launchLocation() != null ? viper.activation().launchShipType() : null;
    }

    // A heavy raider in a launch area boards Galactica when it next activates: Apollo launches beside it, though the
    // civilian ship is nearer the other launch area.
    @Test
    void aPilotLaunchesNextToAHeavyRaiderInALaunchArea() {
        civilianShipAt(GALACTICA_SPACE_1);
        heavyRaiderAt(GALACTICA_SPACE_4);

        assertEquals(GALACTICA_SPACE_4, launchArea(move(decide(APOLLO, LaunchViperEvent.class, MUST_LAUNCH_IN_VIPER))));
    }

    // Nothing to shoot yet: Apollo launches closer to the civilian ships, which the raiders come for.
    @Test
    void aPilotLaunchesCloserToTheCivilianShips() {
        civilianShipAt(GALACTICA_SPACE_5_6);
        assertEquals(GALACTICA_SPACE_4, launchArea(move(decide(APOLLO, LaunchViperEvent.class, MUST_LAUNCH_IN_VIPER))));

        civilianShipAt(GALACTICA_SPACE_1);
        civilianShipAt(GALACTICA_SPACE_1);
        assertEquals(GALACTICA_SPACE_2, launchArea(move(decide(APOLLO, LaunchViperEvent.class, MUST_LAUNCH_IN_VIPER))));
    }

    // One pilot in space is enough: while Starbuck flies, Apollo neither takes the "Hangar Deck"'s action nor a
    // crisis's offer to launch, though the raiders are next to a civilian ship.
    @Test
    void aPilotStaysAboardWhileAnotherFlies() {
        civilianShipAt(GALACTICA_SPACE_2);
        raiderAt(GALACTICA_SPACE_1);
        ops.player(GAETA).removeCharacter();
        player(GAETA).character(KARA_STARBUCK_THRACE);
        moveTo(HANGAR_DECK, KARA_STARBUCK_THRACE);
        ops.player(GAETA).pilot(viperAt(GALACTICA_SPACE_5_6).id());

        val action = move(choose(APOLLO, new PlayerDecisionEvent<>(APOLLO, ActionEvent.class), new NoOpEvent(APOLLO)));
        assertFalse(action instanceof BotMove.Choose(int ignored, HangarDeckEvent hangarDeck), action.toString());
        assertEquals(0, value(APOLLO, new MoveEvent(APOLLO, HANGAR_DECK, null)));
        val offer = choose(APOLLO, new PlayerDecisionEvent<>(APOLLO, LaunchViperEvent.class, MUST_LAUNCH_IN_VIPER),
                new NoOpEvent(APOLLO));
        assertEquals(new BotMove.Choose(1, null), move(offer));
    }

    // Nothing to shoot where he flies: he keeps his fighter in space rather than land for an action aboard.
    @Test
    void aPilotStaysInHisFighter() {
        game.turn().currentPlayerNumber(APOLLO);
        ops.player(APOLLO).pilot(viperAt(GALACTICA_SPACE_5_6).id());

        val move = move(choose(APOLLO, new PlayerDecisionEvent<>(APOLLO, MoveEvent.class), new NoOpEvent(APOLLO)));

        assertFalse(move instanceof BotMove.Choose(int ignored, MoveEvent landing)
                && !landing.destination().isSpaceLocation(), move.toString());
    }

    // Apollo flew his viper from area 4 to area 7-8 in his turn: flying it straight back would undo the move, whether as
    // his move, his viper's activation or "Full Throttle". Another area stays open.
    @Test
    void aPilotDoesNotFlyStraightBackToTheAreaHeLeftThisTurn() {
        game.turn().currentPlayerNumber(APOLLO);
        raiderAt(GALACTICA_SPACE_4);
        val viper = launched(APOLLO, GALACTICA_SPACE_4);
        ops.player(APOLLO).pilot(viper);
        val back = new ActivateViperEvent(APOLLO, ViperActivation.move(viper, GALACTICA_SPACE_4));
        assertFalse(Double.isNaN(value(APOLLO, back)));

        flown(APOLLO, viper, GALACTICA_SPACE_7_8);

        assertTrue(Double.isNaN(value(APOLLO, back)));
        assertTrue(Double.isNaN(value(APOLLO, new MoveEvent(APOLLO, GALACTICA_SPACE_4, null))));
        assertTrue(Double.isNaN(value(APOLLO, new FullThrottleEvent(APOLLO,
                new SkillCard(1, SkillCardType.FULL_THROTTLE), GALACTICA_SPACE_4))));
        assertFalse(Double.isNaN(value(APOLLO,
                new ActivateViperEvent(APOLLO, ViperActivation.move(viper, GALACTICA_SPACE_5_6)))));
    }

    // An unmanned viper sits with a civilian ship the raiders come for: it escorts it rather than launch another.
    @Test
    void aViperEscortsRatherThanLaunchAnother() {
        val civilian = civilianShipAt(GALACTICA_SPACE_1);
        raiderAt(GALACTICA_SPACE_1);
        raiderAt(GALACTICA_SPACE_2);
        viperAt(GALACTICA_SPACE_1);

        val move = move(choose(GAETA, new PlayerDecisionEvent<>(GAETA, ActivateViperEvent.class), new NoOpEvent(GAETA)));

        assertFalse(launches(move), move.toString());
        assertTrue(move instanceof BotMove.Choose(int ignored, ActivateViperEvent viper)
                && Integer.valueOf(civilian.id()).equals(viper.activation().escortCivilianShipId()), move.toString());
    }

    // Apollo flies with two raiders in his area and "Maximum Firepower" in hand: the card attacks for his action, not the
    // viper's single attack. With one raider he keeps the card.
    @Test
    void aPilotPlaysMaximumFirepowerRatherThanAttackOnce() {
        game.turn().currentPlayerNumber(APOLLO);
        val viper = viperAt(GALACTICA_SPACE_5_6);
        ops.player(APOLLO).pilot(viper.id());
        raiderAt(GALACTICA_SPACE_5_6);
        hand(APOLLO, new SkillCard(5, SkillCardType.MAXIMUM_FIREPOWER));

        assertInstanceOf(ActivateViperEvent.class, chosen(move(choose(APOLLO,
                new PlayerDecisionEvent<>(APOLLO, ActivateViperEvent.class),
                new PlayerDecisionEvent<>(APOLLO, ActionEvent.class), new NoOpEvent(APOLLO)))));

        raiderAt(GALACTICA_SPACE_5_6);
        val move = move(choose(APOLLO, new PlayerDecisionEvent<>(APOLLO, ActivateViperEvent.class),
                new PlayerDecisionEvent<>(APOLLO, ActionEvent.class), new NoOpEvent(APOLLO)));

        assertInstanceOf(MaximumFirepowerEvent.class, chosen(move), move.toString());
    }

    // The raider is three areas from the one civilian ship in space: an unmanned viper has nothing to guard yet.
    @Test
    void anUnmannedViperStaysInTheReservesWhileNothingNeedsIt() {
        civilianShipAt(GALACTICA_SPACE_1);
        raiderAt(GALACTICA_SPACE_7_8);

        assertFalse(launches(move(choose(GAETA, new PlayerDecisionEvent<>(GAETA, ActivateViperEvent.class),
                new NoOpEvent(GAETA)))));
        assertEquals(0, value(GAETA, new CommandEvent(GAETA, false)));
    }

    @Test
    void anUnmannedViperLaunchesForACivilianShipTheRaidersReach() {
        civilianShipAt(GALACTICA_SPACE_1);
        raiderAt(GALACTICA_SPACE_3);

        assertTrue(launches(move(choose(GAETA, new PlayerDecisionEvent<>(GAETA, ActivateViperEvent.class),
                new NoOpEvent(GAETA)))));
    }

    // Nothing threatens them yet, but the raiders come for civilian ships, and three are many to escort.
    @Test
    void anUnmannedViperLaunchesToEscortManyCivilianShips() {
        for (int ship = 0; ship < 3; ship++) {
            civilianShipAt(GALACTICA_SPACE_5_6);
        }

        assertTrue(launches(move(choose(GAETA, new PlayerDecisionEvent<>(GAETA, ActivateViperEvent.class),
                new NoOpEvent(GAETA)))));
    }

    // Apollo flies an assault raptor: he lands aboard only with Galactica's space clear, no Cylon ship in it and 2
    // civilian ships at most; a move to another area is always his.
    @Test
    void aRaptorPilotLandsOnlyWithTheSpaceClear() {
        ops.player(APOLLO).pilot(assaultRaptorAt(GALACTICA_SPACE_2).id());
        civilianShipAt(GALACTICA_SPACE_1);
        civilianShipAt(GALACTICA_SPACE_1);
        val landing = new MoveEvent(APOLLO, COMMAND, null);
        assertFalse(Double.isNaN(value(APOLLO, landing)));

        civilianShipAt(GALACTICA_SPACE_1);
        assertTrue(Double.isNaN(value(APOLLO, landing)));
    }

    @Test
    void aRaptorPilotStaysOutWhileACylonShipIsInSpace() {
        ops.player(APOLLO).pilot(assaultRaptorAt(GALACTICA_SPACE_2).id());
        raiderAt(GALACTICA_SPACE_7_8);

        assertTrue(Double.isNaN(value(APOLLO, new MoveEvent(APOLLO, COMMAND, null))));
        assertFalse(Double.isNaN(value(APOLLO, new MoveEvent(APOLLO, GALACTICA_SPACE_4, null))));
    }

    // A viper's pilot isn't held: he lands as the action aboard is worth it.
    @Test
    void aViperPilotMayLandWhileACylonShipIsInSpace() {
        ops.player(APOLLO).pilot(viperAt(GALACTICA_SPACE_2).id());
        raiderAt(GALACTICA_SPACE_7_8);

        assertFalse(Double.isNaN(value(APOLLO, new MoveEvent(APOLLO, COMMAND, null))));
    }

    // The further a centurion is along the track, the harder a human attacks it: beyond the steps it has come.
    @Test
    void theArmoryCountsMoreTheFurtherTheCenturion() {
        val id = centurionOnSpace(1);
        val second = value(GAETA, new ArmoryEvent(GAETA, id, false));
        galacticaBoard.advanceBoardingParty();

        assertTrue(value(GAETA, new ArmoryEvent(GAETA, id, false)) > 2 * second);
    }

    // On the track's last space a centurion's next step loses the game: Gaeta goes to the "Armory" for it rather than
    // to "FTL Control", which would jump from the -1 space.
    @Test
    void aCenturionOnTheLastSpaceIsAMust() {
        centurionOnSpace(3);
        for (int space = 0; space < 4; space++) {
            galacticaBoard.advanceJumpPreparation();
        }

        assertEquals(new BotMove.Choose(0, new MoveEvent(GAETA, ARMORY, null)),
                move(choose(GAETA, new PlayerDecisionEvent<>(GAETA, MoveEvent.class), new NoOpEvent(GAETA))));
    }

    // Only a jump that wins the game comes before it.
    @Test
    void aJumpThatWinsComesBeforeTheLastCenturion() {
        centurionOnSpace(3);
        game.reachDestination(DestinationCard.ASTEROID_FIELD);
        game.reachDestination(DestinationCard.CYLON_AMBUSH);
        game.reachDestination(DestinationCard.BARREN_PLANET);
        for (int space = 0; space < 4; space++) {
            galacticaBoard.advanceJumpPreparation();
        }

        assertEquals(new BotMove.Choose(0, new MoveEvent(GAETA, FTL_CONTROL, null)),
                move(choose(GAETA, new PlayerDecisionEvent<>(GAETA, MoveEvent.class), new NoOpEvent(GAETA))));
    }

    // From the -3 space the roll loses 3 population on a 6 or less: Gaeta jumps only with the Cylon ships pressing,
    // fewer of them with raiders next to a civilian ship and Galactica badly damaged.
    @Test
    void ftlControlFromMinus3WaitsForAThreat() {
        moveTo(FTL_CONTROL, FELIX_GAETA);
        galacticaBoard.advanceJumpPreparation().advanceJumpPreparation().advanceJumpPreparation();
        raiderAt(GALACTICA_SPACE_5_6);
        raiderAt(GALACTICA_SPACE_5_6);
        civilianShipAt(GALACTICA_SPACE_1);
        assertTrue(value(GAETA, new FTLControlEvent(GAETA)) < 0);

        raiderAt(GALACTICA_SPACE_1);
        galacticaBoard.damage(ARMORY).damage(RESEARCH_LAB).damage(COMMUNICATIONS);
        assertTrue(value(GAETA, new FTLControlEvent(GAETA)) > 0);
    }

    // "Administration" draws a Mutiny Card: with one in his hand already it would send Gaeta to the "Brig".
    @Test
    void noActionOfHisOwnSendsTheBotToTheBrig() {
        assertTrue(value(GAETA, new AdministrationEvent(GAETA)) > ActionValues.INTO_BRIG);

        player(GAETA).mutinyCards().addOnTop(MutinyCard.PANIC);
        assertEquals(ActionValues.INTO_BRIG, value(GAETA, new AdministrationEvent(GAETA)));
    }

    // A move between ships pays a card: from a small hand the action there has to be worth the card and more; a hand
    // the limit would cut anyway pays nothing.
    @Test
    void aMoveBetweenShipsAsksMoreOfASmallHand() {
        val card = new SkillCard(1, SkillCardType.CONSOLIDATE_POWER);
        hand(GAETA, card);
        val small = value(GAETA, new MoveEvent(GAETA, PRESS_ROOM, card));
        for (int more = 0; more < 9; more++) {
            hand(GAETA, new SkillCard(2, SkillCardType.REPAIR));
        }

        assertTrue(value(GAETA, new MoveEvent(GAETA, PRESS_ROOM, card)) - small > 0.5);
    }

    // Gaeta moved to "Command" for the vipers: it is one of the best three, so he takes it rather than a "Consolidate
    // Power" worth a little more.
    @Test
    void theBotTakesTheActionItMovedFor() {
        raiderAt(GALACTICA_SPACE_5_6);
        civilianShipAt(GALACTICA_SPACE_3);
        // a hand over the limit: the card costs him nothing
        for (int card = 0; card < 12; card++) {
            hand(GAETA, new SkillCard(1, SkillCardType.CONSOLIDATE_POWER));
        }
        assertInstanceOf(ConsolidatePowerEvent.class, submitted(turnAnswer()));

        moveTo(RESEARCH_LAB, FELIX_GAETA);
        moved(GAETA, FELIX_GAETA, COMMAND);
        assertInstanceOf(CommandEvent.class, submitted(turnAnswer()));
    }

    private BotMove turnAnswer() {
        return Bot.of(policy).answer(decideInput(GAETA, ActionEvent.class)).move();
    }

    // "Attorney" takes Gaeta out of the "Brig", where it would leave one he knows to be a Cylon.
    @Test
    void attorneyTakesTheSeatOutOfTheBrig() {
        moveTo(BRIG, FELIX_GAETA);
        assertTrue(value(GAETA, new AttorneyEvent(GAETA, GAETA, COMMAND)) > 0);

        moveTo(PRESIDENTS_OFFICE, FELIX_GAETA);
        moveTo(BRIG, LAURA_ROSLIN);
        hiddenCylon(ROSLIN);
        looksAt(GAETA, ROSLIN);
        assertTrue(value(GAETA, new AttorneyEvent(GAETA, ROSLIN, COMMAND)) < 0);
    }

    // Two at one location act on the same threat, and one crisis hits both: Gaeta moves where nobody stands.
    @Test
    void aHumanMovesWhereNobodyStands() {
        val alone = value(GAETA, new MoveEvent(GAETA, WEAPONS_CONTROL, null));
        moveTo(WEAPONS_CONTROL, LAURA_ROSLIN);

        assertTrue(value(GAETA, new MoveEvent(GAETA, WEAPONS_CONTROL, null)) < alone - 0.2);
    }

    // With a centurion two spaces from the end of its track, everyone may go to the "Armory".
    @Test
    void theArmoryTakesASecondHumanWithACenturionNearTheEnd() {
        centurionOnSpace(1);
        moveTo(ARMORY, LAURA_ROSLIN);
        val early = value(GAETA, new MoveEvent(GAETA, ARMORY, null));
        moveTo(COMMAND, LAURA_ROSLIN);
        assertTrue(value(GAETA, new MoveEvent(GAETA, ARMORY, null)) > early + 0.2);

        galacticaBoard.advanceBoardingParty();
        val near = value(GAETA, new MoveEvent(GAETA, ARMORY, null));
        moveTo(ARMORY, LAURA_ROSLIN);
        assertEquals(near, value(GAETA, new MoveEvent(GAETA, ARMORY, null)), 1e-9);
    }

    // At the "Captain's Cabin" everyone names Politics, a hidden Cylon too until he means to reveal: morale at 3, his
    // "Reduce Morale" nearly pays for it.
    @Test
    void onlyACylonWhoMeansToRevealNamesTreacheryAtTheCaptainsCabin() {
        assertEquals(SkillCardColor.POLITICS, cabinColor(GAETA));
        hiddenCylon(GAETA);
        assertEquals(SkillCardColor.POLITICS, cabinColor(GAETA));

        galacticaBoard.decreaseMorale(galacticaBoard.morale() - 3);
        assertEquals(SkillCardColor.TREACHERY, cabinColor(GAETA));
    }

    private SkillCardColor cabinColor(int seat) {
        val situation = decide(seat, ActionEvent.class);
        return new ActionValues(situation, new Outcomes(situation)).cabinColor();
    }

    private int centurionOnSpace(int space) {
        val centurion = centurion();
        galacticaBoard.boardGalactica(centurion);
        for (int step = 0; step < space; step++) {
            galacticaBoard.advanceBoardingParty();
        }
        return centurion.id();
    }

    // The seat's move in its turn, as its log shows it.
    private void moved(int seat, Character character, Location to) {
        journal.openScope(new MoveEvent(seat, to, null), seat, Journal.ROOT_SCOPE);
        ops.player(character).moveTo(to);
        journal.closeScope(Followup.NONE);
    }

    // A viper launched into the area, as the log shows it: the seat's memory knows where it is from then on.
    private int launched(int seat, Location area) {
        journal.openScope(new LaunchViperEvent(seat, ShipType.VIPER, area), seat, Journal.ROOT_SCOPE);
        val viper = ops.galactica().launchHumanFighter(ShipType.VIPER, area, null);
        journal.closeScope(Followup.NONE);
        return viper;
    }

    // The seat flies its fighter to the area in its turn, as its log shows it.
    private void flown(int seat, int fighter, Location to) {
        journal.openScope(new MoveEvent(seat, to, null), seat, Journal.ROOT_SCOPE);
        ops.ship(fighter).moveTo(to);
        journal.closeScope(Followup.NONE);
    }

    private static Event chosen(BotMove move) {
        return move instanceof BotMove.Choose(int ignored, Event then) ? then : null;
    }

    private static Event submitted(BotMove move) {
        return move instanceof BotMove.Submit(Event event) ? event : null;
    }

    private static Location launchArea(BotMove move) {
        return move instanceof BotMove.Submit(LaunchViperEvent launch) ? launch.location() : null;
    }

    private static boolean launches(BotMove move) {
        return move instanceof BotMove.Choose(int ignored, ActivateViperEvent viper)
                && viper.activation().launchLocation() != null;
    }

    private double value(int seat, Event event) {
        val situation = decide(seat, ActionEvent.class);
        return new ActionValues(situation, new Outcomes(situation)).of(event);
    }

    // Three locations damaged: Gaeta takes his "Repair" to one of them.
    @Test
    void aHumanMovesToADamagedLocationToRepairIt() {
        galacticaBoard.damage(ARMORY).damage(RESEARCH_LAB).damage(COMMUNICATIONS).damage(WEAPONS_CONTROL);
        hand(GAETA, new SkillCard(1, SkillCardType.REPAIR));

        val move = (MoveEvent) submitted(move(decide(GAETA, MoveEvent.class)));

        assertTrue(List.of(ARMORY, RESEARCH_LAB, COMMUNICATIONS, WEAPONS_CONTROL).contains(move.destination()),
                move.toString());
    }
}
