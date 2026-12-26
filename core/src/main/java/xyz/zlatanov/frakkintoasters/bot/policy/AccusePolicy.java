package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckOdds;
import xyz.zlatanov.frakkintoasters.bot.eval.Suspicion;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ArrestOrderEvent;
import xyz.zlatanov.frakkintoasters.event.action.QuorumCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.AdmiralsQuartersEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.BrigEvent;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.AirlockEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.PlayerProjection;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Accusations and the "Brig" at the Movement and Action steps (agents/bots.md, "Policies"). A human in the "Brig" tries
 * its check when it is likely to pass, the likelier the higher its score. A human accuses the most suspect player once
 * his suspicion passes {@code BotTuning.accuse}, the Admiral, who loses the title there, from
 * {@code BotTuning.distrust} on: "Arrest Order", the "Admiral's Quarters", which he moves to, and the
 * "Airlock" only for a player nearly sure to be a Cylon or already in the "Brig". A hidden Cylon who stays hidden does
 * the same where it looks like the table's own: against the human it suspects, or the Admiral or the President once
 * he is nearly exposed anyway.
 */
public final class AccusePolicy implements Policy {

    public static final String NAME = "accuse";

    // the chance of its check from which a player in the "Brig" tries to leave it
    private static final double LIKELY      = 0.4;
    // the score of an accusation at the threshold, from which it grows with the suspicion, and of the check out of the
    // "Brig" at LIKELY
    private static final int    SUSPECTED   = 60;
    private static final int    SURE        = 95;
    private static final int    BRIG_CHECK  = 50;
    // how much surer of a player a human wants to be to execute him than to accuse him
    private static final double SURER       = 0.1;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public List<Proposal> propose(Situation situation) {
        val playing = situation.playing();
        if (playing != Side.HUMAN && playing != Side.HIDDEN_CYLON) {
            return List.of();
        }
        // a Quorum Card alone is asked for at the "Quorum Chamber"
        val any = Asked.of(situation, ActionEvent.class);
        val actions = any != null ? any : Asked.of(situation, QuorumCardEvent.class);
        val moves = Asked.of(situation, MoveEvent.class);
        if (actions == null && moves == null) {
            return List.of();
        }
        val outcomes = new Outcomes(situation);
        if (playing == Side.HIDDEN_CYLON && actions != null && reveals(situation, outcomes, actions.answers())) {
            return List.of(); // the reveal policy reveals
        }
        if (actions != null) {
            val brig = new BrigEvent(situation.seat());
            if (situation.me().location() == Location.BRIG && actions.answers().covers(brig)) {
                val odds = CheckOdds.prospective(SkillCheckType.BRIG, situation.projection(), situation.tuning(),
                        outcomes::cylon).odds();
                val chance = odds.pass() * (1 - outcomes.suspicion().exposure());
                if (chance >= LIKELY) {
                    return List.of(actions.propose(brig, String.format(Locale.ROOT, "leaves the Brig, %.0f%%",
                            100 * chance), Score.between(BRIG_CHECK, SURE, (chance - LIKELY) / (1 - LIKELY))));
                }
            }
        }
        val suspect = suspect(situation, outcomes);
        if (suspect == null) {
            return List.of();
        }
        val target = suspect.number();
        val chance = playing == Side.HUMAN ? outcomes.cylon(target) : outcomes.tableCylon(target);
        val reason = String.format(Locale.ROOT, "accuses %d, %.0f%%", target, 100 * chance);
        val threshold = threshold(situation, suspect);
        val score = Score.between(SUSPECTED, SURE,
                chance >= Suspicion.CERTAIN ? 1 : (chance - threshold) / (1 - threshold));
        val inBrig = suspect.location() == Location.BRIG;
        if (actions != null) {
            val accusations = new ArrayList<Event>();
            if (!inBrig) {
                accusations.add(new ArrestOrderEvent(situation.seat(), target));
                accusations.add(new AdmiralsQuartersEvent(situation.seat(), target));
            }
            if (playing == Side.HUMAN && (inBrig || chance >= executes(situation))) {
                accusations.add(new AirlockEvent(situation.seat(), target));
            }
            for (val accusation : accusations) {
                if (actions.answers().covers(accusation)) {
                    return List.of(new Proposal(actions.move(accusation), reason, score,
                            accusation instanceof AdmiralsQuartersEvent
                                    && TurnPolicy.movedTo(situation, Location.ADMIRALS_QUARTERS)));
                }
            }
        }
        // a pilot in an assault raptor lands for it only with Galactica's space clear
        if (moves != null && !inBrig && situation.me().location() != Location.ADMIRALS_QUARTERS
                && Board.of(situation.projection(), situation.tuning().value()).mayLand(situation.me().character())) {
            val move = new MoveEvent(situation.seat(), Location.ADMIRALS_QUARTERS, null);
            if (moves.answers().covers(move)) {
                return List.of(moves.propose(move, "to the Admiral's Quarters: " + reason, score));
            }
        }
        return List.of();
    }

    /**
     * The suspicion from which a human wants a player out of the "Airlock" who isn't in the "Brig". A known Cylon always
     * reaches it.
     */
    static double executes(Situation situation) {
        return Math.min(Suspicion.CERTAIN, situation.tuning().accuse() + SURER);
    }

    /**
     * The suspicion from which the player is accused: a human takes the title from an Admiral he takes for a Cylon.
     */
    static double threshold(Situation situation, PlayerProjection player) {
        return situation.playing() == Side.HUMAN && player.character() != null
                && player.character() == situation.projection().titles().admiral()
                ? situation.tuning().distrust() : situation.tuning().accuse();
    }

    private static boolean reveals(Situation situation, Outcomes outcomes, LegalAnswers answers) {
        val cards = answers.events().stream()
                .filter(RevealCylonEvent.class::isInstance)
                .map(event -> ((RevealCylonEvent) event).card())
                .toList();
        return !cards.isEmpty() && RevealPolicy.verdict(situation, outcomes, cards).reveals();
    }

    /**
     * The player the seat accuses: for a human the most suspect one past his threshold, for a hidden Cylon the human the
     * table suspects most past it, or else the Admiral or the President once he is nearly exposed; {@code null} for
     * nobody.
     */
    private static PlayerProjection suspect(Situation situation, Outcomes outcomes) {
        val human = situation.playing() == Side.HUMAN;
        PlayerProjection suspect = null;
        double highest = 0;
        for (val player : candidates(situation, outcomes)) {
            val chance = human ? outcomes.cylon(player.number()) : outcomes.tableCylon(player.number());
            if (chance >= highest && chance >= threshold(situation, player)) {
                highest = chance;
                suspect = player;
            }
        }
        if (suspect != null || human || !outcomes.nearlyExposed()) {
            return suspect;
        }
        val titles = situation.projection().titles();
        return candidates(situation, outcomes).stream()
                .filter(player -> player.character() == titles.admiral() || player.character() == titles.president())
                .findFirst()
                .orElse(null);
    }

    // The players an accusation may aim at: not the seat, nor a Cylon everyone knows, nor a Cylon the seat knows of when
    // it is one. One the seat knows to be human has no suspicion to pass the threshold.
    private static List<PlayerProjection> candidates(Situation situation, Outcomes outcomes) {
        val cylon = situation.playing().cylon();
        return situation.projection().players().stream()
                .filter(player -> player.number() != situation.seat() && player.character() != null)
                .filter(player -> !player.revealedCylon() && player.character().type() != CharacterType.CYLON_LEADER)
                .filter(player -> !cylon || !outcomes.knownCylon(player.number()))
                .toList();
    }
}
