package xyz.zlatanov.frakkintoasters.event.skillcheck;

import lombok.NoArgsConstructor;
import lombok.val;
import xyz.zlatanov.frakkintoasters.event.player.DrawMutinyCardEventProcessor;
import xyz.zlatanov.frakkintoasters.event.ship.DamageVipersEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DamageVipersEventProcessor;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.ProtectTheFleetEventProcessor;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.QuickThinkingEventProcessor;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.RedTapeEventProcessor;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.ViolentOutburstsEventProcessor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.List;

import static lombok.AccessLevel.PRIVATE;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.ALERT_VIPER_PILOT;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.MORAL_DILEMMA;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.PILOTING;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.TREACHERY;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

/**
 * Which skill check ability resolves next: the current player's pick (rule 10.4.2) while one of the abilities left may
 * change what another does, otherwise the first of a fixed order, so nobody is asked for an order that changes nothing
 * (choices.md, "Skill and Quorum Cards").
 */
@NoArgsConstructor(access = PRIVATE)
final class SkillCheckAbilityOrder {

    // without "Trust Instincts", whose place the current player always picks
    static final List<SkillCardType> FIXED = List.of(
            RED_TAPE, FORCE_THEIR_HAND, ALL_HANDS_ON_DECK, IRON_WILL, QUICK_THINKING, PROTECT_THE_FLEET, DOGFIGHT,
            ESTABLISH_NETWORK, INSTALL_UPGRADES, EXPLOIT_A_WEAKNESS, VIOLENT_OUTBURSTS, A_BETTER_MACHINE, PERSONAL_VICES,
            BAIT, DRADIS_CONTACT);

    private static final int A_BETTER_MACHINE_CARDS = 2;

    /**
     * @return the abilities the current player picks the next one from: all the ones left, or one where the order
     * doesn't matter
     */
    static List<SkillCardType> next(GameView game, List<SkillCardType> left) {
        return mayMatter(game, left) ? left : FIXED.stream().filter(left::contains).limit(1).toList();
    }

    private static boolean mayMatter(GameView game, List<SkillCardType> left) {
        return changesTheCards(game, left)
                || left.contains(PROTECT_THE_FLEET) && ProtectTheFleetEventProcessor.mayActivate(game)
                && (left.contains(BAIT) || left.contains(DRADIS_CONTACT) || movesAPilot(game, left))
                || left.contains(PERSONAL_VICES) && personalVicesMeetsAnotherDraw(game, left);
    }

    // A card that leaves the check doesn't resolve its ability, and one that comes in does.
    private static boolean changesTheCards(GameView game, List<SkillCardType> left) {
        return left.contains(TRUST_INSTINCTS)
                || left.contains(QUICK_THINKING)
                && game.activeSkillCheck().dividedCards().stream().anyMatch(QuickThinkingEventProcessor::canTake)
                || left.contains(DOGFIGHT)
                && !DamageVipersEventProcessor.candidates(game, DamageVipersEvent.Area.SPACE_OR_RESERVES).isEmpty()
                || left.contains(RED_TAPE) && redTapeStopsAnother(game, left)
                || left.contains(FORCE_THEIR_HAND) && forceTheirHandMeetsAnother(game, left);
    }

    // "Exploit a Weakness" is a 5 itself, and "Protect the Fleet" counts the piloting strength.
    private static boolean redTapeStopsAnother(GameView game, List<SkillCardType> left) {
        return left.contains(EXPLOIT_A_WEAKNESS)
                || left.contains(PROTECT_THE_FLEET) && ProtectTheFleetEventProcessor.mayActivate(game)
                && game.activeSkillCheck().dividedCards().stream()
                .anyMatch(card -> card.type().color() == PILOTING && RedTapeEventProcessor.discards(card));
    }

    // A revealed Cylon plays no card. "Red Tape" may discard the one a human plays, "Personal Vices" gives him another,
    // and Lee Adama's "Moral Dilemma" costs him 2 when he draws for "Exploit a Weakness". What the card brings is judged
    // again.
    private static boolean forceTheirHandMeetsAnother(GameView game, List<SkillCardType> left) {
        val current = game.currentPlayer();
        return current.isHuman() && (left.contains(PERSONAL_VICES)
                || !current.skillCards().isEmpty() && (left.contains(RED_TAPE)
                || left.contains(EXPLOIT_A_WEAKNESS) && current.hasAbility(MORAL_DILEMMA)));
    }

    // "Protect the Fleet" activates an unmanned viper: a pilot sent to "Sickbay" or the "Brig" leaves his in the
    // "Reserves", and Lee "Apollo" Adama boards the one it launches from a Galactica location, "Sickbay" too, but not
    // from the "Brig".
    private static boolean movesAPilot(GameView game, List<SkillCardType> left) {
        return game.players().stream()
                .filter(player -> player.hasAbility(ALERT_VIPER_PILOT)
                        || game.boards().galactica().pilotedFighter(player.character()).isPresent())
                .anyMatch(player -> isMoved(game, player, left));
    }

    private static boolean isMoved(GameView game, PlayerView player, List<SkillCardType> left) {
        val isCurrent = player.number() == game.turn().currentPlayerNumber();
        val mutinyCards = (left.contains(EXPLOIT_A_WEAKNESS) ? 1 : 0)
                + (isCurrent && left.contains(PERSONAL_VICES) ? 1 : 0)
                + (isCurrent && left.contains(FORCE_THEIR_HAND) ? 1 : 0);
        return isCurrent && left.contains(VIOLENT_OUTBURSTS) && ViolentOutburstsEventProcessor.sendsCurrentPlayer(game)
                || DrawMutinyCardEventProcessor.sentToBrigBy(game, player, mutinyCards);
    }

    // Lee Adama's "Moral Dilemma" discards 2 Skill Cards for the Mutiny Card of "Exploit a Weakness", among them the
    // Treachery Card he drew before it. "A Better Machine" draws from the same deck, which may not hold enough for both.
    private static boolean personalVicesMeetsAnotherDraw(GameView game, List<SkillCardType> left) {
        val players = game.players();
        val drawn = A_BETTER_MACHINE_CARDS + players.stream().filter(PlayerView::isHuman).count();
        return left.contains(EXPLOIT_A_WEAKNESS) && players.stream().anyMatch(player -> player.hasAbility(MORAL_DILEMMA))
                || left.contains(A_BETTER_MACHINE) && game.decks().skillCardsLeft(TREACHERY) < drawn;
    }
}
