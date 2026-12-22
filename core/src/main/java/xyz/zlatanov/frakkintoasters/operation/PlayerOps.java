package xyz.zlatanov.frakkintoasters.operation;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.journal.FactRecorder;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.CardsAddedOnTop;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.CardsAddedToBottom;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.CardsDiscarded;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.CardsPulled;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.DiscardsPulled;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact.CardsRemovedFromGame;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.SkillCardPlayed;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact.*;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.ShipFact.PilotChanged;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.Player;
import xyz.zlatanov.frakkintoasters.state.PlayerPile;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MotiveCard;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.ship.HumanFighter;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;


public class PlayerOps extends GameOps {

    private final Player player;

    PlayerOps(Game game, FactRecorder recorder, int playerNumber) {
        super(game, recorder);
        this.player = game.player(playerNumber);
    }

    public void selectCharacter(Character selectedCharacter) {
        record(new CharacterSelected(player.number(), selectedCharacter));
    }

    public List<LoyaltyCard> drawLoyaltyCards(int cardsToDraw) {
        List<LoyaltyCard> loyaltyCards = draw(DeckId.LOYALTY, cardsToDraw);
        gain(PlayerPile.LOYALTY, loyaltyCards);
        return loyaltyCards;
    }

    // Into the "Brig" only through SendToBrigEvent, which passes the Admiral's and the CAG's titles on (rule 4.4).
    public void moveTo(Location location) {
        assert !location.isSpaceLocation();
        record(new CharacterMoved(player.character(), location));
    }

    public void sendTo(Location location) {
        galacticaBoard().pilotedFighter(player.character())
                .ifPresentOrElse(
                        fighter -> ship(fighter.id()).land(location),
                        () -> moveTo(location));
    }

    public void drawSkillCards(SkillCardColor... colors) {
        drawSkillCards(Arrays.stream(colors).toList());
    }

    // The cards of a color in a row are one draw, so the hand holds them in the order of the colors.
    public List<SkillCard> drawSkillCards(List<SkillCardColor> colors) {
        val drawn = new ArrayList<SkillCard>();
        int from = 0;
        while (from < colors.size()) {
            val color = colors.get(from);
            int to = from + 1;
            while (to < colors.size() && colors.get(to) == color) {
                to++;
            }
            List<SkillCard> cards = draw(DeckId.of(color), to - from);
            gain(PlayerPile.SKILL, cards);
            drawn.addAll(cards);
            from = to;
        }
        return drawn;
    }

    // "Datastream": the cards come out of the deck's draw pile and its discard pile, then the discard pile is shuffled
    // into the deck, which hides the order the player saw. Equal cards are alike, so a card the discard pile holds
    // comes from there.
    public void takeFromSkillDeck(SkillCardColor color, List<SkillCard> cards) {
        val id = DeckId.of(color);
        val discards = new ArrayList<>(game.decks().<SkillCard>deck(id).discardedCards());
        val fromDiscards = new ArrayList<SkillCard>();
        val fromDrawPile = new ArrayList<SkillCard>();
        cards.forEach(card -> (discards.remove(card) ? fromDiscards : fromDrawPile).add(card));
        if (!fromDrawPile.isEmpty()) {
            record(new CardsPulled(id, fromDrawPile));
        }
        if (!fromDiscards.isEmpty()) {
            record(new DiscardsPulled(id, fromDiscards));
        }
        gain(PlayerPile.SKILL, cards);
        shuffle(id);
    }

    public CrisisCard drawCrisisCard() {
        return draw(DeckId.CRISIS);
    }

    /**
     * @param deck the Crisis deck, or the set-aside New Caprica deck for a look ({@code GameView.crisisDeckToLookAt()})
     */
    public CrisisCard drawCrisisCard(DeckId deck) {
        return draw(deck);
    }

    public PlayerOps drawSuperCrisisCard() {
        val card = draw(DeckId.SUPER_CRISIS);
        gain(PlayerPile.SUPER_CRISIS, List.of(card));
        return this;
    }

