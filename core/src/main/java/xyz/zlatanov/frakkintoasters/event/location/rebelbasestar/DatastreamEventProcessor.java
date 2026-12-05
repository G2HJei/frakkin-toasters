package xyz.zlatanov.frakkintoasters.event.location.rebelbasestar;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.location.LocationActionProcessor;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.pickFrom;

public class DatastreamEventProcessor extends LocationActionProcessor<DatastreamEvent> {

    static final int CARDS = 3;

    public static boolean canAct(GameView game, PlayerView player) {
        return RebelBasestarCost.canPay(player)
                && Arrays.stream(SkillCardColor.values()).anyMatch(color -> !cards(game, color).isEmpty());
    }

    // The cards to take from: the deck's draw pile, then its discard pile.
    public static List<SkillCard> cards(GameView game, SkillCardColor color) {
        val deck = game.decks().<SkillCard>deck(DeckId.of(color));
        val cards = new ArrayList<>(deck.cards());
        cards.addAll(deck.discardedCards());
        return cards;
    }

    // 3, or all of them when the deck and its discard pile hold fewer.
    public static int toTake(GameView game, SkillCardColor color) {
        return Math.min(CARDS, cards(game, color).size());
    }

    @Override
    protected boolean isValidAction() {
        return event.color() != null
                && RebelBasestarCost.canPay(player, event.superCrisisCard())
                && !cards(game, event.color()).isEmpty();
    }

    // He sees the draw pile; the discard pile is face up.
    @Override
    protected Followup act() {
        RebelBasestarCost.pay(ops, player, event.superCrisisCard());
        val deck = DeckId.of(event.color());
        ops.player(player.number()).see(deck, game.decks().deck(deck).cards());
        return single(new PlayerDecisionEvent<>(player.number(), DatastreamPickEvent.class, pickFrom(event.color())));
    }
}
