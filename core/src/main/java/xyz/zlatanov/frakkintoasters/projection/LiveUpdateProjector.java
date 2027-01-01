package xyz.zlatanov.frakkintoasters.projection;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.AutoPassed;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ChoiceMade;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.EventInjected;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.FactRecorded;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.OnlyAnswerTaken;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ScopeClosed;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ScopeOpened;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.TimeAdded;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.Undone;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.WaitRevealed;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.*;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.*;
import xyz.zlatanov.frakkintoasters.state.PlayerPile;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckPile;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static xyz.zlatanov.frakkintoasters.engine.journal.Journal.ROOT_SCOPE;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.BASESTAR_DAMAGE;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.GALACTICA_DAMAGE;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.PEGASUS_DAMAGE;

/**
 * Most facts are public and pass as they are. A fact with cards follows the rules of {@link GameProjector}: a player's
 * cards show to him, the others see how many (a draw from a Skill Card deck names its color by the deck). A shuffle never
 * shows its order, and a draw only a count, because the fact that says where the cards went decides who sees them. An
 * event shows its name and its actor, and its fields when they are public ({@link Disclosure}). The scope of a secret
 * event shows only to its actor, and so does that the engine took an answer itself. Followups never show. Once the game
 * has ended, everything shows.
 */
final class LiveUpdateProjector {

    private final List<JournalEntry> journal;
    private final List<Instant>      times;
    private final Viewer             viewer;
    private final boolean            seesEverything;

    private final Map<Character, Integer> playerOf = new HashMap<>();
    private       Character               president;
    private final Map<Integer, List<SkillCard>> playedBefore = new TreeMap<>();

    private final List<LogEntry>       entries = new ArrayList<>();
    private       ScopeOpened          openScope;
    private       Instant              openScopeAt;
    private       boolean              openScopeHidden;
    private       boolean              openScopeAutomatic;
    private       boolean              nextScopeAutomatic;
    private       List<FactProjection> facts;

    LiveUpdateProjector(List<JournalEntry> journal, List<Instant> times, Viewer viewer) {
        this.journal = journal;
        this.times = times;
        this.viewer = viewer;
        this.seesEverything = journal.stream()
                .anyMatch(entry -> entry instanceof FactRecorded(int ignored, GameFact.GameEnded ignoredFact))
                || viewer.seesEverything();
    }

    LiveUpdateProjection project(int from) {
        for (int i = 0; i < journal.size(); i++) {
            val entry = journal.get(i);
            if (i >= from) {
                project(entry, i < times.size() ? times.get(i) : null);
            }
            learn(entry);
        }
        if (openScope != null && !openScopeHidden) {
            entries.add(scopeLog()); // the entries end inside a scope
        }
        return new LiveUpdateProjection(List.copyOf(entries));
    }

    // Counted as project() makes them, without what they hold: each new message of the chat asks for every viewer.
    List<Integer> entriesBefore(List<Integer> points) {
        val before = new int[journal.size() + 1];
        var hidden = false;
        for (int i = 0; i < journal.size(); i++) {
            val entry = journal.get(i);
            if (entry instanceof ScopeOpened opened) {
                hidden = hides(opened);
            }
            val shown = switch (entry) {
                case ScopeClosed ignored -> !hidden;
                case Undone ignored -> true;
                case WaitRevealed ignored -> true;
                case TimeAdded ignored -> true;
                case ChoiceMade ignored -> true;
                case ScopeOpened ignored -> false;
                case FactRecorded ignored -> false;
                case EventInjected ignored -> false;
                case OnlyAnswerTaken ignored -> false;
                case AutoPassed ignored -> false;
            };
            before[i + 1] = before[i] + (shown ? 1 : 0);
        }
        return points.stream().map(point -> before[Math.min(point, journal.size())]).toList();
    }

    // a decision the engine skipped is its scope's event: nothing happened, and it may have been a secret one
    private boolean hides(ScopeOpened opened) {
        return opened.event() instanceof PlayerDecisionEvent<?>
                || opened.event() != null && Disclosure.isSecret(opened.event()) && !sees(opened.actor());
    }

