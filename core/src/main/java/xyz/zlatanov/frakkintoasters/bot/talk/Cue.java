package xyz.zlatanov.frakkintoasters.bot.talk;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMemory;
import xyz.zlatanov.frakkintoasters.bot.eval.Suspicion;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.action.GrantEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.OpenInterruptWindowEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ActionStepEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Choose;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Decide;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.InputProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Topic;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Waiting;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.WaitingFor;
import xyz.zlatanov.frakkintoasters.state.GameStep;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.ArrayList;
import java.util.List;

/**
 * What makes the bots speak at a pause. Everyone at the table sees it, so that they speak tells nothing the game keeps
 * secret, e.g. whom it asks for an interrupt card.
 *
 * @param key    tells it from the others of its kind: a round is held once per cue
 * @param opener who alone may start the talk, {@code null} for anyone: without a word of his nobody else speaks
 */
public record Cue(Kind kind, int key, Integer opener) {

    public enum Kind {
        // a skill check begins
        CHECK,
        // the first cards into it are asked for
        CARDS,
        // a player who may hold an "Executive Order" begins his turn
        ORDER,
        // a player is asked for his action
        ACTION,
        // a player looked at Loyalty Cards of another one
        LOOK,
        // a person said a line
        CHAT
    }

    public Cue(Kind kind, int key) {
        this(kind, key, null);
    }

    /**
     * The cues of the pause as any seat's look tells them, in the order they are talked about; none in an interrupt
     * window.
     */
    public static List<Cue> of(GameProjection game, BotMemory memory) {
        if (game.input() == null || interrupts(game.input())) {
            return List.of();
        }
        val cues = new ArrayList<Cue>();
        if (memory.linesOfPeople() > 0) {
            cues.add(new Cue(Kind.CHAT, memory.linesOfPeople()));
        }
        for (int look = 1; look <= memory.glances().size(); look++) {
            val glance = memory.glances().get(look - 1);
            if (glance.turn() == memory.turn()) {
                cues.add(new Cue(Kind.LOOK, look, glance.looker()));
            }
        }
        val turn = game.turn();
        if ((turn.step() == GameStep.MOVEMENT || turn.step() == GameStep.ACTION) && mayOrder(game, memory)) {
            cues.add(new Cue(Kind.ORDER, turn.number()));
        }
        if (asksAction(game.input(), turn.actingPlayer())) {
            // neither ever goes down
            cues.add(new Cue(Kind.ACTION, turn.number() + memory.actions(), turn.actingPlayer()));
        }
        val check = game.skillCheck();
        if (check != null && memory.check() != null) {
            val into = action(game.input()) == PlayCardsIntoSkillCheckEvent.class;
            // "Political Prowess" may have named its result without any cards
            if (into || !check.playedBeforeRevealed() && check.result() == null) {
                cues.add(new Cue(Kind.CHECK, memory.checks().size()));
            }
            if (into) {
                cues.add(new Cue(Kind.CARDS, memory.checks().size()));
            }
        }
        return cues;
    }

    // whether the current player can hold the card, as far as everyone knows
    private static boolean mayOrder(GameProjection game, BotMemory memory) {
        val current = game.players().stream()
                .filter(player -> player.number() == game.turn().currentPlayer()).findFirst().orElseThrow();
        return !current.revealedCylon() && current.skillCards().count() > 0 && Suspicion.canHold(game, memory, current,
                SkillCardType.EXECUTIVE_ORDER.color(), game.turn().number());
    }

    /**
     * Whether the acting player is asked for his action.
     */
    public static boolean asksAction(GameProjection game) {
        return game.input() != null && asksAction(game.input(), game.turn().actingPlayer());
    }

    // The player's Action step, or an action granted to him, and none of the choices inside it.
    private static boolean asksAction(InputProjection input, int player) {
        val topic = topic(input);
        val asked = topic != null && (topic.event() == ActionStepEvent.class
                || topic.details() instanceof GrantEvent grant && grant.grant() == GrantEvent.Grant.ACTION);
        return asked && switch (input) {
            case Decide decide -> decide.player() == player;
            case Choose choose -> choose.player() == player;
            case WaitingFor waiting -> waiting.players().equals(List.of(player));
            case Waiting ignored -> false;
        };
    }

    private static boolean interrupts(InputProjection input) {
        val topic = topic(input);
        return topic != null
                && topic.event().getPackageName().equals(OpenInterruptWindowEvent.class.getPackageName());
    }

    private static Topic topic(InputProjection input) {
        return switch (input) {
            case Decide decide -> decide.topic();
            case Choose choose -> choose.topic();
            case WaitingFor waiting -> waiting.topic();
            case Waiting(var about) -> about;
        };
    }

    // the decision asked for, null for a choice and for a secret one
    private static Class<? extends Event> action(InputProjection input) {
        return switch (input) {
            case Decide decide -> decide.action();
            case WaitingFor waiting -> waiting.action();
            case Choose ignored -> null;
            case Waiting ignored -> null;
        };
    }
}
