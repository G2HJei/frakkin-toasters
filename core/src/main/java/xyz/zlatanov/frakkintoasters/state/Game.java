package xyz.zlatanov.frakkintoasters.state;

import lombok.*;
import lombok.experimental.Accessors;
import xyz.zlatanov.frakkintoasters.state.board.BoardsHolder;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCardInPlay;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.deck.Deck;
import xyz.zlatanov.frakkintoasters.state.deck.DecksHolder;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.ship.CylonShips;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheck;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;
import xyz.zlatanov.frakkintoasters.state.ally.Allies;
import xyz.zlatanov.frakkintoasters.state.crossroads.Crossroads;
import xyz.zlatanov.frakkintoasters.state.trauma.Trauma;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.*;
import java.util.stream.Collectors;

import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.KOBOL;

@Builder
@Getter
//todo replace getters/setters with explicit methods for View interface usage to ensure no modification is possible
@Accessors(fluent = true)
public class Game implements GameView {
    // todo separate counters in own classes?
    @Builder.Default
    private ObjectiveCard        objective         = KOBOL;
    @Builder.Default
    private GameOptions          options           = GameOptions.DEFAULT;
    @Builder.Default
    @Getter(AccessLevel.NONE)
    private List<Character>      playerBans        = new ArrayList<>();
    @Builder.Default
    @Getter(AccessLevel.NONE)
    private Map<Integer, List<Character>> banPicks = new TreeMap<>();
    @Builder.Default
    private Map<Integer, Player> players           = Map.of(1, new Player(1), 2, new Player(2), 3, new Player(3));
    @Builder.Default
    private Turn                 turn              = new Turn();
    @Builder.Default
    private Randomness           randomness        = new Randomness();
    @Builder.Default
    private Die                  die               = new Die(); // own Randomness: a builder default can't see the other fields, so seed both for a deterministic game
    @Builder.Default
    private BoardsHolder         boards            = new BoardsHolder();
    @Builder.Default
    private DecksHolder          decks             = DecksHolder.builder().build();
    private SkillCheck           activeSkillCheck;
    @Builder.Default
    private CylonShips           cylonShips        = CylonShips.builder().build();
    @Builder.Default
    private int                  nukes             = 2;
    private boolean              moraleLostToExecution;
    @Builder.Default
    @Getter(AccessLevel.NONE)
    private List<SkillCheckType> crisisCardsInPlay = new ArrayList<>();
    @Setter(onMethod_ = @Mutates)
    private Character            president;
    @Builder.Default
    private Deck<QuorumCard>     presidentHand     = new Deck<>(false);
    @Builder.Default
    @Getter(AccessLevel.NONE)
    private List<QuorumCardInPlay> quorumCardsInPlay = new ArrayList<>();
    @Setter(onMethod_ = @Mutates)
    private Character            admiral;
    @Setter(onMethod_ = @Mutates)
    private Character            cag;
    @Builder.Default
    private RemovedComponents    removedComponents = new RemovedComponents();
    @Builder.Default
    private Missions             missions          = new Missions();
    @Builder.Default
    private Trauma               trauma            = new Trauma();
    @Builder.Default
    private Allies               allies            = new Allies();
    @Setter(onMethod_ = @Mutates)
    private Crossroads           crossroads; // from the start of the Crossroads phase
    @Getter(AccessLevel.NONE)
    @Builder.Default
    private List<DestinationCard> destinations     = new ArrayList<>(); // the cards next to the Objective Card
    @Getter(AccessLevel.NONE)
    private Team                 winner;
    @Getter(AccessLevel.NONE)
    @Builder.Default
    private List<Integer>        winners           = List.of();


    public static GameBuilder builder() {
        return builder(3);
    }

    public static GameBuilder builder(int numberOfPlayers) {
        val playersMap = new TreeMap<Integer, Player>();
        for (int i = 1; i <= numberOfPlayers; i++) {
            playersMap.put(i, new Player(i));
        }
        return new GameBuilder()
                .players(playersMap);
    }

    @Override
    public List<Player> players() {
        return players.values().stream().filter(player -> !player.eliminated()).collect(Collectors.toCollection(ArrayList::new));
    }

    @Override
    public List<Player> allPlayers() {
        return new ArrayList<>(players.values());
    }

    @Override
    public Player player(int playerNumber) {
        return players.get(playerNumber);
    }

    @Override
    public Player currentPlayer() {
        return player(turn.currentPlayerNumber());
    }

    @Override
    public Player actingPlayer() {
        return player(turn.actingPlayerNumber());
    }

    @Override
    public int playerNumber(Character character) {
        return players.entrySet().stream()
                .filter(e -> e.getValue().character() == character)
                .mapToInt(Map.Entry::getKey)
                .findFirst()
                .orElseThrow(FrakCallTheAdmiralException::new);
    }

    @Override
    public Optional<Location> locate(Character character) {
        val locations = boards.all().stream()
                .map(board -> board.locate(character))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .toList();
        assert locations.size() <= 1;
        return locations.stream().findFirst();
    }

    @Override
    public Optional<Team> outcome() {
        return Optional.ofNullable(winner);
    }

    @Override
    public List<SkillCheckType> crisisCardsInPlay() {
        return List.copyOf(crisisCardsInPlay);
    }

    @Mutates
    public void keepInPlay(SkillCheckType type) {
        crisisCardsInPlay.add(type);
    }

    @Mutates
    public void discardNuke() {
        assert nukes > 0;
        nukes--;
    }

    @Mutates
    public void gainNuke() {
        nukes++;
    }

    @Override
    public List<QuorumCardInPlay> quorumCardsInPlay() {
        return List.copyOf(quorumCardsInPlay);
    }

    @Mutates
    public void putInPlay(QuorumCardInPlay card) {
        quorumCardsInPlay.add(card);
    }

    @Mutates
    public void removeFromPlay(QuorumCard card) {
        assert quorumCardsInPlay.stream().anyMatch(inPlay -> inPlay.card() == card);
        quorumCardsInPlay.removeIf(inPlay -> inPlay.card() == card);
    }

    @Mutates
    public void loseMoraleToExecution() {
        moraleLostToExecution = true;
    }

    @Override
    public List<DestinationCard> destinations() {
        return List.copyOf(destinations);
    }

    @Override
    public List<Integer> winners() {
        return List.copyOf(winners);
    }

    @Override
    public List<Character> playerBans() {
        return List.copyOf(playerBans);
    }

    // Several players may have banned the same one.
    @Mutates
    public void ban(Character character) {
        if (!playerBans.contains(character)) {
            playerBans.add(character);
        }
    }

    @Override
    public List<Character> banPicks(int playerNumber) {
        return List.copyOf(banPicks.getOrDefault(playerNumber, List.of()));
    }

    @Mutates
    public void pickBan(int playerNumber, Character character) {
        banPicks.computeIfAbsent(playerNumber, number -> new ArrayList<>()).add(character);
    }

    @Mutates
    public void reachDestination(DestinationCard card) {
        destinations.add(card);
    }

    @Mutates
    public void end(Team winner, List<Integer> winners) {
        assert this.winner == null;
        this.winner = winner;
        this.winners = List.copyOf(winners);
    }

    @Mutates
    public SkillCheck startSkillCheck(SkillCheckType type) {
        activeSkillCheck = new SkillCheck(type);
        return activeSkillCheck;
    }

    @Mutates
    public void endSkillCheck() {
        assert activeSkillCheck != null;
        activeSkillCheck = null;
    }
}