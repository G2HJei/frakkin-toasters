package xyz.zlatanov.frakkintoasters.event;

// A viper or an assault raptor attacks a raider, a heavy raider or a basestar in its space area, or Galactica does with
// "Weapons Control" (rule 11.6).
//
// @param humanFighterId the attacking fighter, null when Galactica attacks
// @param roller         who activates the viper or "Weapons Control", and rolls the die, null in a journal from before
//                       the rolls named him
public record AttackCylonShipEvent(Integer humanFighterId, int cylonShipId, Integer roller) implements Event {

    public static AttackCylonShipEvent byGalactica(int roller, int cylonShipId) {
        return new AttackCylonShipEvent(null, cylonShipId, roller);
    }

    public static AttackCylonShipEvent byFighter(int roller, int humanFighterId, int cylonShipId) {
        return new AttackCylonShipEvent(humanFighterId, cylonShipId, roller);
    }
}
