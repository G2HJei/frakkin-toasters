package xyz.zlatanov.frakkintoasters.fuzz;

import lombok.val;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.ResourceModifiers;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.character.Character;

import java.util.ArrayList;
import java.util.Random;

/**
 * The game options of a seed, drawn from the seed and the player count alone, so a run plays them in every combination
 * and a game plays again with its own.
 */
public final class MixedOptions {

    private static final int CHANCE_OF_PLAYER_BANS = 4; // 1 in so many games, as they take up to some 20 inputs

    private MixedOptions() {
    }

    public static GameOptions of(int players, long seed) {
        val random = new Random(seed * 0x9E3779B97F4A7C15L + players);
        val options = GameOptions.builder()
                .bansPerPlayer(random.nextInt(CHANCE_OF_PLAYER_BANS) == 0 ? random.nextInt(GameOptions.MOST_BANS_PER_PLAYER) + 1 : 0)
                .resources(random.nextBoolean() ? ResourceModifiers.NONE : new ResourceModifiers(
                        modifier(random, Resource.FUEL), modifier(random, Resource.FOOD),
                        modifier(random, Resource.MORALE), modifier(random, Resource.POPULATION)))
                .trulyBlindJump(random.nextBoolean())
                .cylonHandicap(random.nextBoolean())
                .balancedMotives(random.nextBoolean())
                .personalGoals(random.nextBoolean())
                .finalFive(random.nextBoolean())
                .build();
        val banned = random.nextBoolean() ? options : withBans(options, players, random);
        return banned.toBuilder().waitForInterrupts(random.nextBoolean())
                .startingCylon(random.nextBoolean() ? random.nextInt(players) + 1 : null).build();
    }

    private static int modifier(Random random, Resource resource) {
        return random.nextInt(ResourceModifiers.lowest(resource), ResourceModifiers.highest(resource) + 1);
    }

    // up to every character the players can do without
    private static GameOptions withBans(GameOptions options, int players, Random random) {
        val tries = random.nextInt(Character.values().length * 2);
        var result = options;
        for (int i = 0; i < tries; i++) {
            val banned = new ArrayList<>(result.bannedCharacters());
            banned.add(Character.values()[random.nextInt(Character.values().length)]);
            val more = result.toBuilder().bannedCharacters(banned).build();
            if (more.problem(players).isEmpty()) {
                result = more;
            }
        }
        return result;
    }
}
