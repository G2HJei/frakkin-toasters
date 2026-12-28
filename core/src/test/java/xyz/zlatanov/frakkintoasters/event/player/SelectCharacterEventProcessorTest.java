package xyz.zlatanov.frakkintoasters.event.player;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.MUST_LAUNCH_IN_VIPER;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.board.LocationsArea.GALACTICA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterType.*;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.ASSAULT_RAPTOR;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.VIPER;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.DISREPUTABLE;


class SelectCharacterEventProcessorTest extends EventTestHarness<SelectCharacterEvent> {

    @BeforeEach
    void setUp() {
        setUpGame(4);
    }

    @Test
    void shouldSelectCharacter() {
        execute(select(KARA_STARBUCK_THRACE));
        assertEquals(KARA_STARBUCK_THRACE, player(1).character());
    }

    @Test
    void shouldPlaceInSetupLocation() {
        execute(select(LOUANNE_KAT_KATRAINE));
        assertEquals(HANGAR_DECK, locate(LOUANNE_KAT_KATRAINE));
    }

    @Test
    void shouldReceiveMiracleToken() {
        execute(select(CHIEF_GALEN_TYROL));
        assertTrue(player(1).hasMiracleToken());
    }

    @Test
    void shouldFollowupWithSetupOptions() {
        player(4).character(LOUANNE_KAT_KATRAINE);
        player(3).character(KARA_STARBUCK_THRACE);
        player(2).character(TOM_ZAREK);

        execute(select(HELENA_CAIN));

        assertFollowup(
                one(
                        new PlaceInSetupLocationEvent(1, PEGASUS_CIC),
                        new PlaceInSetupLocationEvent(1, COMMAND)));
    }

    // A Colonial One start after "Bomb on Colonial One": any Galactica location that isn't hazardous.
    @Test
    void shouldStartInSickbayWhenColonialOneIsDestroyed() {
        ops.keepCrisisCardInPlay(SkillCheckType.BOMB_ON_COLONIAL_1);

        execute(select(LAURA_ROSLIN));

        // "the character starts in "Sickbay" instead" (rule 7.4)
        assertEquals(SICKBAY, locate(LAURA_ROSLIN));
    }

    // Tom Zarek (alt.)'s "Disreputable": he starts the game holding a Mutiny Card.
    @Test
    void disreputableZarekDrawsAMutinyCard() {
        execute(select(TOM_ZAREK_ALT));

        assertTrue(game.turn().hasUsed(1, DISREPUTABLE));
        assertFollowup(new DrawMutinyCardEvent(1));
    }

    @Test
    void shouldNotPlaceVanillaHelo() {
        execute(select(KARL_HELO_AGATHON));
        assertTrue(game.locate(KARL_HELO_AGATHON).isEmpty());
    }

    @Test
    void athenaStartsTheGameInfiltrating() {
        execute(select(SHARON_ATHENA_AGATHON));

        assertTrue(player(1).isInfiltrating());
        assertEquals(HANGAR_DECK, locate(SHARON_ATHENA_AGATHON));
    }

    @Test
    void anotherCylonLeaderStartsTheGameRevealed() {
        execute(select(CAVIL));

        assertFalse(player(1).isInfiltrating());
        assertEquals(CYLON_FLEET, locate(CAVIL));
    }

    @Test
    void shouldFollowupForApollo() {
        execute(select(LEE_APOLLO_ADAMA));
        assertFollowup(new PlayerDecisionEvent<>(1, LaunchViperEvent.class, MUST_LAUNCH_IN_VIPER));
    }

    @Test
    void shouldNotAllowDoubleSelection() {
        player(1).character(KARA_STARBUCK_THRACE);
        assertInvalid(new SelectCharacterEvent(2, KARA_STARBUCK_THRACE));
    }

    @Test
    void shouldNotAllowDoubleSelectionOfAlternateVersion() {
        player(2).character(GAIUS_BALTAR);
        assertInvalid(select(GAIUS_BALTAR_ALT));
    }

    @Test
    void shouldAllowEveryTypeTiedForMostPlentiful() {
        execute(select(LAURA_ROSLIN));
        assertEquals(LAURA_ROSLIN, player(1).character());
    }

