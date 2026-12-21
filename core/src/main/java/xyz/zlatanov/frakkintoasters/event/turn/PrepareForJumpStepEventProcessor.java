package xyz.zlatanov.frakkintoasters.event.turn;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.board.IncreaseJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.OfferEvacuationEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawMutinyCardEvent;

import java.util.ArrayList;
import java.util.Optional;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.state.GameStep.PREPARE_FOR_JUMP;

public class PrepareForJumpStepEventProcessor extends EventProcessor<PrepareForJumpStepEvent> {

    @Override
    public Followup process() {
        if (game.turn().endedEarly() || game.turn().prepareForJumpSkipped()) {
            return NONE;
        }
        // Not skipped on a revealed Cylon's turn: a Crisis Card chosen at "Caprica" counts too (rule 6.1.3.4).
        val followups = new ArrayList<Event>();
        val current = game.currentPlayer();
        // In orbit around New Caprica the jump icons aren't used, and the evacuation icons are (rules 8.7.2, 14.5.2).
        val inOrbit = game.galacticaInOrbit();
        // The "Engine Room"'s card is treated "as if it had" the icon: one with it printed still has one. A card "Secret
        // Destiny" discarded left the turn and took the icon with it.
        val engineRoomCard = game.turn().jumpIconGiven();
        game.turn().crisisCards().stream()
                .filter(card -> !inOrbit && (card.prepareForJump() || engineRoomCard.equals(Optional.of(card))))
                .forEach(card -> followups.add(new IncreaseJumpPreparationEvent())); // one space per icon (rule 8.7)
        val jumpIcons = !followups.isEmpty();
        game.turn().crisisCards().stream()
                .filter(card -> inOrbit && card.evacuation())
                .forEach(card -> followups.add(new OfferEvacuationEvent(current.number())));
        if (followups.isEmpty()) {
            // With the Kobol and the Earth objective the step has nothing else to do, so it only happens for an icon
            // (rule 8.1).
            return NONE;
        }
        ops.changeStep(PREPARE_FOR_JUMP);
        if (jumpIcons && current.isMutineer()) {
            followups.add(new DrawMutinyCardEvent(current.number())); // once, for one or more icons (rule 8.7.1)
        }
        return all(followups.toArray(Event[]::new));
    }
}
