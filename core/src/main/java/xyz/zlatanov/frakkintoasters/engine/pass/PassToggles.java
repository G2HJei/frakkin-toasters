package xyz.zlatanov.frakkintoasters.engine.pass;

import lombok.NoArgsConstructor;
import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.ProcessorRegistry;
import xyz.zlatanov.frakkintoasters.event.EventSources;
import xyz.zlatanov.frakkintoasters.event.action.CharacterActionEvent;
import xyz.zlatanov.frakkintoasters.event.action.CharacterMovementEvent;
import xyz.zlatanov.frakkintoasters.state.RollKind;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.view.DieRollView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static lombok.AccessLevel.PRIVATE;
import static xyz.zlatanov.frakkintoasters.engine.pass.PassMode.*;
import static xyz.zlatanov.frakkintoasters.state.card.QuorumCard.*;
import static xyz.zlatanov.frakkintoasters.state.character.AbilityKind.TRIGGER;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.ECO_OFFICER;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.HOTSHOT;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

/**
 * The toggles a player sets: one per interrupt card, card played before a skill check, optional character ability and
 * Quorum Card held in play, one to put no card into a skill check, one that settles the ties of interrupt cards and
 * of copies of a card played before a skill check, and narrower ones for some die rolls only. A toggle is its constant as
 * {@code "SkillCardType:CALCULATIONS"}, a narrower one adds what it says of the roll, its kind or what rolls it: {@code
 * "SkillCardType:CALCULATIONS|RollKind:RAIDER_ATTACK"}, {@code "SkillCardType:CALCULATIONS|Location:MAIN_BATTERIES"}.
 * The table and the stored settings use these keys too.
 */
@NoArgsConstructor(access = PRIVATE)
public final class PassToggles {

    // the attack's roll did nothing: its outcome is the first
    public static final String MISSED    = "MISSED";

    // Putting no card into a skill check when asked. Only for a check at a time: it never passes for good, and a "Pass
    // once" it didn't use ends with the check it was set in (PassModes.usedUp).
    public static final String CARDS_INTO_CHECK = "CardsIntoSkillCheck";

    // Which of the conflicting cards of an interrupt window, or copies of a card played before a skill check, stays,
    // where the current player decides (rule 13.3): he is asked, or keeps the one of the closest other player in turn
    // order (AutoPass.tiebreak).
    public static final String TIEBREAK_POLICY = "TiebreakPolicy";

    // the cards of the interrupt windows (InterruptWindow.cards()), in the table's order
    public static final List<SkillCardType> INTERRUPT_CARDS    = List.of(STRATEGIC_PLANNING, CALCULATIONS,
            EVASIVE_MANOEUVRES, RUN_INTERFERENCE, BEST_OF_THE_BEST, MAJOR_VICTORY, POLITICAL_PROWESS, DECLARE_EMERGENCY,
            CHANGE_OF_PLANS);
    public static final List<SkillCardType> BEFORE_CHECK_CARDS = Arrays.stream(SkillCardType.values())
            .filter(SkillCardType::playableBeforeSkillCheck)
            .toList();
    // "Assign Arbitrator" and "Assign Chief of Staff" ask their holder at each check they can change, "Probation" the
    // President whenever its holder puts cards into a check
    public static final List<QuorumCard>    QUORUM_CARDS       = List.of(ASSIGN_ARBITRATOR, ASSIGN_CHIEF_OF_STAFF,
            PROBATION);

    // "Action:" and "Movement:" abilities are taken among the other actions, so no toggle skips them
    private static final Set<CharacterAbility> TAKEN_AS_ACTIONS = takenAsActions();

    public static final List<CharacterAbility> ABILITIES = Arrays.stream(CharacterAbility.values())
            .filter(PassToggles::isSkippable)
            .toList();

    // The rolls with toggles of their own, apart from any other roll, by what rolls them (RollSource.source()): both
    // abilities of "Basestar Bridge" that roll share one.
    public static final List<Enum<?>> OWN_ROLLS = List.of(LAUNCH_SCOUT, Location.MAIN_BATTERIES, Location.PEGASUS_CIC,
            Location.BASESTAR_BRIDGE);

    // what a toggle takes unless modesOf says otherwise
    public static final List<PassMode> PASS_MODES = List.of(ASK, PASS);

    // any other roll last
    private static final List<String> ROLLS = Stream.of(
                    Arrays.stream(RollKind.values()).filter(kind -> kind != RollKind.OTHER).map(PassToggles::rollKind),
                    OWN_ROLLS.stream().map(PassToggles::rolledBy),
                    Stream.of(rollKind(RollKind.OTHER)))
            .flatMap(rolls -> rolls)
            .toList();