    private void project(JournalEntry entry, Instant at) {
        switch (entry) {
            case ScopeOpened opened -> {
                openScope = opened;
                openScopeAt = at;
                openScopeHidden = hides(opened);
                openScopeAutomatic = nextScopeAutomatic && sees(opened.actor());
                nextScopeAutomatic = false;
                facts = new ArrayList<>();
            }
            case FactRecorded(int scopeId, Fact fact) -> {
                if (openScope == null || openScope.scopeId() != scopeId) {
                    // a fact outside a scope of these entries
                    openScope = new ScopeOpened(scopeId, ROOT_SCOPE, null, ROOT_SCOPE);
                    openScopeAt = at;
                    openScopeHidden = false;
                    openScopeAutomatic = false;
                    facts = new ArrayList<>();
                }
                if (!openScopeHidden) {
                    facts.add(fact(fact));
                }
            }
            case ScopeClosed ignored -> {
                if (openScope != null && !openScopeHidden) {
                    entries.add(scopeLog());
                }
                openScope = null;
            }
            // the scope of the injected event follows, and shows it
            case EventInjected ignored -> {
            }
            // the scope of the answer follows
            case OnlyAnswerTaken ignored -> nextScopeAutomatic = true;
            // the pass logs as the player's own answer: an auto-pass is never shown
            case AutoPassed ignored -> {
            }
            case Undone(Integer playerNumber) -> entries.add(new UndoLog(playerNumber, at));
            case WaitRevealed(Integer playerNumber, var waitedFor) ->
                    entries.add(new WaitRevealedLog(playerNumber, waitedFor, at));
            case TimeAdded(Integer playerNumber, boolean voted, int minutes) ->
                    entries.add(new TimeAddedLog(playerNumber, voted, minutes, at));
            case ChoiceMade(int scopeId, int chooser, var option) ->
                    entries.add(new ChoiceLog(scopeId, chooser,
                            seesEverything || viewer.is(chooser) || Disclosure.isPublic(option) ? option : null, at));
        }
    }

    private ScopeLog scopeLog() {
        val event = openScope.event();
        return new ScopeLog(openScope.scopeId(), openScope.parentId(), openScope.actor(),
                event == null ? null : event.getClass(),
                event != null && (seesEverything || Disclosure.isPublic(event)) ? event : null,
                List.copyOf(facts), openScopeAutomatic, openScopeAt);
    }

    private void learn(JournalEntry entry) {
        if (!(entry instanceof FactRecorded(int ignored, Fact fact))) {
            return;
        }
        switch (fact) {
            case PlayerFact.CharacterSelected f -> playerOf.put(f.character(), f.playerNumber());
            case PlayerFact.CharacterRemoved f -> playerOf.remove(f.character());
            case TitleFact.PresidentAssigned f -> president = f.character();
            case SkillCheckFact.SkillCheckStarted ignoredFact -> playedBefore.clear();
            case SkillCheckFact.CardsPlayedBefore f -> playedBefore.computeIfAbsent(f.playerNumber(), ignoredPlayer -> new ArrayList<>())
                    .addAll(f.cards());
            case SkillCheckFact.SkillCheckEnded ignoredFact -> playedBefore.clear();
            default -> {
            }
        }
    }

    private boolean sees(int player) {
        return seesEverything || viewer.is(player);
    }

    private boolean seesPresidentsHand() {
        return seesEverything || president != null && playerOf.containsKey(president) && viewer.is(playerOf.get(president));
    }

    /* the rule of each fact: exhaustive, so a new fact doesn't compile until it has one */

    private FactProjection fact(Fact fact) {
        return switch (fact) {
            case BoardFact f -> shown(f);
            case DeckFact f -> deckFact(f);
            case GameFact.GameStarted f ->
                    shown(new GameFact.GameStarted(f.playerCount(), f.objective(), f.options().withoutStartAsCylon()));
            case GameFact.BanPicked f -> sees(f.playerNumber())
                    ? shown(f)
                    : new Hidden(f.getClass(), f.playerNumber(), null, null, null, null, 1, null);
            case GameFact f -> shown(f);
            case InterruptFact f -> interruptFact(f);
            case MissionFact f -> missionFact(f);
            case PlayerFact f -> playerFact(f);
            case ShipFact f -> shown(f);
            case SkillCheckFact f -> skillCheckFact(f);
            case TitleFact f -> titleFact(f);
            case TraumaFact f -> traumaFact(f);
            case AllyFact f -> shown(f); // the Ally Cards lie face up, and an encounter reveals its token
            case CrossroadsFact f -> crossroadsFact(f);
            case NewCapricaFact f -> newCapricaFact(f);
        };
    }

