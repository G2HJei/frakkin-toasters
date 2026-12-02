package xyz.zlatanov.frakkintoasters.state;

/**
 * The die rolls the table names and the auto-pass toggles tell apart: the attacks of the Attack Table (rule 11.6) by
 * who attacks or what is attacked, the Cylon Fleet board's placement, and every other roll.
 */
public enum RollKind {
    // on a viper, an assault raptor or Galactica
    RAIDER_ATTACK,
    BASESTAR_ATTACK,
    // by a fighter or Galactica
    ATTACK_ON_RAIDER,
    ATTACK_ON_HEAVY_RAIDER,
    ATTACK_ON_BASESTAR,
    // rule 11.4.1.1
    CYLON_FLEET_PLACEMENT,
    OTHER
}