    /*
     * Only "Calculations" and "Evasive Manoeuvres" read the result: they are played after the roll. Helo's reroll after a
     * roll on his turn and Kat's card instead of one in her Action step are offered on a roll too (RollAbilities).
     */
    private static final Map<String, List<String>> CONTEXTS = Map.of(
            card(STRATEGIC_PLANNING), ROLLS,
            card(CALCULATIONS), ROLLS,
            card(EVASIVE_MANOEUVRES), List.of(MISSED),
            ability(ECO_OFFICER), ROLLS,
            ability(HOTSHOT), ROLLS);

    private static final List<String> ALL   = everyToggle();
    private static final Set<String>  KNOWN = Set.copyOf(ALL);

    public static String card(SkillCardType type) {
        return "SkillCardType:" + type.name();
    }

    public static String ability(CharacterAbility ability) {
        return "CharacterAbility:" + ability.name();
    }

    public static String quorumCard(QuorumCard card) {
        return "QuorumCard:" + card.name();
    }

    public static String rollKind(RollKind kind) {
        return "RollKind:" + kind.name();
    }

    // one of OWN_ROLLS: "Location:MAIN_BATTERIES"
    public static String rolledBy(Enum<?> source) {
        return source.getDeclaringClass().getSimpleName() + ":" + source.name();
    }

    /**
     * @return the context of the narrower toggles that the roll is: what rolls it where that has toggles of its own,
     * its kind otherwise
     */
    public static String rollContext(DieRollView roll) {
        if (roll.source() != null && OWN_ROLLS.contains(roll.source().source())) {
            return rolledBy(roll.source().source());
        }
        return rollKind(roll.kind() == null ? RollKind.OTHER : roll.kind());
    }

    public static String context(String toggle, String context) {
        return toggle + "|" + context;
    }

    /**
     * @return the toggle of an ability or a Quorum Card an event names as its {@code @Source}, empty for another source
     */
    public static Optional<String> of(Enum<?> source) {
        return switch (source) {
            case QuorumCard card -> Optional.of(quorumCard(card));
            case CharacterAbility ability when isSkippable(ability) -> Optional.of(ability(ability));
            default -> Optional.empty();
        };
    }

    /**
     * Offered when something happens, a miracle ability or not: not an "Action:" or "Movement:" one, nor one always in
     * effect.
     */
    public static boolean isSkippable(CharacterAbility ability) {
        return ability.kind() == TRIGGER && !TAKEN_AS_ACTIONS.contains(ability);
    }

    /**
     * @return the narrower toggles of a toggle, each as its own key, the most specific first
     */
    public static List<String> contextsOf(String toggle) {
        return CONTEXTS.getOrDefault(toggle, List.of()).stream().map(context -> context(toggle, context)).toList();
    }

    public static boolean isKnown(String toggle) {
        return KNOWN.contains(toggle);
    }

    /**
     * @return the modes the toggle takes
     */
    public static List<PassMode> modesOf(String toggle) {
        return switch (toggle) {
            case CARDS_INTO_CHECK -> List.of(ASK, PASS_ONCE);
            case TIEBREAK_POLICY -> List.of(ASK, KEEP_FIRST);
            default -> PASS_MODES;
        };
    }

    public static boolean allows(String toggle, PassMode mode) {
        return modesOf(toggle).contains(mode);
    }

    /**
     * @return every toggle, each followed by its narrower ones
     */
    public static List<String> all() {
        return ALL;
    }

    /**
     * @return the context a narrower toggle adds, null for a toggle of a card, an ability or a Quorum Card
     */
    public static String contextOf(String toggle) {
        val bar = toggle.indexOf('|');
        return bar < 0 ? null : toggle.substring(bar + 1);
    }

    private static List<String> everyToggle() {
        val toggles = new ArrayList<String>();
        Stream.concat(INTERRUPT_CARDS.stream(), BEFORE_CHECK_CARDS.stream()).map(PassToggles::card).forEach(toggles::add);
        ABILITIES.stream().map(PassToggles::ability).forEach(toggles::add);
        QUORUM_CARDS.stream().map(PassToggles::quorumCard).forEach(toggles::add);
        toggles.add(CARDS_INTO_CHECK);
        toggles.add(TIEBREAK_POLICY);
        return toggles.stream()
                .flatMap(toggle -> Stream.concat(Stream.of(toggle), contextsOf(toggle).stream()))
                .toList();
    }

    private static Set<CharacterAbility> takenAsActions() {
        val abilities = new LinkedHashSet<CharacterAbility>();
        ProcessorRegistry.eventClasses().stream()
                .filter(type -> CharacterActionEvent.class.isAssignableFrom(type)
                        || CharacterMovementEvent.class.isAssignableFrom(type))
                .flatMap(type -> EventSources.of(type).stream())
                .filter(CharacterAbility.class::isInstance)
                .map(CharacterAbility.class::cast)
                .forEach(abilities::add);
        return Set.copyOf(abilities);
    }
}
