package xyz.zlatanov.frakkintoasters.state.view;

import xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsCard;
import xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsStep;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The Crossroads phase (rule 15) from its start, kept after it for what the table shows.
 */
public interface CrossroadsView {

    CrossroadsStep step();

    /**
     * The Cylon Leaders judged as humans in the phase, who were Infiltrating as it began (rule 15.3.2).
     */
    List<Integer> humanLeaders();

    /**
     * The Cylon Leaders judged as Cylons in the phase.
     */
    List<Integer> cylonLeaders();

    /**
     * Each player's Crossroads Card, which he alone sees until it is revealed.
     */
    Map<Integer, CrossroadsCard> cards();

    /**
     * The trauma token each player played beside his card, which he alone knows until it is revealed. A player who held
     * none has no entry, and picks a result as his card is revealed.
     */
    Map<Integer, TraumaToken> tokens();

    Set<Integer> revealed();

    /**
     * The player whose card resolves now: the last one revealed, until the Trial begins.
     */
    Optional<Integer> resolving();

    /**
     * The result each revealed player resolves: his token's kind, or his pick.
     */
    Map<Integer, TraumaToken> results();

    /**
     * The Trial's step 2: the tokens each player showed.
     */
    Map<Integer, List<TraumaToken>> shown();

    /**
     * The tokens each player discarded in the Trial's steps 2 and 3.
     */
    Map<Integer, List<TraumaToken>> trialDiscarded();
}
