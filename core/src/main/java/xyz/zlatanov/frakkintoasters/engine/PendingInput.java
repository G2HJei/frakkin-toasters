package xyz.zlatanov.frakkintoasters.engine;

import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.SecretEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.SimultaneousDecisionsEvent;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public sealed interface PendingInput {

    List<Integer> players();

    boolean secret();

    /**
     * @return what the player answers now, empty when nothing is his to answer
     */
    Optional<PendingInput> asks(int player);

    static boolean isSecret(PlayerDecisionEvent<?> decision) {
        return SecretEvent.class.isAssignableFrom(decision.action());
    }

    record AwaitingDecision(PlayerDecisionEvent<?> decision) implements PendingInput {

        public int player() {
            return decision.playerNumber();
        }

        @Override
        public List<Integer> players() {
            return List.of(player());
        }

        @Override
        public boolean secret() {
            return isSecret(decision);
        }

        @Override
        public Optional<PendingInput> asks(int player) {
            return player == player() ? Optional.of(this) : Optional.empty();
        }
    }

    record AwaitingChoice(int player, Set<Followup> options) implements PendingInput {

        @Override
        public List<Integer> players() {
            return List.of(player);
        }

        @Override
        public boolean secret() {
            return false;
        }

        @Override
        public Optional<PendingInput> asks(int player) {
            return player == this.player ? Optional.of(this) : Optional.empty();
        }
    }

    /**
     * @param decisions the ones left, which every player answers in their order, see {@link SimultaneousDecisionsEvent}
     */
    record AwaitingDecisions(List<PlayerDecisionEvent<?>> decisions) implements PendingInput {

        public AwaitingDecisions {
            decisions = List.copyOf(decisions);
        }

        @Override
        public List<Integer> players() {
            return decisions.stream().map(PlayerDecisionEvent::playerNumber).distinct().toList();
        }

        // The engine takes no set that mixes the two.
        @Override
        public boolean secret() {
            return isSecret(decisions.getFirst());
        }

        @Override
        public Optional<PendingInput> asks(int player) {
            return decisionOf(player).map(AwaitingDecision::new);
        }

        public Optional<PlayerDecisionEvent<?>> decisionOf(int player) {
            return Agenda.decisionOf(new SimultaneousDecisionsEvent(decisions), player);
        }

        // The sandbox answers a set in its order.
        public AwaitingDecision first() {
            return new AwaitingDecision(decisions.getFirst());
        }
    }
}
