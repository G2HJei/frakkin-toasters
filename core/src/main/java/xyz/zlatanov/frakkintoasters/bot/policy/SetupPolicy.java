package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.policy.Score.Weighed;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.player.BanCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.player.PlaceInSetupLocationEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;

import java.util.List;
import java.util.Objects;

/**
 * Character selection, at setup and after an execution, and the setup location of a character with a choice (bots
 * plan, "Cards and windows"). The table wants a pilot, a military and a political leader, and one Engineering drawer
 * for repairs; a second political leader adds little, and a Cylon Leader is the last pick. Among
 * those worth about the same the bot's temperature draws. The bans before the choices (a game option) go to whom the bot would choose last.
 */
public final class SetupPolicy implements Policy {

    public static final String NAME = "setup";

    private static final double FIRST_PILOT     = 1;
    private static final double FIRST_LEADER    = 0.8;
    private static final double SECOND_MILITARY = 0.3;
    private static final double SECOND_POLITICS = 0.1;
    private static final double SUPPORT         = 0.4;
    private static final double MORE_PILOTS     = 0.25;
    private static final double CYLON_LEADER    = -1;
    private static final double ENGINEERING     = 0.4;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public List<Proposal> propose(Situation situation) {
        val decide = situation.decide();
        if (decide == null) {
            return List.of();
        }
        if (decide.action() == SelectCharacterEvent.class) {
            return select(situation, decide.answers().events());
        }
        if (decide.action() == BanCharacterEvent.class) {
            return ban(situation, decide.answers().events());
        }
        if (decide.action() == PlaceInSetupLocationEvent.class) {
            return place(situation, decide.answers().events());
        }
        return List.of();
    }

    private static List<Proposal> select(Situation situation, List<Event> events) {
        val table = situation.projection().players().stream()
                .filter(player -> player.number() != situation.seat())
                .map(player -> player.character())
                .filter(Objects::nonNull)
                .toList();
        return Score.of(situation, events.stream()
                .filter(SelectCharacterEvent.class::isInstance)
                .map(event -> ((SelectCharacterEvent) event))
                .map(select -> new Weighed(new BotMove.Submit(select), worth(select.selectedCharacter(), table),
                        "selects " + select.selectedCharacter()))
                .toList());
    }

    private static List<Proposal> ban(Situation situation, List<Event> events) {
        return Score.of(situation, events.stream()
                .filter(BanCharacterEvent.class::isInstance)
                .map(event -> ((BanCharacterEvent) event))
                .map(ban -> new Weighed(new BotMove.Submit(ban), -worth(ban.character(), List.of()),
                        "bans " + ban.character()))
                .toList());
    }

    /**
     * What the character adds to the others at the table.
     */
    static double worth(Character character, List<Character> table) {
        val pilots = table.stream().filter(Character::canPilot).count();
        double worth = switch (character.type()) {
            case PILOT -> pilots == 0 ? FIRST_PILOT : MORE_PILOTS;
            case MILITARY_LEADER -> has(table, CharacterType.MILITARY_LEADER) ? SECOND_MILITARY : FIRST_LEADER;
            case POLITICAL_LEADER -> has(table, CharacterType.POLITICAL_LEADER) ? SECOND_POLITICS : FIRST_LEADER;
            case SUPPORT -> SUPPORT;
            case CYLON_LEADER -> CYLON_LEADER;
        };
        if (character.type() != CharacterType.PILOT && character.canPilot() && pilots == 0) {
            worth += FIRST_PILOT / 2;
        }
        if (drawsEngineering(character) && table.stream().noneMatch(SetupPolicy::drawsEngineering)) {
            worth += ENGINEERING;
        }
        return worth;
    }

    private static boolean has(List<Character> table, CharacterType type) {
        return table.stream().anyMatch(character -> character.type() == type);
    }

    private static boolean drawsEngineering(Character character) {
        return character.skillSet().stream().anyMatch(option -> option.colors().contains(SkillCardColor.ENGINEERING));
    }

    private static List<Proposal> place(Situation situation, List<Event> events) {
        val values = new ActionValues(situation, new Outcomes(situation));
        return Score.of(situation, events.stream()
                .filter(PlaceInSetupLocationEvent.class::isInstance)
                .map(event -> ((PlaceInSetupLocationEvent) event))
                .map(place -> new Weighed(new BotMove.Submit(place), values.location(place.location()),
                        "starts at " + place.location()))
                .toList());
    }
}
