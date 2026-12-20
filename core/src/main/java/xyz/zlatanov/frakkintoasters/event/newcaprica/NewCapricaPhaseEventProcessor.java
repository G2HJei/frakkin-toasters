package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.officials.BrigTitles;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.ship.AssaultRaptor;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;

import static xyz.zlatanov.frakkintoasters.state.board.Location.OCCUPATION_AUTHORITY;
import static xyz.zlatanov.frakkintoasters.state.board.Location.RESISTANCE_HQ;

/**
 * Rule 14.2's steps in order. Step 2 changes nothing: the centurions on the Boarding Party track and the ships in space
 * lie still until Galactica returns (choices.md). Step 6, the New Caprica Crisis deck in place of the Crisis deck, comes
 * with new-caprica-plan.md's phase 6.
 */
public class NewCapricaPhaseEventProcessor extends EventProcessor<NewCapricaPhaseEvent> {

    @Override
    protected boolean isValid() {
        return game.objective() == ObjectiveCard.NEW_CAPRICA && !game.boards().newCaprica().inPlay(); // once (choices.md)
    }

    @Override
    public Followup process() {
        // steps 1 and 3: the board in play, Galactica away and Colonial One destroyed
        ops.newCaprica().start();
        // step 3: every human player, from wherever he is, the "Brig" and "Sickbay" too; a pilot's ship goes back to the
        // Reserves
        sendPlayers(true, RESISTANCE_HQ);
        game.boards().galactica().shipsInSpace().keySet().stream()
                .filter(AssaultRaptor.class::isInstance)
                .map(Ship::id)
                .forEach(id -> ops.ship(id).returnToReserves());
        // step 4
        sendPlayers(false, OCCUPATION_AUTHORITY);
        // step 5
        ops.newCaprica().lockCivilianShips();
        // step 7, in place of a jump's reset
        ops.galactica().resetJumpPreparation();
        // the whole "Brig" left at once, so its titles stand: their holders were the highest in line of all humans,
        // every one of whom was in it (choices.md)
        return BrigTitles.afterLeaving(game);
    }

    // A "Stranded" Karl "Helo" Agathon stays off the board (choices.md).
    private void sendPlayers(boolean humans, Location location) {
        game.players().stream()
                .filter(player -> player.character() != null && player.isHuman() == humans)
                .filter(player -> game.locate(player.character()).isPresent())
                .forEach(player -> ops.player(player.number()).sendTo(location));
    }
}
