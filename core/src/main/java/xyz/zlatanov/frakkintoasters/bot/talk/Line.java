package xyz.zlatanov.frakkintoasters.bot.talk;

import lombok.val;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.Collection;
import java.util.function.ToIntFunction;

/**
 * What a player tells the table in the chat, as the bots say it and understand it (agents/bots.md, "Talk"). Its wording
 * is {@link LineText}'s.
 */
public sealed interface Line {

    /**
     * The cards he means to put into the check, by {@link Bracket}.
     */
    record Pledge(int high, int mid, int low) implements Line {

        public Pledge {
            if (high < 0 || mid < 0 || low < 0 || high + mid + low == 0) {
                throw new IllegalArgumentException("A pledge names a card: " + high + ", " + mid + ", " + low);
            }
        }

        /**
         * @param cards one or more
         */
        public static Pledge of(Collection<SkillCard> cards) {
            val counts = new int[Bracket.values().length];
            cards.forEach(card -> counts[Bracket.of(card.value()).ordinal()]++);
            return new Pledge(counts[Bracket.HIGH.ordinal()], counts[Bracket.MID.ordinal()], counts[Bracket.LOW.ordinal()]);
        }

        public int cards() {
            return high + mid + low;
        }

        /**
         * How many of the cards promised aren't among these; a stronger card stands for a weaker one.
         */
        public int missing(Collection<SkillCard> cards) {
            return missing(bracket -> (int) cards.stream().filter(card -> Bracket.of(card.value()) == bracket).count());
        }

        /**
         * @param cards how many there are of each bracket
         */
        public int missing(ToIntFunction<Bracket> cards) {
            int missing = 0;
            int spare = 0;
            for (val bracket : new Bracket[]{Bracket.HIGH, Bracket.MID, Bracket.LOW}) {
                val there = spare + cards.applyAsInt(bracket);
                missing += Math.max(0, of(bracket) - there);
                spare = Math.max(0, there - of(bracket));
            }
            return missing;
        }

        public int of(Bracket bracket) {
            return switch (bracket) {
                case HIGH -> high;
                case MID -> mid;
                case LOW -> low;
            };
        }
    }

    /**
     * The cards he puts into the check, said right before he does: what he adds in the end, whatever he promised.
     */
    record Playing(Pledge cards) implements Line {
    }

    /**
     * He passes the check alone.
     *
     * @param card played before the check by somebody else, {@code null} where he needs none
     */
    record Solo(SkillCardType card) implements Line {
    }

    /**
     * He plays the card somebody asked for.
     */
    record Offer(SkillCardType card) implements Line {
    }

    /**
     * Nobody should spend cards on the check.
     */
    record Save(Reason reason) implements Line {

        public enum Reason {
            CANT_PASS,
            COSTS_LITTLE
        }
    }

    /**
     * He asks for an "Executive Order".
     *
     * @param promise what he does with it, {@code null} where he doesn't say
     */
    record OrderRequest(Promise promise) implements Line {
    }

    /**
     * @param location of {@code USE_LOCATION}, {@code null} for any other promise
     */
    record Promise(Kind kind, Location location) {

        public enum Kind {
            ESCORT,
            ATTACK,
            PLAY_CARD,
            USE_LOCATION,
            LEAVE_SICKBAY,
            // New Caprica's "Sickbay" (FAQ errata)
            LEAVE_MEDICAL_CENTER
        }

        public Promise {
            if ((kind == Kind.USE_LOCATION) != (location != null)) {
                throw new IllegalArgumentException("Only the use of a location names one: " + kind + " " + location);
            }
        }

        public Promise(Kind kind) {
            this(kind, null);
        }
    }

    /**
     * He asks for "Strategic Planning" on the roll of his next action.
     */
    record RollRequest() implements Line {
    }

    /**
     * What he says a character is.
     */
    record Claim(Character character, boolean cylon) implements Line {
    }

    /**
     * He says he is human.
     */
    record Denial() implements Line {
    }

    /**
     * What a player asks the others.
     *
     * @param card of {@code PLAY}, {@code null} for any other question
     * @param to   whom he asks by name, who then owes him an answer; {@code null} for everyone
     */
    record Question(About about, SkillCardType card, Character to) implements Line {

        public enum About {
            // whether somebody adds cards to the check, or more of them
            ADD,
            // whether the cards are better saved
            SAVE,
            SUSPECT,
            // whether somebody plays the card before the check
            PLAY
        }

        public Question {
            if ((about == About.PLAY) != (card != null)) {
                throw new IllegalArgumentException("Only the ask for a card names one: " + about + " " + card);
            }
        }

        public Question(About about, Character to) {
            this(about, null, to);
        }
    }

    /**
     * The check can be passed: the cards are not better saved.
     */
    record CanPass() implements Line {
    }

    /**
     * Whom he takes for a Cylon, a guess: what he saw is a {@link Claim}.
     *
     * @param character {@code null} for nobody
     */
    record Suspect(Character character) implements Line {
    }

    /**
     * He gives the character his "Executive Order".
     */
    record GiveOrder(Character character) implements Line {
    }

    /**
     * He doesn't do what he was asked for. Whether he can't or won't he leaves open.
     *
     * @param card of {@code PLAY}, {@code null} for any other
     */
    record Refusal(Asked asked, SkillCardType card) implements Line {

        public enum Asked {
            ADD,
            PLAY,
            ORDER
        }

        public Refusal {
            if ((asked == Asked.PLAY) != (card != null)) {
                throw new IllegalArgumentException("Only a card not played is named: " + asked + " " + card);
            }
        }

        public Refusal(Asked asked) {
            this(asked, null);
        }
    }
}
