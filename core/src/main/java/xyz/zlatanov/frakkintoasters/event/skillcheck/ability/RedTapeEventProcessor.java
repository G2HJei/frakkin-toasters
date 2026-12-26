package xyz.zlatanov.frakkintoasters.event.skillcheck.ability;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.Collection;
import java.util.stream.Stream;

public class RedTapeEventProcessor extends EventProcessor<RedTapeEvent> {

    @Override
    public Followup process() {
        val skillCheck = game.activeSkillCheck();
        val cardsToDiscard = Stream.of(
                        skillCheck.matchingPile().cards(),
                        skillCheck.nonMatchingPile().cards())
                .flatMap(Collection::stream)
                .filter(RedTapeEventProcessor::discards)
                .toList();
        ops.skillCheck().discard(cardsToDiscard);
        return Followup.NONE;
    }

    // "Red Tape only checks the printed values of the cards", so not those "Establish Network" doubled (Tim Uren in the
    // BoardGameGeek FAQ).
    public static boolean discards(SkillCard card) {
        return card.value() > 4;
    }
}
