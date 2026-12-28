package xyz.zlatanov.frakkintoasters.engine.pass;

import lombok.NoArgsConstructor;
import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.engine.answer.Pick;
import xyz.zlatanov.frakkintoasters.engine.pass.PassOffer.AnswerPass;
import xyz.zlatanov.frakkintoasters.engine.pass.PassOffer.Offer;
import xyz.zlatanov.frakkintoasters.engine.pass.PassOffer.OptionPass;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.EventSources;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.Followup.Single;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.TiebreakInterruptCardsEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.TiebreakCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.interrupt.PlayedInterruptCard;
import xyz.zlatanov.frakkintoasters.state.skill.PlayedCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.view.DieRollView;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static lombok.AccessLevel.PRIVATE;
import static xyz.zlatanov.frakkintoasters.engine.pass.PassMode.ASK;
import static xyz.zlatanov.frakkintoasters.engine.pass.PassMode.KEEP_FIRST;
import static xyz.zlatanov.frakkintoasters.engine.pass.PassToggles.MISSED;
import static xyz.zlatanov.frakkintoasters.engine.pass.PassToggles.TIEBREAK_POLICY;

/**
 * Whether an input offers only what the toggles skip, and its pass: of an interrupt window, a card played before a
 * skill check, the cards put into one, an optional character ability or a Quorum Card held in play. It adds no rule: it reads the legal
 * answers, which the processors judged.
 */
@NoArgsConstructor(access = PRIVATE)
public final class AutoPass {

    // an answer of the decision, or an option of the choice with the answer of its decision, if it is the chooser's
    private record Move(Followup option, Event event, boolean submits, Pick pick) {
    }

    /**
     * @param topic the event that queued the decision, null without one
     * @return the pass of a decision that offers only what a toggle can skip, whatever the toggles say
     */
    public static Optional<PassOffer> offer(GameView game, PlayerDecisionEvent<?> decision, LegalAnswers answers,
                                            Event topic) {
        val roll = game.turn().dieRoll();
        val all = moves(answers, null);
        if (decision.action() == PlayInterruptCardEvent.class) {
            return interruptPass(all, roll);
        }
        if (decision.action() == PlayCardsBeforeSkillCheckEvent.class) {
            return beforeCheckPass(all, answers);
        }
        if (decision.action() == PlayCardsIntoSkillCheckEvent.class) {
            return intoCheckPass(decision.playerNumber(), all, answers);
        }
        return abilityPass(game, decision.playerNumber(), all, topic, roll);
    }

    /**
     * @param answersOf the answers of the chooser's decision an option asks, empty where the search couldn't judge
     *                  every class, so it may have missed one
     * @param topic     the event that queued the choice, null without one
     * @return the pass of a choice that offers only what a toggle can skip, whatever the toggles say
     */
    public static Optional<PassOffer> offer(GameView game, int chooser, List<Followup> options,
                                            Function<PlayerDecisionEvent<?>, Optional<LegalAnswers>> answersOf,
                                            Event topic) {
        val all = new ArrayList<Move>();
        for (val option : options) {
            if (option instanceof Single(PlayerDecisionEvent<?> decision) && decision.playerNumber() == chooser) {
                val answers = answersOf.apply(decision);
                if (answers.isEmpty()) {
                    return Optional.empty();
                }
                val asked = moves(answers.get(), option);
                if (!asked.isEmpty()) {
                    all.addAll(asked);
                    continue;
                }
            }
            // an option without answers is picked as it is, and the decision it asks comes next
            val event = option instanceof Single(Event single) && !(single instanceof PlayerDecisionEvent<?>)
                    ? single
                    : null;
            all.add(new Move(option, event, false, null));
        }
        return abilityPass(game, chooser, all, topic, game.turn().dieRoll());
    }

    /**
     * @return whether the toggles send the pass: not while the input offers anything they ask about
     */
    public static boolean skips(PassModes modes, PassOffer offer) {
        return offer.offers().stream()
                .allMatch(offered -> offered.toggles().stream().anyMatch(toggle -> modes.modeOf(toggle) != ASK));
    }

    /**
     * The tie of an interrupt window's cards as {@link PassToggles#TIEBREAK_POLICY} settles it. It is no
     * {@link #offer}, as nothing is passed: the projection shows none.
     *
     * @return the option that keeps, of each conflict, the card of the player closest to the chooser in turn order, his
     * own last. Empty for any other choice, and where he is asked
     */
    public static Optional<PassOffer> tiebreak(GameView game, int chooser, List<Followup> options, PassModes modes) {
        if (modes.modeOf(TIEBREAK_POLICY) != KEEP_FIRST || !options.stream().allMatch(AutoPass::keepsTiedCards)) {
            return Optional.empty();
        }
        return options.stream()
                .min(Comparator.comparingInt(option -> seatsAfter(game, chooser,
                        tiedCardsKept(option).stream().mapToInt(PlayedInterruptCard::playerNumber))))
                .map(option -> new OptionPass(option, List.of(new Offer(TIEBREAK_POLICY, List.of()))));
    }

