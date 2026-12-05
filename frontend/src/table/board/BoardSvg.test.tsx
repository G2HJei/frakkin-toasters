import {fireEvent, render, within} from '@testing-library/react';
import {afterEach, describe, expect, it, vi} from 'vitest';
import {AnsweringContext, NO_OFFER, type Offer} from '../../input/boardAnswers';
import type {Move} from '../../input/answers';
import {BoardSvg} from './BoardSvg';
import {DecksDialog} from './DecksDialog';
import {useDecks} from './decks';
import {useReveal} from '../reveal';
import {Table, tableContext} from '../tableContext';
import type {GameProjection} from '../../wire/types';
import {useGameStore} from '../../live/gameStore';

const location = (name: string, characters: string[] = [], damaged = false) => ({location: name, damaged, characters});

// A projection as the backend sends it, cut down to what the board draws.
const game = {
    viewer: {kind: 'Observer'},
    objective: 'KOBOL',
    titles: {president: 'LAURA_ROSLIN', admiral: 'WILLIAM_ADAMA', cag: 'KARA_STARBUCK_THRACE'},
    turn: {
        currentPlayer: 1,
        actingPlayer: 1,
        crisisCards: ['WATER_SABOTAGED'],
        dieRoll: {value: 5, cards: [], modifier: 0, result: 5}
    },
    players: [{number: 1, character: 'WILLIAM_ADAMA'}],
    galactica: {
        fuel: 8,
        food: 7,
        morale: 9,
        population: 12,
        jumpPreparation: 'POSITION_2',
        locations: [
            location('RESEARCH_LAB', ['WILLIAM_ADAMA']),
            location('ARMORY', [], true),
            ...['1', '2', '7_8', '5_6', '3'].map((area) => location(`GALACTICA_SPACE_${area}`)),
        ],
        ships: [{
            id: 3,
            type: 'VIPER',
            location: 'GALACTICA_SPACE_2',
            pilot: 'KARA_STARBUCK_THRACE',
            damage: [],
            cargo: null
        }],
        reserves: [{id: 4, type: 'VIPER', location: null, pilot: null, damage: [], cargo: null}],
        damagedVipers: [],
        boardingParty: [{id: 1040, position: 'POSITION_1'}],
    },
    pegasus: {engineRoomActivated: false, destroyed: false, locations: [location('AIRLOCK', ['LAURA_ROSLIN'])]},
    cylonFleet: {
        pursuit: 'START',
        locations: [location('CYLON_FLEET_SPACE_2')],
        ships: [{id: 1019, type: 'RAIDER', location: 'CYLON_FLEET_SPACE_2', pilot: null, damage: [], cargo: null}],
    },
    cylonSupply: {basestars: 2, raiders: 12, heavyRaiders: 4, centurions: 3},
    decks: [
        {deck: 'CRISIS', size: 70, discardSize: 2, discardTop: 'WATER_SABOTAGED', drawPile: null},
        {deck: 'POLITICS', size: 12, discardSize: 1, discardTop: {type: 'RED_TAPE', value: 0}, drawPile: null},
    ],
    skillCheck: null,
    destinations: ['ALGAE_PLANET'],
    distanceTraveled: 2,
    nukes: 2,
} as unknown as GameProjection;

function renderBoard(offer: Offer, projection: GameProjection = game, onTarget = vi.fn()) {
    return render(
        <Table.Provider value={tableContext(projection, false, null)}>
            <AnsweringContext.Provider value={{offer, onTarget}}>
                <BoardSvg/>
            </AnsweringContext.Provider>
        </Table.Provider>,
    ).container;
}

afterEach(() => {
    useGameStore.getState().reset();
    useDecks.getState().hide();
    useReveal.getState().hide();
});

const inSpace = (id: number, type: string, location: string, extra: object = {}) => ({
    id,
    type,
    location,
    pilot: null,
    damage: [],
    cargo: null, ...extra
});

// more ships of a type than the one row of the Space 5–6 area holds apart, so they pile up
const crowd = (first: number, count: number, type: string) =>
    Array.from({length: count}, (_, index) => inSpace(first + index, type, 'GALACTICA_SPACE_5_6'));

