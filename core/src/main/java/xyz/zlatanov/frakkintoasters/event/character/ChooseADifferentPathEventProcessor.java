package xyz.zlatanov.frakkintoasters.event.character;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.crisis.CrisisCardFollowups;

import java.util.stream.Stream;

import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section.BOTTOM;
import static xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section.TOP;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.CHOOSE_A_DIFFERENT_PATH;

public class ChooseADifferentPathEventProcessor extends EventProcessor<ChooseADifferentPathEvent> {

    @Override
    protected boolean isValid() {
        val cards = game.turn().crisisCards();
        return CharacterAbilities.canUseMiracle(game, player, CHOOSE_A_DIFFERENT_PATH)
                && !cards.isEmpty()
                && cards.getLast() == event.card();
    }

    // "Moral Compass" may change the different path to either section of the card (FAQ); not the other way round, as
    // a section "Moral Compass" chose resolves at once.
    @Override
    public Followup process() {
        ops.player(player.number()).useAbility(CHOOSE_A_DIFFERENT_PATH);
        val card = event.card();
        val changes = Stream.of(TOP, BOTTOM)
                .flatMap(section -> MoralCompassEventProcessor.changer(game, player.number(), card, section).stream()
                        .map(helo -> new MoralCompassEvent(helo, card, section)))
                .toList();
        if (changes.isEmpty()) {
            return new CrisisCardFollowups(game).differentPath();
        }
        return one(Stream.concat(changes.stream(), Stream.of(new ResolveDifferentPathEvent(card))).toArray(Event[]::new));
    }
}
