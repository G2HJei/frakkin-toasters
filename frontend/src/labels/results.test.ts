import {describe, expect, it} from 'vitest';
import {partArt} from '../art/Words';
import type {Cause, Moment} from '../wire/types';
import type {LabelContext} from './describe';
import {momentLabel, momentParts, teamLabel} from './results';

const context = {playerName: (player: number) => `Player ${player}`} as unknown as LabelContext;

const cause = (of: Partial<Cause>) => of as Cause;

const moment = (of: Partial<Moment>) => ({
    turn: 4,
    playerNumber: null,
    character: null,
    distance: null,
    early: false,
    losses: {},
    causes: [],
    destroyed: {},
    depleted: [], ...of
}) as Moment;

const label = (of: Partial<Moment>) => momentLabel(moment(of), context);

// the names to hover, with the image each shows
const named = (of: Partial<Moment>) =>
    momentParts(moment(of), {...context, artOf: partArt})
        .filter((part) => part.art)
        .map((part) => [part.text, part.art?.key]);

describe('momentParts', () => {
    it('names a card with printings of its own once, by the first', () => {
        const causes = [cause({crisis: 'RIOTS_JUMP'}), cause({crisis: 'RIOTS_NO_JUMP'}), cause({trauma: 'DISASTER'})];
        expect(named({kind: 'WORST_TURN', losses: {FUEL: 3}, causes})).toEqual([
            ['Riots', 'CrisisCard/RIOTS_JUMP'],
            ['trauma disaster', 'TraumaToken/DISASTER'],
        ]);
    });
});