    // The civilian ships' stacks lie face down: the others learn how many ships the Locked stack takes, not which ones or
    // in what order, nor which ship a Cylon saw at the "Shipyard" and where he put it (choices.md).
    private FactProjection newCapricaFact(NewCapricaFact fact) {
        if (seesEverything) {
            return shown(fact);
        }
        return switch (fact) {
            case NewCapricaFact.PhaseStarted f -> shown(f);
            // how many cards the new Crisis deck has, not their order, nor what the old one held
            case NewCapricaFact.CrisisDeckReplaced f -> hidden(f, null, null, DeckId.CRISIS, null, null, f.drawPile());
            case NewCapricaFact.ShipsLocked f -> hidden(f, null, null, null, null, null, f.ships());
            case NewCapricaFact.ShipPrepared f -> shown(f);
            case NewCapricaFact.LockedShipSeen f -> sees(f.playerNumber())
                    ? shown(f)
                    : hidden(f, f.playerNumber(), null, null, null, null, List.of(f.ship()));
            case NewCapricaFact.LockedShipPutBack f -> sees(f.playerNumber())
                    ? shown(f)
                    : new Hidden(f.getClass(), f.playerNumber(), null, null, null, null, 1, null);
            case NewCapricaFact.OccupationForcePlaced f -> shown(f);
            case NewCapricaFact.OccupationForceMoved f -> shown(f);
            case NewCapricaFact.OccupationForceLeft f -> shown(f);
            case NewCapricaFact.OccupationForceDestroyed f -> shown(f);
            case NewCapricaFact.GalacticaReturned f -> shown(f);
            case NewCapricaFact.GalacticaLeft f -> shown(f);
        };
    }

    // A dealt Crossroads Card and a played token show to their player only, until the reveal (rule 15.3.3).
    private FactProjection crossroadsFact(CrossroadsFact fact) {
        if (seesEverything) {
            return shown(fact);
        }
        return switch (fact) {
            case CrossroadsFact.CardDealt f -> sees(f.playerNumber())
                    ? shown(f)
                    : new Hidden(f.getClass(), f.playerNumber(), null, null, null, null, 1, null);
            case CrossroadsFact.TokenPlayed f -> sees(f.playerNumber())
                    ? shown(f)
                    : new Hidden(f.getClass(), f.playerNumber(), null, null, null, null, 1, null);
            case CrossroadsFact.PhaseStarted f -> shown(f);
            case CrossroadsFact.CardRevealed f -> shown(f);
            case CrossroadsFact.ResultChosen f -> shown(f);
            case CrossroadsFact.TrialCleared f -> shown(f);
            case CrossroadsFact.TrialTokensShown f -> shown(f);
            case CrossroadsFact.TrialTokensDiscarded f -> shown(f);
            case CrossroadsFact.TokensBoxed f -> shown(f);
            case CrossroadsFact.PhaseEnded f -> shown(f);
        };
    }

    // A player's trauma tokens show to him, a disaster to everyone (rule 4.5.3). The tokens on the locations and in
    // the pool show to nobody.
    private FactProjection traumaFact(TraumaFact fact) {
        if (seesEverything) {
            return shown(fact);
        }
        return switch (fact) {
            case TraumaFact.PoolFilled f -> shown(f);
            case TraumaFact.TokenDrawn f -> sees(f.playerNumber())
                    ? shown(f)
                    : new Hidden(f.getClass(), f.playerNumber(), null, null, null, null, 1, f.from());
            case TraumaFact.TokenRevealed f -> shown(f);
            case TraumaFact.TokensDiscarded f -> sees(f.playerNumber()) || f.tokens().stream().allMatch(TraumaToken.DISASTER::equals)
                    ? shown(f)
                    : hidden(f, f.playerNumber(), null, null, null, null, f.tokens());
            // the token a player puts on an ally shows to him; a pool token to nobody (choices.md)
            case TraumaFact.TokenPlacedOnAlly f -> f.placedBy() != null && sees(f.placedBy())
                    ? shown(f)
                    : new Hidden(f.getClass(), f.placedBy(), null, null, null, null, 1, f.card().location());
            case TraumaFact.TokenPlacedOnLocation f -> new Hidden(f.getClass(), null, null, null, null, null, 1, f.location());
            case TraumaFact.LocationTokenDiscarded f -> new Hidden(f.getClass(), null, null, null, null, null, 1, f.location());
        };
    }

    // The Mission Cards lie face up, but a shuffle never shows its order.
    private FactProjection missionFact(MissionFact fact) {
        if (fact instanceof MissionFact.ShuffledBack f && !seesEverything) {
            return hidden(f, null, null, DeckId.MISSION, null, null, f.drawOrder());
        }
        return shown(fact);
    }