    /**
     * The tie of the cards played before a skill check, settled as an interrupt window's where only copies of one card
     * tie. Different cards (two Reckless ones, or one and "Restore Order") do different things, so he is asked, about
     * every conflict of the check, as one answer settles them all.
     *
     * @return the answer that keeps the closest player's card of each conflict. Empty for any other decision, and where
     * the player is asked
     */
    public static Optional<PassOffer> tiebreak(GameView game, PlayerDecisionEvent<?> decision, LegalAnswers answers,
                                               PassModes modes) {
        if (modes.modeOf(TIEBREAK_POLICY) != KEEP_FIRST || decision.action() != TiebreakCardsBeforeSkillCheckEvent.class
                || !game.activeSkillCheck().playedBeforeConflicts().stream().allMatch(AutoPass::copiesOfOneCard)) {
            return Optional.empty();
        }
        return answers.events().stream()
                .min(Comparator.comparingInt(answer -> seatsAfter(game, decision.playerNumber(),
                        ((TiebreakCardsBeforeSkillCheckEvent) answer).keptCards().stream().mapToInt(PlayedCard::playerNumber))))
                .map(answer -> new AnswerPass(answer, List.of(new Offer(TIEBREAK_POLICY, List.of()))));
    }

    private static boolean copiesOfOneCard(List<PlayedCard> conflict) {
        return conflict.stream().map(card -> card.skillCard().type()).distinct().count() == 1;
    }

    private static boolean keepsTiedCards(Followup option) {
        return option instanceof Single(TiebreakInterruptCardsEvent ignored);
    }

    private static List<PlayedInterruptCard> tiedCardsKept(Followup option) {
        return option instanceof Single(TiebreakInterruptCardsEvent(var kept)) ? kept : List.of();
    }

    // Of each player 0 for the one to the chooser's left, who is next in turn order (rule 8.1), and the most for the
    // chooser. There is an answer for every way to keep one card per conflict, so the least sum keeps the closest
    // player's of each.
    private static int seatsAfter(GameView game, int chooser, IntStream players) {
        return players.map(player -> Math.floorMod(player - chooser - 1, game.allPlayers().size())).sum();
    }

    private static List<Move> moves(LegalAnswers answers, Followup option) {
        return Stream.concat(
                answers.events().stream().map(event -> new Move(option, event, true, null)),
                answers.shapes().stream().map(shape -> new Move(option, shape.example(), true, shape.pick()))
        ).toList();
    }

    // each card the player may play and the ability he may use with them, and the answer without any
    private static Optional<PassOffer> interruptPass(List<Move> all, DieRollView roll) {
        val pass = all.stream().filter(move -> move.pick() == null && playsNothing(move)).findFirst();
        if (pass.isEmpty()) {
            return Optional.empty();
        }
        val played = all.stream().filter(move -> move != pass.get()).toList();
        if (played.isEmpty() || played.stream().anyMatch(AutoPass::playsNothing)) {
            return Optional.empty();
        }
        val types = played.stream().flatMap(move -> cardsOf(move).stream()).distinct().toList();
        if (!PassToggles.INTERRUPT_CARDS.containsAll(types)) {
            return Optional.empty(); // "Maximum Firepower", the reroll of his own attack: no toggle skips it
        }
        val abilities = played.stream().flatMap(move -> sourceOf(move).stream()).distinct();
        val toggles = Stream.concat(types.stream().map(PassToggles::card),
                abilities.map(ability -> PassToggles.of(ability).orElseThrow()));
        return Optional.of(new AnswerPass(pass.get().event(), toggles.map(toggle -> offerOf(toggle, roll)).toList()));
    }

    private static boolean playsNothing(Move move) {
        return cardsOf(move).isEmpty() && sourceOf(move).isEmpty();
    }

    private static List<SkillCardType> cardsOf(Move move) {
        return move.event() instanceof PlayInterruptCardEvent play && play.cards() != null
                ? play.cards().stream().map(SkillCard::type).toList()
                : List.of();
    }

    // The cards he may play, and the answer with none of them. The search lists that one as an event, and its shapes
    // pick one card at least.
    private static Optional<PassOffer> beforeCheckPass(List<Move> all, LegalAnswers answers) {
        val types = all.stream()
                .flatMap(move -> move.pick() != null ? move.pick().elements().stream() : cardsOf(move.event()).stream())
                .filter(SkillCard.class::isInstance)
                .map(card -> ((SkillCard) card).type())
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        val listed = all.stream().filter(move -> move.pick() == null && cardsOf(move.event()).isEmpty()).findFirst();
        if (listed.isEmpty() || types.isEmpty() || !answers.covers(listed.get().event())) {
            return Optional.empty();
        }
        return Optional.of(new AnswerPass(listed.get().event(),
                types.stream().map(type -> new Offer(PassToggles.card(type), List.of())).toList()));
    }

