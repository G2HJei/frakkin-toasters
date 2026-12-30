package xyz.zlatanov.frakkintoasters.bot.talk;

import lombok.val;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.PlayerProjection;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Who of the bots speaks when (agents/bots.md, "Talk"). On each cue every bot may say one line, and once more a line on
 * what it has heard since. The last to put cards into a check speaks first, so whoever puts his in first has heard
 * everyone. A bot hears of the others only what they say in the chat.
 */
public final class TalkRound {

    // to speak, and to react
    private static final int TURNS = 2;

    /**
     * The table the bots sit at.
     */
    public interface Table {

        /**
         * Puts into the chat what the seat's bot says on the cue, having heard every line so far.
         */
        Spoke speak(int seat, Cue cue);
    }

    public enum Spoke {
        A_LINE,
        NOTHING,
        // the game has moved on since the talk began, which ends it
        TOO_LATE
    }

    // the cues talked about: a bot that is asked again, after a restart or where the game moved on before everybody had
    // spoken, hears its own lines and doesn't repeat them
    private final Set<Cue> held = new HashSet<>();

    /**
     * Whether one of the cues wasn't talked about yet.
     */
    public boolean due(List<Cue> cues) {
        return !held.containsAll(cues);
    }

    /**
     * Holds a round for each cue not talked about yet.
     *
     * @param speakers the seats of the bots that speak, in their order ({@link #speakers})
     */
    public void hold(List<Cue> cues, List<Integer> speakers, Table table) {
        for (val cue : cues) {
            if (held.add(cue) && !hold(cue, speakers, table)) {
                held.remove(cue);
                return;
            }
        }
    }

    // whether it was held to its end
    private static boolean hold(Cue cue, List<Integer> speakers, Table table) {
        if (cue.opener() != null) {
            return !speakers.contains(cue.opener()) || opened(cue, speakers, table);
        }
        // the seat of the last line: it has nothing new to react to
        Integer last = null;
        for (int turn = 0; turn < TURNS; turn++) {
            for (val seat : speakers) {
                if (turn > 0 && (last == null || last.equals(seat))) {
                    return true;
                }
                val spoke = table.speak(seat, cue);
                if (spoke == Spoke.TOO_LATE) {
                    return false;
                }
                if (spoke == Spoke.A_LINE) {
                    last = seat;
                }
            }
        }
        return true;
    }

    // one line of the opener, and one of each other bot on it
    private static boolean opened(Cue cue, List<Integer> speakers, Table table) {
        val opening = table.speak(cue.opener(), cue);
        if (opening != Spoke.A_LINE) {
            return opening != Spoke.TOO_LATE;
        }
        return speakers.stream().filter(seat -> !seat.equals(cue.opener()))
                .allMatch(seat -> table.speak(seat, cue) != Spoke.TOO_LATE);
    }

    /**
     * The seats that speak out of the bots' ones, the last to put cards into a check first: the current player, then
     * against the turn order. Nobody listens to a revealed Cylon or an eliminated player, and a Cylon Leader's bot keeps
     * quiet.
     */
    public static List<Integer> speakers(GameProjection game, Collection<Integer> bots) {
        val current = game.turn().currentPlayer();
        val count = game.players().size();
        return game.players().stream()
                .filter(player -> bots.contains(player.number()) && player.character() != null
                        && !player.revealedCylon() && !player.eliminated()
                        && player.character().type() != CharacterType.CYLON_LEADER)
                .map(PlayerProjection::number)
                .sorted(Comparator.comparingInt((Integer seat) -> Math.floorMod(current - seat, count)))
                .toList();
    }
}
