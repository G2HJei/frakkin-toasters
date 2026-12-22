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
 * @param bannedCharacters     nobody may choose them, after an execution neither
 * @param playersBanCharacters before they choose, the players ban characters in turn until there is one left for each
 *                             ({@code BanCharacterEvent}); an executed player may choose one of these
 * @param resources            what the resources start with, above or below the rulebook's levels
 * @param trulyBlindJump       Helena Cain's "Blind Jump" puts the top 2 Destination Cards at the bottom of the deck before
 *                             it draws, so nobody who looked at them knows where it goes
 * @param cylonHandicap        a Cylon side that is short of a Cylon, whose card is still in the Loyalty deck, wins where
 *                             the humans would only just ({@code WinChecks.humansFallShort})
 * @param balancedMotives      a Cylon Leader starts with a Motive Card of each allegiance
 * @param personalGoals        the Personal Goals are among the "You Are Not a Cylon" cards
 * @param finalFive            the Final Five are among the "You Are Not a Cylon" cards
 */
@Builder(toBuilder = true)
public record GameOptions(
        List<Character> bannedCharacters,
        boolean playersBanCharacters,
        ResourceModifiers resources,
        boolean trulyBlindJump,
        boolean cylonHandicap,
        boolean balancedMotives,
        boolean personalGoals,
        boolean finalFive) {

    public static final GameOptions DEFAULT = builder().build();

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
            return Optional.of("A resource starts with at most 4 more or 4 less, and never past the end of its dial");
        }
        val pool = CharacterPool.without(bannedCharacters, playerCount);
        return pool.problem();
    }
}
