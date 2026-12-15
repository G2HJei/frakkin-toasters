package xyz.zlatanov.frakkintoasters.event.character;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.ArrayList;
import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.CHOSEN;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.FOR_LOVE;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.TREACHERY;

public class ForLoveOnPaidDiscardEventProcessor extends EventProcessor<ForLoveOnPaidDiscardEvent> {

    @Override
    protected boolean isValid() {
        val discarder = event.discarderPlayerNumber();
        return isPlayer(discarder) && PaidDiscardEventProcessor.holds(game, discarder, event.cards())
                && ForLoveEventProcessor.athenaFor(game, discarder, CHOSEN, event.cards().size())
                .filter(athena -> athena.number() == player.number())
                .isPresent();
    }

    // 1 fewer of the cards he named, not of his whole hand: a cost of any size, e.g. "Selfish"'s 20 strength, keeps a
    // bounded choice.
    @Override
    public Followup process() {
        ops.player(player.number()).useAbility(FOR_LOVE);
        ops.player(player.number()).drawSkillCards(TREACHERY);
        if (event.cards().size() < 2) {
            return Followup.NONE;
        }
        return one(event.cards().stream()
                .distinct()
                .map(kept -> new DiscardSkillCardsEvent(event.discarderPlayerNumber(), without(event.cards(), kept)))
                .toArray(Event[]::new));
    }

    private static List<SkillCard> without(List<SkillCard> cards, SkillCard kept) {
        val rest = new ArrayList<>(cards);
        rest.remove(kept);
        return List.copyOf(rest);
    }
}
