package xyz.zlatanov.frakkintoasters.event.action;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.action.quorum.DiscardPlayedQuorumCardEvent;
import xyz.zlatanov.frakkintoasters.event.character.AdaptableEventProcessor;
import xyz.zlatanov.frakkintoasters.event.character.OfferAdaptableEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.PresidentDetentionRollEvent;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;

public abstract class QuorumCardEventProcessor<T extends QuorumCardEvent> extends EventProcessor<T> {

    public abstract QuorumCard card();

    @Override
    protected final boolean isValid() {
        // Revealed Cylons can't use the actions of Quorum Cards (rule 6.1.2.3), and hold no title anyway.
        return player.isHuman() && card() != null && holdsCard() && isValidPlay();
    }

    protected boolean isValidPlay() {
        return true;
    }

    @Override
    public final Followup process() {
        val held = player.quorumCards().cards().contains(card());
        // Only for a card the President plays (FAQ), from the President's hand: "Skilled Politician" "is not the same as
        // playing a Quorum card from her hand" (Corey Konieczka in the BoardGameGeek FAQ). He rolls for where he is as he
        // plays it.
        val detentionRoll = !held && player.character() == game.president() && game.onNewCaprica(player)
                ? single(new PresidentDetentionRollEvent(player.number(), player.character()))
                : NONE;
        if (held) {
            ops.player(player.number()).playHeldQuorumCard(card());
        } else {
            ops.titles().play(card());
        }
        // Tory Foster's "Adaptable" answers any player's Quorum Card, after its action.
        val adaptable = AdaptableEventProcessor.mayBeOffered(game) ? single(new OfferAdaptableEvent()) : NONE;
        return allOf(resolve(), detentionRoll, adaptable);
    }

    protected abstract Followup resolve();

    // "Then discard this card", after the effects the card queued.
    protected Event thenDiscard() {
        return new DiscardPlayedQuorumCardEvent(card());
    }

    // The card the player holds himself ("Popular Influence"), otherwise one from the President's hand, which only the
    // President plays (rule 4.4.1.1), also from the "Brig" (rule 4.4.1.2).
    private boolean holdsCard() {
        return player.quorumCards().cards().contains(card())
                || player.character() != null
                && player.character() == game.president()
                && game.presidentHand().cards().contains(card());
    }
}
