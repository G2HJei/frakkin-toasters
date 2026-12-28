package xyz.zlatanov.frakkintoasters.state;

import lombok.Builder;
import lombok.val;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterPool;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * How the host changes the rules of a game, chosen in its lobby beside the Objective Card. {@code GameStarted} journals
 * them, and they stay as they are for the whole game.
 *
 * @param bannedCharacters nobody may choose them, after an execution neither while anyone else is left
 * @param bansPerPlayer    before they choose, the players ban so many characters each, in turn, or fewer once there is only
 *                         one left for each ({@code BanCharacterEvent}); these are banned as the host's are
 * @param resources        what the resources start with, above or below the rulebook's levels
 * @param trulyBlindJump   Helena Cain's "Blind Jump" puts the top 2 Destination Cards at the bottom of the deck before it
 *                         draws, so nobody who looked at them knows where it goes
 * @param cylonHandicap    a Cylon side that is short of a Cylon, whose card is still in the Loyalty deck, wins where the
 *                         humans would only just ({@code WinChecks.humansFallShort})
 * @param balancedMotives  a Cylon Leader starts with a Motive Card of each allegiance
 * @param personalGoals    the Personal Goals are among the "You Are Not a Cylon" cards
 * @param finalFive        the Final Five are among the "You Are Not a Cylon" cards
 * @param waitForInterrupts an interrupt window waits for every player who can play a card or an ability for it (rule
 *                         13.3). Without it the first one played closes the window
 *                         ({@code PlayInterruptCardEventProcessor.isClosed}), so cards never tie
 * @param startingCylon    the player who is always dealt a "You Are a Cylon" card at the setup, and can't choose a Cylon
 *                         Leader for it, {@code null} without one. The host picks him by his seat in the lobby of a
 *                         practice game, and no projection tells who he is
 */
@Builder(toBuilder = true)
public record GameOptions(
        List<Character> bannedCharacters,
        int bansPerPlayer,
        ResourceModifiers resources,
        boolean trulyBlindJump,
        boolean cylonHandicap,
        boolean balancedMotives,
        boolean personalGoals,
        boolean finalFive,
        boolean waitForInterrupts,
        Integer startingCylon) {

    public static final GameOptions DEFAULT               = builder().build();
    public static final int         MOST_BANS_PER_PLAYER = 5;

    public GameOptions {
        bannedCharacters = bannedCharacters == null ? List.of()
                : bannedCharacters.stream().filter(Objects::nonNull).distinct().sorted().toList();
        resources = resources == null ? ResourceModifiers.NONE : resources;
    }

    /**
     * @return why a game of so many players can't start with the options, empty when it can: every player has to find a
     * character to choose
     */
    public Optional<String> problem(int playerCount) {
        if (!resources.withinLimits()) {
            return Optional.of("A resource starts with at most 3 more or 3 less, and never past the end of its dial");
        }
        if (bansPerPlayer < 0 || bansPerPlayer > MOST_BANS_PER_PLAYER) {
            return Optional.of("The players ban at most " + MOST_BANS_PER_PLAYER + " characters each");
        }
        if (startingCylon != null && (startingCylon < 1 || startingCylon > playerCount)) {
            return Optional.of("Nobody holds seat " + startingCylon + ", which starts as a Cylon");
        }
        val pool = CharacterPool.without(bannedCharacters, playerCount);
        return pool.problem();
    }

    public GameOptions withoutStartingCylon() {
        return toBuilder().startingCylon(null).build();
    }
}
