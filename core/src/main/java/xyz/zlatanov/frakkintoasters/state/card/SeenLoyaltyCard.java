package xyz.zlatanov.frakkintoasters.state.card;

// A Loyalty Card of another player that a player saw: he looked at it, e.g. after passing "Informing the Public", or its
// holder showed it to everyone, a Final Five card.
public record SeenLoyaltyCard(int ownerPlayerNumber, LoyaltyCard card) {
}
