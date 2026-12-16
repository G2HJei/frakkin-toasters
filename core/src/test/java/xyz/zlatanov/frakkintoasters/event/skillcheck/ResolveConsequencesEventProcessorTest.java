package xyz.zlatanov.frakkintoasters.event.skillcheck;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateCylonBasestarsEvent;
import xyz.zlatanov.frakkintoasters.event.officials.GiveTitlesToNextInLineEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DamageBattlestarEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.stream.Stream;

import static org.junit.jupiter.params.provider.Arguments.arguments;
import static xyz.zlatanov.frakkintoasters.event.Followup.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.COMMAND;
import static xyz.zlatanov.frakkintoasters.state.board.Location.HANGAR_DECK;
import static xyz.zlatanov.frakkintoasters.state.board.Location.SICKBAY;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.*;

class ResolveConsequencesEventProcessorTest extends EventTestHarness<ResolveConsequencesEvent> {

    public static Stream<Arguments> shouldFollowupWithConsequence() {
        return Stream.of(
                arguments(HAUNTED_BY_THE_PAST, single(new GiveTitlesToNextInLineEvent(1))),
                arguments(POWER_FAILURE, single(new DamageBattlestarEvent())),
                arguments(THREAT_OF_SUPER_NOVA, single(new ActivateCylonBasestarsEvent())),
                arguments(FIRE_ALL_MISSILES, all(new DamageBattlestarEvent(), new DamageBattlestarEvent()))
        );
    }

    @ParameterizedTest
    @MethodSource
    void shouldFollowupWithConsequence(SkillCheckType skillCheckType, Followup expected) {
        game.startSkillCheck(skillCheckType);
        execute(new ResolveConsequencesEvent());
        assertFollowup(expected);
    }

    // "another player", so not the current player 1, and not the character already in "Sickbay" (rule 9.3.2)
    @ParameterizedTest
    @EnumSource(value = SkillCheckType.class, names = {"DIVISIVE_BEHAVIOR", "IN_THE_RING"})
    void shouldLetTheCurrentPlayerChooseAnotherPlayerForSickbay(SkillCheckType skillCheckType) {
        setUpGame(4);
        player(1).character(KARA_STARBUCK_THRACE);
        moveTo(HANGAR_DECK, KARA_STARBUCK_THRACE);
        player(2).character(GAIUS_BALTAR);
        moveTo(SICKBAY, GAIUS_BALTAR);
        player(3).character(SAUL_TIGH);
        moveTo(COMMAND, SAUL_TIGH);
        player(4).character(WILLIAM_ADAMA);
        moveTo(COMMAND, WILLIAM_ADAMA);
        game.startSkillCheck(skillCheckType);

        execute(new ResolveConsequencesEvent());

        assertFollowup(one(new SendToSickbayEvent(3), new SendToSickbayEvent(4)));
    }

    // Only the current player 1 could go, and the card names another player: nobody is chosen.
    @ParameterizedTest
    @EnumSource(value = SkillCheckType.class, names = {"DIVISIVE_BEHAVIOR", "IN_THE_RING"})
    void shouldChooseNobodyWhenOnlyTheCurrentPlayerCouldGo(SkillCheckType skillCheckType) {
        player(1).character(KARA_STARBUCK_THRACE);
        moveTo(HANGAR_DECK, KARA_STARBUCK_THRACE);
        player(2).character(GAIUS_BALTAR);
        moveTo(SICKBAY, GAIUS_BALTAR);
        player(3).character(SAUL_TIGH);
        moveTo(SICKBAY, SAUL_TIGH);
        game.startSkillCheck(skillCheckType);

        execute(new ResolveConsequencesEvent());

        assertFollowup(NONE);
    }

    @Test
    void shouldNotFollowupWhenSkillCheckHasNoConsequence() {
        game.startSkillCheck(ADMIRALS_QUARTERS);
        execute(new ResolveConsequencesEvent());
    }
}
