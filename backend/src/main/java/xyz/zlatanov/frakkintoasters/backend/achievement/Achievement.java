package xyz.zlatanov.frakkintoasters.backend.achievement;

import lombok.val;
import xyz.zlatanov.frakkintoasters.backend.statistics.GameTable.Finished;
import xyz.zlatanov.frakkintoasters.projection.GameReport.Ending;
import xyz.zlatanov.frakkintoasters.projection.GameReport.MomentKind;
import xyz.zlatanov.frakkintoasters.projection.PlayerStatistics.CylonOrigin;
import xyz.zlatanov.frakkintoasters.projection.PlayerStatistics.Reveal;
import xyz.zlatanov.frakkintoasters.state.Title;
import xyz.zlatanov.frakkintoasters.state.board.Allegiance;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

import static xyz.zlatanov.frakkintoasters.projection.Feat.*;
import static xyz.zlatanov.frakkintoasters.projection.GameTally.Side.CYLON;
import static xyz.zlatanov.frakkintoasters.projection.GameTally.Side.HUMAN;

/**
 * What a person earns by playing, each as the count or the game that earns it. "As a Cylon" is never as a Cylon Leader.
 */
public enum Achievement {
    // the ranks, from Ensign to Admiral
    CHAIN_OF_COMMAND(counted(List.of(1, 3, 5, 10, 20, 50, 100, 200, 500), career -> career.all().table().games())),

    // one per character, under his name
    AARON_DORAL(playing(Character.AARON_DORAL)),
    ANASTASIA_DEE_DUALLA(playing(Character.ANASTASIA_DEE_DUALLA)),
    BRENDAN_HOTDOG_COSTANZA(playing(Character.BRENDAN_HOTDOG_COSTANZA)),
    CALLANDRA_CALLY_TYROL(playing(Character.CALLANDRA_CALLY_TYROL)),
    CAPRICA_SIX(playing(Character.CAPRICA_SIX)),
    CAVIL(playing(Character.CAVIL)),
    CHIEF_GALEN_TYROL(playing(Character.CHIEF_GALEN_TYROL)),
    DANNA_BIERS(playing(Character.DANNA_BIERS)),
    ELLEN_TIGH(playing(Character.ELLEN_TIGH)),
    FELIX_GAETA(playing(Character.FELIX_GAETA)),
    GAIUS_BALTAR(playing(Character.GAIUS_BALTAR)),
    GAIUS_BALTAR_ALT(playing(Character.GAIUS_BALTAR_ALT)),
    HELENA_CAIN(playing(Character.HELENA_CAIN)),
    KARL_HELO_AGATHON(playing(Character.KARL_HELO_AGATHON)),
    KARL_HELO_AGATHON_ALT(playing(Character.KARL_HELO_AGATHON_ALT)),
    KARA_STARBUCK_THRACE(playing(Character.KARA_STARBUCK_THRACE)),
    LAURA_ROSLIN(playing(Character.LAURA_ROSLIN)),
    LEE_ADAMA(playing(Character.LEE_ADAMA)),
    LEE_APOLLO_ADAMA(playing(Character.LEE_APOLLO_ADAMA)),
    LEOBEN_CONOY(playing(Character.LEOBEN_CONOY)),
    LOUANNE_KAT_KATRAINE(playing(Character.LOUANNE_KAT_KATRAINE)),
    LOUIS_HOSHI(playing(Character.LOUIS_HOSHI)),
    ROMO_LAMPKIN(playing(Character.ROMO_LAMPKIN)),
    SAMUEL_T_ANDERS(playing(Character.SAMUEL_T_ANDERS)),
    SAUL_TIGH(playing(Character.SAUL_TIGH)),
    SHARON_ATHENA_AGATHON(playing(Character.SHARON_ATHENA_AGATHON)),
    SHARON_BOOMER_VALERII(playing(Character.SHARON_BOOMER_VALERII)),
    SHERMAN_DOC_COTTLE(playing(Character.SHERMAN_DOC_COTTLE)),
    SIMON_ONEIL(playing(Character.SIMON_ONEIL)),
    TOM_ZAREK(playing(Character.TOM_ZAREK)),
    TOM_ZAREK_ALT(playing(Character.TOM_ZAREK_ALT)),
    TORY_FOSTER(playing(Character.TORY_FOSTER)),
    WILLIAM_ADAMA(playing(Character.WILLIAM_ADAMA)),

