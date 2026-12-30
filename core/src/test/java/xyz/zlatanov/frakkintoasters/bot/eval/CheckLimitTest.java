package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.TestHarness;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEventProcessor;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.GameStep;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;

class CheckLimitTest extends TestHarness {

    private static final int HAND = 5;

    private enum As {
        HIMSELF, INFILTRATING, REVEALED_CYLON
    }

    // A bot can't ask the rules, so what it knows has to say the same of everyone, wherever he is.
    @Test
    void whatABotKnowsIsWhatTheRulesSay() {
        for (val character : Character.values()) {
            val leader = character.type() == CharacterType.CYLON_LEADER;
            for (val as : leader ? List.of(As.HIMSELF, As.INFILTRATING) : List.of(As.HIMSELF, As.REVEALED_CYLON)) {
                for (val location : List.of(COMMAND, BRIG, DETENTION)) {
                    for (val type : List.of(SkillCheckType.WATER_SABOTAGED, SkillCheckType.CYLON_INTRUDERS)) {
                        for (val step : List.of(GameStep.CRISIS, GameStep.ACTION)) {
                            compare(character, as, location, type, step);
                        }
                    }
                }
            }
        }
    }

    private void compare(Character character, As as, Location location, SkillCheckType type, GameStep step) {
        setUpGame(3);
        player(2).character(character);
        if (as == As.INFILTRATING) {
            player(2).infiltrateGalactica();
        } else if (as == As.REVEALED_CYLON) {
            player(2).loyaltyCards().addOnTop(LoyaltyCard.CYLON_REDUCE_MORALE).reveal(LoyaltyCard.CYLON_REDUCE_MORALE);
        }
        moveTo(location, character);
        IntStream.range(0, HAND).forEach(card -> player(2).skillCards().addOnTop(new SkillCard(1, SkillCardType.REPAIR)));
        game.turn().currentPlayerNumber(1);
        game.turn().step(step);
        game.startSkillCheck(type);

        val seen = GameProjection.of(game, Optional.empty(), Viewer.player(1));
        val limit = CheckLimit.of(seen, type, seen.players().get(1));

        for (int cards = 0; cards <= HAND; cards++) {
            assertEquals(PlayCardsIntoSkillCheckEventProcessor.canContribute(game, player(2), cards), limit.allows(cards),
                    String.join(" ", character.name(), as.name(), location.name(), type.name(), step.name(), cards + " cards"));
        }
    }
}
