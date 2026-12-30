package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMemory.CheckMemory;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckOdds;
import xyz.zlatanov.frakkintoasters.bot.eval.Deal;
import xyz.zlatanov.frakkintoasters.bot.eval.DeckStats;
import xyz.zlatanov.frakkintoasters.bot.eval.Destiny;
import xyz.zlatanov.frakkintoasters.bot.eval.Suspicion.Word;
import xyz.zlatanov.frakkintoasters.bot.talk.Bracket;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Pledge;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.PlayerProjection;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * What a hidden Cylon said about the active check, as the others will hold it against the cards he puts in
 * (agents/bots.md, "Talk").
 */
final class CheckWord {

    private final Situation    situation;
    private final Outcomes     outcomes;
    private final CheckMemory  check;
    // what he said that he adds, null for nothing
    private final Pledge       pledge;
    // the part of the cards missing of those he promised that is laid at his door, others having named as strong ones
    private final double       share;
    // whether the table names its cards as they go in, unseen
    private final boolean      naming;
    // he passes the check alone by what he said, or somebody else does
    private final boolean      alone;
    private final Integer      soloist;

    CheckWord(Situation situation, Outcomes outcomes) {
        this.situation = situation;
        this.outcomes = outcomes;
        this.check = situation.memory().check();
        this.pledge = check == null ? null : check.pledge(situation.seat(), speaker -> true);
        this.share = pledge == null ? 0 : share(pledge);
        this.naming = situation.memory().cardsNamed() && !situation.projection().skillCheck().investigated();
        val deal = outcomes.deal().filter(Deal::stands);
        this.alone = deal.isPresent() && deal.get().soloist() == situation.seat();
        this.soloist = deal.isPresent() && !alone ? deal.get().soloist() : null;
    }

    private double share(Pledge named) {
        val others = situation.projection().players().stream().map(PlayerProjection::number)
                .filter(player -> player != situation.seat())
                .map(player -> check.cards(player, speaker -> true)).filter(Objects::nonNull).toList();
        double share = 0;
        for (val bracket : Bracket.values()) {
            val his = (double) named.of(bracket);
            if (his > 0) {
                share += his * his / (his + others.stream().mapToInt(other -> other.of(bracket)).sum());
            }
        }
        return share / named.cards();
    }

    /**
     * What these cards leave of it.
     */
    Word unkept(List<SkillCard> cards, CheckOdds odds) {
        val names = names(cards, odds);
        return new Word(tooFew(cards), names ? 0 : replaced(cards, odds), names ? misnamed(cards, odds) : 0,
                alone && brokenBy(cards, odds), soloist != null && !cards.isEmpty()
                && Deal.stranger(check, situation.tuning().talk()).isEmpty());
    }

    /**
     * Whether his silence as he puts the cards in says that they are those he promised, whatever they are.
     */
    boolean promised(int cards) {
        return pledge != null && pledge.cards() == cards;
    }

    // whether he says what he puts in, as everyone does: the truth where he can
    private boolean names(List<SkillCard> cards, CheckOdds odds) {
        return naming && !cards.isEmpty() && (!promised(cards.size()) || cards.stream().allMatch(odds::nameable));
    }

    // the least that any names for the cards leave of his word
    private double misnamed(List<SkillCard> cards, CheckOdds odds) {
        return cards.stream().allMatch(odds::nameable) ? 0
                : namesOf(cards.size()).stream().mapToDouble(named -> misnamed(named, cards, odds)).min().orElse(0);
    }

    /**
     * How many of the cards he names as he puts these in will be missed as his.
     */
    double misnamed(Pledge named, List<SkillCard> cards, CheckOdds odds) {
        return share(named) * Destiny.missed(named, cards.stream().filter(odds::nameable).toList(), odds.colors(),
                CheckOdds.destinyCards(situation.memory()));
    }

    /**
     * What he can call that many cards: all of them low where everyone knows that he holds none the check counts.
     */
    List<Pledge> namesOf(int cards) {
        return holdsColor(situation) ? named(cards) : List.of(new Pledge(0, 0, cards));
    }

    /**
     * Everything that many cards can be called, the strongest first.
     */
    static List<Pledge> named(int cards) {
        val named = new ArrayList<Pledge>();
        for (int high = cards; high >= 0; high--) {
            for (int mid = cards - high; mid >= 0; mid--) {
                named.add(new Pledge(high, mid, cards - high - mid));
            }
        }
        return named;
    }

    /**
     * Whether he can hold a card the check counts: everyone sees which colors a player draws.
     */
    static boolean holdsColor(Situation situation) {
        return CheckOdds.counted(situation.projection().skillCheck()).stream()
                .anyMatch(color -> SkillCheckPolicy.canHold(situation, situation.me(), color));
    }

    private int tooFew(List<SkillCard> cards) {
        return pledge == null ? 0 : Math.max(0, pledge.cards() - cards.size());
    }

    private double replaced(List<SkillCard> cards, CheckOdds odds) {
        return pledge == null ? 0
                : share * Math.max(0, pledge.missing(cards.stream().filter(odds::nameable).toList()) - tooFew(cards));
    }

    private boolean brokenBy(List<SkillCard> cards, CheckOdds odds) {
        return cards.stream().mapToDouble(odds::strength).filter(strength -> strength > 0).sum() < needed();
    }

    private int needed() {
        return SoloPlan.Terms.of(situation).needed(situation.tuning().talk().kept());
    }

    /**
     * How far his cards count where those against the check are looked for ({@code WordKept.blamable}).
     */
    double blamed(List<SkillCard> cards, CheckOdds odds) {
        val vouched = situation.tuning().suspicion().words().vouched();
        if (names(cards, odds)) {
            return Math.max(cards.size() * vouched, misnamed(cards, odds));
        }
        if (pledge == null) {
            return alone && !brokenBy(cards, odds) ? cards.size() * vouched : cards.size();
        }
        val kept = Math.min(cards.size(), pledge.cards());
        return cards.size() - kept + kept * Math.max(vouched, (tooFew(cards) + replaced(cards, odds)) / pledge.cards());
    }

    /**
     * The same of the cards the others put in or are expected to: only those nobody asked for where somebody else passes
     * the check alone.
     */
    double othersBlamed(CheckOdds odds) {
        val vouched = situation.tuning().suspicion().words().vouched();
        if (soloist == null) {
            return odds.otherCards(vouched);
        }
        return Deal.stranger(check, situation.tuning().talk()).map(check::cardsIn).orElse(0)
                + vouched * check.cardsIn(soloist);
    }

    /**
     * What those after him add once he put in fewer cards than could pass the check alone.
     */
    double steppingIn(List<SkillCard> cards) {
        return alone && cards.size() * DeckStats.STRONGEST < needed() ? outcomes.help(player -> true) : 0;
    }

    /**
     * How much more those after him add on hearing him name his cards so, less than 0 for less.
     */
    double answered(Pledge named) {
        val help = outcomes.help(player -> true);
        if (alone) {
            return DeckStats.most(named) < needed() ? help : 0;
        }
        return -Math.min(help, situation.tuning().talk().leaning() * DeckStats.strength(named));
    }
}
