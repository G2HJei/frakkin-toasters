package xyz.zlatanov.frakkintoasters.engine.journal;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.*;
import xyz.zlatanov.frakkintoasters.state.ally.AllyEncounter;
import xyz.zlatanov.frakkintoasters.state.crossroads.Crossroads;
import xyz.zlatanov.frakkintoasters.state.DieRoll;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCardInPlay;
import xyz.zlatanov.frakkintoasters.state.card.SeenLoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.deck.Deck;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.ship.Basestar;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.ship.HumanFighter;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * The only place that calls component write methods on behalf of a fact. Used for live play (through
 * {@code AbstractOps.record}) and for replay, so both share one code path.
 */
public final class FactApplier {

    private FactApplier() {
    }

    public static void apply(Game game, Fact fact) {
        switch (fact) {
            case BoardFact f -> apply(game, f);
            case DeckFact f -> apply(game, f);
            case GameFact f -> apply(game, f);
            case InterruptFact f -> apply(game, f);
            case MissionFact f -> apply(game, f);
            case PlayerFact f -> apply(game, f);
            case ShipFact f -> apply(game, f);
            case SkillCheckFact f -> apply(game, f);
            case TitleFact f -> apply(game, f);
            case TraumaFact f -> apply(game, f);
            case AllyFact f -> apply(game, f);
            case CrossroadsFact f -> apply(game, f);
            case NewCapricaFact f -> apply(game, f);
        }
    }

    private static void apply(Game game, NewCapricaFact fact) {
        val newCaprica = game.boards().newCaprica();
        switch (fact) {
            case NewCapricaFact.PhaseStarted ignored -> newCaprica.begin();
            case NewCapricaFact.CrisisDeckReplaced f -> {
                // a new draw order empties the discard pile too
                game.decks().deck(DeckId.CRISIS).setDrawOrder(f.drawPile());
                game.decks().deck(DeckId.NEW_CAPRICA_CRISIS).setDrawOrder(List.of());
                f.removed().forEach(game.removedComponents()::add);
            }
            case NewCapricaFact.ShipsLocked f -> {
                val galactica = game.boards().galactica();
                galactica.shipsInSpace().keySet().stream()
                        .filter(CivilianShip.class::isInstance)
                        .forEach(galactica::remove);
                game.decks().civilianShips().setDrawOrder(List.of());
                newCaprica.lock(f.ships());
            }
            case NewCapricaFact.ShipPrepared f -> newCaprica.prepare(f.shipId());
            case NewCapricaFact.LockedShipSeen f -> 
                    game.player(f.playerNumber()).revealedCivilianShipIds().add(f.ship().id());
            case NewCapricaFact.LockedShipPutBack f -> {
                if (!f.onTop()) {
                    newCaprica.putTopLockedShipAtBottom();
                }
            }
            case NewCapricaFact.OccupationForcePlaced f -> newCaprica.placeOccupationForce(f.location());
            case NewCapricaFact.OccupationForceMoved f -> {
                newCaprica.removeOccupationForce(f.from());
                newCaprica.placeOccupationForce(f.to());
            }
            case NewCapricaFact.OccupationForceLeft f -> newCaprica.removeOccupationForce(f.from());
            case NewCapricaFact.OccupationForceDestroyed f -> newCaprica.removeOccupationForce(f.location());
            case NewCapricaFact.GalacticaReturned ignored -> newCaprica.returnToOrbit();
            case NewCapricaFact.GalacticaLeft ignored -> newCaprica.leave();
        }
    }

