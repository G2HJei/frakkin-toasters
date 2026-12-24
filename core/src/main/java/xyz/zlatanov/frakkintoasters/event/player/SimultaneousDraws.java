package xyz.zlatanov.frakkintoasters.event.player;

import lombok.NoArgsConstructor;
import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.state.OwedDraw;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.ToIntFunction;

import static lombok.AccessLevel.PRIVATE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.optional;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.simultaneous;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.MAY_DRAW_2;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.drawExactly;

/**
 * Draws of several players, each of the colors he chooses: everyone picks at once and sees what the others picked. A
 * player gets his cards as he picks them, unless a deck may run out before everyone has his: then they are drawn in turn
 * order once everyone picked (choices.md).
 */
@NoArgsConstructor(access = PRIVATE)
public final class SimultaneousDraws {

    public static Followup of(List<PlayerView> players, ToIntFunction<PlayerView> count) {
        return draws(players, player -> new OwedDraw(count.applyAsInt(player), false));
    }

    /**
     * @return "may draw 2 Skill Cards"
     */
    public static Followup mayDraw2(List<PlayerView> players) {
        return draws(players, player -> new OwedDraw(2, true));
    }

    /**
     * Asks one player alone, who draws as he answers.
     */
    static Followup ask(PlayerView player, OwedDraw draw) {
        Event decision = new PlayerDecisionEvent<>(player.number(), DrawSkillCardsEvent.class, drawExactly(draw.count()));
        return draw.optional() ? optional(player.number(), decision) : single(decision);
    }

    private static Followup draws(List<PlayerView> players, Function<PlayerView, OwedDraw> draw) {
        return players.size() < 2
                ? allOf(players.stream()
                .map(player -> ask(player, draw.apply(player)))
                .toArray(Followup[]::new))
                : pick(players, draw);
    }

    private static Followup pick(List<PlayerView> players, Function<PlayerView, OwedDraw> draw) {
        val steps = new ArrayList<Followup>();
        players.forEach(player -> steps.add(single(owe(player, draw.apply(player)))));
        steps.add(simultaneous(players.stream()
                .<PlayerDecisionEvent<?>>map(player -> new PlayerDecisionEvent<>(player.number(), PickDrawEvent.class,
                        draw.apply(player).optional() ? MAY_DRAW_2 : drawExactly(draw.apply(player).count())))
                .toList()));
        steps.add(single(new DrawPickedCardsEvent()));
        return allOf(steps.toArray(Followup[]::new));
    }

    private static Event owe(PlayerView player, OwedDraw draw) {
        return new OweDrawEvent(player.number(), draw.count(), draw.optional());
    }
}
