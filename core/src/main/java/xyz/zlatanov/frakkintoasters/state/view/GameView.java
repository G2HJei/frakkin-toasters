package xyz.zlatanov.frakkintoasters.state.view;

import lombok.val;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.RemovedComponents;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.LocationsArea;
import xyz.zlatanov.frakkintoasters.state.board.NewCapricaStep;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCardInPlay;
import xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsStep;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;

import java.util.List;
import java.util.Optional;

public interface GameView {

    ObjectiveCard objective();

    GameOptions options();

    /**
     * The characters the players banned before they chose theirs, once the bans are revealed, each one once. They are
     * banned as the host's are ({@link GameOptions#bannedCharacters()}).
     */
    List<Character> playerBans();

    /**
     * What the player bans, in the order he picked them. Nobody else may know it until the bans are revealed, and even
     * then one may not count ({@code RevealBansEventProcessor}).
     */
    List<Character> banPicks(int playerNumber);

    /**
     * The players in the game, by their numbers: every one but an eliminated player, whom no rule counts or picks.
     */
    List<? extends PlayerView> players();

    /**
     * Every seat, an eliminated player's too: for the seats' count and for what the table shows of each.
     */
    List<? extends PlayerView> allPlayers();

    PlayerView player(int playerNumber);

    int playerNumber(Character character);

    TurnView turn();

    PlayerView currentPlayer();

    /**
     * @see TurnView#actingPlayerNumber()
     */
    PlayerView actingPlayer();

    BoardsHolderView boards();

    DecksHolderView decks();

    SkillCheckView activeSkillCheck();

    /**
     * A Mission Card's check is running (rule 9.9.3): no ability, Skill Card before the check or "Change of Plans"
     * touches it.
     */
    default boolean onMission() {
        return activeSkillCheck() != null && activeSkillCheck().type().isMission();
    }

    /**
     * "Inspirational Leader": on the check of a Crisis Card William Adama drew, cards of strength 1 count positive. He
     * drew it when he is the current player and acts, which a Cylon at "Caprica" on his turn wouldn't be. Nothing in a
     * check changes who acts, so it holds from the division to the total.
     */
    default boolean oneStrengthCountsPositive() {
        val skillCheck = activeSkillCheck();
        val acting = actingPlayer();
        return skillCheck != null
                && skillCheck.type().onCrisisCard()
                && acting.number() == turn().currentPlayerNumber()
                && acting.hasAbility(CharacterAbility.INSPIRATIONAL_LEADER);
    }

    CylonShipsView cylonShips();

    int nukes();

    /**
     * @return whether an execution has cost the fleet morale in this game, for "Eulogy"
     */
    boolean moraleLostToExecution();

    /**
     * The skill checks of the Crisis Cards that are kept in play, e.g. "Detector Sabotage" and "Legendary Discovery".
     */
    List<SkillCheckType> crisisCardsInPlay();

    /**
     * @return whether "Bomb on Colonial One" failed and stays in play, or the New Caprica phase began, which flips
     * Colonial One's overlay to its destroyed side (rule 14.2 step 3): nobody may move to Colonial One for the rest of
     * the game (rule 9.4), and its locations have no action
     */
    default boolean colonialOneDestroyed() {
        return crisisCardsInPlay().contains(SkillCheckType.BOMB_ON_COLONIAL_1) || boards().newCaprica().inPlay();
    }

    /**
     * @return whether the location is on a destroyed Colonial One or a destroyed Pegasus: nobody moves or starts there,
     * and it has no action
     */
    default boolean isDestroyed(Location location) {
        return colonialOneDestroyed() && LocationsArea.COLONIAL_ONE.locations().contains(location)
                || boards().pegasus().destroyed() && LocationsArea.PEGASUS.locations().contains(location);
    }

