package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import xyz.zlatanov.frakkintoasters.TestHarness;
import xyz.zlatanov.frakkintoasters.bot.BotInput;
import xyz.zlatanov.frakkintoasters.bot.BotMemory;
import xyz.zlatanov.frakkintoasters.bot.BotTuning;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.engine.PendingInput;
import xyz.zlatanov.frakkintoasters.engine.journal.Journal;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.LookAtAllLoyaltyCardsEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.stream.Stream;

import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_REDUCE_MORALE;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.NOT_CYLON;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;

/**
 * A four-player game the policies are asked about from a seat's projection: Gaeta (current player), Roslin
 * (President), Adama (Admiral) and Apollo, each with a "You Are Not a Cylon" card. A seat remembers what the journal
 * shows it: the looks of {@link #looksAt}.
 */
abstract class PolicyHarness extends TestHarness {

    // without noise, so a test sees the best answer
    static final BotTuning CALM = new BotTuning(0, 0.35, 1.0, 1.0, 1.0, 1.0, 0.6, 0.65);

    BotTuning tuning = CALM;

    // the objective of the game, which a test of an objective's decisions names
    ObjectiveCard objective() {
        return ObjectiveCard.KOBOL;
    }

    @BeforeEach
    void setUpTable() {
        setUpGame(Game.builder(4).objective(objective()).build());
        player(1).character(FELIX_GAETA);
        player(2).character(LAURA_ROSLIN);
        player(3).character(WILLIAM_ADAMA);
        player(4).character(LEE_APOLLO_ADAMA);
        moveTo(COMMAND, FELIX_GAETA);
        moveTo(PRESIDENTS_OFFICE, LAURA_ROSLIN);
        moveTo(ADMIRALS_QUARTERS, WILLIAM_ADAMA);
        moveTo(HANGAR_DECK, LEE_APOLLO_ADAMA);
        president(LAURA_ROSLIN);
        admiral(WILLIAM_ADAMA);
        for (int player = 1; player <= 4; player++) {
            player(player).loyaltyCards().addOnTop(NOT_CYLON);
        }
        game.turn().currentPlayerNumber(1);
    }

    void hiddenCylon(int player) {
        player(player).loyaltyCards().addOnTop(CYLON_REDUCE_MORALE);
    }

    // The seat looks at all of the player's Loyalty Cards, as "Cylon Detector" does.
    void looksAt(int seat, int player) {
        journal.openScope(new LookAtAllLoyaltyCardsEvent(seat, player), seat, Journal.ROOT_SCOPE);
        ops.player(seat).lookAtAllLoyaltyCards(player);
        journal.closeScope(Followup.NONE);
    }

    void hand(int player, SkillCard... cards) {
        for (val card : cards) {
            player(player).skillCards().addOnTop(card);
        }
    }

    void food(int food) {
        galacticaBoard.decreaseFood(galacticaBoard.food() - food);
    }

    static boolean neutral(Situation situation, Event event) {
        return TurnPolicy.neutral(new ActionValues(situation, new Outcomes(situation)), event);
    }

    Situation decide(int seat, Class<? extends Event> action) {
        return Situation.of(decideInput(seat, action));
    }

    Situation decide(int seat, Class<? extends Event> action, EventConstraint... constraints) {
        return Situation.of(input(seat, new PendingInput.AwaitingDecision(
                new PlayerDecisionEvent<>(seat, action, constraints))));
    }

    void revealed(int player, LoyaltyCard card) {
        player(player).loyaltyCards().addOnTop(card).reveal(card);
    }

    // What the whole bot is given when the seat is asked a decision.
    BotInput decideInput(int seat, Class<? extends Event> action) {
        return input(seat, new PendingInput.AwaitingDecision(new PlayerDecisionEvent<>(seat, action)));
    }

    Situation choose(int seat, Event... options) {
        return Situation.of(chooseInput(seat, options));
    }

    BotInput chooseInput(int seat, Event... options) {
        return chooseInput(seat, Stream.of(options).map(Followup.Single::new).toArray(Followup[]::new));
    }

    Situation chooseOf(int seat, Followup... options) {
        return Situation.of(chooseInput(seat, options));
    }

    private BotInput chooseInput(int seat, Followup... options) {
        return input(seat, new PendingInput.AwaitingChoice(seat, new LinkedHashSet<>(List.of(options))));
    }

    private BotInput input(int seat, PendingInput pending) {
        val projection = GameProjection.of(game, Optional.of(pending), Viewer.player(seat));
        val memory = new BotMemory(seat);
        memory.fold(LiveUpdateProjection.of(journal.entries(), 0, Viewer.player(seat)), journal.entries().size());
        return new BotInput(projection, memory, tuning, new Random(1));
    }
}
