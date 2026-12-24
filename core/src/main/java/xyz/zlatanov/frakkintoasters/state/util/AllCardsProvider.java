package xyz.zlatanov.frakkintoasters.state.util;

import lombok.val;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.deck.Deck;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

public class AllCardsProvider {

    public static Deck<CivilianShip> civilianShipsDeck() {
        val deck = new Deck<CivilianShip>(false);
        // the ids say nothing about the cargo: every shuffle deals them anew (AbstractOps.shuffle)
        deck.addOnTop(new CivilianShip(2001, 0, 0, 0));
        deck.addOnTop(new CivilianShip(2002, 0, 0, 0));
        deck.addOnTop(new CivilianShip(2003, 0, 0, 2));
        deck.addOnTop(new CivilianShip(2004, 0, 0, 2));
        deck.addOnTop(new CivilianShip(2005, 0, 0, 1));
        deck.addOnTop(new CivilianShip(2006, 0, 0, 1));
        deck.addOnTop(new CivilianShip(2007, 0, 0, 1));
        deck.addOnTop(new CivilianShip(2008, 0, 0, 1));
        deck.addOnTop(new CivilianShip(2009, 0, 0, 1));
        deck.addOnTop(new CivilianShip(2010, 0, 0, 1));
        deck.addOnTop(new CivilianShip(2011, 0, 1, 1));
        deck.addOnTop(new CivilianShip(2012, 1, 0, 1));
        return deck;
    }

    /**
     * The Crisis deck of 141 cards (Appendix A2.3.9): every Crisis Card but New Caprica's, in the enum's order, then the
     * base game's 3 more "Food Shortage" and 2 more "Water Shortage" with the basestar and the jump icon. The New Caprica
     * deck is set aside apart (rule A3.6.1).
     */
    public static Deck<CrisisCard> crisisCards() {
        return new Deck<CrisisCard>(true)
                .addOnTop(Arrays.stream(CrisisCard.values()).filter(card -> !CrisisCard.NEW_CAPRICA.contains(card)).toList())
                .addOnTop(List.of(CrisisCard.FOOD_SHORTAGE, CrisisCard.FOOD_SHORTAGE, CrisisCard.FOOD_SHORTAGE,
                        CrisisCard.WATER_SHORTAGE_BASESTAR_AND_JUMP, CrisisCard.WATER_SHORTAGE_BASESTAR_AND_JUMP));
    }

    @SafeVarargs
    public static <T extends Enum<T>> Deck<T> genericDeck(Class<T> clazz, T... repeatedCards) {
        return genericDeck(clazz, true, repeatedCards);
    }

    @SafeVarargs
    public static <T extends Enum<T>> Deck<T> genericDeck(Class<T> clazz, boolean autoShuffle, T... repeatedCards) {
        return new Deck<T>(autoShuffle)
                .addOnTop(Arrays.asList(clazz.getEnumConstants()))
                .addOnTop(Arrays.asList(repeatedCards));
    }

    public static Deck<DestinationCard> destinationCards() {
        val deck = new Deck<DestinationCard>();
        for (val card : DestinationCard.values()) {
            deck.addOnTop(Collections.nCopies(card.copies(), card));
        }
        return deck;
    }

    // Each color has 35 cards (Appendix A2.3.8): five 0, nine 1, seven 2, six 3, four 4, three 5 and one 6. The 21 of
    // the base game, one of each strength from 1 to 6 (Pegasus), three 0 cards (Exodus), and two 0 cards and one each of
    // 3, 4 and 5 (Daybreak), told apart by the set symbol on the card.
    public static Deck<SkillCard> politicsCards() {
        return new Deck<SkillCard>()
                .addOnTop(skills(8, 1, CONSOLIDATE_POWER))
                .addOnTop(skills(6, 2, CONSOLIDATE_POWER))
                .addOnTop(skills(4, 3, INVESTIGATIVE_COMMITTEE))
                .addOnTop(skills(2, 4, INVESTIGATIVE_COMMITTEE))
                .addOnTop(skills(1, 5, INVESTIGATIVE_COMMITTEE))
                .addOnTop(skills(1, 1, SUPPORT_THE_PEOPLE))
                .addOnTop(skills(1, 2, SUPPORT_THE_PEOPLE))
                .addOnTop(skills(1, 3, PREVENTIVE_POLICY))
                .addOnTop(skills(1, 4, PREVENTIVE_POLICY))
                .addOnTop(skills(1, 5, PREVENTIVE_POLICY))
                .addOnTop(skills(1, 6, POLITICAL_PROWESS))
                .addOnTop(skills(3, 0, RED_TAPE)) // Exodus, as the other colors' three 0 cards
                .addOnTop(skills(1, 3, POPULAR_INFLUENCE))
                .addOnTop(skills(1, 4, POPULAR_INFLUENCE))
                .addOnTop(skills(1, 5, NEGOTIATION))
                .addOnTop(skills(2, 0, FORCE_THEIR_HAND));
    }


