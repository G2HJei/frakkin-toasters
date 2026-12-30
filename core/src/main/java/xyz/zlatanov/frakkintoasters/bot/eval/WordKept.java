package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMemory.CheckMemory;
import xyz.zlatanov.frakkintoasters.bot.TalkTuning;
import xyz.zlatanov.frakkintoasters.bot.talk.Bracket;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Pledge;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Save;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Save.Reason;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Solo;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * What the players said about an ended check, held against the cards that went into it (agents/bots.md, "Talk").
 * Everyone saw how many cards each put in; which of the open ones are his, only the reader's own looks tell.
 */
final class WordKept {

    // short of the difficulty by one strong card at most: it could have been passed
    private static final int    NEARLY  = DeckStats.STRONGEST;
    // the resources moved on since: what it cost then was this many times less at most
    private static final double PLAINLY = 2;

    private final CheckMemory                  check;
    private final TalkTuning                   talk;
    // the cards the reader knows the owner of, by that owner
    private final Map<Integer, List<SkillCard>> known;
    // the other open cards a player's word may mean, the strongest first
    private final List<SkillCard>              open;
    // the cards that have to be there by the word of each player who put some in that the reader doesn't know
    private final Map<Integer, Pledge>         due  = new TreeMap<>();
    // by bracket, how many of those aren't among the open cards
    private final double[]                     gone = new double[Bracket.values().length];
    // who put cards in though somebody else was to pass it alone, null for nobody
    private final Integer                      stranger;

    /**
     * @param players whose word is weighed: not the reader's own, who knows what it put in
     */
    WordKept(CheckMemory check, TalkTuning talk, Collection<Integer> players, Map<Integer, List<SkillCard>> known) {
        this.check = check;
        this.talk = talk;
        this.stranger = Deal.stranger(check, talk).orElse(null);
        this.known = known;
        val open = new ArrayList<>(nameable(
                Stream.concat(check.matching().stream(), check.nonMatching().stream()).toList()));
        check.openDestiny().forEach(open::remove);
        known.values().forEach(cards -> cards.forEach(open::remove));
        this.open = open.stream().sorted(Comparator.comparingInt((SkillCard card) -> -card.value())).toList();
        for (val player : players) {
            if (said(player) != null && unknown(player) > 0) {
                due.put(player, weakest(said(player), unknown(player)));
            }
        }
        int spare = 0;
        for (int at = gone.length - 1; at >= 0; at--) {
            val bracket = Bracket.values()[at];
            val there = spare + (int) this.open.stream().filter(card -> Bracket.of(card.value()) == bracket).count();
            gone[at] = Math.max(0, due(bracket) - there);
            spare = Math.max(0, there - due(bracket));
        }
    }

    // Which of the cards he named he kept nobody knows where he put in fewer: the weakest ones, which any card stands for,
    // have to be there.
    private static Pledge weakest(Pledge named, int cards) {
        val low = Math.min(named.low(), cards);
        val mid = Math.min(named.mid(), cards - low);
        return new Pledge(Math.min(named.high(), cards - low - mid), mid, low);
    }

    private List<SkillCard> known(int player) {
        return nameable(known.getOrDefault(player, List.of()));
    }

    // how many of the cards he put in the reader doesn't know
    private int unknown(int player) {
        return Math.max(0, check.cardsIn(player) - known.getOrDefault(player, List.of()).size());
    }

    // those that helped it, and those of 0, which go in for their abilities
    private List<SkillCard> nameable(List<SkillCard> cards) {
        return cards.stream().filter(card -> card.value() == 0 || check.helping(card)).toList();
    }

    // who kept his cards after "Let's save our cards" broke no word
    private Pledge promised(int player) {
        return check.pledge(player, speaker -> true);
    }

    private Pledge said(int player) {
        return check.cards(player, speaker -> true);
    }

    private int due(Bracket bracket) {
        return due.values().stream().mapToInt(cards -> cards.of(bracket)).sum();
    }

    /**
     * How many of the cards he promised are missing: those he put in too few, unless the check passed without them, and
     * those he put other cards in for.
     */
    double missing(int player) {
        val promised = promised(player);
        if (promised == null) {
            return 0;
        }
        val passed = check.result() == SkillCheckResult.PASS;
        val playing = check.playing(player);
        if (playing != null) {
            // he said himself what he put in instead
            return passed ? 0 : promised.missing(playing::of);
        }
        return Math.min((passed ? 0 : tooFew(player)) + replaced(player), promised.cards());
    }

    /**
     * How many of the cards he named as he put his in aren't there.
     */
    double misnamed(int player) {
        val playing = check.playing(player);
        return playing == null ? 0 : Math.min(tooFew(player) + replaced(player), playing.cards());
    }

    // His part of the cards that are missing though he put something in for them, shared by who named as strong ones.
    private double replaced(int player) {
        if (unknown(player) == 0) {
            return Math.max(0, said(player).missing(known(player)) - tooFew(player));
        }
        val his = due.get(player);
        if (his == null) {
            return 0;
        }
        double part = 0;
        for (val bracket : Bracket.values()) {
            if (his.of(bracket) > 0) {
                part += gone[bracket.ordinal()] * his.of(bracket) / due(bracket);
            }
        }
        return part;
    }

    private int tooFew(int player) {
        return Math.max(0, said(player).cards() - check.cardsIn(player));
    }

    /**
     * Whether he said that he passes it alone, and the strongest cards he can have put in don't.
     */
    boolean brokenSolo(int player) {
        if (check.result() == SkillCheckResult.PASS || !soloist(player)) {
            return false;
        }
        return Stream.concat(known(player).stream(), open.stream().limit(unknown(player)))
                .filter(check::helping).mapToInt(check::strength).sum()
                < Destiny.needed(check.difficulty(), check.counted(), check.destinyCards(), talk.kept());
    }

    // who was to pass it alone: the first who got the card he asked for
    private boolean soloist(int player) {
        return check.solos().stream()
                .filter(said -> said.line() instanceof Solo(var card) && (card == null || check.playedBefore(card)))
                .findFirst()
                .filter(said -> said.player() == player)
                .isPresent();
    }

    /**
     * Whether he was the first to put cards in though somebody else was to pass it alone.
     */
    boolean stranger(int player) {
        return stranger != null && stranger == player;
    }

    /**
     * Whether he said that the cards are better saved on a check that mattered: that it can't be passed where it nearly
     * was, or that failing it costs little where it costs a lot.
     *
     * @param stakes what failing it costs, in resources
     * @param matters from how many on it matters
     */
    boolean falseSave(int player, double stakes, double matters) {
        val nearly = check.result() != SkillCheckResult.FAIL
                || check.strength() != null && check.strength() + NEARLY >= check.difficulty();
        return check.said(player, new Save(Reason.CANT_PASS)) && nearly && stakes >= matters
                || check.said(player, new Save(Reason.COSTS_LITTLE)) && stakes >= PLAINLY * matters;
    }

    /**
     * How far his cards count among those the ones against the check are looked for: the cards he promised or named only
     * by how many of them are missing.
     *
     * @param cards   how many of them the reader doesn't know
     * @param vouched how far promised cards count all the same
     */
    double blamable(int player, int cards, double vouched) {
        val his = said(player);
        if (his == null || unknown(player) == 0) {
            return soloist(player) && !brokenSolo(player) ? cards * vouched : cards;
        }
        val kept = Math.min(cards, his.cards());
        val missing = check.playing(player) == null ? missing(player) : misnamed(player);
        return cards - kept + kept * Math.max(vouched, missing / his.cards());
    }
}