    // the career: the more of it a game brings, the more a tier takes, so that gold is dozens of games away (the arena's
    // games tell how much a player gets of each)
    SO_SAY_WE_ALL(ladder(career -> career.won(HUMAN))),
    FRAKKIN_TOASTER(ladder(career -> career.won(CYLON))),
    TALLIES_ON_THE_FUSELAGE(oftenLadder(career -> career.destroyed(ShipType.RAIDER))),
    RETURN_TO_SENDER(ladder(career -> career.destroyed(ShipType.HEAVY_RAIDER))),
    FALLING_STARS(ladder(career -> career.destroyed(ShipType.BASESTAR))),
    CAN_OPENER(ladder(career -> career.all().play().centurionsDestroyed())),
    SPACE_SHEPHERD(oftenLadder(career -> career.all().play().civilianShipsEscorted())),
    PERCUSSIVE_MAINTENANCE(ladder(career -> career.played(SkillCardType.REPAIR))),
    DELEGATION_IS_A_SKILL(oftenLadder(career -> career.played(SkillCardType.EXECUTIVE_ORDER))),
    SCOUTS_HONOR(ladder(career -> career.played(SkillCardType.LAUNCH_SCOUT))),
    MY_OFFICE_NOW(ladder(career -> career.all().play().locationChecksPassed().getOrDefault(Location.ADMIRALS_QUARTERS, 0))),
    SHOVEL_MORE_TYLIUM(ladder(career -> career.all().play().locationsActivated().getOrDefault(Location.ENGINE_ROOM, 0))),
    STARS_ON_THE_COLLAR(everyGameLadder(career -> career.turnsAs(Title.ADMIRAL))),
    FORTY_THIRD_IN_LINE(everyGameLadder(career -> career.turnsAs(Title.PRESIDENT))),
    FIRST_OUT_OF_THE_TUBE(everyGameLadder(career -> career.turnsAs(Title.CAG))),
    BAD_INFLUENCE(sometimesLadder(career -> career.all().play().mutinyCardsPlayed())),
    JUST_ANOTHER_TUESDAY(everyGameLadder(career -> career.all().play().crisisCards())),

    // milestones
    FRESH_NUGGET(counted(List.of(1), Career::practiceGames)),
    BACK_TO_THE_CRADLE(reached(ObjectiveCard.KOBOL)),
    PUT_DOWN_ROOTS(reached(ObjectiveCard.EARTH)),
    ALL_ALONG_THE_NEBULA(reached(ObjectiveCard.IONIAN_NEBULA)),
    NEVER_UNPACK(reached(ObjectiveCard.NEW_CAPRICA)),
    THE_GRAND_TOUR(counted(List.of(ObjectiveCard.values().length),
            career -> (int) Arrays.stream(ObjectiveCard.values()).filter(objective -> career.humanWins(objective) > 0).count())),
    LOYALTY_IS_FLEXIBLE(counted(List.of(3), career -> career.all().results().won().size())),
    THERE_ARE_MANY_COPIES(counted(List.of(Characters.CYLON_LEADERS), career -> (int) career.all().results().wonWith().keySet().stream()
            .filter(character -> character.type() == CharacterType.CYLON_LEADER).count())),
    ROLL_CALL(counted(List.of(Character.values().length), career -> career.all().play().characters().size())),
    SOMEONE_HAD_TO_FLY_IT(inOneGame(game -> game.games().seatsFilled() > 0 && game.won())),