    public static Deck<SkillCard> leadershipCards() {
        return new Deck<SkillCard>()
                .addOnTop(skills(8, 1, EXECUTIVE_ORDER))
                .addOnTop(skills(6, 2, EXECUTIVE_ORDER))
                .addOnTop(skills(4, 3, DECLARE_EMERGENCY))
                .addOnTop(skills(2, 4, DECLARE_EMERGENCY))
                .addOnTop(skills(1, 5, DECLARE_EMERGENCY))
                .addOnTop(skills(1, 1, MAJOR_VICTORY))
                .addOnTop(skills(1, 2, MAJOR_VICTORY))
                .addOnTop(skills(1, 3, AT_ANY_COST))
                .addOnTop(skills(1, 4, AT_ANY_COST))
                .addOnTop(skills(1, 5, AT_ANY_COST))
                .addOnTop(skills(3, 0, IRON_WILL))
                .addOnTop(skills(1, 6, STATE_OF_EMERGENCY))
                .addOnTop(skills(2, 0, ALL_HANDS_ON_DECK))
                .addOnTop(skills(1, 3, RESTORE_ORDER))
                .addOnTop(skills(1, 4, RESTORE_ORDER))
                .addOnTop(skills(1, 5, CHANGE_OF_PLANS));
    }

    public static Deck<SkillCard> tacticsCards() {
        return new Deck<SkillCard>()
                .addOnTop(skills(8, 1, LAUNCH_SCOUT))
                .addOnTop(skills(6, 2, LAUNCH_SCOUT))
                .addOnTop(skills(4, 3, STRATEGIC_PLANNING))
                .addOnTop(skills(2, 4, STRATEGIC_PLANNING))
                .addOnTop(skills(1, 5, STRATEGIC_PLANNING))
                .addOnTop(skills(1, 1, GUTS_AND_INITIATIVE))
                .addOnTop(skills(1, 2, GUTS_AND_INITIATIVE))
                .addOnTop(skills(1, 3, CRITICAL_SITUATION))
                .addOnTop(skills(1, 4, CRITICAL_SITUATION))
                .addOnTop(skills(1, 5, CRITICAL_SITUATION))
                .addOnTop(skills(3, 0, TRUST_INSTINCTS))
                .addOnTop(skills(1, 6, SCOUTING_FOR_FUEL))
                .addOnTop(skills(1, 3, UNORTHODOX_PLAN))
                .addOnTop(skills(1, 4, UNORTHODOX_PLAN))
                .addOnTop(skills(1, 5, A_SECOND_CHANCE))
                .addOnTop(skills(2, 0, QUICK_THINKING));
    }

    public static Deck<SkillCard> pilotingCards() {
        return new Deck<SkillCard>()
                .addOnTop(skills(8, 1, EVASIVE_MANOEUVRES))
                .addOnTop(skills(6, 2, EVASIVE_MANOEUVRES))
                .addOnTop(skills(4, 3, MAXIMUM_FIREPOWER))
                .addOnTop(skills(2, 4, MAXIMUM_FIREPOWER))
                .addOnTop(skills(1, 5, MAXIMUM_FIREPOWER))
                .addOnTop(skills(1, 1, FULL_THROTTLE))
                .addOnTop(skills(1, 2, FULL_THROTTLE))
                .addOnTop(skills(1, 3, RUN_INTERFERENCE))
                .addOnTop(skills(1, 4, RUN_INTERFERENCE))
                .addOnTop(skills(1, 5, RUN_INTERFERENCE))
                .addOnTop(skills(3, 0, PROTECT_THE_FLEET))
                .addOnTop(skills(1, 6, BEST_OF_THE_BEST))
                .addOnTop(skills(2, 0, DOGFIGHT))
                .addOnTop(skills(1, 3, COMBAT_VETERAN))
                .addOnTop(skills(1, 4, COMBAT_VETERAN))
                .addOnTop(skills(1, 5, LAUNCH_RESERVES));
    }

    public static Deck<SkillCard> engineeringCards() {
        return new Deck<SkillCard>()
                .addOnTop(skills(8, 1, REPAIR))
                .addOnTop(skills(6, 2, REPAIR))
                .addOnTop(skills(4, 3, SCIENTIFIC_RESEARCH))
                .addOnTop(skills(2, 4, SCIENTIFIC_RESEARCH))
                .addOnTop(skills(1, 5, SCIENTIFIC_RESEARCH))
                .addOnTop(skills(1, 1, JURY_RIGGED))
                .addOnTop(skills(1, 2, JURY_RIGGED))
                .addOnTop(skills(1, 3, CALCULATIONS))
                .addOnTop(skills(1, 4, CALCULATIONS))
                .addOnTop(skills(1, 5, CALCULATIONS))
                .addOnTop(skills(3, 0, ESTABLISH_NETWORK))
                .addOnTop(skills(1, 6, BUILD_NUKE))
                .addOnTop(skills(2, 0, INSTALL_UPGRADES))
                .addOnTop(skills(1, 3, RAPTOR_SPECIALIST))
                .addOnTop(skills(1, 4, RAPTOR_SPECIALIST))
                .addOnTop(skills(1, 5, TEST_THE_LIMITS));
    }

    public static Deck<SkillCard> treacheryCards() {
        return new Deck<SkillCard>()
                // 26 cards (Appendix A2.3.8): twelve 0, eight 3, three 4 and three 5. The components sheet in
                // assets/Rules gives how the 0s and the 3s split between their two cards: evenly.
                .addOnTop(skills(6, 0, DRADIS_CONTACT))
                .addOnTop(skills(6, 0, BAIT))
                .addOnTop(skills(4, 3, A_BETTER_MACHINE))
                .addOnTop(skills(4, 3, PERSONAL_VICES))
                .addOnTop(skills(3, 4, VIOLENT_OUTBURSTS))
                .addOnTop(skills(3, 5, EXPLOIT_A_WEAKNESS));
    }

    private static List<SkillCard> skills(int quantity, int value, SkillCardType type) {
        val result = new ArrayList<SkillCard>();
        for (int i = 0; i < quantity; i++) {
            result.add(new SkillCard(value, type));
        }
        return result;
    }
}
