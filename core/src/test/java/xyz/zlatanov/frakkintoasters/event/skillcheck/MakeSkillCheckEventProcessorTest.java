package xyz.zlatanov.frakkintoasters.event.skillcheck;

import xyz.zlatanov.frakkintoasters.event.interrupt.OpenInterruptWindowEvent;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterSkillCheckPassed;
import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.FollowupUtils;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.character.CylonHatredEvent;
import xyz.zlatanov.frakkintoasters.event.character.FriendsInLowPlacesEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;

import java.util.stream.Stream;

import static xyz.zlatanov.frakkintoasters.event.Followup.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.ADMINISTRATION;
import static xyz.zlatanov.frakkintoasters.state.board.Location.COMMAND;
import static xyz.zlatanov.frakkintoasters.state.card.QuorumCard.ASSIGN_ARBITRATOR;
import static xyz.zlatanov.frakkintoasters.state.character.Character.SAUL_TIGH;
import static xyz.zlatanov.frakkintoasters.state.character.Character.TOM_ZAREK;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.FAIL;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.PASS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.ADMIRALS_QUARTERS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.BRIG;

class MakeSkillCheckEventProcessorTest extends EventTestHarness<MakeSkillCheckEvent> {

    @Test
    void shouldLetPlayersPlayCardsBeforeTheCheck() {
        game.startSkillCheck(ADMIRALS_QUARTERS);
        execute(new MakeSkillCheckEvent());
        assertFollowup(FollowupUtils.playCardsBeforeSkillCheck(game));
    }

    // The Arbitrator, "Cylon Hatred" and "Friends in Low Places" come after "Political Prowess" (the BoardGameGeek FAQ's
    // sequence of a skill check).
    @Test
    void theArbitratorAndCylonHatredMayChangeTheDifficulty() {
        ops.titles().putInPlay(ASSIGN_ARBITRATOR, 3);
        player(2).character(SAUL_TIGH);
        moveTo(COMMAND, SAUL_TIGH);
        game.startSkillCheck(ADMIRALS_QUARTERS);

        execute(new MakeSkillCheckEvent());

        assertOffered(one(new UseArbitratorEvent(3, 3), new UseArbitratorEvent(3, -3), new NoOpEvent(3)),
                one(new CylonHatredEvent(2), new NoOpEvent(2)));
    }

    @Test
    void theArbitratorHasNoSayInTheBrig() {
        ops.titles().putInPlay(ASSIGN_ARBITRATOR, 3);
        game.startSkillCheck(BRIG);

        execute(new MakeSkillCheckEvent());

        assertOffered();
    }

    @Test
    void friendsInLowPlacesIsOffered() {
        player(2).character(TOM_ZAREK);
        moveTo(ADMINISTRATION, TOM_ZAREK);
        game.startSkillCheck(BRIG);

        execute(new MakeSkillCheckEvent());

        assertOffered(one(new FriendsInLowPlacesEvent(2, -2), new FriendsInLowPlacesEvent(2, 2), new NoOpEvent(2)));
    }

    // Before the decisions on the cards played before the check, from the left of player 1, and their reveal
    private void assertOffered(Followup... offers) {
        val decisions = Stream.of(2, 3, 1).filter(player -> player(player).isHuman())
                .<PlayerDecisionEvent<?>>map(player -> new PlayerDecisionEvent<>(player, PlayCardsBeforeSkillCheckEvent.class))
                .toList();
        assertFollowup(FollowupUtils.allOf(Stream.concat(Stream.of(offers),
                Stream.of(FollowupUtils.simultaneous(decisions), single(new RevealCardsBeforeSkillCheckEvent()))).toArray(Followup[]::new)));
    }

    // "Political Prowess": "Do not make the skill check; instead, it automatically passes or fails".
    @Test
    void shouldResolveAPassWithoutMakingTheCheck() {
        game.startSkillCheck(ADMIRALS_QUARTERS).result(PASS);

        execute(new MakeSkillCheckEvent());

        assertFollowup(all(
                new OpenInterruptWindowEvent(new AfterSkillCheckPassed()),
                new ResolveSkillCheckResultEvent(),
                new EndSkillCheckEvent()));
    }

    @Test
    void shouldResolveAFailWithoutMakingTheCheck() {
        game.startSkillCheck(ADMIRALS_QUARTERS).result(FAIL);

        execute(new MakeSkillCheckEvent());

        assertFollowup(all(new ResolveSkillCheckResultEvent(), new EndSkillCheckEvent()));
    }

    @Test
    void shouldNotAllowWithoutASkillCheck() {
        assertInvalid(new MakeSkillCheckEvent());
    }
}