    /**
     * @return whether the location is on the table: the "Resurrection Ship" and "Hub Destroyed" by the side the Cylon
     * Locations overlay shows (rule 9.5.1), the Rebel Basestar's once it is placed (rule 9.10), Demetrius' in an Earth
     * game (rule A3.6.3), New Caprica's from its phase on (rule 14.2). Every list of candidate locations asks it.
     */
    default boolean inPlay(Location location) {
        return switch (location) {
            case RESURRECTION_SHIP -> !boards().galactica().hubDestroyed();
            case HUB_DESTROYED -> boards().galactica().hubDestroyed();
            case HYBRID_TANK, DATASTREAM, RAIDER_BAY -> boards().rebelBasestar().inPlay();
            case BRIDGE, TACTICAL_PLOT, CAPTAINS_CABIN -> objective() == ObjectiveCard.EARTH;
            case MEDICAL_CENTER, RESISTANCE_HQ, DETENTION, OCCUPATION_AUTHORITY, BREEDERS_CANYON, SHIPYARD ->
                    boards().newCaprica().inPlay();
            default -> true;
        };
    }

    /**
     * @return whether Galactica is away from New Caprica: from the New Caprica phase's setup until it returns at "Auto
     * Jump" (rules 14.4, 14.5)
     */
    default boolean galacticaAway() {
        return boards().newCaprica().step() == NewCapricaStep.OCCUPIED;
    }

    /**
     * @return whether Galactica is in orbit around New Caprica, from its return until the Admiral orders it to leave
     * (rules 14.5, 14.6): the jump track isn't used (rule 8.7.2), and the Prepared ships are evacuated (rule 14.5.2)
     */
    default boolean galacticaInOrbit() {
        return boards().newCaprica().step() == NewCapricaStep.GALACTICA_IN_ORBIT;
    }

    /**
     * @return the deck that a look at the Crisis deck draws from: the set-aside New Caprica deck at the jump that begins
     * the New Caprica phase, between its Destination Card and its setup, which then makes it the Crisis deck ("Gas Cloud",
     * rule A2.3.14.1); otherwise the Crisis deck
     */
    default DeckId crisisDeckToLookAt() {
        val distance = objective().newCapricaDistance();
        return distance != null && !boards().newCaprica().inPlay() && distanceTraveled() >= distance
                ? DeckId.NEW_CAPRICA_CRISIS
                : DeckId.CRISIS;
    }

    default boolean onNewCaprica(PlayerView player) {
        return locate(player.character()).filter(LocationsArea.NEW_CAPRICA.locations()::contains).isPresent();
    }

    /**
     * @return whether the player's character is in the "Brig" or in "Detention", where what applies to the "Brig" applies
     * too (rule 9.8.2). The titles, the Crisis Card ban and the "Airlock" ask the "Brig" alone.
     */
    default boolean imprisoned(PlayerView player) {
        return locate(player.character())
                .filter(location -> location == Location.BRIG || location == Location.DETENTION).isPresent();
    }

    /**
     * @return where an effect that names the "Brig" sends the player's character (rule 9.8.2). Whom a Quorum Card finds
     * in the "Brig" is {@link #quorumBrig()}'s answer.
     */
    default Location brigFor(PlayerView player) {
        return onNewCaprica(player) ? Location.DETENTION : Location.BRIG;
    }

    /**
     * @return whose prisoners a Quorum Card names with the "Brig" ("Execute Prisoner", "Presidential Pardon"): "Detention"'s
     * while the President is on New Caprica (rule 9.8.2.1), and while Galactica is away, when nobody is elsewhere: the
     * President may be a "Stranded" Helo off the board, and another player hold the card ("Popular Influence")
     */
    default Location quorumBrig() {
        val president = president();
        return galacticaAway() || president != null && onNewCaprica(player(playerNumber(president)))
                ? Location.DETENTION : Location.BRIG;
    }

    /**
     * @return where an effect that names "Sickbay" sends the player's character (FAQ errata)
     */
    default Location sickbayFor(PlayerView player) {
        return onNewCaprica(player) ? Location.MEDICAL_CENTER : Location.SICKBAY;
    }

