package xyz.zlatanov.frakkintoasters.event.action.quorum;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.DrawQuorumCardEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.action.QuorumCardEventProcessor;
import xyz.zlatanov.frakkintoasters.event.officials.MakePresidentEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;
import static xyz.zlatanov.frakkintoasters.event.officials.MakePresidentEventProcessor.canBecomePresident;

public class ResignationEventProcessor extends QuorumCardEventProcessor<ResignationEvent> {

    // "Choose another character, give him the President title": someone who isn't President and plays it, e.g. with
    // "Skilled Politician", gives the title away too, for good (the consensus of the BoardGameGeek FAQ).
    public static boolean canPlay(GameView game, PlayerView player) {
        return candidates(game, player).findAny().isPresent();
    }

    private static Stream<PlayerView> candidates(GameView game, PlayerView player) {
        return playersFrom(game, player.number()).stream()
                .filter(other -> other.number() != player.number())
                .filter(other -> canBecomePresident(game, other.character()));
    }

    @Override
    public QuorumCard card() {
        return QuorumCard.RESIGNATION;
    }

    @Override
    protected boolean isValidPlay() {
        if (event.discards() == null || event.discards().stream().anyMatch(Objects::isNull) || !canPlay(game, player)) {
            return false;
        }
        // The discards come from the hand that is left once "Resignation" is played: "your hand", so only the President's.
        val hand = new ArrayList<>(isPresident() ? game.presidentHand().cards() : List.<QuorumCard>of());
        hand.remove(card());
        return event.discards().stream().allMatch(hand::remove);
    }

    private boolean isPresident() {
        return player.character() == game.president();
    }

    @Override
    protected Followup resolve() {
        if (!isPresident()) {
            // The President he chooses may be the one there is, which changes nothing.
            val options = Stream.concat(candidates(game, player).map(other -> new MakePresidentEvent(other.character())),
                    Stream.of(new NoOpEvent(player.number())));
            return all(one(options.toArray(Event[]::new)), single(thenDiscard()));
        }
        if (!event.discards().isEmpty()) {
            ops.titles().discardQuorumCards(event.discards());
        }
        val draws = Stream.<Event>generate(DrawQuorumCardEvent::new).limit(event.discards().size());
        return all(Stream.concat(draws, Stream.of(
                        new PlayerDecisionEvent<>(player.number(), MakePresidentEvent.class),
                        thenDiscard()))
                .toArray(Event[]::new));
    }
}
