package xyz.zlatanov.frakkintoasters.bot;

import lombok.With;

/**
 * How much a bot says and believes (agents/bots.md, "Talk").
 *
 * @param sure    the chance from which it says that it passes a check alone, and that its cards then have to reach
 * @param kept    the chance that the cards of another who said it have to reach at their best: some say it sooner
 * @param held    the chance that a player it trusts holds a card from which it asks for the card
 * @param trusted the suspicion below which it takes a player's word
 * @param doubted the share of his cards a human still to play is expected to put in where somebody says he passes the
 *                check alone and the seat doesn't believe it: some of the others do
 * @param quiet   the same of one who says what he adds to other checks and nothing of this one
 * @param saved   the same where somebody said that the cards are better saved
 * @param word    what leaving out a card it promised costs it, unless enough is in without
 * @param spare   the chance of a pass without it from which it keeps back a card it promised
 * @param hopeless the chance below which it says that a check can't be passed
 * @param enough  the chance from which it adds cards to a check others want to save them on, and says so
 * @param little  the stakes below which it says that failing a check costs little
 * @param lying   how often a hidden Cylon lies about a check worth it
 * @param lieFrom the stakes from which he does
 * @param leaning how much less the others add for each point of strength he promises
 * @param stranger the chance that cards put in against the word of who passes the check alone are a Cylon's
 * @param revealed the strength a player who passes a check alone reckons with from each revealed Cylon
 * @param hidden  the same from the hidden Cylons together, by how sure one is still to play
 * @param orders  around an "Executive Order"
 * @param cards   around a card before a check that somebody asks for
 */
public record TalkTuning(@With double sure, double kept, double held, @With double trusted, double doubted, double quiet,
                         double saved, double word, double spare, double hopeless, double enough, double little,
                         @With double lying, @With double lieFrom, double leaning, double stranger, double revealed,
                         double hidden, Orders orders, Cards cards) {

    public static final TalkTuning DEFAULT = new TalkTuning(0.9, 0.75, 0.15, 0.5, 0.5, 0.3, 0.4, 2, 0.97, 0.25, 0.5, 1,
            0.5, 2, 0.5, 0.8, 3, 2, Orders.DEFAULT, Cards.DEFAULT);

    /**
     * @param ask    what the seat's two actions have to be worth for it to ask for an "Executive Order"
     * @param unseen the same where they are worth more than everyone sees, by its cards
     * @param asked  how much more the order is worth to a player who trusts the one who asked for it
     * @param counts what the order for him counts at least then, whatever that player sees in it
     * @param next   how much more an asker's suspicion counts where he plays next
     * @param word   what an ordered human's action counts more for when it is the one he promised
     * @param lift   what "Strategic Planning" has to add to a roll for the seat to ask for it
     */
    public record Orders(double ask, double unseen, double asked, double counts, double next, double word, double lift) {

        public static final Orders DEFAULT = new Orders(2, 1, 0.5, 3, 2, 1, 0.4);
    }

    /**
     * @param ask   what a card before the check has to add to it, by the seat's own cards, for the seat to ask for one
     * @param asked how much more it is worth to who holds one that a player he trusts asked for it
     */
    public record Cards(double ask, double asked) {

        public static final Cards DEFAULT = new Cards(0.8, 0.5);
    }
}
