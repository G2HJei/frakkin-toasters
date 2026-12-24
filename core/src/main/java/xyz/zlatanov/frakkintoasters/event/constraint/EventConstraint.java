package xyz.zlatanov.frakkintoasters.event.constraint;

import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;

public enum EventConstraint {
    DRAW_EXACTLY_1,
    DRAW_EXACTLY_2,
    DRAW_EXACTLY_3,
    DRAW_EXACTLY_4,
    DRAW_EXACTLY_5,
    DRAW_EXACTLY_1_OF_ANY_COLOR, // "Accept Prophecy": 1 Skill Card from any deck
    DRAW_EXACTLY_2_OF_ANY_COLOR, // "2 Skill Cards (they may be from outside his skill set)"
    MAY_DRAW_2, // "may draw 2 Skill Cards": 2 or none, where several players pick at once
    DISCARD_EXACTLY_1,
    DISCARD_EXACTLY_2,
    DISCARD_EXACTLY_3,
    DISCARD_EXACTLY_4,
    DISCARD_EXACTLY_5,
    DISCARD_EXACTLY_6, // "Assassination Plot" on an Admiral who is the current player
    DISCARD_DOWN_TO_HAND_LIMIT,
    DISCARD_DOWN_TO_1, // "Deceitful": Romo Lampkin keeps 1 card of the hand a Crisis Card makes him discard
    DISCARD_DOWN_TO_3, // a Cylon who reveals keeps 3 Skill Cards (rule 6.1.1)
    DISCARD_DOWN_TO_4, // "For Love" on a discard down to 3
    MUST_LAUNCH_IN_VIPER,
    ANYWHERE_EVEN_IF_DAMAGED, // "Unorthodox Plan": a location's action from elsewhere, even when it is damaged
    DESTINATION_GALACTICA,
    // "Datastream": the Skill deck its cards come from
    PICK_FROM_POLITICS,
    PICK_FROM_LEADERSHIP,
    PICK_FROM_TACTICS,
    PICK_FROM_PILOTING,
    PICK_FROM_ENGINEERING,
    PICK_FROM_TREACHERY;

    public static EventConstraint pickFrom(SkillCardColor color) {
        return switch (color) {
            case POLITICS -> PICK_FROM_POLITICS;
            case LEADERSHIP -> PICK_FROM_LEADERSHIP;
            case TACTICS -> PICK_FROM_TACTICS;
            case PILOTING -> PICK_FROM_PILOTING;
            case ENGINEERING -> PICK_FROM_ENGINEERING;
            case TREACHERY -> PICK_FROM_TREACHERY;
        };
    }

    /**
     * @return the deck a {@code PICK_FROM_...} constraint names, null for any other
     */
    public SkillCardColor pickedColor() {
        return switch (this) {
            case PICK_FROM_POLITICS -> SkillCardColor.POLITICS;
            case PICK_FROM_LEADERSHIP -> SkillCardColor.LEADERSHIP;
            case PICK_FROM_TACTICS -> SkillCardColor.TACTICS;
            case PICK_FROM_PILOTING -> SkillCardColor.PILOTING;
            case PICK_FROM_ENGINEERING -> SkillCardColor.ENGINEERING;
            case PICK_FROM_TREACHERY -> SkillCardColor.TREACHERY;
            default -> null;
        };
    }

    public static EventConstraint drawExactly(int count) {
        return switch (count) {
            case 1 -> DRAW_EXACTLY_1;
            case 2 -> DRAW_EXACTLY_2;
            case 3 -> DRAW_EXACTLY_3;
            case 4 -> DRAW_EXACTLY_4;
            case 5 -> DRAW_EXACTLY_5;
            default -> throw new FrakCallTheAdmiralException("No constraint to draw " + count);
        };
    }

    public static EventConstraint discardExactly(int count) {
        return switch (count) {
            case 1 -> DISCARD_EXACTLY_1;
            case 2 -> DISCARD_EXACTLY_2;
            case 3 -> DISCARD_EXACTLY_3;
            case 4 -> DISCARD_EXACTLY_4;
            case 5 -> DISCARD_EXACTLY_5;
            case 6 -> DISCARD_EXACTLY_6;
            default -> throw new FrakCallTheAdmiralException("No constraint to discard " + count);
        };
    }

    public static EventConstraint discardDownTo(int count) {
        return switch (count) {
            case 1 -> DISCARD_DOWN_TO_1;
            case 3 -> DISCARD_DOWN_TO_3;
            case 4 -> DISCARD_DOWN_TO_4;
            default -> throw new FrakCallTheAdmiralException("No constraint to discard down to " + count);
        };
    }
}