describe('momentLabel', () => {
    it('tells an early jump with what it left behind, and a blind one with who made it', () => {
        const jump = {kind: 'JUMPED', destination: 'DEEP_SPACE', distance: 3} as const;
        expect(label(jump)).toBe('The fleet jumps to Deep Space: distance 3');
        expect(label({...jump, early: true})).toBe('The fleet jumps early to Deep Space: distance 3');
        expect(label({
            ...jump,
            early: true,
            losses: {POPULATION: 3}
        })).toBe('The fleet jumps early to Deep Space, leaving 3 population behind: distance 3');
        expect(label({
            ...jump,
            early: true,
            character: 'HELENA_CAIN',
            ability: 'BLIND_JUMP',
            losses: {POPULATION: 2, MORALE: 1}
        })).toBe(
            'Helena Cain takes the fleet to Deep Space with Blind Jump, losing 1 morale and 2 population: distance 3',
        );
    });

    it('tells what a nuke did', () => {
        const nuke = {kind: 'NUKE_LAUNCHED', character: 'WILLIAM_ADAMA'} as const;
        expect(label(nuke)).toBe('William Adama launches a nuke, which hits nothing');
        expect(label({...nuke, basestarDamaged: true})).toBe('William Adama launches a nuke, which damages a basestar');
        expect(label({
            ...nuke,
            destroyed: {RAIDER: 3, BASESTAR: 1}
        })).toBe('William Adama launches a nuke, which destroys a basestar and 3 raiders');
    });

    it('names who destroyed a basestar where somebody did', () => {
        expect(label({
            kind: 'BASESTAR_DESTROYED',
            character: 'KARA_STARBUCK_THRACE'
        })).toBe('Kara "Starbuck" Thrace destroys a basestar');
        expect(label({kind: 'BASESTAR_DESTROYED'})).toBe('A basestar is destroyed');
    });

    it('tells a miracle ability with the card it was used on', () => {
        const used = {
            kind: 'MIRACLE_USED',
            character: 'SHARON_BOOMER_VALERII',
            ability: 'MYSTERIOUS_INTUITION'
        } as const;
        expect(label(used)).toBe('Sharon "Boomer" Valerii uses Mysterious Intuition');
        expect(label({
            ...used,
            causes: [cause({crisis: 'WATER_SABOTAGED'})]
        })).toBe('Sharon "Boomer" Valerii uses Mysterious Intuition on Water Sabotaged');
    });

    it('names what a moment came from', () => {
        expect(label({
            kind: 'BRIGGED',
            character: 'TOM_ZAREK'
        })).toBe('Tom Zarek is sent to the “Brig” from the Admiral\'s Quarters');
        expect(label({
            kind: 'DETAINED',
            character: 'TOM_ZAREK'
        })).toBe('Tom Zarek is sent to Detention from the Admiral\'s Quarters');
        expect(label({
            kind: 'EXECUTED',
            character: 'TOM_ZAREK',
            causes: [cause({location: 'AIRLOCK'})]
        })).toBe('Tom Zarek is executed (Airlock)');
        expect(label({
            kind: 'EXECUTED',
            character: 'TOM_ZAREK',
            causes: [cause({quorumCard: 'EXECUTE_PRISONER'})]
        })).toBe('Tom Zarek is executed (Execute Prisoner)');
        expect(label({
            kind: 'BASESTAR_DESTROYED',
            causes: [cause({mission: 'ATTACK_ON_THE_COLONY'})]
        })).toBe('A basestar is destroyed (Attack on the Colony)');
        expect(label({
            kind: 'GALACTICA_BOARDED',
            furthest: 'START',
            causes: [cause({superCrisis: 'CYLON_INTRUDERS'})]
        })).toBe(
            'Centurions board Galactica (Cylon Intruders) and get no further',
        );
        expect(label({
            kind: 'GAME_ENDED',
            winner: 'CYLONS',
            ending: 'RESOURCES_DEPLETED',
            depleted: ['MORALE'],
            causes: [cause({crisis: 'PRISON_LABOR'})]
        })).toBe(
            'The Cylons win: morale ran out (Prison Labor)',
        );
    });

    it('names a Final Five card and a trauma disaster', () => {
        const executed = {kind: 'EXECUTED', character: 'TOM_ZAREK'} as const;
        expect(label({
            ...executed,
            causes: [cause({finalFive: 'FINAL_FIVE_THEY_ARE_EXECUTED'})]
        })).toBe('Tom Zarek is executed (Final Five: They Are Executed)');
        expect(label({
            ...executed,
            causes: [cause({trauma: 'DISASTER'})]
        })).toBe('Tom Zarek is executed (trauma disaster)');
    });

    it('names a card that has printings of its own once', () => {
        const causes = [cause({crisis: 'RIOTS_JUMP'}), cause({crisis: 'RIOTS_NO_JUMP'}), cause({destination: 'TYLIUM_PLANET'})];
        expect(label({
            kind: 'WORST_TURN',
            losses: {FUEL: 3},
            causes
        })).toBe('The fleet’s worst turn (Riots and Tylium Planet): 3 fuel lost');
    });

    it('tells how far the centurions got', () => {
        const boarded = (furthest: Moment['furthest']) => label({kind: 'GALACTICA_BOARDED', furthest});
        expect(boarded('START')).toBe('Centurions board Galactica and get no further');
        expect(boarded('POSITION_2')).toBe('Centurions board Galactica and get 2 of the 4 steps to taking her');
        expect(boarded('HUMANS_LOSE')).toBe('Centurions board Galactica and take it in the end');
    });

    it('tells the start of the Sleeper Agent phase with the distance it began at', () => {
        expect(label({kind: 'SLEEPER_AGENT_PHASE', distance: 5})).toBe('The Sleeper Agent phase begins: distance 5');
    });

    it('names the Loyalty Card a Cylon reveals', () => {
        const revealed = {
            kind: 'CYLON_REVEALED',
            character: 'GAIUS_BALTAR',
            loyaltyCard: 'CYLON_DAMAGE_GALACTICA'
        } as const;
        expect(label(revealed)).toBe('Gaius Baltar reveals You Are a Cylon: Damage Galactica');
        expect(named(revealed)).toContainEqual(['You Are a Cylon: Damage Galactica', 'LoyaltyCard/CYLON_DAMAGE_GALACTICA']);
    });

    it('tells the worst turn, and the goals and motives revealed', () => {
        expect(label({
            kind: 'WORST_TURN',
            losses: {POPULATION: 2, MORALE: 2}
        })).toBe('The fleet’s worst turn: 2 morale and 2 population lost');
        expect(label({
            kind: 'PERSONAL_GOAL_REVEALED',
            character: 'SAUL_TIGH',
            loyaltyCard: 'NOT_CYLON_SELFISH'
        })).toBe('Saul Tigh reveals the Personal Goal Selfish');
        expect(label({
            kind: 'MOTIVE_CARD_REVEALED',
            character: 'CAPRICA_SIX',
            motiveCard: 'END_THE_CHASE'
        })).toBe('Caprica Six reveals the Motive Card End the Chase');
    });

    it('tells how the game was won', () => {
        const won = (moment: Partial<Moment>) => label({kind: 'GAME_ENDED', winner: 'CYLONS', ...moment});
        expect(won({
            ending: 'RESOURCES_DEPLETED',
            depleted: ['FUEL', 'MORALE']
        })).toBe('The Cylons win: fuel and morale ran out');
        expect(won({ending: 'GALACTICA_DESTROYED'})).toBe('The Cylons win: Galactica was destroyed');
        expect(won({ending: 'GALACTICA_BOARDED'})).toBe('The Cylons win: centurions took Galactica');
        expect(won({ending: 'NO_HUMAN_LEFT'})).toBe('The Cylons win: the Trial left no human');
        expect(won({
            ending: 'OBJECTIVE_REACHED',
            winner: 'HUMANS',
            objective: 'IONIAN_NEBULA'
        })).toBe('The humans win: the fleet reached the Ionian Nebula');
        expect(won({
            ending: 'CYLON_HANDICAP',
            winner: 'CYLONS'
        })).toBe('The Cylons win: the humans only just made it, and a "You Are a Cylon" card was never dealt');
        expect(won({ending: null})).toBe('The Cylons win');
    });
});

describe('teamLabel', () => {
    it('tells since when a Cylon is one, and when he showed it', () => {
        expect(teamLabel({cylon: false, cylonSinceTurn: null, revealedOnTurn: null})).toBe('Human');
        expect(teamLabel({
            cylon: true,
            cylonSinceTurn: 0,
            revealedOnTurn: 6
        })).toBe('Cylon from the start, revealed on turn 6');
        expect(teamLabel({
            cylon: true,
            cylonSinceTurn: 18,
            revealedOnTurn: null
        })).toBe('Cylon since turn 18, never revealed');
        expect(teamLabel({cylon: true, cylonSinceTurn: null, revealedOnTurn: null})).toBe('Cylon Leader');
    });
});