    // as a Cylon
    PASSED_EVERY_TEST(inOneGame(Finished::wonUnrevealed)),
    ARMY_OF_ONE(inOneGame(game -> game.games().results().loneCylonWins() > 0)),
    LATE_BOOMER(inOneGame(game -> game.won(CYLON)
            && game.play().becameCylon().containsKey(CylonOrigin.SLEEPER_AGENT_PHASE))),
    TOASTER_IN_CHIEF(inOneGame(game -> game.wonUnrevealed() && game.feats().contains(PRESIDENT_AT_THE_END))),
    NOT_MY_SOLDERING(inOneGame(game -> game.wonUnrevealed() && game.play().strengthAgainstChecks() >= 20)),
    BARS_DONT_STOP_A_DOWNLOAD(inOneGame(game -> game.won(CYLON) && game.play().revealed().containsKey(Reveal.IN_BRIG))),
    KNOCK_KNOCK(inOneGame(game -> game.won(CYLON) && game.endedBy(Ending.GALACTICA_BOARDED))),
    DECOMMISSIONED(inOneGame(game -> game.won(CYLON) && game.endedBy(Ending.GALACTICA_DESTROYED))),
    THE_FOUR_HORSEMEN(counted(List.of(Resource.values().length), career -> career.cylonWinsThrough().size())),
    OBJECTION_SUSTAINED(inOneGame(game -> game.feats().contains(SURVIVED_THE_TRIAL_AS_A_HIDDEN_CYLON))),

    // human wins
    RUNNING_ON_FUMES(inOneGame(game -> game.games().results().comebacks() > 0)),
    HELD_TOGETHER_WITH_DUCT_TAPE(inOneGame(game -> game.won(HUMAN)
            && Arrays.stream(Resource.values()).allMatch(resource -> game.left(resource) <= resource.redZone()))),
    THE_WHOLE_FLEET_FITS_IN_ONE_ROOM(inOneGame(game -> game.won(HUMAN) && game.left(Resource.POPULATION) <= 2)),
    WORTH_EVERY_BOLT(inOneGame(game -> game.won(HUMAN) && game.told(MomentKind.PEGASUS_DESTROYED))),
    SKELETON_CREW(inOneGame(game -> game.won(HUMAN) && game.report().players().size() == 3)),
    CARRIED_THE_FLEET(inOneGame(game -> game.won(HUMAN) && game.play().strengthForChecks() >= 50)),

    // great moments
    BIG_RED_BUTTON(inOneGame(game -> game.feats().contains(LAUNCHED_A_NUKE))),
    EVERYTHING_IN_THAT_DIRECTION(inOneGame(game -> game.feats().contains(NUKED_HUMAN_SHIPS))),
    GRINNING_LIKE_A_MANIAC(inOneGame(game -> game.feats().contains(DESTROYED_FIVE_RAIDERS_IN_ONE_ATTACK))),
    VACUUM_SEALED(inOneGame(game -> game.feats().contains(AIRLOCKED_A_HIDDEN_CYLON))),
    FULL_SET_OF_MUGSHOTS(inOneGame(game -> game.won(HUMAN) && game.feats().contains(CAUGHT_EVERY_CYLON_HIDDEN))),
    ONE_PERSON_GOVERNMENT(inOneGame(game -> game.feats().contains(WAS_ADMIRAL_AND_PRESIDENT))),
    NOTHING_PERSONAL_ADMIRAL(inOneGame(game -> game.won(HUMAN) && game.play().mutineer() > 0)),
    FOR_PURELY_SELFISH_REASONS(inOneGame(game -> game.won() && game.play().personalGoalsRevealed() > 0)),
    X_MARKS_THE_SPOT(inOneGame(game -> game.won(HUMAN) && game.told(MomentKind.LEGENDARY_DISCOVERY))),
    MIRACLE_ON_DEMAND(inOneGame(game -> game.play().abilitiesUsed().keySet().stream().anyMatch(CharacterAbility::isMiracle))),
    SOME_OF_MY_BEST_FRIENDS_ARE_TOASTERS(inOneGame(game -> game.won(HUMAN)
            && game.report().story().stream().anyMatch(moment -> moment.allegiance() == Allegiance.HUMAN))),
    THE_OLD_GIRLS_BELLY_FLOP(inOneGame(game -> game.feats().contains(LEFT_NEW_CAPRICA_WITH_EVERY_SHIP))),

