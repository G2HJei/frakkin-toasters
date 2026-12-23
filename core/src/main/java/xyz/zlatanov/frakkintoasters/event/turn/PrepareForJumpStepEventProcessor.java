package xyz.zlatanov.frakkintoasters.event.turn;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.board.IncreaseJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.OfferEvacuationEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawMutinyCardEvent;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.ArrayList;
import java.util.List;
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
        val current = game.currentPlayer();
        val followups = new ArrayList<Event>(jumpIcons(game, game.turn().crisisCards()));
        val jumpIcons = !followups.isEmpty();
        followups.addAll(evacuationIcons(game, game.turn().crisisCards()));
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

    /**
     * @return what the icons of the cards do, one after the other
     */
    public static List<Event> icons(GameView game, List<CrisisCard> cards) {
        val icons = new ArrayList<Event>(jumpIcons(game, cards));
        icons.addAll(evacuationIcons(game, cards));
        return icons;
    }

    // One space per icon (rule 8.7). In orbit around New Caprica the jump icons aren't used, and the evacuation icons are
    // (rules 8.7.2, 14.5.2).
    private static List<Event> jumpIcons(GameView game, List<CrisisCard> cards) {
        // The "Engine Room"'s card is treated "as if it had" the icon: one with it printed still has one. A card "Secret
        // Destiny" discarded left the turn and took the icon with it.
        val engineRoomCard = game.turn().jumpIconGiven();
        return cards.stream()
                .filter(card -> !game.galacticaInOrbit() && (card.prepareForJump() || engineRoomCard.equals(Optional.of(card))))
                .<Event>map(card -> new IncreaseJumpPreparationEvent())
                .toList();
    }

    private static List<Event> evacuationIcons(GameView game, List<CrisisCard> cards) {
        return cards.stream()
                .filter(card -> game.galacticaInOrbit() && card.evacuation())
                .<Event>map(card -> new OfferEvacuationEvent(game.currentPlayer().number()))
                .toList();
    }
}
