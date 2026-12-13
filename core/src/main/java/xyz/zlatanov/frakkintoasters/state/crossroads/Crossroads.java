package xyz.zlatanov.frakkintoasters.state.crossroads;

import lombok.val;
import xyz.zlatanov.frakkintoasters.state.Mutates;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;
import xyz.zlatanov.frakkintoasters.state.view.CrossroadsView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public class Crossroads implements CrossroadsView {

    private final List<Integer>                    humanLeaders;
    private final List<Integer>                    cylonLeaders;
    private final Map<Integer, CrossroadsCard>     cards          = new LinkedHashMap<>();
    private final Map<Integer, TraumaToken>        tokens         = new LinkedHashMap<>();
    private final Set<Integer>                     revealed       = new LinkedHashSet<>();
    private final Map<Integer, TraumaToken>        results        = new LinkedHashMap<>();
    private final Map<Integer, List<TraumaToken>>  shown          = new LinkedHashMap<>();
    private final Map<Integer, List<TraumaToken>>  trialDiscarded = new LinkedHashMap<>();
    private       CrossroadsStep                   step           = CrossroadsStep.BATTLE;
    private       Integer                          resolving;

    public Crossroads(List<Integer> humanLeaders, List<Integer> cylonLeaders) {
        this.humanLeaders = List.copyOf(humanLeaders);
        this.cylonLeaders = List.copyOf(cylonLeaders);
    }

    @Override
    public CrossroadsStep step() {
        return step;
    }

    @Override
    public List<Integer> humanLeaders() {
        return humanLeaders;
    }

    @Override
    public List<Integer> cylonLeaders() {
        return cylonLeaders;
    }

    @Override
    public Map<Integer, CrossroadsCard> cards() {
        return Map.copyOf(cards);
    }

    @Override
    public Map<Integer, TraumaToken> tokens() {
        return Map.copyOf(tokens);
    }

    @Override
    public Set<Integer> revealed() {
        return Set.copyOf(revealed);
    }

    @Override
    public Optional<Integer> resolving() {
        return Optional.ofNullable(resolving);
    }

    @Override
    public Map<Integer, TraumaToken> results() {
        return Map.copyOf(results);
    }

    @Override
    public Map<Integer, List<TraumaToken>> shown() {
        return Map.copyOf(shown);
    }

    @Override
    public Map<Integer, List<TraumaToken>> trialDiscarded() {
        return Map.copyOf(trialDiscarded);
    }

    @Mutates
    public void deal(int playerNumber, CrossroadsCard card) {
        cards.put(playerNumber, card);
        step = CrossroadsStep.PICKS;
    }

    @Mutates
    public void playToken(int playerNumber, TraumaToken token) {
        tokens.put(playerNumber, token);
    }

    @Mutates
    public void reveal(int playerNumber) {
        revealed.add(playerNumber);
        resolving = playerNumber;
        step = CrossroadsStep.REVEALS;
        if (tokens.containsKey(playerNumber)) {
            results.put(playerNumber, tokens.get(playerNumber));
        }
    }

    @Mutates
    public void chooseResult(int playerNumber, TraumaToken result) {
        results.put(playerNumber, result);
    }

    // The played tokens go back to the pool; the record of what was played stays for the table.
    @Mutates
    public void startTrial() {
        step = CrossroadsStep.TRIAL;
        resolving = null;
    }

    @Mutates
    public void show(int playerNumber, List<TraumaToken> tokens) {
        shown.put(playerNumber, List.copyOf(tokens));
    }

    @Mutates
    public void discardInTrial(int playerNumber, List<TraumaToken> tokens) {
        val all = new ArrayList<>(trialDiscarded.getOrDefault(playerNumber, List.of()));
        all.addAll(tokens);
        trialDiscarded.put(playerNumber, List.copyOf(all));
    }

    @Mutates
    public void end() {
        step = CrossroadsStep.OVER;
    }
}