    private FactProjection deckFact(DeckFact fact) {
        if (seesEverything) {
            return shown(fact);
        }
        return switch (fact) {
            case DeckFact.DeckShuffled f -> hidden(f, null, null, f.deck(), null, null, f.drawOrder());
            case DeckFact.CardsPulled f -> hidden(f, null, null, f.deck(), null, null, f.cards());
            case DeckFact.CardsDrawn f -> hidden(f, null, null, f.deck(), null, null, f.cards());
            // a card put back on a deck is known to who looked at it, a damage token is known to everyone
            case DeckFact.CardsAddedOnTop f -> isDamage(f.deck()) ? shown(f) : hidden(f, null, null, f.deck(), null, null, f.cards());
            case DeckFact.CardsAddedToBottom f -> isDamage(f.deck()) ? shown(f) : hidden(f, null, null, f.deck(), null, null, f.cards());
            case DeckFact.CardsDiscarded f -> Disclosure.FACEDOWN_DISCARDS.contains(f.deck())
                    ? hidden(f, null, null, f.deck(), null, null, f.cards())
                    : shown(f);
            // taken from the discard pile, which everyone sees where it lies face up
            case DeckFact.DiscardsPulled f -> Disclosure.FACEDOWN_DISCARDS.contains(f.deck())
                    ? hidden(f, null, null, f.deck(), null, null, f.cards())
                    : shown(f);
            // a card that leaves the game was played face up
            case DeckFact.CardsRemovedFromGame f -> shown(f);
        };
    }

    private FactProjection interruptFact(InterruptFact fact) {
        return switch (fact) {
            // face down until the window closes, when InterruptCardResolved and InterruptCardReturned show it
            case InterruptFact.InterruptCardPlayed f -> sees(f.card().playerNumber())
                    ? shown(f)
                    : hidden(f, f.card().playerNumber(), null, null, null, null, List.of(f.card().card()));
            case InterruptFact.InterruptWindowOpened f -> shown(f);
            case InterruptFact.InterruptCardReturned f -> shown(f);
            case InterruptFact.InterruptCardResolved f -> shown(f);
            case InterruptFact.InterruptWindowClosed f -> shown(f);
            case InterruptFact.RaidersWillMiss f -> shown(f);
            case InterruptFact.RaiderMissed f -> shown(f);
            // secret until the window closes, when RollAbilityResolved or RollAbilityWithdrawn shows it
            case InterruptFact.RollAbilityUsed f -> sees(f.ability().playerNumber())
                    ? shown(f)
                    : hidden(f, f.ability().playerNumber(), null, null, null, null, List.of());
            case InterruptFact.RollAbilityWithdrawn f -> shown(f);
            case InterruptFact.RollAbilityResolved f -> shown(f);
        };
    }

    private FactProjection playerFact(PlayerFact fact) {
        return switch (fact) {
            case PlayerFact.CardsGained f -> sees(f.playerNumber())
                    ? shown(f)
                    : hidden(f, f.playerNumber(), null, null, f.pile(), null, f.cards());
            case PlayerFact.CardsLost f -> sees(f.playerNumber())
                    ? shown(f)
                    : hidden(f, f.playerNumber(), null, null, f.pile(), null, f.cards());
            // "the owner of the Loyalty Cards is allowed to know which cards are being looked at" (FAQ)
            case PlayerFact.LoyaltyCardSeen f -> sees(f.playerNumber()) || sees(f.targetPlayerNumber())
                    ? shown(f)
                    : hidden(f, f.playerNumber(), f.targetPlayerNumber(), null, PlayerPile.LOYALTY, null, List.of(f.card()));
            case PlayerFact.FinalFiveCardShown f -> shown(f);
            case PlayerFact.CardsSeen f -> sees(f.playerNumber())
                    ? shown(f)
                    : hidden(f, f.playerNumber(), null, f.deck(), null, null, f.cards());
            case PlayerFact.CharacterSelected f -> shown(f);
            case PlayerFact.CharacterMoved f -> shown(f);
            case PlayerFact.CharacterRemovedFromBoards f -> shown(f);
            case PlayerFact.CharacterRemoved f -> shown(f);
            case PlayerFact.MiracleTokenGained f -> shown(f);
            case PlayerFact.MiracleTokenLost f -> shown(f);
            case PlayerFact.AbilityUsed f -> shown(f);
            case PlayerFact.AbilityLost f -> shown(f);
            case PlayerFact.AbilityTriggered f -> shown(f);
            case PlayerFact.AbilityTriggerCleared f -> shown(f);
            case PlayerFact.LoyaltyCardRevealed f -> shown(f);
            case PlayerFact.MotiveCardRevealed f -> shown(f);
            case PlayerFact.InfiltrationStarted f -> shown(f);
            case PlayerFact.InfiltrationEnded f -> shown(f);
            case PlayerFact.Eliminated f -> shown(f);
            // that he looked at the ship is public, its cargo isn't in the fact
            case PlayerFact.CivilianShipRevealed f -> shown(f);
            case PlayerFact.CivilianShipForgotten f -> shown(f);
            case PlayerFact.OwnTurnStarted f -> shown(f);
        };
    }

