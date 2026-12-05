package xyz.zlatanov.frakkintoasters.state.card;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.*;

/**
 * The Mission Cards of the Earth objective (rule 9.9.2), activated from Demetrius' "Bridge": each is a skill check, and
 * two of them count as distance once passed (rule 9.9.3.3).
 */
@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum MissionCard {
    ATTACK_ON_THE_COLONY(MISSION_ATTACK_ON_THE_COLONY, 0),
    CYLON_CIVIL_WAR(MISSION_CYLON_CIVIL_WAR, 0),
    DESTROY_THE_HUB(MISSION_DESTROY_THE_HUB, 0),
    DIGGING_UP_THE_PAST(MISSION_DIGGING_UP_THE_PAST, 1),
    NEEDS_OF_THE_PEOPLE(MISSION_NEEDS_OF_THE_PEOPLE, 0),
    RESCUE_HERA(MISSION_RESCUE_HERA, 0),
    THE_RED_STRIPES(MISSION_THE_RED_STRIPES, 0),
    THE_SEARCH_FOR_HOME(MISSION_THE_SEARCH_FOR_HOME, 2);

    private final SkillCheckType skillCheckType;
    private final int            distance;
}
