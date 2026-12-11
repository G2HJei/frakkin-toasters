package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section;
import xyz.zlatanov.frakkintoasters.state.RollSource;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

/**
 * A row of the {@link EffectTable}: an outcome of a card, as "CHECK WATER_SABOTAGED FAIL".
 *
 * @param outcome the result or section, {@code null} where the card has one outcome
 */
public record EffectKey(Kind kind, String card, String outcome) implements Comparable<EffectKey> {

    public enum Kind {
        // a skill check's result
        CHECK,
        // a Crisis Card's section without a skill check: the alternative of a skill check crisis, either of an event crisis
        CRISIS,
        // a section of a Super Crisis Card without a skill check
        SUPER_CRISIS,
        DESTINATION,
        // a "You Are a Cylon" card's power, used as he reveals
        REVEAL,
        // an outcome of what rolls the die, counted from 0 for the lowest results, as the roll's steps count them
        ROLL
    }

    public static EffectKey check(SkillCheckType type, SkillCheckResult result) {
        return new EffectKey(Kind.CHECK, type.name(), result.name());
    }

    public static EffectKey crisis(CrisisCard card, Section section) {
        return new EffectKey(Kind.CRISIS, card.name(), section.name());
    }

    public static EffectKey superCrisis(SuperCrisisCard card, Section section) {
        return new EffectKey(Kind.SUPER_CRISIS, card.name(), section.name());
    }

    public static EffectKey destination(DestinationCard card) {
        return new EffectKey(Kind.DESTINATION, card.name(), null);
    }

    public static EffectKey reveal(LoyaltyCard card) {
        return new EffectKey(Kind.REVEAL, card.name(), null);
    }

    public static EffectKey roll(RollSource source, int outcome) {
        return new EffectKey(Kind.ROLL, source.name(), String.valueOf(outcome));
    }

    public static EffectKey parse(String text) {
        val words = text.strip().split(" ");
        return new EffectKey(Kind.valueOf(words[0]), words[1], words.length > 2 ? words[2] : null);
    }

    @Override
    public String toString() {
        return kind + " " + card + (outcome == null ? "" : " " + outcome);
    }

    @Override
    public int compareTo(EffectKey other) {
        return toString().compareTo(other.toString());
    }
}