    /**
     * @return where an effect that names the "Resurrection Ship" sends a character: the "Medical Center" while Galactica
     * is away (rule 9.8.3), else "Hub Destroyed" once the overlay is flipped (rule 9.5.1)
     */
    default Location resurrectionLocation() {
        if (galacticaAway()) {
            return Location.MEDICAL_CENTER;
        }
        return boards().galactica().hubDestroyed() ? Location.HUB_DESTROYED : Location.RESURRECTION_SHIP;
    }

    Character president();

    DeckView<QuorumCard> presidentHand();

    /**
     * @return the Quorum Cards that stay in play: the roles with their holders, and "Accept Prophecy"
     */
    List<QuorumCardInPlay> quorumCardsInPlay();

    default boolean inPlay(QuorumCard card) {
        return quorumCardsInPlay().stream().anyMatch(inPlay -> inPlay.card() == card);
    }

    default Optional<Integer> quorumCardHolder(QuorumCard card) {
        return quorumCardsInPlay().stream()
                .filter(inPlay -> inPlay.card() == card)
                .map(QuorumCardInPlay::holderPlayerNumber)
                .filter(java.util.Objects::nonNull)
                .findFirst();
    }

    Character admiral();

    Character cag();

    /**
     * @return the location of the character, empty while it is not on the board (e.g. a "Stranded" Karl "Helo" Agathon)
     */
    Optional<Location> locate(Character character);

    Optional<Team> outcome();

    /**
     * The players who won, empty while the game goes on. A Cylon Leader wins by his Motive Cards, so it can be a player
     * of either team (rule 16.3.2).
     */
    List<Integer> winners();

    List<DestinationCard> destinations();

    /**
     * The distance the fleet has traveled (rule 12.3).
     */
    default int distanceTraveled() {
        // "Legendary Discovery" is placed next to the Kobol Objective card and counts as 1 distance
        val legendaryDiscoveries = crisisCardsInPlay().stream().filter(SkillCheckType.LEGENDARY_DISCOVERY::equals).count();
        return destinations().stream().mapToInt(DestinationCard::distance).sum() + (int) legendaryDiscoveries
                + missions().distance();
    }

    RemovedComponents removedComponents();

    MissionsView missions();

    TraumaView trauma();

    AlliesView allies();

    /**
     * The Crossroads phase (rule 15): null until it begins, and kept after it.
     */
    CrossroadsView crossroads();

    /**
     * "As soon as the Crossroads phase begins, the current player's turn is interrupted" until it ends (rule 15.1): it is
     * nobody's turn then, so nothing "during your turn", "once per turn" or "this turn" applies (choices.md). What his
     * turn holds waits for it to resume.
     */
    default boolean turnInterrupted() {
        val crossroads = crossroads();
        return crossroads != null && crossroads.step() != CrossroadsStep.OVER;
    }

    /**
     * @return whether it is the player's turn: he is the current player, and the Crossroads phase doesn't interrupt it
     */
    default boolean isTurnOf(int playerNumber) {
        return !turnInterrupted() && turn().currentPlayerNumber() == playerNumber;
    }

    /**
     * @return whether no Cylon ship launches or activates: after a "Negotiation", for the rest of the turn, which the
     * Crossroads phase interrupts, and while Galactica is away (rule 14.4.1)
     */
    default boolean cylonShipsHeld() {
        return turn().cylonShipsHeld() && !turnInterrupted() || galacticaAway();
    }

    /**
     * The player who makes the choices the rules give the current player, e.g. the order of the raiders' space areas
     * (rule 11.5): the current player, but while a Crossroads Card resolves the player who revealed it (choices.md).
     */
    default int decidingPlayerNumber() {
        val crossroads = crossroads();
        return crossroads == null ? turn().currentPlayerNumber() : crossroads.resolving().orElse(turn().currentPlayerNumber());
    }
}
