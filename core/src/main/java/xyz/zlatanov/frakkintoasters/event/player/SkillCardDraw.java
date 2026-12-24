package xyz.zlatanov.frakkintoasters.event.player;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.SkillSetOption;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.*;
import java.util.stream.Stream;

import static xyz.zlatanov.frakkintoasters.state.GameStep.RECEIVE_SKILLS;
import static xyz.zlatanov.frakkintoasters.state.GameStep.SETUP;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterType.CYLON_LEADER;

/**
 * Which Skill Cards a player may draw, whether he draws them now ({@link DrawSkillCardsEvent}) or picks them while others
 * pick theirs ({@link PickDrawEvent}).
 */
record SkillCardDraw(GameView game, PlayerView player, EventConstraint drawLimit) {

    boolean allows(Map<SkillCardColor, Integer> selection) {
        val colors = colorsOf(selection);
        return colors != null && canDraw(colors) && meetsDrawLimit(colors);
    }

    /**
     * @return a color per card, in the order of the colors, null for a selection that isn't one
     */
    static List<SkillCardColor> colorsOf(Map<SkillCardColor, Integer> selection) {
        if (selection == null || selection.entrySet().stream().anyMatch(e -> e.getKey() == null || e.getValue() == null || e.getValue() < 0)) {
            return null;
        }
        return new TreeMap<>(selection).entrySet()
                .stream()
                .flatMap(e -> Stream.generate(e::getKey).limit(e.getValue()))
                .toList();
    }

    /**
     * @return the most cards of the color he may draw, however many are left
     */
    int most(SkillCardColor color) {
        int most = 0;
        while (most < count(drawLimit) && fitsTheRules(Collections.nCopies(most + 1, color))) {
            most++;
        }
        return most;
    }

    /**
     * @return whether the decks he may draw from are all empty
     */
    boolean nothingLeft() {
        return Arrays.stream(SkillCardColor.values()).noneMatch(color -> canDraw(List.of(color)));
    }

    private boolean canDraw(List<SkillCardColor> colors) {
        return leftInTheDecks(colors) && fitsTheRules(colors);
    }

    private boolean fitsTheRules(List<SkillCardColor> colors) {
        return meetsHazardousLocationReceiveSkillsStepRestrictions(colors)
                && (fromAnyDeck() || (drawsFromSkillSet() ? fitsSkillSet(colors) : fitsRevealedCylon(colors)));
    }

    // "Draws 2 Skill Cards (they may be from outside his skill set)", e.g. "Consult the Hybrid".
    private boolean fromAnyDeck() {
        return drawLimit == EventConstraint.DRAW_EXACTLY_1_OF_ANY_COLOR
                || drawLimit == EventConstraint.DRAW_EXACTLY_2_OF_ANY_COLOR;
    }

    // The player draws fewer only when no other card he could draw is left in the decks (rule 8.2.2.5). The cards he
    // can draw together form a matroid, so a selection that no card can be added to is as large as any.
    private boolean meetsDrawLimit(List<SkillCardColor> colors) {
        if (drawLimit == null || drawLimit == EventConstraint.MAY_DRAW_2 && colors.isEmpty()) {
            return true;
        }
        val limit = count(drawLimit);
        return colors.size() == limit
                || colors.size() < limit && Arrays.stream(SkillCardColor.values()).noneMatch(c -> canDraw(plus(colors, c)));
    }

    private boolean leftInTheDecks(List<SkillCardColor> colors) {
        return colors.stream()
                .distinct()
                .allMatch(c -> Collections.frequency(colors, c) <= game.decks().skillCardsLeft(c));
    }

    private boolean meetsHazardousLocationReceiveSkillsStepRestrictions(List<SkillCardColor> colors) {
        if (game.turn().step() != RECEIVE_SKILLS) {
            return true;
        }
        val location = game.locate(player.character()).orElse(null);
        return switch (location) {
            case SICKBAY, RESURRECTION_SHIP, MEDICAL_CENTER -> colors.size() <= 1;
            case HUB_DESTROYED -> colors.isEmpty();
            case null, default -> true;
        };
    }

