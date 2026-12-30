package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMemory;
import xyz.zlatanov.frakkintoasters.bot.BotMemory.CheckMemory;
import xyz.zlatanov.frakkintoasters.bot.TalkTuning;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Solo;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.Optional;
import java.util.function.IntPredicate;

/**
 * That one player passes the check under way alone and the others keep their cards, as long as his word stands
 * (agents/bots.md, "Talk"): the first word the seat believes, a person's before a bot's. It falls when the card he asked
 * for doesn't come, or once he put in fewer cards than could do it.
 *
 * @param soloist who passes it
 * @param awaited the card he asked for as long as it may still come, {@code null} where he waits for none
 * @param offered whether somebody the seat believes said that he plays that card
 */
public record Deal(int soloist, SkillCardType awaited, boolean offered) {

    /**
     * @param believed whose word the seat takes, its own among them
     */
    public static Optional<Deal> of(GameProjection game, BotMemory memory, TalkTuning talk, IntPredicate believed) {
        val check = memory.check();
        val active = game.skillCheck();
        if (check == null || active == null || check.type() != active.type()) {
            return Optional.empty();
        }
        for (val said : check.solos()) {
            if (!believed.test(said.player()) || memory.revealedCylons().contains(said.player())) {
                continue;
            }
            val card = ((Solo) said.line()).card();
            if (card != null && !check.playedBefore(card)) {
                if (active.playedBeforeRevealed()) {
                    continue;
                }
                return Optional.of(new Deal(said.player(), card, check.offers(card).stream().anyMatch(believed::test)));
            }
            if (CheckOdds.played(game, said.player()) ? couldDoIt(check, said.player(), active.difficulty(), talk)
                    : mayDoIt(game, check, said.player(), active.difficulty(), talk)) {
                return Optional.of(new Deal(said.player(), null, false));
            }
        }
        return Optional.empty();
    }

    /**
     * Whether the others can count on it: the soloist waits for no card, or somebody plays it.
     */
    public boolean stands() {
        return awaited == null || offered;
    }

    /**
     * Who put cards in though somebody else passes the check alone: the humans keep theirs until he shows that he
     * can't, or until the first of these did, since those after him may step in. A Cylon everyone knows puts in one card
     * at most, which who passes it alone reckons with.
     */
    public static Optional<Integer> stranger(CheckMemory check, TalkTuning talk) {
        val solo = check.solos().stream()
                .filter(said -> ((Solo) said.line()).card() == null || check.playedBefore(((Solo) said.line()).card()))
                .findFirst();
        if (solo.isEmpty()) {
            return Optional.empty();
        }
        val soloist = solo.get().player();
        val turn = check.asked().indexOf(soloist);
        val until = turn < 0 || couldDoIt(check, soloist, check.difficulty(), talk) ? check.asked().size() : turn;
        return check.asked().subList(Math.min(solo.get().asked(), until), until).stream()
                .filter(player -> player != soloist && check.cardsIn(player) > 0 && !check.openCylon(player))
                .findFirst();
    }

    // Whether as many cards as the player may still put in can pass the check alone.
    private static boolean mayDoIt(GameProjection game, CheckMemory check, int player, int difficulty, TalkTuning talk) {
        return game.players().stream().filter(each -> each.number() == player)
                .mapToInt(each -> CheckLimit.of(game, check.type(), each).most()).findFirst().orElse(0) * DeckStats.STRONGEST
                >= Destiny.needed(difficulty, check.counted(), check.destinyCards(), talk.kept());
    }

    /**
     * Whether as many cards as the player put in, as strong as he named them, can pass the check alone.
     */
    static boolean couldDoIt(CheckMemory check, int player, int difficulty, TalkTuning talk) {
        val strongest = check.cardsIn(player) * DeckStats.STRONGEST;
        val named = check.playing(player);
        return (named == null ? strongest : Math.min(strongest, DeckStats.most(named)))
                >= Destiny.needed(difficulty, check.counted(), check.destinyCards(), talk.kept());
    }
}