    @Test
    void shouldObserveCharacterTypeLimits() {
        player(2).character(TORY_FOSTER);
        assertInvalid(select(LAURA_ROSLIN));
    }

    @Test
    void shouldObserveCharacterTypeLimits2() {
        player(2).character(SAUL_TIGH);
        assertInvalid(select(HELENA_CAIN));
    }

    @Test
    void shouldObserveCharacterTypeLimits3() {
        execute(select(GAIUS_BALTAR_ALT));
    }

    @Test
    void shouldAllowOnlyOneCylonLeader() {
        player(2).character(CAPRICA_SIX);
        assertInvalid(select(SIMON_ONEIL));
    }

    @Test
    void shouldNotAllowCylonLeaderIn3PlayerGame() {
        setUpGame();
        assertInvalid(select(SHARON_ATHENA_AGATHON));
    }

    @Test
    void shouldRequireCylonLeaderIn7PlayerGame() {
        setup7playerGame();
        execute(select(CAVIL));
    }

    // The last player to choose in a 7 player game has to be the Cylon Leader if nobody else is.
    @Test
    void shoudlForbidNonCylonLeaderIn7PlayerGame() {
        setup7playerGame();
        assertInvalid(select(WILLIAM_ADAMA));
    }

    @Test
    void shouldAllowAHumanBeforeTheLastSeatOfA7PlayerGame() {
        setUpGame(7);
        player(2).character(CHIEF_GALEN_TYROL);

        execute(select(ANASTASIA_DEE_DUALLA));

        assertEquals(ANASTASIA_DEE_DUALLA, player(1).character());
    }

    @Test
    void shouldAllowAHumanInTheLastSeatOnceTheCylonLeaderIsChosen() {
        setUpGame(7);
        player(2).character(CHIEF_GALEN_TYROL);
        player(3).character(ANASTASIA_DEE_DUALLA);
        player(4).character(CALLANDRA_CALLY_TYROL);
        player(5).character(GAIUS_BALTAR_ALT);
        player(6).character(SHERMAN_DOC_COTTLE);
        player(7).character(CAVIL);

        execute(select(WILLIAM_ADAMA));
    }

    @Test
    void thePlayerWhoStartsAsACylonIsNoCylonLeader() {
        setUpGame(withStartingCylon(4, 1));

        assertInvalid(select(CAVIL));
    }

    @Test
    void anotherPlayerMayBeTheCylonLeaderBesideHim() {
        setUpGame(withStartingCylon(4, 2));

        execute(select(CAVIL));
    }

    // Player 7 starts as a Cylon and chooses last, so the Leader the game needs is player 1.
    @Test
    void theLastPlayerBeforeHimIsTheCylonLeaderASevenPlayerGameNeeds() {
        setUpGame(withStartingCylon(7, 7));
        sixthSeatChooses();

        assertInvalid(select(WILLIAM_ADAMA));
    }

    @Test
    void theCylonLeaderSuitsThere() {
        setUpGame(withStartingCylon(7, 7));
        sixthSeatChooses();

        execute(select(CAVIL));
    }

    private void sixthSeatChooses() {
        player(2).character(CHIEF_GALEN_TYROL);
        player(3).character(ANASTASIA_DEE_DUALLA);
        player(4).character(CALLANDRA_CALLY_TYROL);
        player(5).character(GAIUS_BALTAR_ALT);
        player(6).character(SHERMAN_DOC_COTTLE);
    }

    // The bans left 3 humans and the Leaders to 4 players: whoever chooses before the starting Cylon leaves him one.
    @Test
    void theLastHumanIsLeftToHim() {
        setUpGame(withStartingCylon(4, 2, allBut(WILLIAM_ADAMA, LAURA_ROSLIN, KARA_STARBUCK_THRACE, CAVIL)));
        player(3).character(WILLIAM_ADAMA);
        player(4).character(LAURA_ROSLIN);

        assertInvalid(select(KARA_STARBUCK_THRACE));
    }

    @Test
    void anExecutedCharacterIsReplacedWithoutRegardToHim() {
        setUpGame(withStartingCylon(4, 2));
        game.turn().number(5);
        leaveOnly(WILLIAM_ADAMA);

        execute(select(WILLIAM_ADAMA));
    }