    private static void apply(Game game, CrossroadsFact fact) {
        val trauma = game.trauma();
        switch (fact) {
            case CrossroadsFact.PhaseStarted f -> game.crossroads(new Crossroads(f.humanLeaders(), f.cylonLeaders()));
            case CrossroadsFact.CardDealt f -> game.crossroads().deal(f.playerNumber(), f.card());
            case CrossroadsFact.TokenPlayed f -> {
                game.player(f.playerNumber()).loseTrauma(f.token());
                game.crossroads().playToken(f.playerNumber(), f.token());
            }
            case CrossroadsFact.CardRevealed f -> {
                val crossroads = game.crossroads();
                if (crossroads.cards().get(f.playerNumber()) != f.card()
                        || !Objects.equals(crossroads.tokens().get(f.playerNumber()), f.token())) {
                    throw new FrakCallTheAdmiralException("Player " + f.playerNumber() + " didn't play " + f.card() + " and " + f.token());
                }
                crossroads.reveal(f.playerNumber());
            }
            case CrossroadsFact.ResultChosen f -> game.crossroads().chooseResult(f.playerNumber(), f.result());
            case CrossroadsFact.TrialCleared ignored -> {
                game.crossroads().tokens().values().forEach(token -> trauma.addToPool(token, 1));
                for (val ally : game.allies().inPlay()) {
                    game.allies().remove(ally.card());
                    if (ally.token() != null) {
                        trauma.addToPool(ally.token(), 1);
                    }
                    game.removedComponents().add(ally.card());
                }
                for (val location : trauma.onLocations().keySet()) {
                    trauma.addToPool(trauma.takeFrom(location), 1);
                }
                game.crossroads().cards().values().forEach(game.removedComponents()::add);
                game.crossroads().startTrial();
            }
            case CrossroadsFact.TrialTokensShown f -> game.crossroads().show(f.playerNumber(), f.tokens());
            case CrossroadsFact.TrialTokensDiscarded f -> {
                f.tokens().forEach(token -> {
                    game.player(f.playerNumber()).loseTrauma(token);
                    trauma.addToPool(token, 1);
                });
                game.crossroads().discardInTrial(f.playerNumber(), f.tokens());
            }
            case CrossroadsFact.TokensBoxed ignored -> {
                trauma.emptyPool();
                game.allPlayers().forEach(player -> player.trauma().forEach(player::loseTrauma));
            }
            case CrossroadsFact.PhaseEnded ignored -> game.crossroads().end();
        }
    }

    private static void apply(Game game, AllyFact fact) {
        switch (fact) {
            case AllyFact.AllyPlaced f -> game.allies().place(f.card(), f.drawnBy());
            case AllyFact.AllySkipped f -> game.removedComponents().add(f.card());
            case AllyFact.AllyEncountered f -> {
                val token = game.allies().takeToken(f.card());
                if (!Objects.equals(token, f.token())) {
                    throw new FrakCallTheAdmiralException(f.card() + " holds " + token + ", not " + f.token());
                }
                if (token != null) {
                    game.trauma().addToPool(token, 1);
                }
                game.turn().encounterAlly(new AllyEncounter(f.card(), token));
            }
            case AllyFact.AllyRemoved f -> {
                val ally = game.allies().remove(f.card());
                if (ally.token() != null) {
                    game.trauma().addToPool(ally.token(), 1);
                }
                game.removedComponents().add(f.card());
            }
        }
    }

    private static void apply(Game game, TraumaFact fact) {
        val trauma = game.trauma();
        switch (fact) {
            case TraumaFact.PoolFilled f -> {
                trauma.addToPool(TraumaToken.BENEVOLENT, f.benevolent());
                trauma.addToPool(TraumaToken.ANTAGONISTIC, f.antagonistic());
                trauma.addToPool(TraumaToken.DISASTER, f.disaster());
            }
            case TraumaFact.TokenDrawn f -> {
                if (f.from() == null) {
                    trauma.takeFromPool(f.token());
                } else if (trauma.takeFrom(f.from()) != f.token()) {
                    throw new FrakCallTheAdmiralException("Another trauma token lies on " + f.from());
                }
                game.player(f.playerNumber()).gainTrauma(f.token());
            }
            case TraumaFact.TokenRevealed ignored -> {
            }
            case TraumaFact.TokensDiscarded f -> f.tokens().forEach(token -> {
                game.player(f.playerNumber()).loseTrauma(token);
                trauma.addToPool(token, 1);
            });
            case TraumaFact.TokenPlacedOnAlly f -> {
                if (f.placedBy() == null) {
                    game.trauma().takeFromPool(f.token());
                } else {
                    game.player(f.placedBy()).loseTrauma(f.token());
                }
                game.allies().putToken(f.card(), f.token(), f.placedBy());
            }
            case TraumaFact.TokenPlacedOnLocation f -> {
                trauma.takeFromPool(f.token());
                trauma.placeOn(f.location(), f.token());
            }
            case TraumaFact.LocationTokenDiscarded f -> {
                if (trauma.takeFrom(f.location()) != f.token()) {
                    throw new FrakCallTheAdmiralException("Another trauma token lies on " + f.location());
                }
                trauma.addToPool(f.token(), 1);
            }
        }
    }