    // The answer without a card, where he may put one in: without any, his only answer is no offer.
    private static Optional<PassOffer> intoCheckPass(int player, List<Move> all, LegalAnswers answers) {
        val none = new PlayCardsIntoSkillCheckEvent(player, List.of());
        val anyCard = all.stream().anyMatch(move -> move.pick() != null
                ? move.pick().max() > 0 && !move.pick().elements().isEmpty()
                : move.event() instanceof PlayCardsIntoSkillCheckEvent(var ignored, var cards) && cards != null
                && !cards.isEmpty());
        if (!anyCard || !answers.covers(none)) {
            return Optional.empty();
        }
        return Optional.of(new AnswerPass(none, List.of(new Offer(PassToggles.CARDS_INTO_CHECK, List.of()))));
    }

    private static List<SkillCard> cardsOf(Event event) {
        return event instanceof PlayCardsBeforeSkillCheckEvent(var ignored, var cards) && cards != null
                ? cards
                : List.of();
    }

    /**
     * The offer of an optional ability or of a Quorum Card held in play: answers that use the one source, and a single
     * other to go on without it (a {@code NoOpEvent}, or the event that follows, e.g. the Crisis Card "Secret Destiny"
     * would replace or the discard "For Love" would make smaller). What comes after a use is no offer, though it looks
     * alike: an input the use itself queued (the cards "Fast Learner" took, into the check or not), and a miracle
     * ability's once its player has no token left.
     */
    private static Optional<PassOffer> abilityPass(GameView game, int player, List<Move> all, Event topic,
                                                   DieRollView roll) {
        val sources = all.stream().map(AutoPass::sourceOf).toList();
        val others = new ArrayList<Move>();
        for (int at = 0; at < all.size(); at++) {
            if (sources.get(at).isEmpty()) {
                others.add(all.get(at));
            }
        }
        val used = sources.stream().flatMap(Optional::stream).distinct().toList();
        if (others.size() != 1 || used.size() != 1) {
            return Optional.empty();
        }
        val pass = others.getFirst();
        // the pass is sent as it is: neither a part still to pick nor an option with its decision's answer
        if (pass.pick() != null || (pass.option() != null && pass.submits())) {
            return Optional.empty();
        }
        val source = used.getFirst();
        val spent = source instanceof CharacterAbility ability && ability.isMiracle()
                && game.player(player).miracleTokens() == 0;
        if (spent || queuedByItsUse(source, topic)) {
            return Optional.empty();
        }
        val offers = List.of(offerOf(PassToggles.of(source).orElseThrow(), roll));
        return Optional.of(pass.option() == null
                ? new AnswerPass(pass.event(), offers)
                : new OptionPass(pass.option(), offers));
    }

    /**
     * The ability or Quorum Card a move uses: its event's {@code @Source}, or an ability it names (an interrupt
     * window's answers). An ability of another kind, taken as an action or always in effect, is none.
     */
    private static Optional<Enum<?>> sourceOf(Move move) {
        val type = move.event() != null ? move.event().getClass() : decisionAction(move.option());
        if (type == null) {
            return Optional.empty();
        }
        val source = EventSources.usedWith(type).filter(named -> PassToggles.of(named).isPresent());
        if (source.isPresent() || move.event() == null || !type.isRecord()) {
            return source;
        }
        return Arrays.stream(type.getRecordComponents())
                .filter(component -> component.getType() == CharacterAbility.class)
                .map(component -> valueOf(component, move.event()))
                .filter(value -> value instanceof CharacterAbility ability && PassToggles.isSkippable(ability))
                .<Enum<?>>map(CharacterAbility.class::cast)
                .findFirst();
    }

    private static Class<?> decisionAction(Followup option) {
        return option instanceof Single(PlayerDecisionEvent<?> decision) ? decision.action() : null;
    }

    private static Object valueOf(RecordComponent component, Event event) {
        try {
            return component.getAccessor().invoke(event);
        } catch (IllegalAccessException | InvocationTargetException e) {
            throw new IllegalStateException("A record's accessor reads its component", e);
        }
    }

    /**
     * Whether the event that queued the input is a use of the source: an input that follows a use, not one that offers
     * it. An ability's offer is queued by what lets it be used (a launch, a check), or by its own {@code OfferXxxEvent},
     * which names the ability too.
     */
    private static boolean queuedByItsUse(Enum<?> source, Event topic) {
        if (topic == null || topic.getClass().getSimpleName().startsWith("Offer")) {
            return false;
        }
        return EventSources.usedWith(topic.getClass()).filter(source::equals).isPresent();
    }

    // a toggle's offer with the narrower toggles that apply to the turn's roll
    private static Offer offerOf(String toggle, DieRollView roll) {
        return new Offer(toggle, PassToggles.contextsOf(toggle).stream()
                .filter(key -> appliesTo(PassToggles.contextOf(key), roll))
                .toList());
    }

    // what has a roll context is offered in a roll's windows, on the turn's roll
    private static boolean appliesTo(String context, DieRollView roll) {
        if (roll == null) {
            return false;
        }
        if (MISSED.equals(context)) {
            return Integer.valueOf(0).equals(roll.outcome());
        }
        return context.equals(PassToggles.rollContext(roll));
    }
}
