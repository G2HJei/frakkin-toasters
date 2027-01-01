package xyz.zlatanov.frakkintoasters.event.turn;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.deck.CreateDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.CreateLoyaltyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextAdmiralEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextCagEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextPresidentEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.BanCharacterEventProcessor;
import xyz.zlatanov.frakkintoasters.event.player.OpenBansEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;

import java.util.ArrayList;
import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;

public class StartGameEventProcessor extends EventProcessor<StartGameEvent> {

    // Rule A3.1. The game boards (A3.3) are set up when the game is built.
    @Override
    public Followup process() {
        ops.startGame(); // shuffles the decks (A3.5)
        ops.galactica().setUp(); // ships (A3.4)
        ops.galactica().setStartingResources(game.options().resources());
        switch (game.objective()) {
            case KOBOL -> {
            }
            case EARTH -> ops.setUpEarth(); // A3.6.3
            case IONIAN_NEBULA -> ops.setUpIonianNebula(); // A3.6.2
            case NEW_CAPRICA -> ops.setUpNewCaprica(); // A3.6.1
        }
        val firstPlayer = ops.chooseFirstPlayer(); // A3.7.1
        val steps = new ArrayList<Followup>();
        steps.add(single(new CreateDestinyDeckEvent())); // A3.5.1
        val bansEach = BanCharacterEventProcessor.bansEach(game);
        if (bansEach > 0) {
            steps.add(single(new OpenBansEvent(bansEach))); // before anyone chooses
        }
        steps.addAll(List.of(
                selectCharacters(firstPlayer),
                all(new DetermineNextPresidentEvent(), new DetermineNextAdmiralEvent(), new DetermineNextCagEvent()), // A3.7.3
                single(new CreateLoyaltyDeckEvent()), // A3.8
                single(new ReceiveStartingSkillsEvent()))); // A3.9
        if (game.objective() == ObjectiveCard.IONIAN_NEBULA) {
            steps.add(single(new SetUpTraumaAndAlliesEvent())); // A3.10
        }
        steps.add(single(new StartTurnEvent()));
        return allOf(steps.toArray(Followup[]::new));
    }

    // Clockwise from the first player (rule A3.7.2).
    private Followup selectCharacters(int firstPlayer) {
        return all(playersFrom(game, firstPlayer).stream()
                .map(player -> new PlayerDecisionEvent<>(player.number(), SelectCharacterEvent.class))
                .toArray(Event[]::new));
    }
}
