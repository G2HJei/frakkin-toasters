package xyz.zlatanov.frakkintoasters.state.card;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;

/**
 * The Destination deck, with the distance printed at the bottom of each card (rule 12.3) and how many copies the deck
 * has, 33 cards in all (A2.3.14, choices.md). The effects are in
 * {@code DestinationCardFollowups}, the images in {@code materials/images}. The "Mining Asteroid" card is left out: it
 * searches the Crisis deck for the "Scar" card, which the Crisis deck doesn't have.
 */
@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum DestinationCard {
    // Galactica
    ASTEROID_FIELD(3, 2),
    BARREN_PLANET(2, 4),
    CYLON_AMBUSH(3, 1),
    CYLON_REFINERY(2, 1),
    DEEP_SPACE(2, 3),
    DESOLATE_MOON(3, 1),
    ICY_MOON(1, 2),
    RAGNAR_ANCHORAGE(1, 1),
    REMOTE_PLANET(2, 3),
    TYLIUM_PLANET(1, 4),
    // Exodus
    ALGAE_PLANET(1, 1),
    CYLON_RAIDERS(3, 1),
    DERELICT_BASESTAR(2, 1),
    DYING_STAR(2, 1),
    GAS_GIANT(1, 1),
    LIONS_HEAD_NEBULA(3, 1),
    RADIOACTIVE_CLOUD(2, 1),
    // Pegasus
    A_CIVILIAN_CONVOY(3, 1),
    BINARY_STAR(2, 1),
    GAS_CLOUD(1, 1),
    MISJUMP(0, 1); // has no distance: the card is discarded and a new one drawn

    private final int distance;
    private final int copies;
}
