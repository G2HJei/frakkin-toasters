package xyz.zlatanov.frakkintoasters.event.loyalty;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.ship.ChooseBattlestarDamageTokensEvent;
import xyz.zlatanov.frakkintoasters.event.ship.ChooseGalacticaDamageTokensEvent;
import xyz.zlatanov.frakkintoasters.state.damage.GalacticaDamage;
import xyz.zlatanov.frakkintoasters.state.damage.PegasusDamage;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;

public class CylonPowerDamageGalacticaEventProcessor extends EventProcessor<CylonPowerDamageGalacticaEvent> {

    static final int TOKENS_DRAWN    = 5;
    static final int TOKENS_RESOLVED = 2;

    static int galacticaTokensLeft(GameView game) {
        return game.decks().deck(DeckId.GALACTICA_DAMAGE).size();
    }

    static int pegasusTokensLeft(GameView game) {
        return game.boards().pegasus().destroyed() ? 0 : game.decks().deck(DeckId.PEGASUS_DAMAGE).size();
    }

    // Drawing fewer than he may only takes choices away, so he draws as many as there are, up to 5.
    static int tokensDrawn(GameView game) {
        return Math.min(TOKENS_DRAWN, galacticaTokensLeft(game) + pegasusTokensLeft(game));
    }

    // A token of either pile to draw, Pegasus' too while it is in play (FAQ). Neither is damaged while Galactica is away
    // (rule 14.4).
    static boolean canDraw(GameView game) {
        return tokensDrawn(game) > 0 && !game.galacticaAway();
    }

    @Override
    protected boolean isValid() {
        return canDraw(game);
    }

    @Override
    public Followup process() {
        if (pegasusTokensLeft(game) == 0) {
            return tokensChoice(player.number(), ops.galactica().drawDamage(tokensDrawn(game)), List.of());
        }
        // "For each of the five damage tokens drawn, the current player chooses whether to draw a Galactica or Pegasus
        // damage token" (FAQ). He doesn't see what the revealer draws, so he chooses how many come from each pile.
        val drawn = tokensDrawn(game);
        val current = game.turn().currentPlayerNumber();
        val fewest = Math.max(0, drawn - galacticaTokensLeft(game));
        return one(IntStream.rangeClosed(fewest, Math.min(drawn, pegasusTokensLeft(game)))
                .mapToObj(pegasus -> new CylonPowerDamagePilesEvent(current, player.number(), pegasus))
                .toArray(Event[]::new));
    }

    /**
     * @return the revealer's choice of the 2 tokens he resolves, of every pair in the order drawn, Galactica's first;
     * the others go back to their piles
     */
    static Followup tokensChoice(int revealer, List<GalacticaDamage> galactica, List<PegasusDamage> pegasus) {
        val count = galactica.size() + pegasus.size();
        if (count <= TOKENS_RESOLVED) {
            return single(pegasus.isEmpty()
                    ? new ChooseGalacticaDamageTokensEvent(revealer, galactica, List.of())
                    : new ChooseBattlestarDamageTokensEvent(revealer, galactica, pegasus, List.of(), List.of()));
        }
        val options = new ArrayList<Event>();
        for (int first = 0; first < count; first++) {
            for (int second = first + 1; second < count; second++) {
                val pair = Set.of(first, second);
                val offset = galactica.size();
                options.add(pegasus.isEmpty()
                        ? new ChooseGalacticaDamageTokensEvent(revealer, pick(galactica, 0, pair, true),
                        pick(galactica, 0, pair, false))
                        : new ChooseBattlestarDamageTokensEvent(revealer, pick(galactica, 0, pair, true),
                        pick(pegasus, offset, pair, true), pick(galactica, 0, pair, false),
                        pick(pegasus, offset, pair, false)));
            }
        }
        return one(options.toArray(Event[]::new));
    }

    // The tokens at the positions of the pair, or the others, of a pile whose first token is at the offset.
    private static <T> List<T> pick(List<T> tokens, int offset, Set<Integer> pair, boolean inPair) {
        return IntStream.range(0, tokens.size())
                .filter(at -> pair.contains(offset + at) == inPair)
                .mapToObj(tokens::get)
                .toList();
    }
}
