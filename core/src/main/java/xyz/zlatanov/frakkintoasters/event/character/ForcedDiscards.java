package xyz.zlatanov.frakkintoasters.event.character;

import lombok.NoArgsConstructor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.FollowupUtils;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardAllSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardKind;
import xyz.zlatanov.frakkintoasters.event.player.DiscardRandomSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.OweDiscardEvent;
import xyz.zlatanov.frakkintoasters.event.player.TreacheryDiscards;
import xyz.zlatanov.frakkintoasters.operation.GameOps;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.List;

import static lombok.AccessLevel.PRIVATE;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.discardDownTo;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.AT_ONCE;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.CHOSEN;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.DOWN_TO;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.RANDOM;

/**
 * The Skill Card discards Sharon "Athena" Agathon's "For Love" can make smaller ({@link ForLoveEventProcessor}): every
 * discard, for any reason, but the discard down to the hand limit, a Super Crisis Card's and one that uses a positive
 * ability of the discarder's own character sheet, e.g. "Hotshot" (FAQ): "For Love can be used to counter Tigh's
 * Alcoholic, Roslin's Terminal Illness, and Hoshi's Reluctant" (BoardGameGeek FAQ). A cost the player chooses to pay is
 * one too.
 */
@NoArgsConstructor(access = PRIVATE)
public final class ForcedDiscards {

    /**
     * @return the discard a card or an ability makes him do, through a {@link ForcedDiscardEvent} in games where another
     * player has "For Love", so she is asked when the discard happens. Games without her are left alone
     */
    public static Event discard(GameView game, int playerNumber, DiscardKind kind, int count) {
        return forced(game, playerNumber, CharacterPenalties.discardKind(game, playerNumber, kind), count); // "Headstrong"
    }

    public static Event discard(GameView game, int playerNumber, int count) {
        return discard(game, playerNumber, CHOSEN, count);
    }

    public static Event discardRandom(GameView game, int playerNumber, int count) {
        return discard(game, playerNumber, RANDOM, count);
    }

    // The reveal's and the return action's discard down to 3, which isn't one of "Headstrong"'s.
    public static Event downTo(GameView game, int playerNumber, int keep) {
        return forced(game, playerNumber, DOWN_TO, keep);
    }

    // A cost the player pays in cards of his choice, e.g. "Hub Destroyed"'s: chosen, so never random for "Headstrong".
    public static Event cost(GameView game, int playerNumber, int count) {
        return forced(game, playerNumber, CHOSEN, count);
    }

    /**
     * @return a cost in the cards the player named, e.g. "Assume Command"'s, through a {@link PaidDiscardEvent} in games
     * where another player has "For Love"
     */
    public static Event cost(GameView game, int playerNumber, List<SkillCard> cards) {
        return ForLoveEventProcessor.mayBeOffered(game, playerNumber)
                ? new PaidDiscardEvent(playerNumber, cards, false)
                : new DiscardSkillCardsEvent(playerNumber, cards);
    }

    /**
     * Pays a cost in the cards the player named, e.g. the card to move to another ship: now, or after the processor's
     * own effects where "For Love" may be offered, as a {@link PaidDiscardEvent}.
     */
    public static Followup pay(GameView game, GameOps ops, int playerNumber, List<SkillCard> cards) {
        if (ForLoveEventProcessor.mayBeOffered(game, playerNumber)) {
            return single(new PaidDiscardEvent(playerNumber, cards, false));
        }
        ops.player(playerNumber).discard(cards.toArray(SkillCard[]::new));
        return TreacheryDiscards.mutinyCardFor(game, ops, playerNumber, cards); // a discard he chose
    }

    public static Event plain(int playerNumber, DiscardKind kind, int count) {
        return switch (kind) {
            case CHOSEN -> FollowupUtils.discard(playerNumber, count);
            case AT_ONCE -> new OweDiscardEvent(playerNumber, count);
            case RANDOM -> new DiscardRandomSkillCardsEvent(playerNumber, count);
            case HEADSTRONG -> new DiscardRandomSkillCardsEvent(playerNumber, count, true);
            case HAND -> new DiscardAllSkillCardsEvent(playerNumber);
            case DOWN_TO -> new PlayerDecisionEvent<>(playerNumber, DiscardSkillCardsEvent.class, discardDownTo(count));
        };
    }

    /**
     * @return the discard 1 card smaller, counted from the hand he holds now: nothing when that leaves none, and a whole
     * hand becomes "keep 1". A chosen or random one is still forced, so another ability may make it smaller again
     */
    public static Followup oneFewer(GameView game, int playerNumber, DiscardKind kind, int count) {
        int smaller = cardsTaken(game, playerNumber, kind, count) - 1;
        if (smaller <= 0) {
            return NONE;
        }
        return single(switch (kind) {
            case HAND -> plain(playerNumber, DOWN_TO, 1);
            case DOWN_TO -> plain(playerNumber, DOWN_TO, count + 1);
            case CHOSEN, AT_ONCE, RANDOM, HEADSTRONG -> forced(game, playerNumber, kind, smaller);
        });
    }

    static int cardsTaken(GameView game, int playerNumber, DiscardKind kind, int count) {
        int hand = game.player(playerNumber).skillCards().size();
        return switch (kind) {
            case HAND -> hand;
            case DOWN_TO -> Math.max(0, hand - count);
            case CHOSEN, AT_ONCE, RANDOM, HEADSTRONG -> Math.min(count, hand);
        };
    }

    private static Event forced(GameView game, int playerNumber, DiscardKind kind, int count) {
        return ForLoveEventProcessor.mayBeOffered(game, playerNumber)
                ? new ForcedDiscardEvent(playerNumber, kind, count, false)
                : plain(playerNumber, kind, count);
    }
}
