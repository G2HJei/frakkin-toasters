package xyz.zlatanov.frakkintoasters.state.view;

import lombok.val;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionOutcome;

import java.util.List;

/**
 * The Mission Cards out of their deck (rule 9.9): the one on Demetrius' "Active Mission" space, and the ones reached,
 * which lie next to the Objective Card with their distance. The deck and its face up discard pile are
 * {@code DeckId.MISSION}.
 */
public interface MissionsView {

    /**
     * @return the card on "Active Mission", until the next jump removes it (rule 12.1.1 step 3); null when it is empty
     */
    MissionCard active();

    /**
     * A failed distance mission is turned face down, and counts nothing (rule 9.9.3.3).
     */
    boolean activeFaceDown();

    /**
     * @return null while the active card's check runs
     */
    MissionOutcome outcome();

    List<MissionCard> reached();

    /**
     * @return the distance the missions count: the ones reached, and a passed distance mission still on "Active
     * Mission", which counts at once (rule 9.9.3.3)
     */
    default int distance() {
        val active = active() != null && outcome() == MissionOutcome.PASSED && !activeFaceDown() ? active().distance() : 0;
        return reached().stream().mapToInt(MissionCard::distance).sum() + active;
    }
}
