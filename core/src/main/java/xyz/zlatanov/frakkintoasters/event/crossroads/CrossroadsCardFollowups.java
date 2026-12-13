package xyz.zlatanov.frakkintoasters.event.crossroads;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.ally.ShuffleNotACylonInEvent;
import xyz.zlatanov.frakkintoasters.event.board.IncreaseJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateRaidersEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardRandomSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsOfColorEvent;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEvent;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEventProcessor;
import xyz.zlatanov.frakkintoasters.event.player.LookAtAllLoyaltyCardsEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DrawAndDestroyCivilianShipsEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.DiscardTraumaEventProcessor;
import xyz.zlatanov.frakkintoasters.event.trauma.DrawTraumaEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.DrawTraumaEventProcessor;
import xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsCard;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;
import xyz.zlatanov.frakkintoasters.state.view.BasestarView;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.ArrayList;
import java.util.Arrays;

import static xyz.zlatanov.frakkintoasters.event.Followup.*;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.*;
import static xyz.zlatanov.frakkintoasters.event.player.LookAtLoyaltyCardEventProcessor.canExamine;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.MORALE;

/**
 * Builds the results of the Crossroads Cards (rule 15.3.4): the upper one for a benevolent token, the lower one for an
 * antagonistic token. "You" is the player who reveals the card; each result is paraphrased in a comment. A "may" is a
 * choice with a decline, and a Cylon player is one on the Cylon side of the phase ({@code CrossroadsSides}).
 */
public class CrossroadsCardFollowups {

    private static final int SCANNED_RAIDERS = 4;

    private final GameView game;
    private final int      you;

    public CrossroadsCardFollowups(GameView game, int playerNumber) {
        this.game = game;
        this.you = playerNumber;
    }

    public Followup result(CrossroadsCard card, TraumaToken token) {
        return token == TraumaToken.BENEVOLENT ? benevolent(card) : antagonistic(card);
    }

    public Followup benevolent(CrossroadsCard card) {
        return switch (card) {
            // you discard 2 trauma tokens and 2 random Skill Cards
            case DISTURBING_VISION -> allOf(DiscardTraumaEventProcessor.offer(game, you, 2),
                    single(new DiscardRandomSkillCardsEvent(you, 2)));
            // +1 morale, a destroyed viper back to the "Reserves", then the raiders activate twice
            case MIRACULOUS_RETURN -> all(gain(MORALE, 1), new ReturnDestroyedViperEvent(), new ActivateRaidersEvent(),
                    new ActivateRaidersEvent());
            // you discard 2 random Skill Cards, then may discard 2 trauma tokens
            case PERJURY -> allOf(single(new DiscardRandomSkillCardsEvent(you, 2)), mayDiscardTrauma(you, 2));
            // you take 4 raiders of your choice off the main board, then -1 morale
            case SCANNED -> allOf(ScanRaidersEventProcessor.offer(game, you, SCANNED_RAIDERS), single(lose(MORALE, 1)));
            // you look at every Loyalty Card of a player of your choice, then discard a trauma token
            case STRANGE_MUSIC -> allOf(lookAtLoyalty(), DiscardTraumaEventProcessor.offer(game, you, 1));
            // another player of your choice discards 2 random Skill Cards and may discard 2 trauma tokens
            case TESTIMONY -> pickTarget(card, TraumaToken.BENEVOLENT);
            // you draw 3 trauma tokens, then so does another player of your choice
            case THE_OPERA_HOUSE -> allOf(single(new DrawTraumaEvent(you, 3)), pickTarget(card, TraumaToken.BENEVOLENT));
        };
    }

    public Followup antagonistic(CrossroadsCard card) {
        return switch (card) {
            // each Cylon player draws 2 trauma tokens, then the Admiral is executed
            case DISTURBING_VISION -> allOf(cylonsDraw(2), executeAdmiral());
            // -1 morale, a civilian ship drawn and destroyed, then a basestar of your choice on the main board is damaged
            case MIRACULOUS_RETURN -> allOf(all(lose(MORALE, 1), new DrawAndDestroyCivilianShipsEvent(1)), damageBasestar());
            // you draw 2 trauma tokens, then may draw 2 Skill Cards
            case PERJURY -> allOf(single(new DrawTraumaEvent(you, 2)),
                    one(all(anyColor(you), anyColor(you)), single(new NoOpEvent(you))));
            // every raider on the main board activates, then +1 on the jump preparation track
            case SCANNED -> all(new ActivateRaidersEvent(), new IncreaseJumpPreparationEvent());
            // a "You Are Not a Cylon" card into the Loyalty deck, a human of your choice draws a Loyalty Card, then each
            // Cylon player draws a trauma token
            case STRANGE_MUSIC -> allOf(single(new ShuffleNotACylonInEvent()), pickTarget(card, TraumaToken.ANTAGONISTIC),
                    cylonsDraw(1));
            // another player of your choice draws 2 Skill Cards and 2 trauma tokens
            case TESTIMONY -> pickTarget(card, TraumaToken.ANTAGONISTIC);
            // nothing happens
            case THE_OPERA_HOUSE -> NONE;
        };
    }

    // One card of a color of his choice: twice for 2 cards of any colors.
    static Followup anyColor(int playerNumber) {
        return one(Arrays.stream(SkillCardColor.values())
                .map(color -> new DrawSkillCardsOfColorEvent(playerNumber, color, 1))
                .toArray(Event[]::new));
    }

    static Followup mayDiscardTrauma(GameView game, int playerNumber, int count) {
        val offer = DiscardTraumaEventProcessor.offer(game, playerNumber, count);
        return offer == NONE ? NONE : one(offer, single(new NoOpEvent(playerNumber)));
    }

    private Followup mayDiscardTrauma(int playerNumber, int count) {
        return mayDiscardTrauma(game, playerNumber, count);
    }

    private Followup cylonsDraw(int count) {
        val draws = CrossroadsSides.cylonsFrom(game, you).stream()
                .filter(player -> DrawTraumaEventProcessor.hasTrauma(game, player.number()))
                .map(player -> new DrawTraumaEvent(player.number(), count))
                .toArray(Event[]::new);
        return draws.length == 0 ? NONE : all(draws);
    }

    private Followup executeAdmiral() {
        val admiral = game.admiral();
        if (admiral == null) {
            return NONE;
        }
        val playerNumber = game.playerNumber(admiral);
        return ExecuteEventProcessor.canBeExecuted(game, playerNumber) ? single(new ExecuteEvent(playerNumber)) : NONE;
    }

    private Followup damageBasestar() {
        val options = game.boards().galactica().shipsInSpace(BasestarView.class).stream()
                .map(basestar -> new DamageChosenBasestarEvent(you, basestar.id()))
                .toArray(Event[]::new);
        return options.length == 0 ? NONE : one(options);
    }

    private Followup lookAtLoyalty() {
        val options = playersFrom(game, you).stream()
                .filter(player -> canExamine(game, you, player.number()) && !player.loyaltyCards().cards().isEmpty())
                .map(player -> new LookAtAllLoyaltyCardsEvent(you, player.number()))
                .toArray(Event[]::new);
        return options.length == 0 ? NONE : one(options);
    }

    private Followup pickTarget(CrossroadsCard card, TraumaToken result) {
        val options = new ArrayList<Event>();
        playersFrom(game, you).stream()
                .filter(player -> CrossroadsTargetEventProcessor.isTarget(game, you, card, result, player.number()))
                .forEach(player -> options.add(new CrossroadsTargetEvent(you, card, result, player.number())));
        return options.isEmpty() ? NONE : one(options.toArray(Event[]::new));
    }
}