    // bad days
    THEY_NAMED_A_HALLWAY_AFTER_YOU(inOneGame(game -> game.won() && game.feats().contains(EXECUTED_AS_A_HUMAN))),
    INNOCENT_UNTIL_AIRLOCKED(inOneGame(game -> game.feats().contains(AIRLOCKED_A_HUMAN))),
    CURIOSITY_KILLED_THE_COLONEL(inOneGame(game -> game.feats().contains(EXECUTED_BY_A_FINAL_FIVE_CARD_HE_LOOKED_AT))),
    EJECT_EJECT_EJECT(inOneGame(game -> game.play().shotDown() >= 3)),
    LONG_TERM_TENANT(inOneGame(game -> game.play().turnsStartedInBrig() >= 5)),
    THE_GODS_WERENT_LISTENING(inOneGame(game -> game.play().dieRolls().getOrDefault(1, 0) >= 4)),
    HELL_OF_A_WEEK(inOneGame(game -> game.play().brigByVote() + game.play().brigOtherwise() > 0
            && game.play().sentToSickbay() > 0 && !game.play().executions().isEmpty()));

    // apart, as the constants above are made before the enum's own
    private static final class Characters {
        static final int CYLON_LEADERS = (int) Arrays.stream(Character.values())
                .filter(character -> character.type() == CharacterType.CYLON_LEADER).count();
    }

    /**
     * @param tiers  the count each tier needs
     * @param career what counts, null for what a single game earns
     * @param game   whether a game earns it, null for what counts
     */
    private record Rule(List<Integer> tiers, ToIntFunction<Career> career, Predicate<Finished> game) {
    }

    private final Rule rule;

    Achievement(Rule rule) {
        this.rule = rule;
    }

    /**
     * The one of the games a person completes with the character, which is under his name.
     */
    public static Achievement of(Character character) {
        return valueOf(character.name());
    }

    public List<Integer> tiers() {
        return rule.tiers();
    }

    /**
     * @return the tier the career has come to with this game, 0 before the first
     */
    int tier(Career career, Finished game) {
        if (rule.game() != null) {
            return rule.game().test(game) ? 1 : 0;
        }
        val count = count(career);
        return (int) tiers().stream().filter(needed -> count >= needed).count();
    }

    /**
     * @return how much of what counts there is, 0 for what a single game earns
     */
    int count(Career career) {
        return rule.career() == null ? 0 : rule.career().applyAsInt(career);
    }

    private static Rule counted(List<Integer> tiers, ToIntFunction<Career> career) {
        return new Rule(tiers, career, null);
    }

    private static Rule ladder(ToIntFunction<Career> career) {
        return counted(List.of(1, 5, 10), career);
    }

    // about one in two games
    private static Rule sometimesLadder(ToIntFunction<Career> career) {
        return counted(List.of(1, 10, 25), career);
    }

    // about one a game
    private static Rule oftenLadder(ToIntFunction<Career> career) {
        return counted(List.of(1, 20, 50), career);
    }

    // several a game, just by playing
    private static Rule everyGameLadder(ToIntFunction<Career> career) {
        return counted(List.of(10, 100, 250), career);
    }

    private static Rule playing(Character character) {
        return ladder(career -> career.all().play().characters().getOrDefault(character, 0));
    }

    private static Rule reached(ObjectiveCard objective) {
        return counted(List.of(1), career -> career.humanWins(objective));
    }

    private static Rule inOneGame(Predicate<Finished> game) {
        return new Rule(List.of(1), null, game);
    }
}
