package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMemory.Heard;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckOdds;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckOdds.Odds;
import xyz.zlatanov.frakkintoasters.bot.talk.Line;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Offer;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Question;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Question.About;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * A card asked for before a check that nobody passes alone (agents/bots.md, "Talk"). Only who asks knows what the card
 * does for his own hand, so his ask counts for whoever holds it.
 */
final class CardAsk {

    // the cards whose use the asker's hand decides
    private static final List<SkillCardType> CARDS = List.of(SkillCardType.GUTS_AND_INITIATIVE, SkillCardType.JURY_RIGGED,
            SkillCardType.SCIENTIFIC_RESEARCH);

    private CardAsk() {
    }

    private record Wanted(SkillCardType card, double gain) {
    }

    /**
     * The card that lifts the check the most with what the seat means to put in, where one lifts it enough, somebody it
     * trusts may hold it and the seat doesn't. One ask a check, whoever's.
     */
    static Optional<Line> of(Situation situation, Outcomes outcomes) {
        val check = situation.memory().check();
        val odds = outcomes.odds();
        if (odds.isEmpty() || !check.cardsAskedFor().isEmpty() || check.saved(outcomes::believes)
                || check.solos().stream().anyMatch(said -> outcomes.believes(said.player()))) {
            return Optional.empty();
        }
        val talk = situation.tuning().talk();
        val results = outcomes.results(situation.projection().skillCheck().type(), SoloPlan.hit(situation));
        val plan = SkillCheckPolicy.plan(situation, outcomes);
        val without = Outcomes.expected(odds.get().odds(plan), results);
        return CARDS.stream()
                .filter(card -> !situation.holds(card) && outcomes.playedByTrusted(card, 1) >= talk.held())
                .map(card -> new Wanted(card, Outcomes.expected(with(card, situation, odds.get(), plan), results) - without))
                .filter(wanted -> wanted.gain() >= talk.cards().ask())
                .max(Comparator.comparingDouble(Wanted::gain))
                .map(wanted -> new Question(About.PLAY, wanted.card(), null));
    }

    private static Odds with(SkillCardType card, Situation situation, CheckOdds odds, List<SkillCard> plan) {
        return switch (card) {
            case GUTS_AND_INITIATIVE -> odds.withoutDestiny().odds(plan);
            case JURY_RIGGED -> odds.odds(plan, SoloPlan.JURY_RIGGED_REDUCTION);
            // his cards of the color go in too then
            case SCIENTIFIC_RESEARCH -> odds.colors().contains(SkillCardColor.ENGINEERING) ? odds.odds(plan)
                    : odds.counting(SkillCardColor.ENGINEERING).odds(Stream.concat(plan.stream(),
                            situation.me().skillCards().cards().stream()
                                    .filter(held -> held.type().color() == SkillCardColor.ENGINEERING && !plan.contains(held))
                                    .sorted(Comparator.comparingInt((SkillCard held) -> -held.value()))
                                    .limit(1)).toList());
            default -> odds.odds(plan);
        };
    }

    /**
     * That the seat plays the card somebody asked for, everyone or the seat by name.
     */
    static Optional<Line> offer(Situation situation, Outcomes outcomes) {
        return situation.memory().check().cardsAskedFor().stream()
                .flatMap(asked -> offer(situation, outcomes, asked).stream())
                .findFirst();
    }

    static Optional<Line> offer(Situation situation, Outcomes outcomes, Heard asked) {
        val check = situation.memory().check();
        val question = (Question) asked.line();
        val card = question.card();
        if (situation.playing() != Side.HUMAN || asked.player() == situation.seat() || !situation.memory().asks(question)
                || !situation.holds(card) || !outcomes.believes(asked.player())
                || check.lines().stream().filter(heard -> outcomes.believes(heard.player())).map(Heard::line)
                .anyMatch(line -> line instanceof Offer(var offered) && (offered == card
                        // one Reckless card stays in a check (rule 10.4.4)
                        || offered.recklessOrRestoreOrder() && card.recklessOrRestoreOrder()))) {
            return Optional.empty();
        }
        val trust = 1 - 2 * outcomes.cylon(asked.player());
        return SkillCheckPolicy.net(situation, outcomes, cheapest(situation, card))
                + situation.tuning().talk().cards().asked() * trust > 0 ? Optional.of(new Offer(card)) : Optional.empty();
    }

    /**
     * The card the seat said it plays because somebody asked for it, as long as it holds it.
     */
    static Optional<SkillCardType> promised(Situation situation) {
        val check = situation.memory().check();
        return check == null || situation.playing() != Side.HUMAN ? Optional.empty() : check.cardsAskedFor().stream()
                .map(asked -> ((Question) asked.line()).card())
                .filter(card -> situation.holds(card) && check.offers(card).contains(situation.seat()))
                .findFirst();
    }

    private static SkillCard cheapest(Situation situation, SkillCardType type) {
        return situation.me().skillCards().cards().stream().filter(card -> card.type() == type)
                .min(Comparator.comparingInt(SkillCard::value)).orElseThrow();
    }
}
