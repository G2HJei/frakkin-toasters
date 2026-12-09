package xyz.zlatanov.frakkintoasters.engine.pass;

import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;

import java.util.List;
import java.util.stream.Stream;

/**
 * An input that offers only what a toggle can skip: the answer or option that passes, and what it passes on.
 */
public sealed interface PassOffer {

    List<Offer> offers();

    record AnswerPass(Event answer, List<Offer> offers) implements PassOffer {

        public AnswerPass {
            offers = List.copyOf(offers);
        }
    }

    // chosen as it is: not an option whose decision the player would answer at once
    record OptionPass(Followup option, List<Offer> offers) implements PassOffer {

        public OptionPass {
            offers = List.copyOf(offers);
        }
    }

    /**
     * A card or ability the input offers.
     *
     * @param contexts its narrower toggles that apply now, the most specific first
     */
    record Offer(String toggle, List<String> contexts) {

        public Offer {
            contexts = List.copyOf(contexts);
        }

        // the toggles that can skip it, the most specific first
        public List<String> toggles() {
            return Stream.concat(contexts.stream(), Stream.of(toggle)).toList();
        }
    }
}