    private static Game withStartingCylon(int players, int startingCylon, Character... banned) {
        return Game.builder(players).options(GameOptions.builder().startingCylon(startingCylon)
                .bannedCharacters(List.of(banned)).build()).build();
    }

    private static Character[] allBut(Character... left) {
        return Arrays.stream(Character.values()).filter(c -> !List.of(left).contains(c)).toArray(Character[]::new);
    }

    // Boomer and Athena aren't versions of one character: both may be in the same game (rule 6.2.4).
    @Test
    void shouldAllowBoomerAndAthenaInTheSameGame() {
        player(2).character(SHARON_BOOMER_VALERII);

        execute(select(SHARON_ATHENA_AGATHON));
    }

    @Test
    void shouldNotSelectASecondCharacter() {
        player(1).character(WILLIAM_ADAMA);
        assertInvalid(select(SAUL_TIGH));
    }

    // whoever banned him
    @ParameterizedTest
    @EnumSource(names = {"WILLIAM_ADAMA", "SAUL_TIGH"})
    void aBannedCharacterIsNotSelectedWhileAnotherIsLeft(Character banned) {
        setUpWithBothBans();
        assertFalse(SelectCharacterEventProcessor.canBeSelected(game, banned));

        game.turn().number(5);
        leaveOnly(WILLIAM_ADAMA, SAUL_TIGH, ELLEN_TIGH);

        assertInvalid(select(banned));
        assertTrue(SelectCharacterEventProcessor.canBeSelected(game, ELLEN_TIGH));
    }

    @ParameterizedTest
    @EnumSource(names = {"WILLIAM_ADAMA", "SAUL_TIGH"})
    void aBannedCharacterReplacesAnExecutedOneOnceNobodyElseIsLeft(Character banned) {
        setUpWithBothBans();
        game.turn().number(5);
        leaveOnly(WILLIAM_ADAMA, SAUL_TIGH);

        execute(select(banned));

        assertEquals(banned, player(1).character());
    }

    // An unbanned Leader left (Caprica Six) keeps nobody out either, as she can't replace an executed character.
    @Test
    void aBannedCylonLeaderNeverReplacesAnExecutedCharacter() {
        setUpGame(withBans(4, WILLIAM_ADAMA, CAVIL));
        game.turn().number(5);
        leaveOnly(WILLIAM_ADAMA, CAVIL, CAPRICA_SIX);

        assertInvalid(select(CAVIL));
        assertTrue(SelectCharacterEventProcessor.canBeSelected(game, WILLIAM_ADAMA));
    }

    // Adama banned by the host, Tigh by a player
    private void setUpWithBothBans() {
        setUpGame(Game.builder(4).options(GameOptions.builder().bansPerPlayer(1)
                .bannedCharacters(List.of(WILLIAM_ADAMA)).build()).build());
        ops.banCharacter(2, SAUL_TIGH);
    }

    private void leaveOnly(Character... left) {
        Arrays.stream(Character.values()).filter(c -> !List.of(left).contains(c)).forEach(game.removedComponents()::add);
    }

    // The ban covers the one version: the other is a character of its own to ban.
    @Test
    void theOtherVersionOfABannedCharacterMayBeSelected() {
        setUpGame(withBans(4, GAIUS_BALTAR));

        execute(select(GAIUS_BALTAR_ALT));
    }

    // Roslin taken, the military leaders are the most plentiful, also when Adama is the last one of them unbanned.
    @Test
    void theBannedCharactersCountForTheMostPlentifulType() {
        setUpGame(withBans(4, allMilitaryLeadersBut(WILLIAM_ADAMA)));
        player(2).character(LAURA_ROSLIN);
        player(3).character(KARA_STARBUCK_THRACE);
        assertEquals(Set.of(MILITARY_LEADER), mostPlentifulTypes());

        execute(select(WILLIAM_ADAMA));
    }

    @Test
    void aTypeWithNobodyLeftToChooseIsPassedOver() {
        setUpGame(withBans(4, allMilitaryLeadersBut(WILLIAM_ADAMA)));
        player(2).character(WILLIAM_ADAMA);
        player(3).character(LAURA_ROSLIN);
        player(4).character(KARA_STARBUCK_THRACE);
        assertFalse(mostPlentifulTypes().contains(MILITARY_LEADER));

        execute(select(ROMO_LAMPKIN));
    }