describe('the board', () => {
    it('lights up the locations, ships and standees an input can be answered with, and the Act chip, and sends a click on each', () => {
        const move = {
            option: null,
            followup: null,
            event: {kind: 'MoveEvent', playerNumber: 1, destination: 'ARMORY', discardCard: null},
            submits: true,
            pick: null
        } as Move;
        const offer: Offer = {
            targets: new Map([
                ['location:ARMORY', [move]],
                ['ship:3', [move]],
                ['player:1', [move]],
            ]),
            acts: new Map([['RESEARCH_LAB', {kind: 'ResearchLabEvent', moves: [move]}]]),
            picked: new Set(),
        };
        const onTarget = vi.fn();
        const board = renderBoard(offer, game, onTarget);

        const armory = board.querySelector('[data-location="ARMORY"]')!;
        expect(armory.getAttribute('role')).toBe('button');
        expect(board.querySelector('[data-location="RESEARCH_LAB"]')?.getAttribute('role')).toBeNull();
        fireEvent.click(armory);
        expect(onTarget).toHaveBeenLastCalledWith({type: 'location', location: 'ARMORY'}, expect.anything());

        const viper = board.querySelector('[data-ship="3"]')!;
        expect(viper.classList).toContain('target');
        fireEvent.click(viper);
        expect(onTarget).toHaveBeenLastCalledWith({type: 'ship', id: 3}, expect.anything());

        fireEvent.click(board.querySelector('[data-character="WILLIAM_ADAMA"]')!);
        expect(onTarget).toHaveBeenLastCalledWith({type: 'player', playerNumber: 1}, expect.anything());

        fireEvent.click(board.querySelector('[data-location="RESEARCH_LAB"] .act')!);
        expect(onTarget).toHaveBeenLastCalledWith({type: 'kind', kind: 'ResearchLabEvent'}, expect.anything());
    });

    it('takes a click anywhere on a stack of civilian ships with a lit one: its lit ships to pick from, or its one lit ship', () => {
        const destroy = (option: number, shipId: number) => ({
            option,
            followup: null,
            event: {kind: 'DestroyCivilianShipEvent', shipId, escortOffered: false},
            submits: false,
            pick: null
        }) as Move;
        const offerOf = (ids: number[]): Offer => ({
            targets: new Map(ids.map((id, option) => [`ship:${id}`, [destroy(option, id)]])),
            acts: new Map(),
            picked: new Set(),
        });
        const projection = {
            ...game,
            galactica: {...game.galactica!, ships: crowd(30, 14, 'CIVILIAN').reverse()},
        } as unknown as GameProjection;
        const onTarget = vi.fn();
        const onStack = vi.fn();
        const board = (offer: Offer) => (
            <Table.Provider value={tableContext(projection, false, null)}>
                <AnsweringContext.Provider value={{offer, onTarget, onStack}}>
                    <BoardSvg/>
                </AnsweringContext.Provider>
            </Table.Provider>
        );
        const view = render(board(offerOf([30, 32])));
        const stack = view.container.querySelector('[data-stack="30"]')!;

        // the stack is the target, its ships take no click of their own
        expect(stack.classList).toContain('target');
        expect(stack.querySelector('[data-ship="30"]')?.getAttribute('role')).toBeNull();
        fireEvent.click(stack.querySelector('[data-ship="31"]')!);
        expect(onStack).toHaveBeenCalledWith([30, 32], expect.anything());
        expect(onTarget).not.toHaveBeenCalled();

        view.rerender(board(offerOf([32])));
        fireEvent.click(stack.querySelector('[data-ship="30"]')!);
        expect(onTarget).toHaveBeenCalledWith({type: 'ship', id: 32}, expect.anything());

        view.rerender(board(NO_OFFER));
        expect(stack.classList).not.toContain('target');
    });

    it("picks the first of a stack of alike ships in a space area; the reserves' ships are a target each", () => {
        const attack = (cylonShipId: number) => ({
            option: null,
            followup: null,
            event: {kind: 'AttackCylonShipEvent', humanFighterId: null, cylonShipId},
            submits: true,
            pick: null
        }) as Move;
        const repair = (viperId: number) => ({
            option: null,
            followup: null,
            event: {kind: 'RepairEvent', playerNumber: 1, card: null, viperIds: [viperId]},
            submits: true,
            pick: null
        }) as Move;
        const reserve = (id: number) => ({id, type: 'VIPER', location: null, pilot: null, damage: [], cargo: null});
        const projection = {
            ...game,
            galactica: {
                ...game.galactica!,
                ships: crowd(1016, 14, 'RAIDER'),
                reserves: [reserve(4), reserve(5)],
            },
        } as unknown as GameProjection;
        const onTarget = vi.fn();
        const onStack = vi.fn();
        const offer: Offer = {
            targets: new Map([['ship:1016', [attack(1016)]], ['ship:1017', [attack(1017)]], ['ship:4', [repair(4)]], ['ship:5', [repair(5)]]]),
            acts: new Map(),
            picked: new Set(),
        };
        const board = render(
            <Table.Provider value={tableContext(projection, false, null)}>
                <AnsweringContext.Provider value={{offer, onTarget, onStack}}>
                    <BoardSvg/>
                </AnsweringContext.Provider>
            </Table.Provider>,
        ).container;

        // raiders are alike: no list, the click is on the first
        expect(board.querySelector('[data-stack="1016"]')?.classList).toContain('target');
        fireEvent.click(board.querySelector('[data-ship="1017"]')!);
        expect(onStack).not.toHaveBeenCalled();
        expect(onTarget).toHaveBeenLastCalledWith({type: 'ship', id: 1016}, expect.anything());

        // the reserves aren't space: a click on a viper there is on it
        expect(board.querySelector('[data-stack="4"]')?.classList).not.toContain('target');
        fireEvent.click(board.querySelector('[data-ship="5"]')!);
        expect(onTarget).toHaveBeenCalledWith({type: 'ship', id: 5}, expect.anything());
    });

    it('takes a pick back on a click on the picked ship, or a stack lit by nothing but it; not what is only shown picked', () => {
        const destroy = (shipId: number) => ({
            option: 0,
            followup: null,
            event: {kind: 'DestroyCivilianShipEvent', shipId, escortOffered: false},
            submits: false,
            pick: null
        }) as Move;
        const reserve = (id: number) => ({id, type: 'VIPER', location: null, pilot: null, damage: [], cargo: null});
        const projection = {
            ...game,
            galactica: {
                ...game.galactica!,
                ships: [...crowd(20, 10, 'VIPER'), ...crowd(30, 14, 'CIVILIAN')],
                reserves: [reserve(4)],
            },
        } as unknown as GameProjection;
        const onTarget = vi.fn();
        const onStack = vi.fn();
        const onUnpick = vi.fn();
        const board = (offer: Offer) => (
            <Table.Provider value={tableContext(projection, false, null)}>
                <AnsweringContext.Provider value={{offer, onTarget, onStack, onUnpick}}>
                    <BoardSvg/>
                </AnsweringContext.Provider>
            </Table.Provider>
        );
        const view = render(board({
            targets: new Map([['ship:30', [destroy(30)]], ['ship:32', [destroy(32)]]]),
            acts: new Map(),
            picked: new Set(['ship:20', 'ship:31', 'ship:4']),
            unpicks: new Set(['ship:20', 'ship:31', 'ship:4']),
        }));
        const at = (selector: string) => view.container.querySelector(selector)!;

        // the vipers' stack is lit by nothing but its pick: a click takes it back
        fireEvent.click(at('[data-ship="21"]'));
        expect(onUnpick).toHaveBeenLastCalledWith({type: 'ship', id: 20});
        // a picked ship of the reserves takes its own click back
        fireEvent.click(at('[data-ship="4"]'));
        expect(onUnpick).toHaveBeenLastCalledWith({type: 'ship', id: 4});
        // the civilian stack lists its lit ships with its picked one
        fireEvent.click(at('[data-ship="30"]'));
        expect(onStack).toHaveBeenCalledWith([30, 32, 31], expect.anything());

        // what every answer names shows picked, but isn't a pick to take back
        view.rerender(board({targets: new Map(), acts: new Map(), picked: new Set(['ship:4']), unpicks: new Set()}));
        expect(at('[data-ship="4"]').getAttribute('role')).toBeNull();
        fireEvent.click(at('[data-ship="4"]'));
        expect(onUnpick).toHaveBeenCalledTimes(2);
    });

    it('lists the lit ships of a crowded stack that differ, alike ones once, a piloted viper apart', () => {
        const attack = (humanFighterId: number) => ({
            option: null,
            followup: null,
            event: {kind: 'AttackCylonShipEvent', humanFighterId, cylonShipId: 100},
            submits: true,
            pick: null
        }) as Move;
        const pilots = ['LEE_ADAMA', 'KARA_STARBUCK_THRACE', 'KARL_HELO_AGATHON'];
        const projection = {
            ...game,
            galactica: {
                ...game.galactica!,
                ships: [
                    ...crowd(100, 8, 'RAIDER'),
                    ...crowd(110, 4, 'HEAVY_RAIDER'),
                    ...crowd(120, 6, 'CIVILIAN'),
                    ...crowd(130, 4, 'VIPER'),
                    ...pilots.map((pilot, index) => inSpace(134 + index, 'VIPER', 'GALACTICA_SPACE_5_6', {pilot})),
                    ...crowd(140, 3, 'VIPER_MARK_VII'),
                    ...crowd(150, 2, 'ASSAULT_RAPTOR'),
                    inSpace(160, 'BASESTAR', 'GALACTICA_SPACE_5_6'),
                    inSpace(161, 'BASESTAR', 'GALACTICA_SPACE_5_6', {damage: ['CRITICAL_HIT']}),
                ],
            },
        } as unknown as GameProjection;
        const onTarget = vi.fn();
        const onStack = vi.fn();
        const board = (lit: number[]) => (
            <Table.Provider value={tableContext(projection, false, null)}>
                <AnsweringContext.Provider value={{offer: {targets: new Map(lit.map((id) => [`ship:${id}`, [attack(id)]])), acts: new Map(), picked: new Set()}, onTarget, onStack}}>
                    <BoardSvg/>
                </AnsweringContext.Provider>
            </Table.Provider>
        );
        const view = render(board([130, 131, 134, 135]));
        const vipers = view.container.querySelector('[data-stack="130"]')!;

        // the two lit unpiloted vipers are one choice, each piloted one another
        fireEvent.click(vipers.querySelector('[data-ship="136"]')!);
        expect(onStack).toHaveBeenLastCalledWith([130, 134, 135], expect.anything());

        // lit unpiloted vipers alone are alike: the click picks the first
        view.rerender(board([131, 132]));
        fireEvent.click(vipers.querySelector('[data-ship="136"]')!);
        expect(onTarget).toHaveBeenLastCalledWith({type: 'ship', id: 131}, expect.anything());
        expect(onStack).toHaveBeenCalledTimes(1);
    });

    it('opens the decks dialog from the decks button, and closes it on Escape, a click outside it and its ✕', () => {
        const view = render(
            <Table.Provider value={tableContext(game, false, null)}>
                <AnsweringContext.Provider value={{offer: NO_OFFER, onTarget: vi.fn()}}>
                    <BoardSvg/>
                    <DecksDialog/>
                </AnsweringContext.Provider>
            </Table.Provider>,
        );
        const button = view.getByRole('button', {name: 'Decks'});
        const dialog = () => view.queryByRole('dialog', {name: 'Decks'});
        expect(dialog()).toBeNull();
        // no deck lies on the board any more: a card drawn flies out of the button, a discarded one into it
        expect([...button.querySelectorAll('[data-flight]')].map((place) => place.getAttribute('data-flight'))).toEqual(['draw-CRISIS', 'draw-POLITICS']);

        fireEvent.click(button);
        expect(button.getAttribute('aria-expanded')).toBe('true');
        fireEvent.keyDown(window, {key: 'Escape'});
        expect(dialog()).toBeNull();

        fireEvent.click(button);
        fireEvent.click(dialog()!);
        expect(dialog()).not.toBeNull();
        fireEvent.click(view.container.querySelector('.decks-backdrop')!);
        expect(dialog()).toBeNull();

        fireEvent.click(button);
        fireEvent.click(within(dialog()!).getByRole('button', {name: 'Close'}));
        expect(dialog()).toBeNull();
    });

    it("shows each deck's draw pile and the top of its discard pile, face down or empty, in the dialog's rows", () => {
        const deck = (id: string, size: number, discardSize: number, discardTop: unknown = null) =>
            ({deck: id, size, discardSize, discardTop, drawPile: null});
        const projection = {
            ...game,
            decks: [
                deck('CIVILIAN_SHIPS', 10, 0),
                deck('CRISIS', 70, 2, 'WATER_SABOTAGED'),
                deck('DESTINATION', 20, 3),
                deck('QUORUM', 15, 0),
                deck('MOTIVE', 0, 0),
                deck('LOYALTY', 2, 0),
                deck('POLITICS', 12, 1, {type: 'RED_TAPE', value: 0}),
            ],
        } as unknown as GameProjection;
        useDecks.getState().toggle();
        const dialog = render(
            <Table.Provider value={tableContext(projection, false, null)}>
                <DecksDialog/>
            </Table.Provider>,
        ).getByRole('dialog', {name: 'Decks'});
        const cell = (id: string) => dialog.querySelector(`[data-deck="${id}"]`)!;
        const pile = (id: string, which: string) => cell(id).querySelector(`[data-pile="${which}"]`)!;

        // the rack's rows: Destination before Crisis, the player cards next (no Motive Cards in this game), then the
        // colours; the civilian ships lie on the board
        expect([...dialog.querySelectorAll('.decks-row')].map((row) =>
            [...row.querySelectorAll('[data-deck]')].map((each) => each.getAttribute('data-deck')))).toEqual([
            ['DESTINATION', 'CRISIS', 'QUORUM'],
            ['LOYALTY'],
            ['POLITICS'],
        ]);
        expect(within(cell('CRISIS') as HTMLElement).getByLabelText('70 in the draw pile')).toBeTruthy();
        expect(within(cell('CRISIS') as HTMLElement).getByLabelText('2 in the discard pile')).toBeTruthy();
        expect(pile('CRISIS', 'discard').querySelector('img')?.getAttribute('data-art')).toBe('CrisisCard/WATER_SABOTAGED');
        expect(pile('POLITICS', 'discard').querySelector('img')?.getAttribute('data-art')).toContain('RED_TAPE');
        // a face-down discard pile shows its back, marked; an empty one its outline
        expect(pile('DESTINATION', 'discard').textContent).toContain('face down');
        expect(pile('DESTINATION', 'discard').querySelector('img')?.getAttribute('data-art')).toBe('DeckId/DESTINATION');
        expect(pile('QUORUM', 'discard').textContent).toBe('no discards');
    });

    it("reveals a deck's draw pile on hover only in a sandbox, and the top of a face-up discard pile to everyone", () => {
        const projection = {
            ...game,
            decks: [
                {deck: 'CRISIS', size: 2, discardSize: 1, discardTop: 'WATER_SABOTAGED', drawPile: ['WATER_SABOTAGED', 'RIOTS_NO_JUMP']},
                {deck: 'DESTINATION', size: 1, discardSize: 3, discardTop: null, drawPile: ['ALGAE_PLANET']},
            ],
        } as unknown as GameProjection;
        const open = (sandbox: boolean) => {
            useDecks.getState().toggle();
            const view = render(
                <Table.Provider value={tableContext(projection, sandbox, null)}>
                    <DecksDialog/>
                </Table.Provider>,
            );
            return {dialog: view.getByRole('dialog', {name: 'Decks'}), unmount: view.unmount};
        };
        const titles = () => useReveal.getState().open?.sections.map((section) => section.title);

        const live = open(false);
        // nothing of the Destination deck shows to a player: neither pile reveals anything
        expect(live.dialog.querySelector('[data-deck="DESTINATION"] [data-reveal]')).toBeNull();
        fireEvent.mouseEnter(live.dialog.querySelector('[data-reveal="deck-CRISIS"]')!);
        expect(titles()).toEqual(['Crisis: top of discard pile']);
        // the dialog closed under the pointer takes the popover with it
        live.unmount();
        expect(useReveal.getState().open).toBeNull();

        const {dialog: sandbox} = open(true);
        fireEvent.mouseEnter(sandbox.querySelector('[data-reveal="deck-CRISIS"]')!);
        expect(titles()).toEqual(['Crisis: draw pile, top first', 'Crisis: top of discard pile']);
        expect(sandbox.querySelector('[data-reveal="deck-DESTINATION"]')).not.toBeNull();
    });

    it('lights a space area only while an answer names it, and takes the click on it', () => {
        const move = {
            option: null,
            followup: null,
            event: {kind: 'LaunchNukeEvent', playerNumber: 1, area: 'GALACTICA_SPACE_7_8'},
            submits: true,
            pick: null
        } as Move;
        const offer: Offer = {
            targets: new Map([['location:GALACTICA_SPACE_7_8', [move]]]),
            acts: new Map(),
            picked: new Set(),
        };
        const onTarget = vi.fn();
        const board = renderBoard(offer, game, onTarget);

        expect(board.querySelector('[data-location="GALACTICA_SPACE_2"] .space-sector')).toBeNull();
        fireEvent.click(board.querySelector('[data-location="GALACTICA_SPACE_7_8"] .sector-fill')!);
        expect(onTarget).toHaveBeenLastCalledWith({type: 'location', location: 'GALACTICA_SPACE_7_8'}, expect.anything());
    });
});
