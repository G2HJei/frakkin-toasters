package xyz.zlatanov.frakkintoasters.projection;

import lombok.RequiredArgsConstructor;
import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.Fact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.ShipFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact;
import xyz.zlatanov.frakkintoasters.event.AttackViperResultEvent;
import xyz.zlatanov.frakkintoasters.event.AttackViperResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.DamageHumanFighterEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.event.character.CharacterPenalties;
import xyz.zlatanov.frakkintoasters.event.crossroads.EliminatePlayerEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.CreateLoyaltyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardRandomSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DamageChosenViperEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ReceiveSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ReceiveSkillsStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ReceiveSkillsStepEventProcessor;
import xyz.zlatanov.frakkintoasters.event.turn.StartTurnEvent;
import xyz.zlatanov.frakkintoasters.state.PlayerPile;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.function.Predicate;

import static xyz.zlatanov.frakkintoasters.projection.GameReporter.playerOf;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.*;

/**
 * The abilities no fact names, as they take effect: most of them are a sheet's negative one, e.g. a cost or a discard. The
 * ones that only forbid something ("Vanity", "Reckless") never do.
 */
@RequiredArgsConstructor
final class PassiveAbilities {

    @FunctionalInterface
    interface Counted {
        void count(int player, CharacterAbility ability);
    }

    private final Counted counted;

    // "Headstrong" makes his discards random
    private Integer discardsAtRandom;

    void open(Event event) {
        discardsAtRandom = event instanceof DiscardRandomSkillCardsEvent discard ? discard.playerNumber() : null;
    }

    void fragile(int player) {
        counted.count(player, EMOTIONALLY_FRAGILE);
    }

    // "Forced to Eject": the pilot leaves the viper before it is destroyed.
    void readBefore(GameView game, Event event, Fact fact) {
        if (!(fact instanceof ShipFact.PilotChanged(int ship, var pilot)) || pilot != null) {
            return;
        }
        val ejects = switch (event) {
            case AttackViperResultEvent ignored ->
                    AttackViperResultEventProcessor.isForcedToEject(game, ship, game.turn().dieRoll().result());
            case DamageHumanFighterEvent ignored -> CharacterPenalties.destroyedInsteadOfDamaged(game, ship);
            case DamageChosenViperEvent ignored -> CharacterPenalties.destroyedInsteadOfDamaged(game, ship);
            case null, default -> false;
        };
        if (ejects) {
            countFor(game, FORCED_TO_EJECT, player -> true);
        }
    }

    void read(GameView game, ScopeTrail scopes, Fact fact) {
        switch (fact) {
            case GameFact.TurnStarted ignored -> countFor(game, ALCOHOLIC, CharacterPenalties::discardsAsATurnStarts);
            // the Trial's reveal isn't one the card speaks of
            case PlayerFact.LoyaltyCardRevealed(int ignored, var card)
                    when card.isCylon() && !(scopes.event() instanceof EliminatePlayerEvent) ->
                    countFor(game, LIES_AND_SECRETS, CharacterPenalties::discardsForAReveal);
            case PlayerFact.CardsGained(int player, var pile, var cards) -> gained(game, scopes, game.player(player), pile, cards.size());
            case GameFact.ActionCostPaid(var player) when player != null -> costs(game.player(player), scopes.event());
            // "Stranded" keeps him off the board until his second turn
            case PlayerFact.CharacterMoved(var character, var ignored) when scopes.event() instanceof StartTurnEvent ->
                    countIf(game.player(playerOf(game, character)), STRANDED);
            case SkillCheckFact.TotalStrengthDetermined ignored -> inspires(game);
            default -> {
            }
        }
    }

    void close(GameView game, Event event, Followup followup) {
        if (discardsAtRandom != null) {
            countIf(game.player(discardsAtRandom), HEADSTRONG);
            discardsAtRandom = null;
        }
        val draws = event instanceof ReceiveSkillsStepEvent && !GameStory.queues(followup, new ReceiveSkillCardsEvent())
                || event instanceof ReceiveSkillCardsEvent && !game.turn().endedEarly();
        if (draws && game.locate(game.currentPlayer().character()).filter(Location.HUB_DESTROYED::equals).isEmpty()) {
            val ability = ReceiveSkillsStepEventProcessor.drawOf(game, game.currentPlayer()).ability();
            if (ability != null) {
                counted.count(game.currentPlayer().number(), ability);
            }
        }
    }

    private void gained(GameView game, ScopeTrail scopes, PlayerView player, PlayerPile pile, int cards) {
        if (pile == PlayerPile.LOYALTY && cards > 1 && scopes.event() instanceof CreateLoyaltyDeckEvent) {
            countIf(player, COWARD);
        } else if (pile == PlayerPile.MUTINY) {
            if (CharacterPenalties.discardsForAMutinyCard(player)) {
                counted.count(player.number(), MORAL_DILEMMA);
            }
            if (scopes.queuedBy().filter(SelectCharacterEvent.class::isInstance).isPresent()) {
                countIf(player, DISREPUTABLE);
            }
        }
    }

    private void costs(PlayerView player, Event event) {
        if (event instanceof LocationEvent activated) {
            countIf(player, TERMINAL_ILLNESS);
            if (activated.location() == Location.CYLON_FLEET) {
                countIf(player, CONFLICTED_LOYALTIES);
            }
        } else {
            countIf(player, RELUCTANT);
        }
    }

    // "Inspirational Leader", where it turns a card of strength 1
    private void inspires(GameView game) {
        val skillCheck = game.activeSkillCheck();
        if (game.oneStrengthCountsPositive() && skillCheck.dividedCards().stream()
                .anyMatch(card -> skillCheck.pileOf(card, true) != skillCheck.pileOf(card, false))) {
            countIf(game.actingPlayer(), INSPIRATIONAL_LEADER);
        }
    }

    private void countFor(GameView game, CharacterAbility ability, Predicate<PlayerView> takesEffect) {
        game.players().stream()
                .filter(player -> player.character() != null && player.hasAbility(ability) && takesEffect.test(player))
                .forEach(player -> counted.count(player.number(), ability));
    }

    private void countIf(PlayerView player, CharacterAbility ability) {
        if (player.character() != null && player.hasAbility(ability)) {
            counted.count(player.number(), ability);
        }
    }
}
