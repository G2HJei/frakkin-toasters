package xyz.zlatanov.frakkintoasters.state;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;
import lombok.val;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MotiveCard;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.card.SeenLoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard;
import xyz.zlatanov.frakkintoasters.state.deck.Deck;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.MUTINEER;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.RECKLESS;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterType.CYLON_LEADER;

@RequiredArgsConstructor
@Getter //todo replace getters with explicit methods for View interface usage to ensure no modification is possible
@Accessors(fluent = true)
public class Player implements PlayerView {

    private final int                   number;
    private       Character             character;
    private final Deck<SkillCard>       skillCards              = new Deck<>();
    private final Deck<MotiveCard>      motiveCards             = new Deck<>();
    private final Deck<LoyaltyCard>     loyaltyCards            = new Deck<>();
    private final Deck<MutinyCard>      mutinyCards             = new Deck<>();
    private final Deck<SuperCrisisCard> superCrisisCards        = new Deck<>();
    private final Deck<QuorumCard>      quorumCards             = new Deck<>();
    private       int                   miracleTokens           = 1;
    private       boolean               isInfiltrating          = false;
    private final Set<Integer>          revealedCivilianShipIds = new LinkedHashSet<>();
    private       int                   turns                   = 0;
    @Getter(AccessLevel.NONE)
    private final Set<CharacterAbility> lostAbilities           = EnumSet.noneOf(CharacterAbility.class);
    private       boolean               eliminated              = false;
    @Getter(AccessLevel.NONE)
    private       Character             removedCharacter;
    @Getter(AccessLevel.NONE)
    private final List<SeenLoyaltyCard>  seenLoyaltyCards       = new ArrayList<>();
    @Getter(AccessLevel.NONE)
    private final List<TraumaToken>     trauma                  = new ArrayList<>();

    @SuppressWarnings("unchecked")
    public <T> Deck<T> pile(PlayerPile pile) {
        return (Deck<T>) switch (pile) {
            case SKILL -> skillCards;
            case MOTIVE -> motiveCards;
            case LOYALTY -> loyaltyCards;
            case MUTINY -> mutinyCards;
            case SUPER_CRISIS -> superCrisisCards;
            case QUORUM -> quorumCards;
        };
    }

    @Mutates
    public Player character(Character selection) {
        assert character == null; //todo use asserts in core to avoid throwing FrakCallTheAdmiralException(s) everywhere
        character = selection;
        return this;
    }

    // An executed character leaves the game, and the player chooses a new one, whose turns count from 0.
    @Mutates
    public void removeCharacter() {
        assert character != null;
        removedCharacter = character;
        character = null;
        turns = 0;
    }

    @Override
    public Set<CharacterAbility> lostAbilities() {
        return Set.copyOf(lostAbilities);
    }

    @Mutates
    public void loseAbility(CharacterAbility ability) {
        lostAbilities.add(ability);
    }

    // out of the game for good, by the Trial (rule 15.4.1.1)
    @Mutates
    public void eliminate() {
        eliminated = true;
    }

    @Override
    public Character eliminatedCharacter() {
        return eliminated ? removedCharacter : null;
    }

    @Mutates
    public void gainSkillCards(SkillCard... cardsToAdd) {
        skillCards.addOnTop(Arrays.asList(cardsToAdd));
    }

    @Override
    public List<SeenLoyaltyCard> seenLoyaltyCards() {
        return List.copyOf(seenLoyaltyCards);
    }

    // There is one of each Final Five card, so a second look at it, or its holder showing it, is no second card.
    @Mutates
    public void seeLoyaltyCard(SeenLoyaltyCard card) {
        if (!card.card().isFinalFive() || !seenLoyaltyCards.contains(card)) {
            seenLoyaltyCards.add(card);
        }
    }

    @Override
    public List<TraumaToken> trauma() {
        return List.copyOf(trauma);
    }

    @Mutates
    public void gainTrauma(TraumaToken token) {
        trauma.add(token);
    }

    @Mutates
    public void loseTrauma(TraumaToken token) {
        if (!trauma.remove(token)) {
            throw new FrakCallTheAdmiralException("Player " + number + " holds no " + token + " token");
        }
    }

    @Mutates
    public void countTurn() {
        turns++;
    }

    @Override
    public int handLimit() {
        return hasAbility(RECKLESS) ? 8 : 10; // "Chief" Galen Tyrol's "Reckless"
    }

    @Mutates
    public void exhaustMiracleToken() {
        if (miracleTokens == 0) {
            throw new FrakCallTheAdmiralException("No miracle token to lose");
        }
        miracleTokens--;
    }

    @Mutates
    public void gainMiracleToken() {
        if (miracleTokens >= maxMiracleTokens()) {
            throw new FrakCallTheAdmiralException("No room for another miracle token");
        }
        miracleTokens++;
    }

    @Override
    public boolean isHuman() {
        if (character == null) {
            // Between an execution and the choice of a new character he plays no character, so no effect on the
            // humans reaches him, e.g. the discards of a Final Five card another execution reveals meanwhile.
            return false;
        }
        val isCylonLeader = character.type() == CYLON_LEADER;
        return isCylonLeader && isInfiltrating ||
                !isCylonLeader && !isRevealedCylon();
    }

    //todo review when a cylon leader is revealed cylon and when a human and updathe the methods if needed
    @Override
    public boolean isRevealedCylon() {
        return loyaltyCards.revealedCards()
                .stream()
                .anyMatch(LoyaltyCard::isCylon);
    }

    @Override
    public boolean isMutineer() {
        // The Mutineer reveals the card when receiving it (rule 5.2.1).
        return loyaltyCards.cards().contains(MUTINEER) || loyaltyCards.revealedCards().contains(MUTINEER);
    }

    @Mutates
    public void infiltrateGalactica() {
        assert character.type() == CYLON_LEADER;
        isInfiltrating = true;
    }

    @Mutates
    public void endInfiltration() {
        assert character.type() == CYLON_LEADER;
        isInfiltrating = false;
    }
}
