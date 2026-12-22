package xyz.zlatanov.frakkintoasters.event.endgame;

import lombok.NoArgsConstructor;
import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.Arrays;

import static lombok.AccessLevel.PRIVATE;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.LocationsArea.GALACTICA;
import static xyz.zlatanov.frakkintoasters.state.track.BoardingParty.HUMANS_LOSE;
import static xyz.zlatanov.frakkintoasters.state.track.BoardingParty.POSITION_3;

/**
 * The Cylon wins of rule 16.1 that can happen in the middle of anything. The engine asks after every event and runs the
 * result before what the event queued. The resource check waits for the end of the turn, in {@code EndTurnEvent}.
 */
@NoArgsConstructor(access = PRIVATE)
public final class WinChecks {

    private static final int DAMAGED_LOCATIONS_TO_DESTROY_GALACTICA = 6;
    // how close to losing the humans may not be at the end against a Cylon side that is short of a Cylon
    private static final int HANDICAP_RESOURCE                       = 1;
    private static final int HANDICAP_DAMAGED_LOCATIONS              = DAMAGED_LOCATIONS_TO_DESTROY_GALACTICA - 1;

    public static Followup check(GameView game) {
        if (game.outcome().isPresent()) {
            return NONE;
        }
        return isBoarded(game) || isGalacticaDestroyed(game) ? single(new CylonsWinEvent()) : NONE;
    }

    /**
     * @return whether a centurion reached the end of the Boarding Party track
     */
    public static boolean isBoarded(GameView game) {
        return game.boards().galactica().boardingPartyTrack().containsValue(HUMANS_LOSE);
    }

    public static boolean isGalacticaDestroyed(GameView game) {
        return damagedLocations(game) >= DAMAGED_LOCATIONS_TO_DESTROY_GALACTICA;
    }

    /**
     * @return whether the end game, which the humans would win, goes to the Cylons for their handicap (a game option): a
     * "You Are a Cylon" card was never dealt, and a resource is at 1, 5 Galactica locations are damaged or a centurion is
     * one space from the end of the Boarding Party track
     */
    public static boolean humansFallShort(GameView game) {
        return game.options().cylonHandicap()
                && game.decks().loyalty().cards().stream().anyMatch(LoyaltyCard::isCylon)
                && (Arrays.stream(Resource.values())
                .anyMatch(resource -> game.boards().galactica().level(resource) <= HANDICAP_RESOURCE)
                || damagedLocations(game) >= HANDICAP_DAMAGED_LOCATIONS
                || game.boards().galactica().boardingPartyTrack().containsValue(POSITION_3));
    }

    private static long damagedLocations(GameView game) {
        return GALACTICA.locations().stream().filter(game.boards().galactica()::isDamaged).count();
    }
}
