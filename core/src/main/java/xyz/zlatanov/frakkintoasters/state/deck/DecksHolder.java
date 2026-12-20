package xyz.zlatanov.frakkintoasters.state.deck;

import lombok.Builder;
import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;
import xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsCard;
import lombok.Getter;
import lombok.experimental.Accessors;
import lombok.val;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.card.MotiveCard;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard;
import xyz.zlatanov.frakkintoasters.state.damage.BasestarDamage;
import xyz.zlatanov.frakkintoasters.state.damage.GalacticaDamage;
import xyz.zlatanov.frakkintoasters.state.damage.PegasusDamage;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.view.DecksHolderView;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.state.util.AllCardsProvider.*;

@Builder
@Getter
@Accessors(fluent = true)
public class DecksHolder implements DecksHolderView {
    @Builder.Default
    private       Deck<CivilianShip>    civilianShips   = civilianShipsDeck();
    @Builder.Default
    private final Deck<GalacticaDamage> galacticaDamage = genericDeck(GalacticaDamage.class, false);
    @Builder.Default
    private final Deck<PegasusDamage>   pegasusDamage   = genericDeck(PegasusDamage.class, false);
    @Builder.Default
    private final Deck<BasestarDamage>  basestarDamage  = new Deck<BasestarDamage>(false).addOnTop(BasestarDamage.CORE);
    @Builder.Default
    private final Deck<DestinationCard> destination     = destinationCards();
    @Builder.Default
    private final Deck<SkillCard>       politics        = politicsCards();
    @Builder.Default
    private final Deck<SkillCard>       leadership      = leadershipCards();
    @Builder.Default
    private final Deck<SkillCard>       tactics         = tacticsCards();
    @Builder.Default
    private final Deck<SkillCard>       piloting        = pilotingCards();
    @Builder.Default
    private final Deck<SkillCard>       engineering     = engineeringCards();
    @Builder.Default
    private final Deck<SkillCard>       treachery       = treacheryCards();
    @Builder.Default
    private final Deck<SkillCard>       destiny         = new Deck<>(false);
    @Builder.Default
    // 29 cards (rule A2.3.13): "Inspirational Speech" x4, "Authorization of Brutal Force", "Arrest Order" (A4.6.1) and
    // "Food Rationing" x2, every other card once, as the players' deck lists give them.
    private final Deck<QuorumCard>      quorum          = genericDeck(QuorumCard.class, QuorumCard.ARREST_ORDER,
            QuorumCard.AUTHORIZATION_OF_BRUTAL_FORCE, QuorumCard.FOOD_RATIONING, QuorumCard.INSPIRATIONAL_SPEECH,
            QuorumCard.INSPIRATIONAL_SPEECH, QuorumCard.INSPIRATIONAL_SPEECH);
    @Builder.Default
    // 141 cards: the base game has 4 "Food Shortage" and 3 "Water Shortage" with the basestar and the jump icon. Under
    // New Caprica the set-aside deck replaces its cards in the phase (rule 14.2 step 6), and it keeps its id.
    private final Deck<CrisisCard>      crisis          = crisisCards();
    // New Caprica only: its setup shuffles the 30 cards in, set aside until the phase (rule A3.6.1).
    @Builder.Default
    private final Deck<CrisisCard>      newCapricaCrisis = new Deck<>(false);
    @Builder.Default
    private final Deck<SuperCrisisCard> superCrisis     = genericDeck(SuperCrisisCard.class);
    @Builder.Default
    private final Deck<LoyaltyCard>     loyalty         = new Deck<>(false);
    @Builder.Default
    private final Deck<LoyaltyCard>     loyaltyNotCylon = new Deck<>(false);
    @Builder.Default
    private final Deck<MutinyCard>      mutiny          = genericDeck(MutinyCard.class);
    @Builder.Default
    private final Deck<MotiveCard>      motive          = genericDeck(MotiveCard.class);
    // Earth only: its setup puts the cards in (rule A3.6.3), and an empty deck reshuffles its discard pile (A2.3.12).
    @Builder.Default
    private final Deck<MissionCard>     mission         = new Deck<>(true);
    // Ionian Nebula only, its setup shuffles the cards in. An empty one draws nothing: its cards leave the game.
    @Builder.Default
    private final Deck<AllyCard>        ally            = new Deck<>(false);
    @Builder.Default
    private final Deck<CrossroadsCard>  crossroads      = new Deck<>(false);

    public void discard(SkillCard... cards) {
        discard(List.of(cards));
    }

    public void discard(Enum<?>... cards) {
        discard(List.of(cards));
    }

    public void discard(List<?> cards) {
        cards.forEach(this::discard);
    }

    public void discard(Object card) {
        switch (card) {
            case SkillCard skillCard -> {
                val deck = switch (skillCard.type().color()) {
                    case POLITICS -> politics;
                    case LEADERSHIP -> leadership;
                    case TACTICS -> tactics;
                    case PILOTING -> piloting;
                    case ENGINEERING -> engineering;
                    case TREACHERY -> treachery;
                };
                deck.discard(skillCard);
            }
            // damage cards go back on top; the calling op shuffles the deck (it has to be logged)
            case GalacticaDamage dmg -> galacticaDamage.addOnTop(dmg);
            case BasestarDamage dmg -> basestarDamage.addOnTop(dmg);
            case PegasusDamage dmg -> pegasusDamage.addOnTop(dmg);
            case MutinyCard mutinyCard -> {
                mutiny.discard(mutinyCard);
            }
            case null, default ->
                //todo
                    throw new FrakCallTheAdmiralException();
        }
    }

    @SuppressWarnings("unchecked")
    @Override
    public int skillCardsLeft(SkillCardColor color) {
        Deck<SkillCard> deck = deck(DeckId.of(color));
        return deck.size() + deck.discardSize();
    }

    @Override
    public int civilianShipsLeft() {
        return civilianShips.size();
    }

    @Override
    public int loyaltyCardsLeft() {
        return loyalty.size();
    }

    @Override
    public int crisisCardsLeft() {
        return crisis.size() + crisis.discardSize();
    }

    @Override
    public int quorumCardsLeft() {
        return quorum.size() + quorum.discardSize();
    }

    public <T> Deck<T> deck(DeckId id) {
        return (Deck<T>) switch (id) {
            case CIVILIAN_SHIPS -> civilianShips;
            case GALACTICA_DAMAGE -> galacticaDamage;
            case PEGASUS_DAMAGE -> pegasusDamage;
            case BASESTAR_DAMAGE -> basestarDamage;
            case DESTINATION -> destination;
            case POLITICS -> politics;
            case LEADERSHIP -> leadership;
            case TACTICS -> tactics;
            case PILOTING -> piloting;
            case ENGINEERING -> engineering;
            case TREACHERY -> treachery;
            case DESTINY -> destiny;
            case QUORUM -> quorum;
            case CRISIS -> crisis;
            case SUPER_CRISIS -> superCrisis;
            case LOYALTY -> loyalty;
            case LOYALTY_NOT_CYLON -> loyaltyNotCylon;
            case MUTINY -> mutiny;
            case MOTIVE -> motive;
            case MISSION -> mission;
            case ALLY -> ally;
            case CROSSROADS -> crossroads;
            case NEW_CAPRICA_CRISIS -> newCapricaCrisis;
        };
    }
}