    private static Character[] allMilitaryLeadersBut(Character left) {
        return Arrays.stream(Character.values()).filter(c -> c.type() == MILITARY_LEADER && c != left)
                .toArray(Character[]::new);
    }

    private Set<CharacterType> mostPlentifulTypes() {
        return Arrays.stream(Character.values())
                .filter(c -> SelectCharacterEventProcessor.canBeSelected(game, c))
                .map(Character::type)
                .filter(t -> t != SUPPORT && t != CYLON_LEADER)
                .collect(Collectors.toSet());
    }

    private static Game withBans(int players, Character... banned) {
        return Game.builder(players).options(GameOptions.builder().bannedCharacters(List.of(banned)).build()).build();
    }

    // "He may choose any character without regard to character type" (rule 7.1). With 3 political leaders taken, the
    // type isn't the most plentiful any more.
    @Test
    void shouldIgnoreTheCharacterTypeAfterAnExecution() {
        player(2).character(LEE_ADAMA);
        player(3).character(TOM_ZAREK);
        player(4).character(LAURA_ROSLIN);
        assertFalse(SelectCharacterEventProcessor.canBeSelected(game, ELLEN_TIGH)); // at setup

        game.turn().number(5);
        execute(select(ELLEN_TIGH));

        assertEquals(ELLEN_TIGH, player(1).character());
    }

    // "This character may no longer be used during the game."
    @Test
    void shouldNotSelectAnExecutedCharacterOrItsOtherVersion() {
        game.turn().number(5);
        game.removedComponents().add(GAIUS_BALTAR);

        assertFalse(SelectCharacterEventProcessor.canBeSelected(game, GAIUS_BALTAR_ALT));
        assertInvalid(select(GAIUS_BALTAR));
    }

    @Test
    void shouldNotSelectACylonLeaderAfterAnExecution() {
        game.turn().number(5);
        assertInvalid(select(CAVIL));
    }

    // "If there are no vipers available in the reserves, he is instead placed on the "Hangar Deck."" (rule A2.1.1.12)
    @Test
    void shouldPlaceApolloOnTheHangarDeckWithoutAViperInTheReserves() {
        for (int i = 0; i < 6; i++) {
            ops.galactica().launchHumanFighter(VIPER, GALACTICA_SPACE_2, null);
        }
        ops.galactica().launchHumanFighter(ASSAULT_RAPTOR, GALACTICA_SPACE_2, null);

        execute(select(LEE_APOLLO_ADAMA));

        assertEquals(HANGAR_DECK, locate(LEE_APOLLO_ADAMA));
    }

    // "use the "Resistance HQ" location instead of the character's normal starting location" (rule 14.4.7): without a
    // viper, though the "Reserves" are full.
    @Test
    void shouldPlaceApolloAtResistanceHqWhileGalacticaIsAway() {
        ops.newCaprica().start();

        execute(select(LEE_APOLLO_ADAMA));

        assertEquals(RESISTANCE_HQ, locate(LEE_APOLLO_ADAMA));
    }

    // "Assault raptors are treated as vipers, not raptors, for all game effects." (rule 11.3.2.2)
    @Test
    void shouldLaunchApolloInTheAssaultRaptorWhenNoViperIsLeft() {
        for (int i = 0; i < 6; i++) {
            ops.galactica().launchHumanFighter(VIPER, GALACTICA_SPACE_2, null);
        }

        execute(select(LEE_APOLLO_ADAMA));

        assertFollowup(new PlayerDecisionEvent<>(1, LaunchViperEvent.class, MUST_LAUNCH_IN_VIPER));
    }

    private void setup7playerGame() {
        setUpGame(7);
        player(2).character(CHIEF_GALEN_TYROL);
        player(3).character(ANASTASIA_DEE_DUALLA);
        player(4).character(CALLANDRA_CALLY_TYROL);
        player(5).character(GAIUS_BALTAR_ALT);
        player(6).character(SHERMAN_DOC_COTTLE);
        player(7).character(SAMUEL_T_ANDERS);
    }

    static SelectCharacterEvent select(Character character) {
        return new SelectCharacterEvent(1, character);
    }

}