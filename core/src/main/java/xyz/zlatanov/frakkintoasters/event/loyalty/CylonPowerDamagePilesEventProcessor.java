package xyz.zlatanov.frakkintoasters.event.loyalty;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.event.loyalty.CylonPowerDamageGalacticaEventProcessor.galacticaTokensLeft;
import static xyz.zlatanov.frakkintoasters.event.loyalty.CylonPowerDamageGalacticaEventProcessor.pegasusTokensLeft;
import static xyz.zlatanov.frakkintoasters.event.loyalty.CylonPowerDamageGalacticaEventProcessor.tokensChoice;
import static xyz.zlatanov.frakkintoasters.event.loyalty.CylonPowerDamageGalacticaEventProcessor.tokensDrawn;

public class CylonPowerDamagePilesEventProcessor extends EventProcessor<CylonPowerDamagePilesEvent> {

    @Override
    protected boolean isValid() {
        val pegasus = event.pegasusTokens();
        return player.number() == game.turn().currentPlayerNumber()
                && game.players().stream().anyMatch(other -> other.number() == event.revealerPlayerNumber())
                && pegasus >= 0
                && pegasus <= pegasusTokensLeft(game)
                && tokensDrawn(game) - pegasus <= galacticaTokensLeft(game);
    }

    @Override
    public Followup process() {
        val pegasus = event.pegasusTokens();
        val galacticaTokens = ops.galactica().drawDamage(tokensDrawn(game) - pegasus);
        val pegasusTokens = ops.pegasus().drawDamage(pegasus);
        return tokensChoice(event.revealerPlayerNumber(), galacticaTokens, pegasusTokens);
    }
}
