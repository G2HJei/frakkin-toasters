package xyz.zlatanov.frakkintoasters.event.player;

import lombok.NoArgsConstructor;
import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;

import static lombok.AccessLevel.PRIVATE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.simultaneous;
import static xyz.zlatanov.frakkintoasters.event.character.CharacterPenalties.discardKind;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.AT_ONCE;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.CHOSEN;

/**
 * Discards that several players choose: "If there is no draw component, all discards are simultaneous. If there is a draw
 * component, start with current player and go clockwise." (BoardGameGeek FAQ). Nobody sees what the others discard before
 * he picks. A card that names one player "and then" another isn't one of them.
 */
@NoArgsConstructor(access = PRIVATE)
public final class SimultaneousDiscards {

    /**
     * @param players in turn order, from the current player; a revealed Cylon among them ignores it (rule 6.1.2.1)
     * @param discard what makes a player discard, of the kind it is given. How many cards it takes is settled first,
     *                player by player ("Deceitful", "For Love"), then everyone picks. What nobody chooses, "Headstrong"'s
     *                random discard, comes last, as it would show cards
     */
    public static Followup of(GameView game, List<PlayerView> players, BiFunction<Integer, DiscardKind, Followup> discard) {
        val humans = players.stream().filter(PlayerView::isHuman).toList();
        val pick = humans.stream()
                .filter(player -> discardKind(game, player.number(), CHOSEN) == CHOSEN)
                .toList();
        if (pick.stream().filter(player -> !player.skillCards().isEmpty()).count() < 2) {
            return allOf(humans.stream()
                    .map(player -> discard.apply(player.number(), CHOSEN))
                    .toArray(Followup[]::new));
        }
        val followups = new ArrayList<Followup>();
        // one without a card too: "For Love" may draw her one
        pick.forEach(player -> followups.add(discard.apply(player.number(), AT_ONCE)));
        followups.add(single(new PickOwedDiscardsEvent()));
        humans.stream()
                .filter(player -> !pick.contains(player) && !player.skillCards().isEmpty())
                .forEach(player -> followups.add(discard.apply(player.number(), CHOSEN)));
        return allOf(followups.toArray(Followup[]::new));
    }

    /**
     * @return the players' decisions: secret ones, unless only one player has to discard
     */
    public static Followup pick(List<PlayerView> players, Function<PlayerView, EventConstraint> limit) {
        if (players.size() < 2) {
            return allOf(players.stream()
                    .map(player -> single(new PlayerDecisionEvent<>(player.number(), DiscardSkillCardsEvent.class, limit.apply(player))))
                    .toArray(Followup[]::new));
        }
        return allOf(simultaneous(players.stream()
                        .<PlayerDecisionEvent<?>>map(player -> new PlayerDecisionEvent<>(player.number(), PickDiscardEvent.class,
                                limit.apply(player)))
                        .toList()),
                single(new DiscardPickedCardsEvent()));
    }
}