    private static void apply(Game game, MissionFact fact) {
        val missions = game.missions();
        Deck<MissionCard> deck = game.decks().deck(DeckId.MISSION);
        switch (fact) {
            case MissionFact.Activated f -> missions.activate(f.card());
            case MissionFact.Resolved f -> missions.resolve(f.outcome());
            case MissionFact.TurnedFaceDown ignored -> missions.turnFaceDown();
            case MissionFact.Reached f -> missions.reach(f.card());
            case MissionFact.Discarded f -> deck.discard(missions.clear(f.card()));
            case MissionFact.ShuffledBack f -> {
                missions.clear(f.card());
                deck.replaceDrawPile(f.drawOrder());
            }
        }
    }

    private static void apply(Game game, BoardFact fact) {
        val galactica = game.boards().galactica();
        switch (fact) {
            case BoardFact.ResourceDecreased f -> {
                switch (f.resource()) {
                    case FUEL -> galactica.decreaseFuel(f.amount());
                    case FOOD -> galactica.decreaseFood(f.amount());
                    case MORALE -> galactica.decreaseMorale(f.amount());
                    case POPULATION -> galactica.decreasePopulation(f.amount());
                }
            }
            case BoardFact.ResourceIncreased f -> {
                switch (f.resource()) {
                    case FUEL -> galactica.increaseFuel(f.amount());
                    case FOOD -> galactica.increaseFood(f.amount());
                    case MORALE -> galactica.increaseMorale(f.amount());
                    case POPULATION -> galactica.increasePopulation(f.amount());
                }
            }
            case BoardFact.StartingResourcesSet f ->
                    galactica.setResources(f.fuel(), f.food(), f.morale(), f.population());
            case BoardFact.JumpPreparationIncreased ignored -> galactica.advanceJumpPreparation();
            case BoardFact.JumpPreparationDecreased ignored -> galactica.decreaseJumpPreparation();
            case BoardFact.JumpPreparationReset ignored -> galactica.resetJumpPreparation();
            case BoardFact.LocationDamaged f -> {
                val board = Stream.of(galactica, game.boards().pegasus())
                        .filter(b -> b.locations().contains(f.location()))
                        .findFirst()
                        .orElseThrow(FrakCallTheAdmiralException::new);
                board.damage(f.location());
            }
            case BoardFact.LocationRepaired f -> Stream.of(galactica, game.boards().pegasus())
                    .filter(b -> b.locations().contains(f.location()))
                    .findFirst()
                    .orElseThrow(FrakCallTheAdmiralException::new)
                    .repair(f.location());
            case BoardFact.BoardingPartyAdvanced ignored -> galactica.advanceBoardingParty();
            case BoardFact.BoardingPartyPushedBack ignored -> galactica.pushBackBoardingParty();
            case BoardFact.PursuitAdvanced ignored -> game.boards().cylonFleet().advancePursuit();
            case BoardFact.PursuitReset ignored -> game.boards().cylonFleet().resetPursuit();
            case BoardFact.EngineRoomActivated ignored -> game.turn().activateEngineRoom();
            case BoardFact.PegasusDestroyed ignored -> game.boards().pegasus().destroy();
            case BoardFact.CylonOverlayFlipped ignored -> game.boards().galactica().flipCylonOverlay();
            case BoardFact.RebelBasestarPlaced f -> game.boards().rebelBasestar().place(f.allegiance());
        }
    }

