package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckOdds;
import xyz.zlatanov.frakkintoasters.bot.eval.Suspicion;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ArrestOrderEvent;
import xyz.zlatanov.frakkintoasters.event.action.QuorumCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.colonialone.AdministrationEvent;
import xyz.zlatanov.frakkintoasters.event.location.colonialone.PressRoomEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.AdmiralsQuartersEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.BrigEvent;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.AirlockEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.PlayerProjection;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Accusations and the "Brig" at the Movement and Action steps (agents/bots.md, "Policies"). A human in the "Brig" tries
 * its check when it is likely to pass, the likelier the higher its score. A human acts on every player whose suspicion
 * passes {@code BotTuning.accuse}, the most suspect first, and goes where he has to for it: he calls the vote of the
 * "Admiral's Quarters" or plays "Arrest Order", and takes the title from a President by a Mutiny Card in the "Press
 * Room", then "Administration". The "Airlock" is only for a player nearly sure to be a Cylon or already in the "Brig".
 * A hidden Cylon who stays hidden accuses where it looks like the table's own: the human it suspects, or the Admiral or
 * the President once he is nearly exposed anyway.
 */
public final class AccusePolicy implements Policy {

    public static final String NAME = "accuse";

    // the chance of its check from which a player in the "Brig" tries to leave it
    private static final double LIKELY      = 0.4;
    // the score of an accusation at the threshold, a hidden Cylon's and a human's, from which it grows with the
    // suspicion, and of the check out of the "Brig" at LIKELY
    private static final int    COVER       = 60;
    private static final int    SUSPECTED   = 80;
    private static final int    SURE        = 95;
    private static final int    BRIG_CHECK  = 50;
    // of two steps against as suspect players, the one where the seat stands comes first
    private static final int    HERE        = 1;
    // how much surer of a player a human wants to be to execute him out of the "Brig"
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
        val turn = new Turn(situation, outcomes, new ActionValues(situation, outcomes), actions, moves);
        val proposals = new ArrayList<Proposal>();
        if (playing == Side.HUMAN) {
            turn.unseat().ifPresent(proposals::add);
        }
        turn.accuse().ifPresent(proposals::add);
        return proposals;
    }

    /**
     * The suspicion from which a human wants a player out of the "Airlock" who isn't in the "Brig". A known Cylon always
     * reaches it.
     */
    static double executes(Situation situation) {
        return Math.min(Suspicion.CERTAIN, situation.tuning().accuse() + SURER);
    }

    private static boolean reveals(Situation situation, Outcomes outcomes, LegalAnswers answers) {
        val cards = answers.events().stream()
                .filter(RevealCylonEvent.class::isInstance)
                .map(event -> ((RevealCylonEvent) event).card())
                .toList();
        return !cards.isEmpty() && RevealPolicy.verdict(situation, outcomes, cards).reveals();
    }

    private record Turn(Situation situation, Outcomes outcomes, ActionValues values, Asked actions, Asked moves) {

        /**
         * The next step to the title of a President the seat, a human, would accuse: "Administration" once he holds a
         * Mutiny Card, the "Press Room" to give him one. That one also lets the seat's own Mutiny Card go, with which
         * "Administration" would send it to the "Brig".
         */
        Optional<Proposal> unseat() {
            val plays = values.plays();
            val president = plays.president();
            if (president == null || chance(president) < threshold() || plays.presidentReplaced() <= 0) {
                return Optional.empty();
            }
            val step = plays.presidentMutinous() && !outcomes.drawsIntoBrig()
                    ? new AdministrationEvent(situation.seat()) : new PressRoomEvent(situation.seat(), president);
            return step(step, "takes the title from", president);
        }

        Optional<Proposal> accuse() {
            for (val suspect : suspects()) {
                val target = suspect.number();
                val inBrig = suspect.location() == Location.BRIG || suspect.location() == Location.DETENTION;
                val steps = new ArrayList<Event>();
                if (!inBrig) {
                    steps.add(new ArrestOrderEvent(situation.seat(), target));
                    if (situation.me().character() != CharacterAbility.EMOTIONALLY_ATTACHED.character()) {
                        steps.add(new AdmiralsQuartersEvent(situation.seat(), target));
                    }
                }
                if (human() && (inBrig || chance(target) >= executes(situation))) {
                    steps.add(new AirlockEvent(situation.seat(), target));
                }
                for (val step : steps) {
                    val proposal = step(step, "accuses", target);
                    if (proposal.isPresent()) {
                        return proposal;
                    }
                }
            }
            return Optional.empty();
        }

        // The step itself where the seat acts now; at its move the way there, or staying where it stands there already.
        private Optional<Proposal> step(Event step, String what, int target) {
            val reason = String.format(Locale.ROOT, "%s %d, %.0f%%", what, target, 100 * chance(target));
            val score = score(target);
            if (actions != null) {
                return !actions.answers().covers(step) ? Optional.empty() : Optional.of(new Proposal(actions.move(step),
                        reason, score, human() || step instanceof AdmiralsQuartersEvent
                        && TurnPolicy.movedTo(situation, Location.ADMIRALS_QUARTERS)));
            }
            // nobody moves for a card, nor to the "Airlock", which waits for one who happens to stand there
            if (!(step instanceof LocationEvent there) || step instanceof AirlockEvent || values.damaged(there.location())) {
                return Optional.empty();
            }
            val location = there.location();
            if (situation.me().location() == location) {
                val stay = Asked.noOp(situation);
                return !human() || stay == null ? Optional.empty() : Optional.of(new Proposal(
                        new BotMove.Choose(stay, null), "stays: " + reason, score + HERE, true));
            }
            if (values.board().piloted(situation.me().character()).isPresent() && !values.board().clear()) {
                return Optional.empty(); // a pilot in space is needed there
            }
            return TurnPolicy.candidates(moves.answers(), outcomes::discardStrength).stream()
                    .filter(MoveEvent.class::isInstance).map(MoveEvent.class::cast)
                    .filter(move -> move.destination() == location && (move.discardCard() == null
                            || human() && !values.intoBrig(move.discardCard())))
                    .min(Comparator.comparingDouble(move -> move.discardCard() == null ? 0
                            : outcomes.discardCost(List.of(move.discardCard()))))
                    .map(move -> new Proposal(moves.move(move), "to " + location + ": " + reason, score, human()));
        }

        private boolean human() {
            return situation.playing() == Side.HUMAN;
        }

        private double chance(int player) {
            return human() ? outcomes.cylon(player) : outcomes.tableCylon(player);
        }

        private double threshold() {
            return situation.tuning().accuse();
        }

        private int score(int target) {
            val chance = chance(target);
            return Score.between(human() ? SUSPECTED : COVER, SURE,
                    chance >= Suspicion.CERTAIN ? 1 : (chance - threshold()) / (1 - threshold()));
        }

        // Whom the seat accuses, the most suspect first: for a human everyone past his threshold, for a hidden Cylon the
        // humans the table suspects past it, or else the Admiral or the President once he is nearly exposed.
        private List<PlayerProjection> suspects() {
            val suspects = candidates().stream()
                    .filter(player -> chance(player.number()) >= threshold())
                    .sorted(Comparator.comparingDouble((PlayerProjection player) -> -chance(player.number())))
                    .toList();
            if (!suspects.isEmpty() || human() || !outcomes.nearlyExposed()) {
                return suspects;
            }
            val titles = situation.projection().titles();
            return candidates().stream()
                    .filter(player -> player.character() == titles.admiral() || player.character() == titles.president())
                    .limit(1)
                    .toList();
        }

        // The players an accusation may aim at: not the seat, nor a Cylon everyone knows, nor a Cylon the seat knows of
        // when it is one. One the seat knows to be human has no suspicion to pass the threshold.
        private List<PlayerProjection> candidates() {
            val cylon = situation.playing().cylon();
            return situation.projection().players().stream()
                    .filter(player -> player.number() != situation.seat() && player.character() != null)
                    .filter(player -> !player.revealedCylon() && player.character().type() != CharacterType.CYLON_LEADER)
                    .filter(player -> !cylon || !outcomes.knownCylon(player.number()))
                    .toList();
        }
    }
}