    /**
     * Draws Mutiny Cards to choose from, e.g. for Tom Zarek (alt.)'s "Abuse Power": they are in no pile and in no hand
     * until the caller says where they go, so drawing them sends nobody to the "Brig".
     */
    public List<MutinyCard> drawMutinyCardsToChoose(int count) {
        return draw(DeckId.MUTINY, count);
    }

    public void holdMutinyCard(MutinyCard card) {
        gain(PlayerPile.MUTINY, List.of(card));
    }

    public void putMutinyCardsAtBottom(List<MutinyCard> cards) {
        if (!cards.isEmpty()) {
            record(new CardsAddedToBottom(DeckId.MUTINY, cards));
        }
    }

    public void drawMutinyCard() {
        val card = draw(DeckId.MUTINY);
        gain(PlayerPile.MUTINY, List.of(card)); // DrawMutinyCardEventProcessor sends a player to the "Brig"
    }

    public void drawMotiveCards() {
        List<MotiveCard> motiveCards = draw(DeckId.MOTIVE, 2);
        gain(PlayerPile.MOTIVE, motiveCards);
    }

    /**
     * A Motive Card of each allegiance, the top one of each in the shuffled deck: a game option for the setup.
     */
    public void drawBalancedMotiveCards() {
        val deck = game.decks().<MotiveCard>deck(DeckId.MOTIVE).cards();
        val motiveCards = Arrays.stream(Team.values())
                .map(team -> deck.stream().filter(card -> card.allegiance() == team).findFirst().orElseThrow())
                .toList();
        record(new CardsPulled(DeckId.MOTIVE, motiveCards));
        gain(PlayerPile.MOTIVE, motiveCards);
    }

    public DestinationCard drawDestinationCard() {
        return draw(DeckId.DESTINATION);
    }

    public void placeCrisisCardOnBottom(CrisisCard card) {
        record(new CardsAddedToBottom(DeckId.CRISIS, List.of(card)));
    }

    /**
     * Puts cards he looked at back on their deck: the top ones on top, the first highest, and the others at the bottom,
     * the first above the rest.
     */
    public void putBack(DeckId deck, List<?> top, List<?> bottom) {
        if (!top.isEmpty()) {
            record(new CardsAddedOnTop(deck, top));
        }
        if (!bottom.isEmpty()) {
            record(new CardsAddedToBottom(deck, bottom));
        }
    }

    public MissionCard drawMissionCard() {
        return draw(DeckId.MISSION);
    }

    public PlayerOps discard(SkillCard... cards) {
        if (cards.length > 0) {
            record(new CardsLost(player.number(), PlayerPile.SKILL, List.of(cards)));
            discardToDecks(List.of(cards));
        }
        return this;
    }

    /**
     * It goes to its discard pile before the ability resolves.
     */
    public void play(SkillCard card) {
        record(new CardsLost(player.number(), PlayerPile.SKILL, List.of(card)));
        record(new SkillCardPlayed(player.number(), card));
        discardToDeck(card);
    }

    public void discardRandomSkillCards(int count) {
        val hand = game.randomness().shuffled(player.skillCards().cards());
        discard(hand.stream().limit(count).toArray(SkillCard[]::new));
    }

    public Optional<LoyaltyCard> lookAtLoyaltyCard(int targetPlayerNumber) {
        val cards = game.player(targetPlayerNumber).loyaltyCards().cards();
        if (cards.isEmpty()) {
            return Optional.empty();
        }
        val card = game.randomness().shuffled(cards).getFirst();
        record(new LoyaltyCardSeen(player.number(), targetPlayerNumber, card));
        return Optional.of(card);
    }

    public List<LoyaltyCard> lookAtAllLoyaltyCards(int targetPlayerNumber) {
        val cards = game.player(targetPlayerNumber).loyaltyCards().cards();
        cards.forEach(card -> record(new LoyaltyCardSeen(player.number(), targetPlayerNumber, card)));
        return cards;
    }

    /**
     * Shows one of his Final Five cards to everyone after another player looked at it (rule 5.4.1.1).
     */
    public void showFinalFiveCard(LoyaltyCard card) {
        record(new FinalFiveCardShown(player.number(), card));
    }

