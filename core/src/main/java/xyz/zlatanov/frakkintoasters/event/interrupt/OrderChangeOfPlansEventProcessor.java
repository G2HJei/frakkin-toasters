package xyz.zlatanov.frakkintoasters.event.interrupt;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.character.IntolerantEvent;
import xyz.zlatanov.frakkintoasters.event.character.IntolerantEventProcessor;

import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;

public class OrderChangeOfPlansEventProcessor extends EventProcessor<OrderChangeOfPlansEvent> {

    @Override
    protected boolean isValid() {
        return KeepChangeOfPlansEventProcessor.besideIntolerant(game).isPresent();
    }

    // "If CoP goes second, no execution and humans draw 2. If CoP goes first, execution and no human draw." (Tim Uren in the
    // BoardGameGeek FAQ) Cain may still leave the result as it is then: the cards.
    @Override
    public Followup process() {
        ops.interrupts().resolve(KeepChangeOfPlansEventProcessor.besideIntolerant(game).orElseThrow());
        ops.interrupts().closeWindow();
        ops.skillCheck().replacePassResult();
        val draws = new ChangeOfPlansDrawEvent();
        if (!event.beforeIntolerant()) {
            return single(draws);
        }
        val cain = IntolerantEventProcessor.user(game).orElseThrow();
        return one(new IntolerantEvent(cain.number(), game.activeSkillCheck().targetPlayerNumber()), draws);
    }
}