    // Humans and Cylon Leaders draw from their skill set (rule 6.2.1.1), revealed Cylons from any deck.
    private boolean drawsFromSkillSet() {
        return player.isHuman() || player.character().type() == CYLON_LEADER;
    }

    // Only the Receive Skills step and the starting hand take the counts the sheet lists (rules 8.2.2.2, A3.9). Any
    // other draw keeps to the skill set's colors, as many of one as the player likes (rule A2.1.1.4, e.g. "Support the
    // People").
    private boolean fitsSkillSet(List<SkillCardColor> colors) {
        return receivesSkills()
                ? fits(player.character(), colors, extraCards())
                : inSkillSet(player.character(), colors);
    }

    static boolean inSkillSet(Character character, List<SkillCardColor> colors) {
        return colors.stream().allMatch(color -> character.skillSet().stream()
                .anyMatch(option -> option.colors().contains(color)));
    }

    // Each card takes the place of an option that has its color. Options can share a color, as in Helena Cain's
    // "2xL, 2xTa, 1xTa/L", so a card may have to try each of them.
    private static boolean fits(Character character, List<SkillCardColor> colors, int extra) {
        val options = List.copyOf(character.skillSet());
        val room = options.stream().mapToInt(SkillSetOption::count).toArray();
        return fits(colors, 0, options, room, extra);
    }

    private static boolean fits(List<SkillCardColor> colors, int next, List<SkillSetOption> options, int[] room,
                                int extra) {
        if (next == colors.size()) {
            return true;
        }
        val color = colors.get(next);
        for (int i = 0; i < options.size(); i++) {
            if (room[i] > 0 && options.get(i).colors().contains(color)) {
                room[i]--;
                val fits = fits(colors, next + 1, options, room, extra);
                room[i]++;
                if (fits) {
                    return true;
                }
            }
        }
        // The extra card can be of any color of the skill set, also one already drawn (rule 8.2.2.4).
        val inSkillSet = options.stream().anyMatch(option -> option.colors().contains(color));
        return extra > 0 && inSkillSet && fits(colors, next + 1, options, room, extra - 1);
    }

    private boolean receivesSkills() {
        val step = game.turn().step();
        return step == RECEIVE_SKILLS || step == SETUP;
    }

    // An Infiltrating Cylon Leader draws 1 more in his Receive Skills step (rule 8.2.2.4), and at the start of the
    // game, as Sharon "Athena" Agathon does (rule 6.2.1.1).
    private int extraCards() {
        return player.isInfiltrating() ? 1 : 0;
    }

    // A revealed Cylon draws from any deck. Only in his Receive Skills step each card comes from a different one, 2 at
    // most (rule 6.1.3.1), so the "Human Fleet"'s 2 may be of one type.
    private boolean fitsRevealedCylon(List<SkillCardColor> colors) {
        return !receivesSkills() || colors.size() <= 2 && new HashSet<>(colors).size() == colors.size();
    }

    private static List<SkillCardColor> plus(List<SkillCardColor> colors, SkillCardColor color) {
        val more = new ArrayList<>(colors);
        more.add(color);
        return more;
    }

    private static int count(EventConstraint drawLimit) {
        return switch (drawLimit) {
            case DRAW_EXACTLY_1, DRAW_EXACTLY_1_OF_ANY_COLOR -> 1;
            case DRAW_EXACTLY_2, DRAW_EXACTLY_2_OF_ANY_COLOR, MAY_DRAW_2 -> 2;
            case DRAW_EXACTLY_3 -> 3;
            case DRAW_EXACTLY_4 -> 4;
            case DRAW_EXACTLY_5 -> 5;
            default -> throw new FrakCallTheAdmiralException("A draw doesn't take " + drawLimit);
        };
    }
}
