package xyz.zlatanov.frakkintoasters;

import xyz.zlatanov.frakkintoasters.state.RollFor;
import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import xyz.zlatanov.frakkintoasters.engine.journal.FactRecorder;
import xyz.zlatanov.frakkintoasters.engine.journal.Journal;
import xyz.zlatanov.frakkintoasters.fake.FakeDeck;
import xyz.zlatanov.frakkintoasters.fake.FakeDie;
import xyz.zlatanov.frakkintoasters.operation.GameOps;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.Player;
import xyz.zlatanov.frakkintoasters.state.board.*;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard;
import xyz.zlatanov.frakkintoasters.state.damage.BasestarDamage;
import xyz.zlatanov.frakkintoasters.state.damage.GalacticaDamage;
import xyz.zlatanov.frakkintoasters.state.damage.PegasusDamage;
import xyz.zlatanov.frakkintoasters.state.deck.Deck;
import xyz.zlatanov.frakkintoasters.state.deck.DecksHolder;
import xyz.zlatanov.frakkintoasters.state.ship.*;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.state.board.LocationsArea.CYLON_FLEET_SPACE;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_SEND_TO_BRIG;

/**
 * Replaces the decks and the die of the game with fakes ({@link FakeDeck}, {@link FakeDie}), so a test controls every
 * draw and roll.
 */
public abstract class TestHarness {

    protected Game game;

    protected Journal journal;

    protected FactRecorder recorder;

    protected GameOps ops;

    protected GalacticaBoard  galacticaBoard;
    protected PegasusBoard    pegasusBoard;
    protected CylonFleetBoard cylonFleetBoard;
    protected CylonShips      cylonShips;

    protected Deck<QuorumCard>          presidentHand;
    protected FakeDie                   die;
    protected FakeDeck<CivilianShip>    civilianShips;
    protected FakeDeck<GalacticaDamage> galacticaDamage;
    protected FakeDeck<PegasusDamage>   pegasusDamage;
    protected FakeDeck<BasestarDamage>  basestarDamageDeck;
    protected FakeDeck<DestinationCard> destinationDeck;
    protected FakeDeck<SkillCard>       politicsDeck;
    protected FakeDeck<SkillCard>       leadershipDeck;
    protected FakeDeck<SkillCard>       tacticsDeck;
    protected FakeDeck<SkillCard>       pilotingDeck;
    protected FakeDeck<SkillCard>       engineeringDeck;
    protected FakeDeck<SkillCard>       treacheryDeck;
    protected FakeDeck<SkillCard>       destinyDeck;
    protected FakeDeck<QuorumCard>      quorumDeck;
    protected FakeDeck<CrisisCard>      crisisDeck;
    protected FakeDeck<SuperCrisisCard> superCrisisDeck;
    protected FakeDeck<LoyaltyCard>     loyaltyDeck;
    protected FakeDeck<LoyaltyCard>     loyaltyNotCylonDeck;
    protected FakeDeck<MutinyCard>      mutinyDeck;

    @BeforeEach
    protected void setUpGame() {
        setUpGame(Game.builder().build());
    }

    protected void setUpGame(int playerCount) {
        setUpGame(Game.builder(playerCount).build());
    }

    protected void setUpGame(Game template) {
        this.galacticaBoard = template.boards().galactica();
        this.pegasusBoard = template.boards().pegasus();
        this.cylonFleetBoard = template.boards().cylonFleet();
        this.cylonShips = template.cylonShips();
        this.presidentHand = template.presidentHand();

        this.die = new FakeDie();
        this.civilianShips = new FakeDeck<>(template.decks().civilianShips());
        this.galacticaDamage = new FakeDeck<>(template.decks().galacticaDamage());
        this.pegasusDamage = new FakeDeck<>(template.decks().pegasusDamage());
        this.basestarDamageDeck = new FakeDeck<>(template.decks().basestarDamage());
        this.destinationDeck = new FakeDeck<>(template.decks().destination());
        this.politicsDeck = new FakeDeck<>(template.decks().politics());
        this.leadershipDeck = new FakeDeck<>(template.decks().leadership());
        this.tacticsDeck = new FakeDeck<>(template.decks().tactics());
        this.pilotingDeck = new FakeDeck<>(template.decks().piloting());
        this.engineeringDeck = new FakeDeck<>(template.decks().engineering());
        this.treacheryDeck = new FakeDeck<>(template.decks().treachery());
        this.destinyDeck = new FakeDeck<>(template.decks().destiny());
        this.quorumDeck = new FakeDeck<>(template.decks().quorum());
        this.crisisDeck = new FakeDeck<>(template.decks().crisis());
        this.superCrisisDeck = new FakeDeck<>(template.decks().superCrisis());
        this.loyaltyDeck = new FakeDeck<>(template.decks().loyalty());
        this.loyaltyNotCylonDeck = new FakeDeck<>(template.decks().loyaltyNotCylon());
        this.mutinyDeck = new FakeDeck<>(template.decks().mutiny());

        this.game = Game.builder(template.players().size())
                .randomness(template.randomness())
                .turn(template.turn())
                .objective(template.objective())
                .options(template.options())
                .boards(template.boards())
                .cylonShips(template.cylonShips())
                .nukes(template.nukes())
                .president(template.president())
                .presidentHand(template.presidentHand())
                .admiral(template.admiral())
                .cag(template.cag())
                .die(die)
                .decks(DecksHolder.builder()
                        .civilianShips(civilianShips)
                        .galacticaDamage(galacticaDamage)
                        .pegasusDamage(pegasusDamage)
                        .basestarDamage(basestarDamageDeck)
                        .destination(destinationDeck)
                        .politics(politicsDeck)
                        .leadership(leadershipDeck)
                        .tactics(tacticsDeck)
                        .piloting(pilotingDeck)
                        .engineering(engineeringDeck)
                        .treachery(treacheryDeck)
                        .destiny(destinyDeck)
                        .quorum(quorumDeck)
                        .crisis(crisisDeck)
                        .superCrisis(superCrisisDeck)
                        .loyalty(loyaltyDeck)
                        .loyaltyNotCylon(loyaltyNotCylonDeck)
                        .mutiny(mutinyDeck)
                        .build())
                .build();
        this.journal = new Journal();
        this.recorder = new FactRecorder(game, journal);
        this.ops = new GameOps(game, recorder);
    }

