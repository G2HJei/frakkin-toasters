package xyz.zlatanov.frakkintoasters.engine.journal;

import java.util.List;
import lombok.val;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.Fact;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.operation.GameOps;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.Die;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.ResourceModifiers;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollKind;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.BeforeRaidersActivate;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterDieRoll;
import xyz.zlatanov.frakkintoasters.state.interrupt.PlayedInterruptCard;
import xyz.zlatanov.frakkintoasters.state.interrupt.UsedRollAbility;
import xyz.zlatanov.frakkintoasters.state.ship.*;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import static xyz.zlatanov.frakkintoasters.event.Followup.*;
import static xyz.zlatanov.frakkintoasters.state.GameStep.CRISIS;
import static xyz.zlatanov.frakkintoasters.state.GameStep.RECEIVE_SKILLS;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.STRATEGIC_PLANNING;

/**
 * A game that uses every kind of op: setup shuffles, draws, a skill check, ship damage and destruction, a Cylon attack,
 * a die roll. It records every kind of fact. One of its scopes has no event, so only {@link GameReplayer} can rebuild
 * it, not {@code GameEngine.restore}.
 */
public final class ScriptedScenario {

    private ScriptedScenario() {
    }

    public static Game play(Journal journal) {
        val game = Game.builder()
                .randomness(Randomness.seeded(7))
                .die(new Die(Randomness.seeded(8)))
                .build();
        val ops = new GameOps(game, new FactRecorder(game, journal));

        ops.startGame();
        ops.galactica().setStartingResources(new ResourceModifiers(2, -1, 0, 3));
        ops.pickBan(1, SAUL_TIGH);
        ops.pickBan(2, LAURA_ROSLIN);
        ops.banCharacter(1, SAUL_TIGH);
        ops.dropBan(2, LAURA_ROSLIN);
        ops.player(1).selectCharacter(LOUANNE_KAT_KATRAINE);
        ops.player(2).selectCharacter(FELIX_GAETA);
        ops.player(3).selectCharacter(AARON_DORAL);
        ops.player(1).moveTo(HANGAR_DECK);
        ops.player(2).moveTo(FTL_CONTROL);
        ops.player(3).moveTo(CAPRICA);
        ops.titles().assignPresident(FELIX_GAETA);
        ops.titles().assignAdmiral(FELIX_GAETA);
        ops.titles().assignCag(LOUANNE_KAT_KATRAINE);
        ops.titles().drawQuorumCard();
        ops.titles().drawQuorumCard();
        ops.titles().discardQuorumCards(java.util.List.of(game.presidentHand().cards().getFirst()));
        val playedQuorumCard = game.presidentHand().cards().getFirst();
        ops.titles().play(playedQuorumCard);
        ops.titles().removeQuorumCardFromGame(playedQuorumCard);
        ops.titles().putInPlay(QuorumCard.PROBATION, 1);
        ops.titles().discardFromPlay(QuorumCard.PROBATION);
        ops.loyaltyDeck().createNotACylon().create(2, 1, false);
        ops.player(1).drawLoyaltyCards(1);
        ops.skillCheck().createDestinyDeck();
        ops.galactica().setUp();
        ops.changeCurrentPlayer(1);
        ops.startTurn();
        ops.changeStep(RECEIVE_SKILLS);

        ops.player(1).drawSkillCards(POLITICS, LEADERSHIP, TACTICS, PILOTING, ENGINEERING);
        ops.player(2).drawSkillCards(POLITICS, POLITICS, TACTICS, ENGINEERING, TREACHERY);
        ops.player(3).drawMotiveCards();
        ops.player(1).drawMutinyCard();
        ops.player(2).drawSuperCrisisCard();
        CrisisCard crisis = ops.player(1).drawCrisisCard();
        ops.player(1).placeCrisisCardOnBottom(crisis);
        ops.playCrisisCard(ops.player(1).drawCrisisCard());
        ops.playCrisisCard(ops.player(1).drawCrisisCard());
        ops.discardCrisisCards();
        ops.playCrisisCard(ops.player(1).drawCrisisCard()); // stays with the turn
        DestinationCard destination = ops.player(2).drawDestinationCard();
        ops.player(2).see(xyz.zlatanov.frakkintoasters.state.deck.DeckId.DESTINATION, List.of(destination));
        ops.sandbox().stackOnTop(xyz.zlatanov.frakkintoasters.state.deck.DeckId.CRISIS, game.decks().crisis().cards().get(3));
        ops.player(2).putBack(xyz.zlatanov.frakkintoasters.state.deck.DeckId.DESTINATION, List.of(destination), List.of());
        ops.player(2).discard(game.player(2).skillCards().cards().getFirst());
        ops.player(2).play(game.player(2).skillCards().cards().getFirst());
        ops.player(1).discard(game.player(1).mutinyCards().cards().getFirst());

        ops.keepCrisisCardInPlay(SkillCheckType.DETECTOR_SABOTAGE);
        ops.returnToCrisisStep(true);
        ops.discardNuke();
        ops.gainNuke();
        ops.moraleLostToExecution();
        ops.holdCylonShips();
        ops.useTurnLimit(1, xyz.zlatanov.frakkintoasters.state.TurnLimit.CAG_PILOT_ACTION);
        ops.allowRemoteAction(1, xyz.zlatanov.frakkintoasters.state.board.Location.RESEARCH_LAB);
        ops.noteStartLocation(xyz.zlatanov.frakkintoasters.state.board.Location.HANGAR_DECK);
        ops.sendToBrigAtEndOfTurn(2);
        ops.oweDiscard(1, 2);
        ops.pickDiscard(1, List.of());
        ops.oweDraw(1, new xyz.zlatanov.frakkintoasters.state.OwedDraw(1, false));
        ops.pickDraw(1, List.of(POLITICS));
        ops.resolveDraw(1);
        ops.settleDraws();
        ops.settleDiscards();
        ops.oweDiscard(2, 1);
        ops.payActionCost(1);
        ops.actionCostSettled();
        xyz.zlatanov.frakkintoasters.operation.TestOps.triggerAbility(ops, 2, CharacterAbility.MEMENTO);
        ops.player(2).clearAbilityTrigger(CharacterAbility.MEMENTO);
        xyz.zlatanov.frakkintoasters.operation.TestOps.triggerAbility(ops, 1, CharacterAbility.MEMENTO); // still pending
        ops.titles().borrow(xyz.zlatanov.frakkintoasters.state.Title.ADMIRAL, LOUANNE_KAT_KATRAINE); // from Felix Gaeta
        ops.endRemoteAction();
        ops.reduceNextLoss(xyz.zlatanov.frakkintoasters.state.board.Resource.FOOD);
        ops.galactica().decreaseResource(xyz.zlatanov.frakkintoasters.state.board.Resource.FOOD, 1); // reduced to nothing
        ops.player(2).lookAtLoyaltyCard(1);
        ops.player(1).showFinalFiveCard(xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.FINAL_FIVE_DAMAGE_GALACTICA_TWICE);

        val scope = journal.openScope(null, 1, Journal.ROOT_SCOPE);
        ops.skillCheck().start(SkillCheckType.values()[0], 2);
        val played = game.player(1).skillCards().cards().getFirst();
        ops.skillCheck().playBeforeSkillCheck(1, java.util.List.of(played));
        ops.skillCheck().revealPlayedBefore();
        ops.skillCheck().adjustDifficulty(3);
        ops.skillCheck().makePoliticsCountPositive();
        ops.skillCheck().zeroStrength(xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.TREACHERY);
        ops.skillCheck().lookAt(1, 2, java.util.List.of());
        val shown = List.of(game.player(2).skillCards().cards().get(0), game.player(2).skillCards().cards().get(1));
        ops.skillCheck().playCards(2, shown);
        ops.skillCheck().show(2, shown);
        ops.skillCheck().playFromDestinyDeck(2);
        ops.skillCheck().playFromDestinyDeck(1, true);
        ops.skillCheck().shuffleAndDivideCards();
        ops.skillCheck().resolveAbility(xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.IRON_WILL);
        ops.skillCheck().declareEmergency();
        ops.skillCheck().totalStrength(5);
        ops.skillCheck().determineResult(xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.PASS);
        ops.skillCheck().replacePassResult();
        val inPile = game.activeSkillCheck().matchingPile().isEmpty()
                ? game.activeSkillCheck().nonMatchingPile().cards().getFirst()
                : game.activeSkillCheck().matchingPile().cards().getFirst();
        ops.skillCheck().discard(inPile);
        ops.skillCheck().end(); // discards the card played before it and what is left in the piles
        val option = single(new NoOpEvent(1));
        journal.closeScope(one(option, NONE));
        journal.recordChoice(scope, 1, option);
        ops.skillCheck().startSuperCrisis(SkillCheckType.values()[1], 1); // a second check, that fails and is prevented
        ops.skillCheck().determineResult(xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.FAIL);
        ops.skillCheck().preventFailResult();
        ops.skillCheck().revealAndDiscardTreacheryCard();
        ops.skillCheck().shuffleIntoDestinyDeck(TREACHERY, TREACHERY, POLITICS);

        val galactica = game.boards().galactica();
        val viperIds = galactica.shipsInSpace(Viper.class).stream().map(Ship::id).sorted().toList();
        ops.player(1).pilot(viperIds.get(0));
        ops.ship(viperIds.get(0)).moveTo(GALACTICA_SPACE_5_6);
        ops.ship(viperIds.get(0)).damage();
        ops.galactica().buildAssaultRaptor();
        val launched = ops.galactica().launchHumanFighter(ShipType.VIPER, GALACTICA_SPACE_3, null);
        ops.ship(launched).destroy();
        ops.player(2).pilot(viperIds.get(1));
        ops.ship(viperIds.get(1)).land(HANGAR_DECK);
        val basestar = galactica.shipsInSpace(Basestar.class).getFirst().id();
        ops.ship(basestar).damage();
        ops.ship(basestar).damage();
        ops.ship(basestar).launchRaiders(3);
        ops.ship(basestar).launchHeavyRaider();
        val raider = galactica.shipsInSpace(Raider.class).getFirst().id();
        ops.ship(raider).moveTo(GALACTICA_SPACE_1);
        ops.ship(raider).destroy();
        val heavyRaider = galactica.shipsInSpace(HeavyRaider.class).getFirst().id();
        ops.ship(heavyRaider).boardGalactica();
        ops.galactica().advanceBoardingParty();
        val civilians = galactica.shipsInSpace(CivilianShip.class).stream().map(Ship::id).sorted().toList();
        ops.ship(civilians.get(0)).destroy();
        ops.player(2).lookAtShip(civilians.get(1));
        ops.ship(civilians.get(1)).escort(); // player 2 forgets it
        ops.galactica().placeCivilianShip(GALACTICA_SPACE_4);
        ops.galactica().placeRaider(GALACTICA_SPACE_4);
        ops.ship(basestar).destroy();

        for (int i = 0; i < 4; i++) {
            ops.galactica().damage();
        }
        ops.pegasus().damage();
        ops.pegasus().damage();
        ops.pegasus().repairLocation(game.boards().pegasus().damagedLocations().iterator().next());
        ops.pegasus().activateEngineRoom();
        ops.playCrisisCard(ops.player(1).drawCrisisCard()); // takes the Engine Room's icon
        ops.galactica().flipCylonOverlay();
        ops.placeRebelBasestar(xyz.zlatanov.frakkintoasters.state.board.Allegiance.HUMAN);
        // the missions: one discarded after its pass, one shuffled back face down, one reached
        ops.setUpEarth();
        ops.skipCrisisDraw();
        ops.missions().activate();
        ops.missions().resolve(xyz.zlatanov.frakkintoasters.state.card.MissionOutcome.PASSED);
        ops.missions().discard();
        ops.missions().activate();
        ops.missions().resolve(xyz.zlatanov.frakkintoasters.state.card.MissionOutcome.FAILED);
        ops.missions().turnFaceDown();
        ops.missions().shuffleBack();
        ops.missions().activate();
        ops.missions().resolve(xyz.zlatanov.frakkintoasters.state.card.MissionOutcome.PASSED);
        ops.missions().reach();
        // the trauma: the pool, a token on "Sickbay" taken, one drawn, a disaster shown, both discarded, and a token on
        // the "Brig" set twice
        ops.trauma().fillPool();
        ops.trauma().placeOn(xyz.zlatanov.frakkintoasters.state.board.Location.SICKBAY);
        ops.trauma().takeFrom(1, xyz.zlatanov.frakkintoasters.state.board.Location.SICKBAY);
        ops.trauma().draw(1);
        ops.trauma().reveal(1, xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.DISASTER);
        ops.trauma().discard(1, game.player(1).trauma());
        ops.sandbox().setLocationTrauma(xyz.zlatanov.frakkintoasters.state.board.Location.BRIG,
                xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.BENEVOLENT);
        ops.sandbox().setLocationTrauma(xyz.zlatanov.frakkintoasters.state.board.Location.BRIG,
                xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.ANTAGONISTIC);
        // the allies: the deck, one skipped, one placed with a pool token and one with a player's token, the first
        // encountered and the other removed; Aaron Doral's look at the Quorum Cards, and the centurions pushed back
        ops.allies().shuffleDeck();
        ops.allies().skip(ops.allies().draw(), xyz.zlatanov.frakkintoasters.state.ally.AllySkip.CHARACTER_IN_PLAY);
        val firstAlly = ops.allies().draw();
        ops.allies().place(firstAlly, null);
        ops.trauma().placeOnAlly(firstAlly);
        val secondAlly = ops.allies().draw();
        ops.allies().place(secondAlly, 1);
        ops.trauma().draw(1);
        ops.trauma().placeOnAlly(1, secondAlly, game.player(1).trauma().getFirst());
        ops.allies().encounter(1, firstAlly);
        ops.allies().remove(firstAlly, xyz.zlatanov.frakkintoasters.state.ally.AllyRemoval.ENCOUNTERED);
        ops.allies().remove(secondAlly, xyz.zlatanov.frakkintoasters.state.ally.AllyRemoval.LOCATION_DAMAGED);
        ops.allies().putQuorumCardsAtBottom(ops.allies().takeTopQuorumCards(2));
        ops.galactica().pushBackBoardingParty();
        // the Crossroads phase: the Leaders' sides, two cards dealt, a token played, both revealed, a result picked, then
        // the Trial: cleared, a player's tokens shown and discarded, the rest boxed
        val crossroads = ops.crossroads();
        crossroads.shuffleDeck();
        crossroads.start(List.of(3), List.of());
        crossroads.deal(1);
        crossroads.deal(2);
        ops.trauma().draw(1);
        crossroads.playToken(1, game.player(1).trauma().getFirst());
        crossroads.reveal(1);
        crossroads.reveal(2);
        crossroads.chooseResult(2, xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.ANTAGONISTIC);
        crossroads.clearForTrial();
        ops.trauma().draw(1);
        crossroads.showTokens(1);
        crossroads.discardInTrial(1, game.player(1).trauma());
        crossroads.boxTokens();
        crossroads.end();
        // "Datastream": a card back from the discard pile and one from the draw pile, then the shuffle
        val politics = game.player(2).skillCards().cards().stream()
                .filter(card -> card.type().color() == POLITICS)
                .findFirst()
                .orElseThrow();
        ops.player(2).discard(politics);
        ops.player(2).takeFromSkillDeck(POLITICS,
                List.of(politics, game.decks().<SkillCard>deck(xyz.zlatanov.frakkintoasters.state.deck.DeckId.POLITICS).cards().getFirst()));
        while (!game.boards().pegasus().damagedLocations().containsAll(game.boards().pegasus().locations())) {
            ops.pegasus().damage();
        }
        ops.pegasus().destroy(); // its board leaves the game
        ops.galactica().decreasePopulation(2);
        ops.galactica().decreaseMorale(1);
        ops.galactica().decreaseResource(Resource.FUEL, 1);
        ops.galactica().increaseResource(Resource.FOOD, 2);
        ops.galactica().increaseJumpPreparation();
        ops.galactica().increaseJumpPreparation();
        ops.galactica().decreaseJumpPreparation();
        ops.cylonFleet().place(ShipType.RAIDER, CYLON_FLEET_SPACE_1);
        ops.cylonFleet().place(ShipType.BASESTAR, CYLON_FLEET_SPACE_2);
        ops.cylonFleet().advancePursuit();
        ops.cylonFleet().advancePursuit();
        ops.cylonFleet().moveShipsToGalactica(CYLON_FLEET_SPACE_1);
        ops.cylonFleet().resetPursuit();
        ops.cylonFleet().advancePursuit();
        ops.cylonFleet().moveShipsToGalactica(CYLON_FLEET_SPACE_2);
        ops.ship(galactica.shipsInSpace(Basestar.class).getFirst().id()).damage(); // stays alive with its damage
        val newViper = ops.galactica().launchHumanFighter(ShipType.VIPER, GALACTICA_SPACE_4, null);
        ops.player(1).pilot(newViper); // stays alive with its pilot

        ops.player(3).infiltrateGalactica(BRIG);
        ops.player(2).lookAtShip(2005);
        ops.player(2).useAbility(CharacterAbility.CYLON_DETECTOR); // a miracle: the token goes
        ops.player(2).loseAbility(CharacterAbility.CYLON_DETECTOR);
        ops.player(2).gainMiracleToken();
        ops.player(2).sendTo(SICKBAY);
        ops.actingPlayer(3);
        ops.startDieRoll(new RollFor(RollKind.RAIDER_ATTACK, List.of(8), null), 1);
        ops.changeDieRoller(2);
        ops.rollDie();
        ops.resetActingPlayer();
        ops.playOnDieRoll(STRATEGIC_PLANNING, 2);
        ops.rollDie();
        ops.rollDie();
        ops.changeStep(CRISIS);

        val hand = game.player(1).skillCards().cards();
        val returned = new PlayedInterruptCard(1, hand.get(0), null);
        val resolved = new PlayedInterruptCard(1, hand.get(1), null);
        ops.interrupts().openWindow(new BeforeRaidersActivate());
        ops.interrupts().play(returned);
        ops.interrupts().play(resolved);
        ops.interrupts().returnToHand(returned);
        ops.interrupts().resolve(resolved);
        ops.interrupts().closeWindow();
        val withdrawn = new UsedRollAbility(3, CharacterAbility.FTL_OPERATOR, null, null);
        val usedAbility = new UsedRollAbility(2, CharacterAbility.ECO_OFFICER, null, null);
        ops.interrupts().openWindow(new AfterDieRoll());
        ops.interrupts().useAbility(withdrawn);
        ops.interrupts().useAbility(usedAbility);
        ops.interrupts().withdraw(withdrawn);
        ops.interrupts().resolve(usedAbility);
        ops.interrupts().closeWindow();
        ops.replaceDieRoll(6, true);
        ops.interrupts().raidersWillMiss(GALACTICA_SPACE_4, 2);
        ops.interrupts().raiderMissed(GALACTICA_SPACE_4);

        ops.player(3).endInfiltration();
        ops.player(1).loseMiracleTokens();
        ops.player(1).revealLoyaltyCard(game.player(1).loyaltyCards().cards().getFirst());
        ops.player(3).revealMotiveCard(game.player(3).motiveCards().cards().getFirst());
        ops.player(2).removeCharacter();
        ops.player(2).eliminate();
        ops.endTurnEarly();

        ops.galactica().reachDestination(DestinationCard.DEEP_SPACE);
        ops.galactica().resetJumpPreparation();
        // the New Caprica phase: the board in play, the stacks with a look at a ship, the Crisis deck replaced, a ship of
        // the stacks into space, the occupation forces over the whole track, then Galactica back in orbit and gone
        ops.newCaprica().start();
        ops.newCaprica().lockCivilianShips();
        ops.newCaprica().replaceCrisisDeck();
        val locked = game.boards().newCaprica().lockedShips().getFirst().id();
        ops.sandbox().relocateCivilianShip(locked, ShipZone.LOCKED_CIVILIAN_SHIPS, ShipZone.PREPARED_CIVILIAN_SHIPS, null);
        ops.sandbox().relocateCivilianShip(locked, ShipZone.PREPARED_CIVILIAN_SHIPS, ShipZone.GALACTICA_SPACE, GALACTICA_SPACE_1);
        ops.newCaprica().prepareShip();
        ops.newCaprica().lookAtTopLockedShip(3);
        ops.newCaprica().putBackTopLockedShip(3, true);
        ops.newCaprica().putBackTopLockedShip(3, false);
        ops.newCaprica().placeOccupationForce(OCCUPATION_AUTHORITY);
        ops.newCaprica().advanceOccupationForces();
        ops.newCaprica().advanceOccupationForces();
        ops.newCaprica().advanceOccupationForces();
        ops.newCaprica().placeOccupationForce(BREEDERS_CANYON);
        ops.newCaprica().placeOccupationForce(SHIPYARD);
        ops.newCaprica().destroyOccupationForce(SHIPYARD);
        ops.newCaprica().returnGalactica();
        ops.newCaprica().leave();
        ops.skipPrepareForJump();
        ops.addCardActivation();
        ops.endGame(Team.CYLONS, List.of());

        return game;
    }
}
