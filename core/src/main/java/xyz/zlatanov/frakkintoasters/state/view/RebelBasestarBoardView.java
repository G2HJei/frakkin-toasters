package xyz.zlatanov.frakkintoasters.state.view;

import xyz.zlatanov.frakkintoasters.state.board.Allegiance;

public interface RebelBasestarBoardView extends BoardView {

    /**
     * @return the side of the allegiance marker, null while the board is out of play (rule 9.10)
     */
    Allegiance allegiance();

    default boolean inPlay() {
        return allegiance() != null;
    }
}