    private static void apply(Game game, DeckFact fact) {
        switch (fact) {
            case DeckFact.DeckShuffled f -> game.decks().deck(f.deck()).setDrawOrder(f.drawOrder());
            case DeckFact.CardsDrawn f -> {
                val deck = game.decks().deck(f.deck());
                assertSame(f.cards(), deck.removeTop(f.cards().size()));
            }
            case DeckFact.CardsAddedOnTop f -> addOnTop(game.decks().deck(f.deck()), f.cards());
            case DeckFact.CardsAddedToBottom f -> addToBottom(game.decks().deck(f.deck()), f.cards());
            case DeckFact.CardsDiscarded f -> discard(game.decks().deck(f.deck()), f.cards());
            case DeckFact.CardsPulled f -> remove(game.decks().deck(f.deck()), f.cards());
            case DeckFact.DiscardsPulled f -> removeFromDiscards(game.decks().deck(f.deck()), f.cards());
            case DeckFact.CardsRemovedFromGame f -> f.cards().forEach(game.removedComponents()::add);
        }
    }

    private static void apply(Game game, GameFact fact) {
        switch (fact) {
            case GameFact.GameStarted ignored -> {
                // the replayer already built the game from it
            }
            case GameFact.BanPicked f -> game.pickBan(f.playerNumber(), f.character());
            case GameFact.CharacterBanned f -> game.ban(f.character());
            case GameFact.BanDropped ignored -> {
            }
            case GameFact.DieRollStarted started -> game.turn().startDieRoll(started.rollFor(), started.roller());
            case GameFact.DieRollerChanged f -> dieRoll(game).roller(f.playerNumber());
            case GameFact.DieRolled f -> dieRoll(game).roll(f.value());
            case GameFact.DieRollCardPlayed f -> dieRoll(game).play(f.card(), f.modifier());
            case GameFact.DieRollAbilityUsed f -> dieRoll(game).useAbility(f.ability());
            case GameFact.DieRollReplaced f -> dieRoll(game).replace(f.value(), f.fixed());
            case GameFact.StepChanged f -> game.turn().step(f.step());
            case GameFact.TurnStarted f -> game.turn().start(f.turn());
            case GameFact.TurnEndedEarly ignored -> game.turn().endEarly();
            case GameFact.CurrentPlayerChanged f -> game.turn().currentPlayerNumber(f.playerNumber());
            case GameFact.ActingPlayerChanged f -> game.turn().actingPlayerNumber(f.playerNumber());
            case GameFact.CrisisCardPlayed f -> game.turn().playCrisisCard(f.card());
            case GameFact.CrisisCardsCleared f -> game.turn().removeCrisisCards(f.cards());
            case GameFact.CrisisCardKeptInPlay f -> game.keepInPlay(f.type());
            case GameFact.ReturnToCrisisStepChanged f -> game.turn().returnsToCrisisStep(f.returns());
            case GameFact.NukeDiscarded ignored -> game.discardNuke();
            case GameFact.NukeGained ignored -> game.gainNuke();

            case GameFact.MoraleLostToExecution ignored -> game.loseMoraleToExecution();
            case GameFact.SkillCardPlayed f -> game.turn().playSkillCard(f.card().type());
            case GameFact.LossReductionAdded f -> game.turn().addLossReduction(f.resource());
            case GameFact.LossReduced f -> game.turn().useLossReduction(f.resource());
            case GameFact.CylonShipsHeld ignored -> game.turn().holdCylonShips();
            case GameFact.CrisisDrawSkipped ignored -> game.turn().skipCrisisDraw();
            case GameFact.PrepareForJumpSkipped ignored -> game.turn().skipPrepareForJump();
            case GameFact.CardActivationAdded ignored -> game.turn().addCardActivation();
            case GameFact.JumpIconGiven f -> game.turn().giveJumpIcon(f.card());
            case GameFact.TurnLimitUsed f -> game.turn().useTurnLimit(f.playerNumber(), f.limit());
            case GameFact.StartLocationNoted f -> game.turn().noteStartLocation(f.location());
            case GameFact.SentToBrigAtEndOfTurn f -> game.turn().sendToBrigAtEndOfTurn(f.playerNumber());
            case GameFact.DiscardOwed f -> game.turn().oweDiscard(f.playerNumber(), f.count());
            case GameFact.DiscardPicked f -> game.turn().pickDiscard(f.playerNumber(), f.cards());
            case GameFact.DiscardsSettled ignored -> game.turn().settleDiscards();
            case GameFact.DrawOwed f -> game.turn().oweDraw(f.playerNumber(), f.draw());
            case GameFact.DrawPicked f -> game.turn().pickDraw(f.playerNumber(), f.colors());
            case GameFact.DrawResolved f -> game.turn().resolveDraw(f.playerNumber());
            case GameFact.DrawsSettled ignored -> game.turn().settleDraws();
            case GameFact.ActionCostPaid f -> game.turn().payActionCost(f.playerNumber());
            case GameFact.TitleBorrowed f -> game.turn().borrowTitle(f.title(), f.previousHolder());
            case GameFact.RemoteActionAllowed f -> game.turn().allowRemoteAction(f.playerNumber(), f.location());
            case GameFact.RemoteActionEnded ignored -> game.turn().endRemoteAction();
            case GameFact.GameEnded f -> game.end(f.winner(), f.winnerPlayerNumbers());
            case GameFact.DestinationReached f -> game.reachDestination(f.card());
        }
    }

