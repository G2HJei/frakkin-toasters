package xyz.zlatanov.frakkintoasters.state.ally;

import lombok.Getter;
import lombok.experimental.Accessors;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.character.Character;

import java.util.EnumSet;
import java.util.Set;

import static xyz.zlatanov.frakkintoasters.state.board.Location.*;

/**
 * The Ionian Nebula's 35 Ally Cards (rule A2.3.15): the location each ally token stands on, and the characters it stands
 * for, in every version, so no ally comes into play beside a player of the same person (rule 8.3.6.1). Seven stand for
 * no playable character.
 */
@Getter
@Accessors(fluent = true)
public enum AllyCard {
    AARON_DORAL(ADMINISTRATION, Character.AARON_DORAL),
    AARON_KELLY(COMMAND),
    ALEX_CRASHDOWN_QUARTARARO(ARMORY),
    ANASTASIA_DEE_DUALLA(COMMUNICATIONS, Character.ANASTASIA_DEE_DUALLA),
    BILLY_KEIKEYA(ADMINISTRATION),
    BRENDAN_HOT_DOG_COSTANZA(WEAPONS_CONTROL, Character.BRENDAN_HOTDOG_COSTANZA),
    BROTHER_CAVIL(RESEARCH_LAB, Character.CAVIL),
    CALLANDRA_CALLY_TYROL(HANGAR_DECK, Character.CALLANDRA_CALLY_TYROL),
    CAPRICA_SIX(BRIG, Character.CAPRICA_SIX),
    CHIEF_GALEN_TYROL(HANGAR_DECK, Character.CHIEF_GALEN_TYROL),
    DANNA_BIERS(PRESS_ROOM, Character.DANNA_BIERS),
    DIANA_HARDBALL_SEELIX(ARMORY),
    SHERMAN_COTTLE(SICKBAY, Character.SHERMAN_DOC_COTTLE),
    ELLEN_TIGH(ADMIRALS_QUARTERS, Character.ELLEN_TIGH),
    FELIX_GAETA(FTL_CONTROL, Character.FELIX_GAETA),
    GAIUS_BALTAR(RESEARCH_LAB, Character.GAIUS_BALTAR, Character.GAIUS_BALTAR_ALT),
    HELENA_CAIN(COMMAND, Character.HELENA_CAIN),
    KARA_STARBUCK_THRACE(HANGAR_DECK, Character.KARA_STARBUCK_THRACE),
    KARL_HELO_AGATHON(WEAPONS_CONTROL, Character.KARL_HELO_AGATHON, Character.KARL_HELO_AGATHON_ALT),
    KENDRA_SHAW(WEAPONS_CONTROL),
    LAURA_ROSLIN(PRESIDENTS_OFFICE, Character.LAURA_ROSLIN),
    LEE_APOLLO_ADAMA(HANGAR_DECK, Character.LEE_ADAMA, Character.LEE_APOLLO_ADAMA),
    LEOBEN_CONOY(COMMUNICATIONS, Character.LEOBEN_CONOY),
    LOUANNE_KAT_KATRAINE(HANGAR_DECK, Character.LOUANNE_KAT_KATRAINE),
    LOUIS_HOSHI(COMMUNICATIONS, Character.LOUIS_HOSHI),
    MARGARET_RACETRACK_EDMONDSON(WEAPONS_CONTROL),
    PRIESTESS_ELOSHA(PRESIDENTS_OFFICE),
    ROMO_LAMPKIN(BRIG, Character.ROMO_LAMPKIN),
    SAMUEL_T_ANDERS(ARMORY, Character.SAMUEL_T_ANDERS),
    SAUL_TIGH(COMMAND, Character.SAUL_TIGH),
    SHARON_BOOMER_VALERII(ARMORY, Character.SHARON_BOOMER_VALERII),
    SIMON_ONEILL(SICKBAY, Character.SIMON_ONEIL),
    TOM_ZAREK(ADMINISTRATION, Character.TOM_ZAREK, Character.TOM_ZAREK_ALT),
    TORY_FOSTER(PRESS_ROOM, Character.TORY_FOSTER),
    WILLIAM_ADAMA(ADMIRALS_QUARTERS, Character.WILLIAM_ADAMA);

    private final Location       location;
    private final Set<Character> characters;

    AllyCard(Location location, Character... characters) {
        this.location = location;
        this.characters = characters.length == 0 ? Set.of() : Set.copyOf(EnumSet.of(characters[0], characters));
    }
}
