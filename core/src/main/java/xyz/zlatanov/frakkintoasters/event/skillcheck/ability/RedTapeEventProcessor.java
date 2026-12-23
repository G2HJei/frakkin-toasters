package xyz.zlatanov.frakkintoasters.event.skillcheck.ability;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import java.util.Collection;
import java.util.stream.Stream;

public class RedTapeEventProcessor extends EventProcessor<RedTapeEvent> {

    // "Red Tape only checks the printed values of the cards", so not those "Establish Network" doubled (Tim Uren in the
    // BoardGameGeek FAQ).
    @Override
    public Followup process() {
        val skillCheck = game.activeSkillCheck();
        val cardsToDiscard = Stream.of(
                        skillCheck.matchingPile().cards(),
                        skillCheck.nonMatchingPile().cards())
                .flatMap(Collection::stream)
                .filter(c -> c.value() > 4)
                .toList();
        ops.skillCheck().discard(cardsToDiscard);
        return Followup.NONE;
    }
}