    private static void apply(Game game, InterruptFact fact) {
        val turn = game.turn();
        switch (fact) {
            case InterruptFact.InterruptWindowOpened f -> turn.openInterruptWindow(f.window());
            case InterruptFact.InterruptCardPlayed f -> turn.playInterruptCard(f.card());
            case InterruptFact.InterruptCardReturned f -> turn.returnInterruptCard(f.card());
            case InterruptFact.InterruptCardResolved f -> turn.resolveInterruptCard(f.card());
            case InterruptFact.InterruptWindowClosed ignored -> turn.closeInterruptWindow();
            case InterruptFact.RollAbilityUsed f -> turn.useRollAbility(f.ability());
            case InterruptFact.RollAbilityWithdrawn f -> turn.removeRollAbility(f.ability());
            case InterruptFact.RollAbilityResolved f -> turn.removeRollAbility(f.ability());
            case InterruptFact.RaidersWillMiss f -> turn.raidersWillMiss(f.area(), f.count());
            case InterruptFact.RaiderMissed f -> turn.raiderMissed(f.area());
        }
    }

    private static void apply(Game game, PlayerFact fact) {
        switch (fact) {
            case PlayerFact.CharacterSelected f -> game.player(f.playerNumber()).character(f.character());
            case PlayerFact.CharacterMoved f -> {
                game.boards().all().forEach(b -> b.remove(f.character()));
                game.boards().all().stream()
                        .filter(b -> b.locations().contains(f.to()))
                        .findFirst()
                        .orElseThrow(FrakCallTheAdmiralException::new)
                        .place(f.to(), f.character());
            }
            case PlayerFact.CharacterRemovedFromBoards f -> game.boards().all().forEach(b -> b.remove(f.character()));
            case PlayerFact.CharacterRemoved f -> {
                game.player(f.playerNumber()).removeCharacter();
                game.removedComponents().add(f.character());
            }
            case PlayerFact.CardsGained f -> addOnTop(game.player(f.playerNumber()).pile(f.pile()), f.cards());
            case PlayerFact.CardsLost f -> remove(game.player(f.playerNumber()).pile(f.pile()), f.cards());
            case PlayerFact.MiracleTokenGained f -> game.player(f.playerNumber()).gainMiracleToken();
            case PlayerFact.MiracleTokenLost f -> game.player(f.playerNumber()).exhaustMiracleToken();
            case PlayerFact.AbilityUsed f -> game.turn().useAbility(f.playerNumber(), f.ability());
            case PlayerFact.AbilityLost f -> game.player(f.playerNumber()).loseAbility(f.ability());
            case PlayerFact.AbilityTriggered f -> game.turn().triggerAbility(f.playerNumber(), f.ability());
            case PlayerFact.AbilityTriggerCleared f -> game.turn().clearAbilityTrigger(f.playerNumber(), f.ability());
            case PlayerFact.LoyaltyCardRevealed f -> game.player(f.playerNumber()).loyaltyCards().reveal(f.card());
            case PlayerFact.MotiveCardRevealed f -> game.player(f.playerNumber()).motiveCards().reveal(f.card());
            case PlayerFact.InfiltrationStarted f -> game.player(f.playerNumber()).infiltrateGalactica();
            case PlayerFact.InfiltrationEnded f -> game.player(f.playerNumber()).endInfiltration();
            case PlayerFact.Eliminated f -> game.player(f.playerNumber()).eliminate();
            case PlayerFact.CivilianShipRevealed f ->
                    game.player(f.playerNumber()).revealedCivilianShipIds().add(f.shipId());
            case PlayerFact.CivilianShipForgotten f ->
                    game.player(f.playerNumber()).revealedCivilianShipIds().remove(f.shipId());
            case PlayerFact.OwnTurnStarted f -> game.player(f.playerNumber()).countTurn();
            case PlayerFact.CardsSeen ignored -> {
                // only who knows the cards changes
            }
            case PlayerFact.LoyaltyCardSeen f -> game.player(f.playerNumber())
                    .seeLoyaltyCard(new SeenLoyaltyCard(f.targetPlayerNumber(), f.card()));
            // the holder keeps the card, everyone else learns it, an eliminated player too, who still watches
            case PlayerFact.FinalFiveCardShown f -> game.allPlayers().stream()
                    .filter(player -> player.number() != f.playerNumber())
                    .forEach(player -> player.seeLoyaltyCard(new SeenLoyaltyCard(f.playerNumber(), f.card())));
        }
    }