    protected void nextRoll(int result) {
        die.nextRoll(result);
    }

    // The die as a result event finds it: the window before the roll started it, and RollDieEvent rolled it.
    protected void rolled(int value) {
        ops.startDieRoll(RollFor.OTHER, 1);
        nextRoll(value);
        ops.rollDie();
    }

    protected void moveTo(Location location, Character character) {
        ops.player(character).moveTo(location);
    }

    protected Location locate(Character character) {
        return game.locate(character).orElseThrow();
    }

    protected Location locate(Ship ship) {
        return galacticaBoard.locate(ship);
    }

    protected Player player(int playerNumber) {
        return game.player(playerNumber);
    }

    protected void assertSkillCards(int playerNumber, SkillCard... expected) {
        assertEquals(Set.of(expected), new HashSet<>(player(playerNumber).skillCards().cards()));
    }

    protected void assertNoSkillCards(int playerNumber) {
        assertEquals(0, player(playerNumber).skillCards().size());
    }

    protected void revealCylon() {
        player(1).loyaltyCards()
                .addOnTop(CYLON_SEND_TO_BRIG)
                .reveal(CYLON_SEND_TO_BRIG);
    }

    protected Basestar basestar() {
        return cylonShips.basestar().orElseThrow();
    }

    protected Raider raider() {
        return cylonShips.raider().orElseThrow();
    }

    protected HeavyRaider heavyRaider() {
        return cylonShips.heavyRaider().orElseThrow();
    }

    protected Centurion centurion() {
        return cylonShips.centurion().orElseThrow();
    }

    protected Viper viper() {
        return galacticaBoard.removeFromReserves(Viper.class).orElseThrow();
    }

    protected AssaultRaptor assaultRaptor() {
        return galacticaBoard.removeFromReserves(AssaultRaptor.class).orElseThrow();
    }

    protected CivilianShip civilianShip() {
        return civilianShips.draw();
    }

    protected CivilianShip civilianShipAt(Location location) {
        val civ = civilianShip();
        place(location, civ);
        return civ;
    }

    protected void place(Location location, Ship... ships) {
        val board = getSpaceLocationsBoard(location);
        for (val ship : ships) {
            board.place(location, ship);
        }
    }

    protected Basestar basestarAt(Location location) {
        val basestar = basestar();
        place(location, basestar);
        return basestar;
    }

    protected Raider raiderAt(Location location) {
        val raider = raider();
        place(location, raider);
        return raider;
    }

    protected HeavyRaider heavyRaiderAt(Location location) {
        val heavyRaider = heavyRaider();
        place(location, heavyRaider);
        return heavyRaider;
    }

    protected Viper viperAt(Location location) {
        val viper = viper();
        place(location, viper);
        return viper;
    }

    protected ViperMarkVII viperMarkVIIAt(Location location) {
        val viper = galacticaBoard.removeFromDamagedShips(ViperMarkVII.class).orElseThrow();
        place(location, viper);
        return viper;
    }

    protected AssaultRaptor assaultRaptorAt(Location location) {
        val assaultRaptor = assaultRaptor();
        place(location, assaultRaptor);
        return assaultRaptor;
    }

    protected void assertNoShips(Location location) {
        assertShipCount(location, 0);
    }

    protected void assertShipCount(Location location, int expected) {
        assertEquals(expected, getSpaceLocationsBoard(location).shipsIn(location).size());
    }

    protected <T extends Ship> void assertShipCount(Location location, Class<T> shipClass, int expected) {
        assertEquals(expected, getSpaceLocationsBoard(location).shipsIn(location, shipClass).size());
    }

    private SpaceLocationsBoard getSpaceLocationsBoard(Location location) {
        return CYLON_FLEET_SPACE.locations().contains(location)
                ? cylonFleetBoard
                : galacticaBoard;
    }

    protected Character admiral() {
        return game.admiral();
    }

    protected Character cag() {
        return game.cag();
    }

    protected Character president() {
        return game.president();
    }

    protected void admiral(Character admiral) {
        game.admiral(admiral);
    }

    protected void cag(Character cag) {
        game.cag(cag);
    }

    protected void president(Character president) {
        game.president(president);
    }

}
