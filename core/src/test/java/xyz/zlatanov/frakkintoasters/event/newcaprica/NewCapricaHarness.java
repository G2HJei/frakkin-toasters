package xyz.zlatanov.frakkintoasters.event.newcaprica;

import lombok.val;
import xyz.zlatanov.frakkintoasters.TestHarness;
import xyz.zlatanov.frakkintoasters.engine.ProcessorRegistry;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.NewCapricaBoard;
import xyz.zlatanov.frakkintoasters.state.board.NewCapricaStep;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.exception.InvalidActionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.NEW_CAPRICA;

/**
 * A New Caprica game whose events run one by one, whatever their type. {@link #occupy()} sends Galactica away; a
 * character placed on New Caprica without it stands there as after Galactica's return.
 */
abstract class NewCapricaHarness extends TestHarness {

    protected void newGame(int players) {
        setUpGame(Game.builder(players).objective(NEW_CAPRICA).build());
        game.turn().number(5); // under way, so no Cylon Leader replaces an executed character
    }

    protected void occupy() {
        ops.newCaprica().start();
    }

    // Galactica is back in orbit (rule 14.5): new-caprica-plan.md's phase 7 brings the fact that does this in a game.
    protected void orbit() {
        occupy();
        try {
            val step = NewCapricaBoard.class.getDeclaredField("step");
            step.setAccessible(true);
            step.set(board(), NewCapricaStep.GALACTICA_IN_ORBIT);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    protected NewCapricaBoard board() {
        return game.boards().newCaprica();
    }

    protected void occupationForces(Location location, int count) {
        for (int i = 0; i < count; i++) {
            ops.newCaprica().placeOccupationForce(location);
        }
    }

    protected void seat(int playerNumber, Character character, Location location) {
        player(playerNumber).character(character);
        moveTo(location, character);
    }

    protected void reveal(int playerNumber, LoyaltyCard card) {
        player(playerNumber).loyaltyCards().addOnTop(card).reveal(card);
    }

    protected void prepare(Event event) {
        ProcessorRegistry.create(event).prepare(game, event);
    }

    protected Followup run(Event event) {
        return ProcessorRegistry.create(event).prepare(game, event).run(ops);
    }

    /**
     * Runs the event and all it queues, which asks nobody anything.
     */
    protected void play(Event event) {
        play(run(event));
    }

    protected void play(Followup followup) {
        switch (followup) {
            case Followup.None ignored -> {
            }
            case Followup.Single(var event) -> play(event);
            case Followup.AllOf(var followups) -> followups.forEach(this::play);
            case Followup.OneOf choice -> throw new AssertionError("It asks for " + choice);
        }
    }

    protected void assertRefused(Event event) {
        assertThrows(InvalidActionException.class, () -> prepare(event), event.toString());
    }

    protected void assertAt(Location location, Character character) {
        assertEquals(location, locate(character));
    }

    protected int moves() {
        return (int) journal.facts().stream().filter(PlayerFact.CharacterMoved.class::isInstance).count();
    }
}