    private static void apply(Game game, ShipFact fact) {
        switch (fact) {
            case ShipFact.ShipMoved f -> ShipZones.move(game, f.shipId(), f.from(), f.to(), f.location());
            case ShipFact.PilotChanged f -> game.boards().galactica()
                    .shipInSpace(f.shipId(), HumanFighter.class)
                    .pilot(f.pilot());
            case ShipFact.BasestarDamageAttached f -> basestar(game, f.shipId()).damage(f.card());
            case ShipFact.BasestarDamageCleared f -> basestar(game, f.shipId()).clearDamage();
        }
    }

    private static void apply(Game game, SkillCheckFact fact) {
        switch (fact) {
            case SkillCheckFact.SkillCheckStarted f -> game.startSkillCheck(f.type());
            case SkillCheckFact.TargetChosen f -> game.activeSkillCheck().targetPlayerNumber(f.playerNumber());
            case SkillCheckFact.PlayedBy f -> game.activeSkillCheck().playedBy(f.playerNumber());
            case SkillCheckFact.CardsPlayedBefore f ->
                    game.activeSkillCheck().playedBefore(f.playerNumber(), f.cards());
            case SkillCheckFact.PlayedBeforeRevealed ignored -> game.activeSkillCheck().revealPlayedBefore();
            case SkillCheckFact.CardsShown f -> game.activeSkillCheck().show(f.playerNumber(), f.cards());
            case SkillCheckFact.CardsPlaced f -> {
                val pile = game.activeSkillCheck().pile(f.pile());
                if (f.onTop()) {
                    pile.addOnTop(f.cards());
                } else {
                    f.cards().forEach(pile::addToBottom);
                }
            }
            case SkillCheckFact.CardsDrawn f -> {
                val pile = game.activeSkillCheck().pile(f.pile());
                assertSame(f.cards(), pile.removeTop(f.cards().size()));
            }
            case SkillCheckFact.CardRemoved f -> game.activeSkillCheck().remove(f.card(), f.playerNumber());
            case SkillCheckFact.AbilityResolved f -> game.activeSkillCheck().resolved(f.type());
            case SkillCheckFact.EmergencyDeclared ignored -> game.activeSkillCheck().declareEmergency();
            case SkillCheckFact.DifficultyAdjusted f -> game.activeSkillCheck().adjustDifficulty(f.delta());
            case SkillCheckFact.PoliticsCountPositive ignored -> game.activeSkillCheck().makePoliticsCountPositive();
            case SkillCheckFact.StrengthZeroed f -> game.activeSkillCheck().zeroStrength(f.color());
            case SkillCheckFact.CardsDivided ignored -> game.activeSkillCheck().divideCards();
            case SkillCheckFact.CardsLookedAt ignored -> {
                // what a player learns changes no component
            }
            case SkillCheckFact.TotalStrengthDetermined f -> game.activeSkillCheck().totalStrength(f.totalStrength());
            case SkillCheckFact.ResultDetermined f -> game.activeSkillCheck().result(f.result());
            case SkillCheckFact.PassResultReplaced ignored -> game.activeSkillCheck().replacePassResult();
            case SkillCheckFact.FailResultPrevented ignored -> game.activeSkillCheck().preventFailResult();
            case SkillCheckFact.SkillCheckEnded ignored -> game.endSkillCheck();
        }
    }

