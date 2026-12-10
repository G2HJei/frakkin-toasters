package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckOdds;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ArrestOrderEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.AdmiralsQuartersEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.BrigEvent;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.AirlockEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.PlayerProjection;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Accusations and the "Brig" at the Movement and Action steps (bots plan, "The "Brig", titles and accusations"). A
 * human in the "Brig" tries its check when it is likely to pass. A human accuses the most suspect player once his
 * suspicion passes {@code BotTuning.accuse}: "Arrest Order", the "Admiral's Quarters", which he moves to, and the
 * "Airlock" only for a player nearly sure to be a Cylon or already in the "Brig". A hidden Cylon who stays hidden does
 * the same where it looks like the table's own: against the human it suspects, or the Admiral or the President once
 * he is nearly exposed anyway.
 */
public final class AccusePolicy implements Policy {

    public static final String NAME = "accuse";

    // the chance of its check from which a player in the "Brig" tries to leave it
    private static final double LIKELY      = 0.4;
    // how sure a human wants to be before he executes a player who isn't in the "Brig"
    private static final double AIRLOCK     = 0.85;
    // the share of his patience from which a hidden Cylon accuses a title holder
    private static final double NEARLY_EXPOSED = 0.8;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Optional<Proposal> propose(Situation situation) {
        val playing = situation.playing();
        if (playing != Side.HUMAN && playing != Side.HIDDEN_CYLON) {
            return Optional.empty();
        }
        val actions = asked(situation, ActionEvent.class);
        val moves = asked(situation, MoveEvent.class);
        if (actions == null && moves == null) {
            return Optional.empty();
        }
        val outcomes = new Outcomes(situation);
        if (playing == Side.HIDDEN_CYLON && actions != null && reveals(situation, outcomes, actions.answers())) {
            return Optional.empty(); // the reveal policy reveals
        }
        if (actions != null) {
            val brig = new BrigEvent(situation.seat());
            if (situation.me().location() == Location.BRIG && actions.answers().covers(brig)) {
                val odds = CheckOdds.prospective(SkillCheckType.BRIG, situation.projection(), situation.tuning(),
                        outcomes::cylon).odds();
                val chance = odds.pass() * (1 - outcomes.suspicion().exposure());
                if (chance >= LIKELY) {
                    return propose(actions, brig, String.format(Locale.ROOT, "leaves the Brig, %.0f%%", 100 * chance));
                }
            }
        }
        val suspect = suspect(situation, outcomes);
        if (suspect == null) {
            return Optional.empty();
        }
        val target = suspect.number();
        val chance = playing == Side.HUMAN ? outcomes.cylon(target) : outcomes.tableCylon(target);
        val reason = String.format(Locale.ROOT, "accuses %d, %.0f%%", target, 100 * chance);
        val inBrig = suspect.location() == Location.BRIG;
        if (actions != null) {
            val accusations = new ArrayList<Event>();
            if (!inBrig) {
                accusations.add(new ArrestOrderEvent(situation.seat(), target));
                accusations.add(new AdmiralsQuartersEvent(situation.seat(), target));
            }
            if (playing == Side.HUMAN && (inBrig || chance >= AIRLOCK)) {
                accusations.add(new AirlockEvent(situation.seat(), target));
            }
            for (val accusation : accusations) {
                if (actions.answers().covers(accusation)) {
                    return propose(actions, accusation, reason);
                }
            }
        }
        if (moves != null && !inBrig && situation.me().location() != Location.ADMIRALS_QUARTERS) {
            val move = new MoveEvent(situation.seat(), Location.ADMIRALS_QUARTERS, null);
            if (moves.answers().covers(move)) {
                return propose(moves, move, "to the Admiral's Quarters: " + reason);
            }
        }
        return Optional.empty();
    }

    /**
     * The answers of a decision the seat is asked now, or that an option of its choice asks.
     *
     * @param option {@code null} for the decision itself
     */
    private record Asked(Integer option, LegalAnswers answers) {
    }

    private static Asked asked(Situation situation, Class<? extends Event> action) {
        if (situation.decide() != null) {
            return situation.decide().action() == action ? new Asked(null, situation.decide().answers()) : null;
        }
        if (situation.choose() == null) {
            return null;
        }
        for (int option = 0; option < situation.choose().options().size(); option++) {
            if (situation.choose().options().get(option) instanceof Followup.Single(PlayerDecisionEvent<?> decision)
                    && decision.action() == action && !situation.dead(option)) {
                val answers = situation.optionAnswers(option);
                if (answers.isPresent()) {
                    return new Asked(option, answers.get());
                }
            }
        }
        return null;
    }

    private static Optional<Proposal> propose(Asked asked, Event event, String reason) {
        val move = asked.option() == null ? new BotMove.Submit(event) : new BotMove.Choose(asked.option(), event);
        return Optional.of(new Proposal(move, reason));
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
        val threshold = situation.tuning().accuse();
        PlayerProjection suspect = null;
        double highest = threshold;
        for (val player : candidates(situation, outcomes)) {
            val chance = human ? outcomes.cylon(player.number()) : outcomes.tableCylon(player.number());
            if (chance >= highest) {
                highest = chance;
                suspect = player;
            }
        }
        if (suspect != null || human
                || outcomes.suspicion().exposure() < NEARLY_EXPOSED * situation.tuning().revealPatience()) {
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
