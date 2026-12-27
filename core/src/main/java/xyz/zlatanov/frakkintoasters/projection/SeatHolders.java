package xyz.zlatanov.frakkintoasters.projection;

/**
 * Who sat where as the game went: a seat may change hands, and what is played at it counts for whoever held it then.
 */
@FunctionalInterface
public interface SeatHolders {

    SeatHolders UNKNOWN = (playerNumber, entry) -> null;

    /**
     * @param entry the index of the journal's entry
     * @return the id of who held the seat as the entry was recorded, null for nobody the statistics count for
     */
    Long at(int playerNumber, int entry);
}
