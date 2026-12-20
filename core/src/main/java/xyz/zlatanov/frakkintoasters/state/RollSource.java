package xyz.zlatanov.frakkintoasters.state;

import lombok.Getter;
import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;
import lombok.experimental.Accessors;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

/**
 * What rolls the die, besides the attacks and the Cylon Fleet placement that a {@link RollKind} names: the table says
 * it on the roll, the bots measure each outcome of it (bot/effects.txt). Its {@link #source} is the card, location or
 * title that the table pictures for it, as an event's {@code @Source} is.
 */
@Getter
@Accessors(fluent = true)
public enum RollSource {
    ARMORY(Location.ARMORY),
    FTL_CONTROL(Location.FTL_CONTROL),
    MAIN_BATTERIES(Location.MAIN_BATTERIES),
    PEGASUS_CIC(Location.PEGASUS_CIC),
    // the two abilities of the "Basestar Bridge" that roll
    BASESTAR_BRIDGE_JUMP_OR_PURSUIT(Location.BASESTAR_BRIDGE),
    BASESTAR_BRIDGE_GALACTICA_DAMAGE(Location.BASESTAR_BRIDGE),
    // the Admiral's title action
    NUKE(Title.ADMIRAL),
    AUTHORIZATION_OF_BRUTAL_FORCE(QuorumCard.AUTHORIZATION_OF_BRUTAL_FORCE),
    CIVILIAN_SELF_DEFENSE(QuorumCard.CIVILIAN_SELF_DEFENSE),
    ENCOURAGE_MUTINY(QuorumCard.ENCOURAGE_MUTINY),
    FOOD_RATIONING(QuorumCard.FOOD_RATIONING),
    INSPIRATIONAL_SPEECH(QuorumCard.INSPIRATIONAL_SPEECH),
    RELEASE_CYLON_MUGSHOTS(QuorumCard.RELEASE_CYLON_MUGSHOTS),
    CONTROVERSIAL_SPEECH(MutinyCard.CONTROVERSIAL_SPEECH),
    PEACEFUL_RESISTANCE(MutinyCard.PEACEFUL_RESISTANCE),
    RUINED_REPUTATION(MutinyCard.RUINED_REPUTATION),
    SEND_A_MESSAGE(MutinyCard.SEND_A_MESSAGE),
    // a nuke without the Admiral
    UNAUTHORIZED_USAGE(MutinyCard.UNAUTHORIZED_USAGE),
    LAUNCH_SCOUT(SkillCardType.LAUNCH_SCOUT),
    SCOUT_FOR_FUEL(SkillCardType.SCOUTING_FOR_FUEL),
    TEST_THE_LIMITS(SkillCardType.TEST_THE_LIMITS),
    MAJOR_VICTORY(SkillCardType.MAJOR_VICTORY),
    // the ships the Admiral risks at a destination
    CYLON_REFINERY(DestinationCard.CYLON_REFINERY),
    ICY_MOON(DestinationCard.ICY_MOON),
    TYLIUM_PLANET(DestinationCard.TYLIUM_PLANET),
    // the Crisis Cards that roll, in a section or in the fail of their check
    AN_AMBITIOUS_OPERATION(CrisisCard.AN_AMBITIOUS_OPERATION),
    ANALYZE_ENEMY_FIGHTER(CrisisCard.ANALYZE_ENEMY_FIGHTER),
    BOMB_THREAT(CrisisCard.BOMB_THREAT),
    CRIPPLED_RAIDER(CrisisCard.CRIPPLED_RAIDER),
    CYLON_GENOCIDE(CrisisCard.CYLON_GENOCIDE),
    DEFENDING_A_PRISONER(CrisisCard.DEFENDING_A_PRISONER),
    FOOD_HOARDING_IN_THE_FLEET(CrisisCard.FOOD_HOARDING_IN_THE_FLEET),
    GALACTICA_FALLING_APART(CrisisCard.GALACTICA_FALLING_APART),
    INFORMING_THE_PUBLIC(CrisisCard.INFORMING_THE_PUBLIC),
    KEEP_TABS_ON_VISITOR(CrisisCard.KEEP_TABS_ON_VISITOR),
    ONE_LAST_COCKTAIL(CrisisCard.ONE_LAST_COCKTAIL),
    RELIGIOUS_TURMOIL(CrisisCard.RELIGIOUS_TURMOIL),
    REQUISITION_FOR_DEMETRIUS(CrisisCard.REQUISITION_FOR_DEMETRIUS),
    SCOUTING_FOR_FUEL(CrisisCard.SCOUTING_FOR_FUEL),
    SEND_SURVEY_TEAM(CrisisCard.SEND_SURVEY_TEAM),
    SET_A_TRAP(CrisisCard.SET_A_TRAP),
    // either section: both roll for the same, and cost alike
    STARVATION_IN_DOGSVILLE(CrisisCard.STARVATION_IN_DOGSVILLE),
    THE_PASSAGE(CrisisCard.THE_PASSAGE),
    // the Ionian Nebula's allies whose lower result rolls
    ALEX_CRASHDOWN_QUARTARARO(AllyCard.ALEX_CRASHDOWN_QUARTARARO),
    BRENDAN_HOT_DOG_COSTANZA(AllyCard.BRENDAN_HOT_DOG_COSTANZA),
    CALLANDRA_CALLY_TYROL(AllyCard.CALLANDRA_CALLY_TYROL),
    KARL_HELO_AGATHON(AllyCard.KARL_HELO_AGATHON),
    // the President's Title Card, after a Quorum Card played on New Caprica
    PRESIDENT_DETENTION(Title.PRESIDENT),
    // the two actions of the New Caprica board itself (rule 8.4.2)
    OCCUPATION_FORCES_ATTACK(ObjectiveCard.NEW_CAPRICA),
    DETAIN_HUMAN(ObjectiveCard.NEW_CAPRICA),
    // the New Caprica Crisis Cards that roll in a section
    A_CYLON_ALLY(CrisisCard.A_CYLON_ALLY),
    EXECUTION_LIST(CrisisCard.EXECUTION_LIST),
    RESCUE_DETAINEES(CrisisCard.RESCUE_DETAINEES);

    private final Enum<?> source;

    RollSource(Enum<?> source) {
        this.source = source;
    }
}