    /**
     * Takes Loyalty Cards out of the game, e.g. the Final Five cards an execution reveals (rule 5.4.1.2).
     */
    public void removeLoyaltyCardsFromGame(List<LoyaltyCard> cards) {
        if (!cards.isEmpty()) {
            record(new CardsLost(player.number(), PlayerPile.LOYALTY, cards));
            record(new CardsRemovedFromGame(DeckId.LOYALTY, cards));
        }
    }

    public void holdQuorumCard(QuorumCard card) {
        gain(PlayerPile.QUORUM, List.of(card));
    }

    public void playHeldQuorumCard(QuorumCard card) {
        record(new CardsLost(player.number(), PlayerPile.QUORUM, List.of(card)));
    }

    public void discardHeldQuorumCard(QuorumCard card) {
        playHeldQuorumCard(card);
        discardToDeck(card);
    }

    /**
     * Each of the two players sees the cards, the others only how many.
     */
    public void giveSkillCards(int recipientPlayerNumber, List<SkillCard> cards) {
        if (!cards.isEmpty()) {
            record(new CardsLost(player.number(), PlayerPile.SKILL, cards));
            record(new CardsGained(recipientPlayerNumber, PlayerPile.SKILL, cards));
        }
    }

    public void takeRandomSkillCards(int fromPlayerNumber, int count) {
        val hand = game.randomness().shuffled(game.player(fromPlayerNumber).skillCards().cards());
        player(fromPlayerNumber).giveSkillCards(player.number(), hand.stream().limit(count).toList());
    }

    /**
     * It is in no pile until its text says where it goes.
     */
    public void playMutinyCard(MutinyCard card) {
        record(new CardsLost(player.number(), PlayerPile.MUTINY, List.of(card)));
    }

    /**
     * It is in no pile while it resolves.
     */
    public void playSuperCrisisCard(SuperCrisisCard card) {
        record(new CardsLost(player.number(), PlayerPile.SUPER_CRISIS, List.of(card)));
    }

    public void discardSuperCrisisCard(SuperCrisisCard card) {
        playSuperCrisisCard(card);
        record(new CardsDiscarded(DeckId.SUPER_CRISIS, List.of(card)));
    }

    /**
     * An empty Destiny deck is built anew before the next card, as after a skill check.
     */
    public void drawFromDestinyDeck(int count) {
        int left = count;
        while (left > 0) {
            if (game.decks().destiny().isEmpty()) {
                skillCheck().createDestinyDeck();
            }
            // a deck still empty after it was built anew fails the draw
            List<SkillCard> cards = draw(DeckId.DESTINY, Math.min(left, Math.max(1, game.decks().destiny().size())));
            gain(PlayerPile.SKILL, cards);
            left -= cards.size();
        }
        if (game.decks().destiny().isEmpty()) {
            skillCheck().createDestinyDeck();
        }
    }

    /**
     * The first card ends on top.
     */
    public void placeOnDestinyDeck(List<SkillCard> cards) {
        if (!cards.isEmpty()) {
            record(new CardsLost(player.number(), PlayerPile.SKILL, cards));
            record(new CardsAddedOnTop(DeckId.DESTINY, cards));
        }
    }

    public void discard(MutinyCard... cards) {
        if (cards.length > 0) {
            record(new CardsLost(player.number(), PlayerPile.MUTINY, List.of(cards)));
            discardToDecks(List.of(cards));
        }
    }

    public void infiltrateGalactica(Location infiltrateLocation) {
        record(new InfiltrationStarted(player.number()));
        moveTo(infiltrateLocation);
    }

    public void lookAtShip(Integer civId) {
        record(new CivilianShipRevealed(player.number(), civId));
    }

    // The player looks at cards of the deck that he doesn't take, so only he knows them.
    public void see(DeckId deck, List<?> cards) {
        record(new CardsSeen(player.number(), deck, cards));
    }

    public void pilot(int humanFighterId) {
        val character = player.character();
        galacticaBoard().shipInSpace(humanFighterId, HumanFighter.class); // fails when there is no such fighter
        record(new CharacterRemovedFromBoards(character));
        record(new PilotChanged(humanFighterId, character));
    }

    public void receiveSkillCard(SkillCard card) {
        gain(PlayerPile.SKILL, List.of(card));
    }

