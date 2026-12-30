package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMemory.Heard;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.Deal;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Offer;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.List;
import java.util.Optional;

/**
 * The card before the check with which the seat helps who passes it alone (agents/bots.md, "Talk"): the one he asked
 * for; where he asked for none, the most helpful the seat holds; and where nobody has the one he asked for, another that
 * is enough for him.
 *
 * @param said whether the seat says that it plays the card: the others then keep theirs
 */
record SoloHelp(SkillCardType card, boolean said) {

    private static final List<SkillCardType> HELP = List.of(SkillCardType.GUTS_AND_INITIATIVE, SkillCardType.JURY_RIGGED,
            SkillCardType.SUPPORT_THE_PEOPLE, SkillCardType.SCIENTIFIC_RESEARCH);
    private static final List<SkillCardType> INSTEAD = List.of(SkillCardType.GUTS_AND_INITIATIVE, SkillCardType.JURY_RIGGED);
    // "Support the People": 2 cards to each human with 4 or less in hand
    private static final int                 SUPPORT_HAND = 4;
    // who passes a check alone has more than he needs, by half a card on average
    private static final int                 TO_SPARE     = 1;

    static Optional<SoloHelp> of(Situation situation, Outcomes outcomes, Deal deal) {
        val check = situation.memory().check();
        val promised = HELP.stream()
                .filter(card -> check.offers(card).contains(situation.seat()) && situation.holds(card))
                .findFirst();
        if (promised.isPresent()) {
            return promised.map(card -> new SoloHelp(card, true));
        }
        if (deal.awaited() == null) {
            // one Reckless card stays in a check (rule 10.4.4)
            val taken = check.lines().stream()
                    .filter(heard -> heard.player() != situation.seat() && outcomes.believes(heard.player()))
                    .map(Heard::line)
                    .anyMatch(line -> line instanceof Offer(var card) && card.recklessOrRestoreOrder());
            return HELP.stream()
                    .filter(card -> situation.holds(card) && !(taken && card.recklessOrRestoreOrder())
                            && helps(situation, deal, card))
                    .findFirst()
                    .map(card -> new SoloHelp(card, true));
        }
        if (deal.offered()) {
            return Optional.empty();
        }
        if (situation.holds(deal.awaited())) {
            return Optional.of(new SoloHelp(deal.awaited(), true));
        }
        val sure = situation.tuning().talk().sure();
        val terms = SoloPlan.Terms.of(situation);
        val strength = terms.with(deal.awaited()).needed(sure) + TO_SPARE;
        return INSTEAD.stream()
                .filter(card -> situation.holds(card) && terms.with(card).chance(strength) >= sure)
                .findFirst()
                .map(card -> new SoloHelp(card, false));
    }

    private static boolean helps(Situation situation, Deal deal, SkillCardType card) {
        val soloist = situation.player(deal.soloist());
        return switch (card) {
            case SUPPORT_THE_PEOPLE -> soloist.skillCards().count() <= SUPPORT_HAND;
            // the cards of the color he may hold count for the check
            case SCIENTIFIC_RESEARCH -> !SoloPlan.Terms.of(situation).colors().contains(SkillCardColor.ENGINEERING)
                    && SkillCheckPolicy.canHold(situation, soloist, SkillCardColor.ENGINEERING);
            default -> true;
        };
    }
}
