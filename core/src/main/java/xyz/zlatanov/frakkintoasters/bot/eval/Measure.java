package xyz.zlatanov.frakkintoasters.bot.eval;

/**
 * What an outcome changes, each as a count the humans' position is read in ({@link Position}): an {@link Effect} holds
 * the change of each, a {@link Position} its level.
 */
public enum Measure {
    FUEL,
    FOOD,
    MORALE,
    POPULATION,
    // the damaged locations
    GALACTICA_DAMAGE,
    PEGASUS_DAMAGE,
    // the ones that can fly: in the reserves or in space, not damaged or destroyed
    VIPERS,
    RAPTORS,
    // the ones left: in their deck or in space
    CIVILIAN_SHIPS,
    // the Cylon ships in space
    RAIDERS,
    HEAVY_RAIDERS,
    BASESTARS,
    // the boarding party's steps along its track, added up
    CENTURIONS,
    // the jump preparation track's position
    JUMP,
    DISTANCE,
    // the humans' Skill Cards in hand
    SKILL_CARDS,
    // the Treachery cards shuffled into the Destiny deck
    TREACHERY,
    // the characters there
    BRIG,
    SICKBAY,
    EXECUTED,
    // the Mutiny Cards in the humans' hands: the position value doesn't weigh them, the one who draws them does, since
    // a card more than he may keep sends him to the "Brig" (rule 5.2.3.2)
    MUTINY_CARDS
}