    private FactProjection skillCheckFact(SkillCheckFact fact) {
        if (seesEverything) {
            return fact instanceof SkillCheckFact.PlayedBeforeRevealed ? revealed(fact) : shown(fact);
        }
        return switch (fact) {
            case SkillCheckFact.CardsPlayedBefore f -> sees(f.playerNumber())
                    ? shown(f)
                    : hidden(f, f.playerNumber(), null, null, null, null, f.cards());
            // the face down pile: its order would tell who played which card
            case SkillCheckFact.CardsPlaced f -> f.pile() == SkillCheckPile.CARDS
                    ? hidden(f, null, null, null, null, f.pile(), f.cards())
                    : shown(f);
            case SkillCheckFact.CardsDrawn f -> f.pile() == SkillCheckPile.CARDS
                    ? hidden(f, null, null, null, null, f.pile(), f.cards())
                    : shown(f);
            case SkillCheckFact.SkillCheckStarted f -> shown(f);
            case SkillCheckFact.TargetChosen f -> shown(f);
            case SkillCheckFact.PlayedBy f -> shown(f);
            // the reveal names the cards, by who played them
            case SkillCheckFact.PlayedBeforeRevealed f -> revealed(f);
            case SkillCheckFact.CardsShown f -> shown(f);
            case SkillCheckFact.CardsLookedAt f -> sees(f.playerNumber())
                    ? shown(f)
                    : hidden(f, f.playerNumber(), null, null, null, null, f.cards());
            case SkillCheckFact.DifficultyAdjusted f -> shown(f);
            case SkillCheckFact.PoliticsCountPositive f -> shown(f);
            case SkillCheckFact.StrengthZeroed f -> shown(f);
            case SkillCheckFact.CardsDivided f -> shown(f);
            case SkillCheckFact.CardRemoved f -> shown(f);
            case SkillCheckFact.AbilityResolved f -> shown(f);
            case SkillCheckFact.EmergencyDeclared f -> shown(f);
            case SkillCheckFact.TotalStrengthDetermined f -> shown(f);
            case SkillCheckFact.ResultDetermined f -> shown(f);
            case SkillCheckFact.PassResultReplaced f -> shown(f);
            case SkillCheckFact.FailResultPrevented f -> shown(f);
            case SkillCheckFact.SkillCheckEnded f -> shown(f);
        };
    }

    private FactProjection titleFact(TitleFact fact) {
        return switch (fact) {
            case TitleFact.PresidentQuorumCardGained f -> seesPresidentsHand()
                    ? shown(f)
                    : hidden(f, president(), null, null, null, null, List.of(f.card()));
            case TitleFact.PresidentQuorumCardsLost f -> seesPresidentsHand()
                    ? shown(f)
                    : hidden(f, president(), null, null, null, null, f.cards());
            case TitleFact.PresidentAssigned f -> shown(f);
            case TitleFact.AdmiralAssigned f -> shown(f);
            case TitleFact.CagAssigned f -> shown(f);
            // the cards in play lie face up
            case TitleFact.QuorumCardPutInPlay f -> shown(f);
            case TitleFact.QuorumCardLeftPlay f -> shown(f);
        };
    }

    private Shown revealed(SkillCheckFact fact) {
        return new Shown(fact, playedBefore.entrySet().stream()
                .filter(played -> !played.getValue().isEmpty())
                .map(played -> new GameProjection.ShownCards(played.getKey(), List.copyOf(played.getValue())))
                .toList());
    }

    private Integer president() {
        return president == null ? null : playerOf.get(president);
    }

    private static boolean isDamage(DeckId deck) {
        return deck == GALACTICA_DAMAGE || deck == PEGASUS_DAMAGE || deck == BASESTAR_DAMAGE;
    }

    private static Shown shown(Fact fact) {
        return new Shown(fact);
    }

    private static Hidden hidden(Fact fact, Integer player, Integer otherPlayer, DeckId deck, PlayerPile pile,
                                 SkillCheckPile skillCheckPile, List<?> cards) {
        return new Hidden(fact.getClass(), player, otherPlayer, deck, pile, skillCheckPile, cards.size());
    }

}
