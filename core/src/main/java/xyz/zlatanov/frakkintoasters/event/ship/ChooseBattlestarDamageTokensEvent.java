package xyz.zlatanov.frakkintoasters.event.ship;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.damage.GalacticaDamage;
import xyz.zlatanov.frakkintoasters.state.damage.PegasusDamage;

import java.util.List;

// The player drew Galactica and Pegasus damage tokens and resolves some of them, Galactica's first, e.g. "Can damage
// Galactica" with Pegasus in play (FAQ). The others go back to their piles.
public record ChooseBattlestarDamageTokensEvent(int playerNumber, List<GalacticaDamage> galacticaResolved,
                                                List<PegasusDamage> pegasusResolved,
                                                List<GalacticaDamage> galacticaReturned,
                                                List<PegasusDamage> pegasusReturned) implements PlayerEvent {
}
