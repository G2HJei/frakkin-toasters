package xyz.zlatanov.frakkintoasters.state.damage;

import java.util.List;

public enum BasestarDamage {
    STRUCTURAL_DAMAGE,
    DISABLED_WEAPONS,
    DISABLED_HANGAR_BAY,
    CRITICAL_HIT,
    // the Ionian Nebula's alternate tokens add these two to the four (rule A2.5.10)
    COLLATERAL_DAMAGE,
    DAMAGE_TO_PERSONNEL;

    /**
     * The deck of a Kobol and an Earth game, in this order: the Ionian Nebula's set up shuffles in all six.
     */
    public static final List<BasestarDamage> CORE = List.of(STRUCTURAL_DAMAGE, DISABLED_WEAPONS, DISABLED_HANGAR_BAY,
            CRITICAL_HIT);
}