    public void clearAbilityTrigger(CharacterAbility ability) {
        record(new AbilityTriggerCleared(player.number(), ability));
    }

    public void gainMiracleToken() {
        // "He can do so only if he does not currently have one" (rule 4.3.1), up to three for Gaius Baltar (alt.), and
        // never as a revealed Cylon (rule 4.3.2).
        if (player.canGainMiracleToken()) {
            record(new MiracleTokenGained(player.number()));
        }
    }

    public void giveMiracleToken(int recipientPlayerNumber) {
        record(new MiracleTokenLost(player.number()));
        player(recipientPlayerNumber).gainMiracleToken();
    }

    // A miracle token paid as a cost, e.g. for a Rebel Basestar location (A2.3.10.1): no ability is used.
    public void spendMiracleToken() {
        record(new MiracleTokenLost(player.number()));
    }

    public void loseMiracleTokens() {
        val tokens = player.miracleTokens(); // each fact applies at once
        for (int i = 0; i < tokens; i++) {
            record(new MiracleTokenLost(player.number()));
        }
    }

    public void loseAbility(CharacterAbility ability) {
        record(new AbilityLost(player.number(), ability));
    }

    /**
     * Uses an ability of his character sheet. A miracle ability spends its miracle tokens (rule 4.3).
     */
    public void useAbility(CharacterAbility ability) {
        record(new AbilityUsed(player.number(), ability));
        for (int i = 0; i < ability.miracleTokens(); i++) {
            record(new MiracleTokenLost(player.number()));
        }
    }

    public void revealLoyaltyCard(LoyaltyCard card) {
        record(new LoyaltyCardRevealed(player.number(), card));
    }

    public void revealMotiveCard(MotiveCard card) {
        record(new MotiveCardRevealed(player.number(), card));
    }

    public void discardLoyaltyCards(List<LoyaltyCard> cards) {
        if (!cards.isEmpty()) {
            record(new CardsLost(player.number(), PlayerPile.LOYALTY, cards));
            record(new CardsDiscarded(DeckId.LOYALTY, cards));
        }
    }

    public void giveLoyaltyCards(int recipientPlayerNumber, List<LoyaltyCard> cards) {
        record(new CardsLost(player.number(), PlayerPile.LOYALTY, cards));
        record(new CardsGained(recipientPlayerNumber, PlayerPile.LOYALTY, cards));
    }

    public void eliminate() {
        record(new Eliminated(player.number()));
    }

    /**
     * A viper he pilots goes back to the "Reserves".
     */
    public void removeCharacter() {
        val character = player.character();
        galacticaBoard().pilotedFighter(character).ifPresent(fighter -> ship(fighter.id()).returnToReserves());
        if (game.locate(character).isPresent()) {
            record(new CharacterRemovedFromBoards(character));
        }
        record(new CharacterRemoved(player.number(), character));
    }

    /**
     * Ends the Cylon Leader's Infiltration, for any reason (rule 6.2.3.5): he goes back to the "Resurrection Ship" (or
     * "Hub Destroyed") and
     * discards the Quorum Cards given to him, without effect, and his Mutiny Cards. He keeps his miracle token (rule
     * 4.3.2).
     */
    public void endInfiltration() {
        endInfiltration(game.resurrectionLocation());
    }

    /**
     * Ends the Infiltration at another Cylon location, as Aaron Doral's "Meticulous" lets him.
     */
    public void endInfiltration(Location destination) {
        record(new InfiltrationEnded(player.number()));
        sendUnlessThere(destination);
        titles().discardQuorumCardsGivenTo(player.number());
        discard(player.mutinyCards().cards().toArray(MutinyCard[]::new));
    }

    /**
     * Sends a Cylon player to the "Resurrection Ship", or to what stands for it ({@code GameView.resurrectionLocation}).
     */
    public void resurrect() {
        sendUnlessThere(game.resurrectionLocation());
    }

    // While Galactica is away he may stand in the "Medical Center" already.
    private void sendUnlessThere(Location destination) {
        if (!game.locate(player.character()).equals(Optional.of(destination))) {
            sendTo(destination);
        }
    }

    private void gain(PlayerPile pile, List<?> cards) {
        record(new CardsGained(player.number(), pile, cards));
    }
}
