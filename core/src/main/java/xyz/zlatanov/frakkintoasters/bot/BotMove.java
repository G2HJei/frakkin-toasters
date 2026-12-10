package xyz.zlatanov.frakkintoasters.bot;

import xyz.zlatanov.frakkintoasters.event.Event;

/**
 * What a bot does at a pause, each one of the answers its projection lists.
 */
public sealed interface BotMove {

    /**
     * An answer to the decision the seat is asked.
     */
    record Submit(Event event) implements BotMove {
    }

    /**
     * @param then the answer to the decision the option asks at once, which the bot means to give when it is asked
     *             ({@code null} for an option without one): the table's intent
     */
    record Choose(int option, Event then) implements BotMove {
    }

    /**
     * Something the seat may do at any pause without being asked ({@code AnytimeEvent}).
     */
    record Anytime(Event event) implements BotMove {
    }

    /**
     * Nothing to answer: the seat isn't asked.
     */
    record Wait() implements BotMove {
    }
}
