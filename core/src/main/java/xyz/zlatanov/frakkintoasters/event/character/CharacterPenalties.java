package xyz.zlatanov.frakkintoasters.event.character;

import lombok.NoArgsConstructor;
import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.player.DiscardKind;
import xyz.zlatanov.frakkintoasters.operation.GameOps;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.Optional;
import java.util.function.Predicate;

import static lombok.AccessLevel.PRIVATE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.AT_ONCE;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.CHOSEN;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.HAND;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.*;

@NoArgsConstructor(access = PRIVATE)
public final class CharacterPenalties {

    // Lee Adama's "Moral Dilemma": a Mutiny Card he draws costs him 2 Skill Cards.
    static final int MORAL_DILEMMA_CARDS = 2;

    /**
     * Cavil's "Lies and Secrets": whenever a player reveals a "You Are a Cylon" card, Cavil discards his hand.
     */
    public static Followup cylonCardRevealed(GameView game, GameOps ops) {
        return discardHands(game, ops, LIES_AND_SECRETS, player -> !player.skillCards().isEmpty());
    }

    /**
     * Lee Adama's "Moral Dilemma", after the player got a Mutiny Card.
     */
    public static Followup mutinyCardDrawn(GameView game, GameOps ops, PlayerView player) {
        if (!player.hasAbility(MORAL_DILEMMA) || player.skillCards().isEmpty()) {
            return Followup.NONE;
        }
        ops.player(player.number()).useAbility(MORAL_DILEMMA);
        return all(ForcedDiscards.discard(game, player.number(), CHOSEN, MORAL_DILEMMA_CARDS));
    }

    /**
     * Saul Tigh's "Alcoholic": at the start of every turn, he discards his only Skill Card.
     */
    public static Followup turnStarted(GameView game, GameOps ops) {
        return discardHands(game, ops, ALCOHOLIC, player -> player.skillCards().size() == 1);
    }

    private static Followup discardHands(GameView game, GameOps ops, CharacterAbility ability, Predicate<PlayerView> discards) {
        val players = game.players().stream()
                .filter(player -> player.hasAbility(ability) && discards.test(player))
                .toList();
        players.forEach(player -> ops.player(player.number()).useAbility(ability));
        return all(players.stream()
                .map(player -> ForcedDiscards.discard(game, player.number(), HAND, 0))
                .toArray(Event[]::new));
    }

    /**
     * Damages a human fighter. Brendan "Hot Dog" Costanza's "Forced to Eject": a viper he pilots is destroyed instead.
     */
    public static void damage(GameView game, GameOps ops, int humanFighterId) {
        val pilot = forcedToEject(game, humanFighterId);
        if (pilot.isPresent()) {
            ops.player(pilot.get().number()).useAbility(FORCED_TO_EJECT);
            ops.ship(humanFighterId).destroy();
        } else {
            ops.ship(humanFighterId).damage();
        }
    }

    /**
     * @return the pilot whose fighter is destroyed when it would be damaged
     */
    public static Optional<PlayerView> forcedToEject(GameView game, int humanFighterId) {
        return game.players().stream()
                .filter(player -> player.hasAbility(FORCED_TO_EJECT))
                .filter(player -> game.boards().galactica().pilotedFighter(player.character())
                        .filter(fighter -> fighter.id() == humanFighterId)
                        .isPresent())
                .map(PlayerView.class::cast)
                .findFirst();
    }

    /**
     * Lee "Apollo" Adama's "Headstrong": the Skill Cards he is made to discard are random.
     */
    public static DiscardKind discardKind(GameView game, int playerNumber, DiscardKind kind) {
        return (kind == CHOSEN || kind == AT_ONCE) && game.player(playerNumber).hasAbility(HEADSTRONG)
                ? DiscardKind.HEADSTRONG
                : kind;
    }
}