    private static void apply(Game game, TitleFact fact) {
        switch (fact) {
            case TitleFact.PresidentAssigned f -> game.president(f.character());
            case TitleFact.AdmiralAssigned f -> game.admiral(f.character());
            case TitleFact.CagAssigned f -> game.cag(f.character());
            case TitleFact.PresidentQuorumCardGained f -> game.presidentHand().addOnTop(f.card());
            case TitleFact.PresidentQuorumCardsLost f -> remove(game.presidentHand(), f.cards());
            case TitleFact.QuorumCardPutInPlay f -> game.putInPlay(new QuorumCardInPlay(f.card(), f.holderPlayerNumber()));
            case TitleFact.QuorumCardLeftPlay f -> game.removeFromPlay(f.card());
        }
    }

    private static DieRoll dieRoll(Game game) {
        val dieRoll = game.turn().dieRoll();
        if (dieRoll == null) {
            throw new FrakCallTheAdmiralException("No die roll was started");
        }
        return dieRoll;
    }

    private static Basestar basestar(Game game, int id) {
        return game.boards().galactica().shipsInSpace(Basestar.class).stream()
                .filter(b -> b.id() == id)
                .findFirst()
                .orElseThrow(FrakCallTheAdmiralException::new);
    }

    private static void assertSame(List<?> expected, List<?> actual) {
        if (!expected.equals(actual)) {
            throw new FrakCallTheAdmiralException(); // the state differs from the one the fact was recorded in
        }
    }

    // the lists come from facts that were recorded for a deck of the same card type
    @SuppressWarnings("unchecked")
    private static <T> void addOnTop(Deck<T> deck, List<?> cards) {
        deck.addOnTop((List<T>) cards);
    }

    @SuppressWarnings("unchecked")
    private static <T> void addToBottom(Deck<T> deck, List<?> cards) {
        cards.forEach(card -> deck.addToBottom((T) card));
    }

    @SuppressWarnings("unchecked")
    private static <T> void discard(Deck<T> deck, List<?> cards) {
        deck.discard((List<T>) cards);
    }

    @SuppressWarnings("unchecked")
    private static <T> void remove(Deck<T> deck, List<?> cards) {
        deck.remove((List<T>) cards);
    }

    @SuppressWarnings("unchecked")
    private static <T> void removeFromDiscards(Deck<T> deck, List<?> cards) {
        deck.removeFromDiscards((List<T>) cards);
    }
}
