package xyz.zlatanov.frakkintoasters.event.officials;

import lombok.val;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

public interface LineOfSuccessionSelector {

    List<Character> lineOfSuccession();

    // The excluded player gives the title away, but keeps it when he is the last human (choices.md): cards name the
    // title's holder as long as a human plays. Null only once nobody can hold it, e.g. Galactica left them all on New
    // Caprica, and a hidden Cylon President revealed by the last execution gives the title to nobody before the End Game
    // (rule 14.6).
    default Character calcNextInLine(GameView game, Integer excludedPlayerNumber) {
        return Optional.ofNullable(nextInLine(game, excludedPlayerNumber, character -> true))
                .orElseGet(() -> nextInLine(game, null, character -> true));
    }

    default Character nextInLine(GameView game, Integer excludedPlayerNumber, Predicate<Character> eligible) {
        val lineOfSuccession = lineOfSuccession();
        Character nextInLine = null;
        var nextRank = 99;
        for (val player : game.players()) {
            val character = player.character();
            // Revealed Cylons hold no titles (rule 6.1.1).
            if (Objects.equals(player.number(), excludedPlayerNumber) || character == null || !player.isHuman()) {
                continue;
            }
            val rank = lineOfSuccession.indexOf(character);
            if (rank > -1 && rank < nextRank && eligible.test(character)) {
                nextRank = rank;
                nextInLine = character;
            }
        }
        return nextInLine;
    }
}
