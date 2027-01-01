import {fireEvent, render, within} from '@testing-library/react';
import {afterEach, describe, expect, it, vi} from 'vitest';
import {AnsweringContext, NO_OFFER, type Offer} from '../../input/boardAnswers';
import type {Move} from '../../input/answers';
import {BoardButtons} from './BoardButtons';
import {BoardSvg} from './BoardSvg';
import {DecksDialog} from './DecksDialog';
import {deckRows, useDecks} from './decks';
import {useReveal} from '../reveal';
import {Table, tableContext} from '../tableContext';
import type {GameProjection} from '../../wire/types';
import {useGameStore} from '../../live/gameStore';
import {usePreview} from '../../art/Art';
import {layoutFor} from './layout';
import {useShipView} from './shipView';
import {useCrossroads} from '../crossroads/crossroadsStore';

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
    cylonSupply: {
        ships: [{id: 1000, type: 'BASESTAR', location: null, pilot: null, damage: [], cargo: null}, {id: 1002, type: 'RAIDER', location: null, pilot: null, damage: [], cargo: null}],
        centurions: 3,
    },
    decks: [
        {deck: 'CRISIS', size: 70, discarded: true, discardSize: 2, discardTop: 'WATER_SABOTAGED', drawPile: null},
        {deck: 'POLITICS', size: 12, discarded: true, discardSize: 1, discardTop: {type: 'RED_TAPE', value: 0}, drawPile: null},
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
    useCrossroads.getState().reset();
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
    it('takes the clicks of the pieces the answers are about: a resource, a ship of the Reserves, a pile, a track and Galactica herself', () => {
        const move = {option: null, followup: null, event: {kind: 'NoOpEvent'}, submits: true, pick: null} as unknown as Move;
        const pieces = ['resource:FUEL', 'supply:RAIDER', 'track:JumpPreparation', 'hull:galactica'];
        const onTarget = vi.fn();
        const container = renderBoard({...NO_OFFER, targets: new Map([...pieces, 'reserve:VIPER'].map((piece) => [`piece:${piece}`, [move]]))}, game, onTarget);

        for (const piece of pieces) {
            fireEvent.click(container.querySelector(`[data-target="${piece}"]`)!);
            expect(onTarget).toHaveBeenLastCalledWith({type: 'piece', piece}, expect.anything());
        }
        fireEvent.click(container.querySelector('[data-slot="reserves"] .ship.target')!);
        expect(onTarget).toHaveBeenLastCalledWith({type: 'piece', piece: 'reserve:VIPER'}, expect.anything());
        onTarget.mockClear();
        fireEvent.click(container.querySelector('[data-target="resource:FOOD"]')!);
        expect(onTarget).not.toHaveBeenCalled();
    });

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
                    <BoardButtons/>
                    <DecksDialog/>
                </AnsweringContext.Provider>
            </Table.Provider>,
        );
        const button = view.getByRole('button', {name: 'Decks'});
        const dialog = () => view.queryByRole('dialog', {name: 'Decks'});
        expect(dialog()).toBeNull();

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

    it("shows each deck's draw pile and the top of its discard pile, face down or empty", () => {
        const deck = (id: string, size: number, discardSize: number, discardTop: unknown = null) =>
            ({deck: id, size, discarded: discardSize > 0, discardSize, discardTop, drawPile: null});
        const projection = {
            ...game,
            decks: [
                deck('CIVILIAN_SHIPS', 10, 0),
                deck('CRISIS', 70, 2, 'WATER_SABOTAGED'),
                deck('DESTINATION', 20, 1),
                deck('QUORUM', 15, 0),
                deck('MOTIVE', 14, 0),
                deck('LOYALTY', 2, 3),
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

        expect(within(cell('CRISIS') as HTMLElement).getByLabelText('70 in the draw pile')).toBeTruthy();
        expect(within(cell('CRISIS') as HTMLElement).getByLabelText('2 in the discard pile')).toBeTruthy();
        expect(pile('CRISIS', 'discard').querySelector('img')?.getAttribute('data-art')).toBe('CrisisCard/WATER_SABOTAGED');
        expect(pile('POLITICS', 'discard').querySelector('img')?.getAttribute('data-art')).toContain('RED_TAPE');
        // a face-down discard pile shows its back, marked; an empty one isn't there
        expect(pile('LOYALTY', 'discard').textContent).toContain('face down');
        expect(pile('LOYALTY', 'discard').querySelector('img')?.getAttribute('data-art')).toBe('DeckId/LOYALTY');
        expect(cell('QUORUM').querySelector('[data-pile="discard"]')).toBeNull();
        // the discarded "Misjump" lies under the objective instead
        expect(cell('DESTINATION').querySelector('[data-pile="discard"]')).toBeNull();
    });

    it('has the Motive deck only once a Cylon Leader is chosen, also after his elimination', () => {
        const motiveDeck = {deck: 'MOTIVE', size: 14, discarded: false, discardSize: null, discardTop: null, drawPile: null};
        const shown = (...players: object[]) => deckRows({...game, decks: [motiveDeck], players} as unknown as GameProjection).length > 0;
        const none = {count: 0, revealed: [], cards: null};
        expect(shown({number: 1, character: 'WILLIAM_ADAMA', motiveCards: none}, {number: 2, character: null, motiveCards: none})).toBe(false);
        expect(shown({number: 1, character: 'WILLIAM_ADAMA', motiveCards: none}, {number: 2, character: 'CAVIL', motiveCards: none})).toBe(true);
        expect(shown({number: 2, character: null, motiveCards: {...none, count: 2}})).toBe(true);
        expect(shown({number: 2, character: null, motiveCards: {...none, revealed: ['END_THE_CHASE']}})).toBe(true);
    });

    it("reveals a deck's draw pile on hover only in a sandbox, and the top of a face-up discard pile to everyone", () => {
        const projection = {
            ...game,
            decks: [
                {deck: 'CRISIS', size: 2, discarded: true, discardSize: 1, discardTop: 'WATER_SABOTAGED', drawPile: ['WATER_SABOTAGED', 'RIOTS_NO_JUMP']},
                {deck: 'DESTINATION', size: 1, discarded: true, discardSize: 1, discardTop: null, drawPile: ['ALGAE_PLANET']},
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
        fireEvent.pointerEnter(live.dialog.querySelector('[data-reveal="deck-CRISIS"]')!);
        expect(titles()).toEqual(['Crisis: top of discard pile']);
        // the dialog closed under the pointer takes the popover with it
        live.unmount();
        expect(useReveal.getState().open).toBeNull();

        const {dialog: sandbox} = open(true);
        fireEvent.pointerEnter(sandbox.querySelector('[data-reveal="deck-CRISIS"]')!);
        expect(titles()).toEqual(['Crisis: draw pile, top first', 'Crisis: top of discard pile']);
        expect(sandbox.querySelector('[data-reveal="deck-DESTINATION"]')).not.toBeNull();
    });

    it('lights the unmanned vipers in space together, not a piloted one or a raider', () => {
        const move = {option: null, followup: null, event: {kind: 'UnmannedVipersStrikeEvent'}, submits: true, pick: null} as unknown as Move;
        const ships = [
            inSpace(3, 'VIPER', 'GALACTICA_SPACE_1'),
            inSpace(4, 'VIPER', 'GALACTICA_SPACE_2', {pilot: 'SAUL_TIGH'}),
            inSpace(51, 'RAIDER', 'GALACTICA_SPACE_7_8'),
        ];
        const onTarget = vi.fn();
        const board = renderBoard({...NO_OFFER, targets: new Map([['piece:unmanned', [move]]])}, {...game, galactica: {...game.galactica, ships}} as unknown as GameProjection, onTarget);

        const lit = [...board.querySelectorAll('.ship.target')];
        expect(lit.map((ship) => ship.getAttribute('data-ship'))).toEqual(['3']);
        fireEvent.click(lit[0]);
        expect(onTarget).toHaveBeenLastCalledWith({type: 'piece', piece: 'unmanned'}, expect.anything());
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

    it('lays "Legendary Discovery" kept in play among the cards that count as distance, the other kept cards apart', () => {
        const board = renderBoard(NO_OFFER, {...game, crisisCardsInPlay: ['DETECTOR_SABOTAGE', 'LEGENDARY_DISCOVERY']});
        const arts = (selector: string) => [...board.querySelector(selector)!.querySelectorAll('image[data-art]')].map((image) => image.getAttribute('data-art'));
        expect(arts('[data-flight="distance"]')).toEqual(['CrisisCard/LEGENDARY_DISCOVERY', 'DestinationCard/ALGAE_PLANET', 'ObjectiveCard/KOBOL']);
        expect(arts('[data-slot="in-play"]')).toEqual(['CrisisCard/DETECTOR_SABOTAGE']);
    });

    it('lays a discarded "Misjump" among the destinations, without a distance', () => {
        const misjumped = {deck: 'DESTINATION', size: 20, discarded: true, discardSize: null, discardTop: null, drawPile: null};
        const board = renderBoard(NO_OFFER, {...game, decks: [...game.decks!, misjumped], crisisCardsInPlay: ['LEGENDARY_DISCOVERY']} as unknown as GameProjection);
        const strips = board.querySelector('[data-slot="distance"]')!;
        expect([...strips.querySelectorAll('image[data-art]')].map((image) => image.getAttribute('data-art'))).toEqual(
            ['CrisisCard/LEGENDARY_DISCOVERY', 'DestinationCard/MISJUMP', 'DestinationCard/ALGAE_PLANET', 'ObjectiveCard/KOBOL'],
        );
    });

});

describe('the board under Earth', () => {
    // Demetrius is in play from the start; the Rebel Basestar comes with "Cylon Civil War"
    const earth = (extra: Record<string, unknown> = {}) => ({
        ...game,
        objective: 'EARTH',
        demetrius: [location('BRIDGE', ['LEE_APOLLO_ADAMA']), location('TACTICAL_PLOT'), location('CAPTAINS_CABIN')],
        rebelBasestar: null,
        missions: {active: null, activeFaceDown: false, outcome: null, reached: [], discards: []},
        ...extra,
    }) as unknown as GameProjection;
    const rebels = (allegiance: string) => ({
        allegiance,
        locations: [location('HYBRID_TANK', ['GAIUS_BALTAR']), location('DATASTREAM'), location('RAIDER_BAY', ['TORY_FOSTER'])],
    });
    const mission = (active: string | null, outcome: string | null) => ({missions: {active, activeFaceDown: outcome === 'FAILED', outcome, reached: [], discards: []}});
    const portraits = (button: Element) => [...button.querySelectorAll('[data-character]')].map((portrait) => portrait.getAttribute('data-character'));

    afterEach(() => {
        useShipView.setState({gameId: null, shown: 'DEMETRIUS', swapped: false});
        usePreview.setState({art: null, extra: null});
        window.localStorage.clear();
    });

    it('has Demetrius from the start, with nothing to swap before "Cylon Civil War"', () => {
        const board = renderBoard(NO_OFFER, earth());
        expect(board.querySelector('.ship-box')!.getAttribute('data-ship-board')).toBe('DEMETRIUS');
        expect(board.querySelector('[data-location="BRIDGE"] [data-character="LEE_APOLLO_ADAMA"]')).not.toBeNull();
        expect(board.querySelector('[data-ship-button]')).toBeNull();
        expect(renderBoard(NO_OFFER).querySelector('.ship-box')).toBeNull();
    });

    it('swaps the two boards, the button showing who is aboard the other', () => {
        const board = renderBoard(NO_OFFER, earth({rebelBasestar: rebels('CYLON')}));
        const button = () => board.querySelector('[data-ship-button]')!;
        const shown = () => board.querySelector('.ship-box')!;
        expect(button().getAttribute('data-ship-button')).toBe('REBEL_BASESTAR');
        expect(portraits(button())).toEqual(['GAIUS_BALTAR', 'TORY_FOSTER']);
        expect(board.querySelector('[data-location="HYBRID_TANK"]')).toBeNull();

        fireEvent.click(button());
        expect(shown().getAttribute('data-ship-board')).toBe('REBEL_BASESTAR');
        expect(shown().getAttribute('data-allegiance')).toBe('CYLON');
        expect(board.querySelector('[data-location="HYBRID_TANK"] [data-character="GAIUS_BALTAR"]')).not.toBeNull();
        expect(board.querySelector('[data-location="BRIDGE"]')).toBeNull();
        expect(button().getAttribute('data-ship-button')).toBe('DEMETRIUS');
        expect(portraits(button())).toEqual(['LEE_APOLLO_ADAMA']);
    });

    it('keeps the choice per game in this browser, Demetrius by default', () => {
        useShipView.getState().load('one');
        useShipView.getState().swap();
        expect(window.localStorage.getItem('frakkin:shipView:one')).toBe('REBEL_BASESTAR');
        useShipView.getState().load('two');
        expect(useShipView.getState().shown).toBe('DEMETRIUS');
        useShipView.getState().load('one');
        expect(useShipView.getState().shown).toBe('REBEL_BASESTAR');
    });

    it('lights the button while a pending answer names a location on the hidden board', () => {
        const move = {option: 0, event: {kind: 'MoveEvent'}} as unknown as Move;
        const lit = (offer: Offer) => renderBoard(offer, earth({rebelBasestar: rebels('HUMAN')})).querySelector('[data-ship-button]')!.getAttribute('class')!.includes('lit');
        expect(lit(NO_OFFER)).toBe(false);
        expect(lit({...NO_OFFER, targets: new Map([['location:DATASTREAM', [move]]])})).toBe(true);
        expect(lit({...NO_OFFER, acts: new Map([['RAIDER_BAY', {kind: 'RaiderBayEvent', moves: [move]}]])})).toBe(true);
        // a location of the shown board lights on it
        expect(lit({...NO_OFFER, targets: new Map([['location:BRIDGE', [move]]])})).toBe(false);
    });

    it("shows the Bridge's plate from a mission's result until the jump, none while its check runs", () => {
        const plate = (extra: Record<string, unknown>) => renderBoard(NO_OFFER, earth(extra)).querySelector('[data-location="BRIDGE"] .mission-plate');
        expect(plate(mission('RESCUE_HERA', 'PASSED'))!.getAttribute('aria-label')).toBe('mission completed');
        expect(plate(mission('THE_SEARCH_FOR_HOME', 'FAILED'))!.getAttribute('aria-label')).toBe('mission failed');
        expect(plate(mission('RESCUE_HERA', null))).toBeNull();
        expect(plate(mission(null, null))).toBeNull();
    });

    it('lays a passed distance mission among the cards that count as distance from its result on, and a failed one not', () => {
        const strips = (board: HTMLElement) =>
            [...board.querySelector('[data-flight="distance"]')!.querySelectorAll('image[data-art]')].map((image) => image.getAttribute('data-art'));
        const passed = renderBoard(NO_OFFER, earth(mission('THE_SEARCH_FOR_HOME', 'PASSED')));
        expect(strips(passed)).toEqual(['MissionCard/THE_SEARCH_FOR_HOME', 'DestinationCard/ALGAE_PLANET', 'ObjectiveCard/EARTH']);

        const failed = renderBoard(NO_OFFER, earth(mission('THE_SEARCH_FOR_HOME', 'FAILED')));
        expect(strips(failed)).toEqual(['DestinationCard/ALGAE_PLANET', 'ObjectiveCard/EARTH']);
    });

    it('lays the Mission Cards reached among the destinations, and the Mission deck in the dialog', () => {
        const reached = earth({missions: {active: null, activeFaceDown: false, outcome: null, reached: ['THE_SEARCH_FOR_HOME'], discards: []}});
        const strips = renderBoard(NO_OFFER, reached).querySelector('[data-flight="distance"]')!;
        expect([...strips.querySelectorAll('image[data-art]')].map((image) => image.getAttribute('data-art'))).toEqual([
            'MissionCard/THE_SEARCH_FOR_HOME',
            'DestinationCard/ALGAE_PLANET',
            'ObjectiveCard/EARTH',
        ]);

        useDecks.getState().toggle();
        const withMissions = {...reached, decks: [...game.decks!, {deck: 'MISSION', size: 7, discarded: false, discardSize: 0, discardTop: null, drawPile: null}]} as GameProjection;
        const dialog = render(
            <Table.Provider value={tableContext(withMissions, false, null)}>
                <DecksDialog/>
            </Table.Provider>,
        ).getByRole('dialog', {name: 'Decks'});
        const mission = dialog.querySelector('[data-deck="MISSION"]')!;
        expect(mission.querySelector('[data-pile="draw"] img')!.getAttribute('data-art')).toBe('DeckId/MISSION');
    });
});
describe("the Ionian Nebula's tokens on the board", () => {
    const ionian = {
        ...game,
        objective: 'IONIAN_NEBULA',
        players: [...game.players!, {number: 2, character: 'LAURA_ROSLIN'}],
        galactica: {...game.galactica, locations: [...(game.galactica?.locations ?? []), location('SICKBAY')]},
        ionianNebula: {
            traumaPool: 30,
            locationTrauma: [{location: 'SICKBAY', token: null}],
            allies: [
                {card: 'SAUL_TIGH', location: 'RESEARCH_LAB', hasToken: true, token: null, placedBy: 2},
                {card: 'TOM_ZAREK', location: 'RESEARCH_LAB', hasToken: true, token: null, placedBy: null},
            ],
            crossroads: null,
        },
    } as unknown as GameProjection;
    const move = {option: null, followup: null, event: {kind: 'EncounterAllyEvent', playerNumber: 1, card: 'TOM_ZAREK'}, submits: true, pick: null} as unknown as Move;

    it('lights the ally an answer names, and sends the click on it', () => {
        const onTarget = vi.fn();
        const board = renderBoard({targets: new Map([['card:AllyCard:TOM_ZAREK', [move]]]), acts: new Map(), picked: new Set()}, ionian, onTarget);

        expect(board.querySelector('[data-ally="SAUL_TIGH"]')!.classList).not.toContain('target');
        fireEvent.click(board.querySelector('[data-ally="TOM_ZAREK"]')!);
        expect(onTarget).toHaveBeenLastCalledWith({type: 'card', deck: 'AllyCard', card: 'TOM_ZAREK'}, expect.anything());
    });

    it("tells on hover what the viewer knows of a location's tokens, and who placed them", () => {
        const known = {
            ...ionian,
            ionianNebula: {
                ...ionian.ionianNebula,
                allies: [{...ionian.ionianNebula!.allies![0], token: 'BENEVOLENT'}, ionian.ionianNebula!.allies![1]],
            },
        } as unknown as GameProjection;
        const board = renderBoard(NO_OFFER, known);
        const tokens = (location: string) => {
            fireEvent.pointerEnter(board.querySelector(`[data-location="${location}"] .location-hotspot`)!);
            const extra = render(<>{usePreview.getState().extra}</>).container;
            return [...extra.querySelectorAll('.preview-token')].map((line) => line.textContent);
        };

        expect(tokens('RESEARCH_LAB')).toEqual(['Ally token: benevolent, placed by Laura Roslin', 'Ally token: unknown, placed by fate']);
        expect(tokens('SICKBAY')).toEqual(['Location token: unknown, placed by fate']);
    });

    it('has a Crossroads switch from the phase on, lit while an answer waits on the board not shown', () => {
        const tree = (projection: GameProjection) => (
            <Table.Provider value={tableContext(projection, false, null)}>
                <AnsweringContext.Provider value={{offer: NO_OFFER, onTarget: vi.fn()}}>
                    <BoardButtons/>
                    <BoardSvg/>
                </AnsweringContext.Provider>
            </Table.Provider>
        );
        const none = render(tree(ionian));
        expect(none.queryByRole('button', {name: 'Crossroads'})).toBeNull();
        none.unmount();

        const crossroads = {step: 'PICKS', humanLeaders: [], cylonLeaders: [], seats: []};
        const asked = (action: string) =>
            ({...ionian, input: {kind: 'Decide', player: 1, action}, ionianNebula: {...ionian.ionianNebula, crossroads}}) as unknown as GameProjection;
        const view = render(tree(asked('PlayCrossroadsTokenEvent')));
        const button = view.getByRole('button', {name: 'Crossroads'});
        expect(button.getAttribute('aria-pressed')).toBe('false');
        expect(button.classList).toContain('lit');

        fireEvent.click(button);
        expect(useCrossroads.getState().shown).toBe(true);
        expect(button.getAttribute('aria-pressed')).toBe('true');
        expect(button.classList).not.toContain('lit');

        // "Scanned"'s raiders are picked on the main board
        view.rerender(tree(asked('ScanRaidersEvent')));
        expect(button.classList).toContain('lit');
        fireEvent.keyDown(button, {key: 'Enter'});
        expect(useCrossroads.getState().shown).toBe(false);
        expect(button.classList).not.toContain('lit');
    });
});
describe("the Ionian Nebula's decks", () => {
    afterEach(() => useDecks.getState().hide());

    const deck = (id: string, size: number) => ({deck: id, size, discarded: false, discardSize: 0, discardTop: null, drawPile: null});
    const dialogOf = (crossroads: unknown) => {
        const projection = {
            ...game,
            objective: 'IONIAN_NEBULA',
            decks: [deck('CRISIS', 70), deck('ALLY', 29), deck('CROSSROADS', 7)],
            ionianNebula: {traumaPool: 34, locationTrauma: [], allies: [], alliesOut: ['SAUL_TIGH', 'TOM_ZAREK'], crossroads},
        } as unknown as GameProjection;
        useDecks.getState().toggle();
        return render(
            <Table.Provider value={tableContext(projection, false, null)}>
                <DecksDialog/>
            </Table.Provider>,
        ).getByRole('dialog', {name: 'Decks'});
    };

    it('shows the Ally deck with the allies out of the game face up, the Crossroads deck and the trauma pool', () => {
        const dialog = dialogOf(null);
        expect([...dialog.querySelectorAll('[data-deck]')].map((each) => each.getAttribute('data-deck'))).toEqual(['CRISIS', 'ALLY', 'CROSSROADS', 'TRAUMA']);
        const out = dialog.querySelector('[data-deck="ALLY"] [data-pile="out"]')!;
        expect(out.querySelector('img')?.getAttribute('data-art')).toBe('AllyCard/TOM_ZAREK');
        expect(within(out as HTMLElement).getByLabelText('2 out of the game')).toBeTruthy();
        const pool = dialog.querySelector('[data-deck="TRAUMA"]') as HTMLElement;
        expect(pool.querySelector('img')?.getAttribute('data-art')).toBe('Back/TRAUMA');
        expect(within(pool).getByLabelText('34 in the pool')).toBeTruthy();
    });

    it('leaves the Crossroads deck out once the phase has dealt it', () => {
        const dialog = dialogOf({step: 'PICKS', humanLeaders: [], cylonLeaders: [], seats: []});
        expect(dialog.querySelector('[data-deck="CROSSROADS"]')).toBeNull();
        expect(dialog.querySelector('[data-deck="TRAUMA"]')).not.toBeNull();
    });
});

describe('the board under New Caprica', () => {
    const civilian = (id: number) => ({id, type: 'CIVILIAN', location: null, pilot: null, damage: [], cargo: {fuel: 0, morale: 1, population: 1}});
    // the phase begins at 7 distance (step OCCUPIED); before it the board isn't in play (step null)
    const newCaprica = (step: string | null, extra: Record<string, unknown> = {}) => ({
        ...game,
        objective: 'NEW_CAPRICA',
        newCaprica: {
            step,
            locations: step ? [location('DETENTION'), location('MEDICAL_CENTER'), location('RESISTANCE_HQ', ['SAUL_TIGH']), location('OCCUPATION_AUTHORITY'),
                location('BREEDERS_CANYON'), location('SHIPYARD')] : [],
            occupationForces: step ? [{location: 'OCCUPATION_AUTHORITY', count: 2}, {location: 'BREEDERS_CANYON', count: 1}] : [],
            occupationForcesInSupply: 1,
            lockedShips: {size: 9, known: null, ships: null},
            preparedShips: {size: 2, known: null, ships: null},
            ...extra,
        },
    }) as unknown as GameProjection;

    it('has Colonial One until the phase', () => {
        const board = renderBoard(NO_OFFER, newCaprica(null));

        expect(board.querySelector('[data-piece="colonial-one"]')).not.toBeNull();
        expect(board.querySelector('[data-piece="new-caprica"]')).toBeNull();
        expect(board.querySelector('.away-plate')).toBeNull();
    });

    it("draws New Caprica's board in Colonial One's place, its locations with who stands on them", () => {
        const board = renderBoard(NO_OFFER, newCaprica('OCCUPIED'));

        expect(board.querySelector('[data-piece="new-caprica"]')).not.toBeNull();
        expect(board.querySelector('[data-piece="colonial-one"]')).toBeNull();
        expect(board.querySelector('[data-location="RESISTANCE_HQ"] [data-character="SAUL_TIGH"]')).not.toBeNull();
        for (const name of ['DETENTION', 'MEDICAL_CENTER', 'OCCUPATION_AUTHORITY', 'BREEDERS_CANYON', 'SHIPYARD']) {
            expect(board.querySelector(`[data-location="${name}"]`), name).not.toBeNull();
        }
    });

    it('counts the occupation forces at each location', () => {
        const board = renderBoard(NO_OFFER, newCaprica('OCCUPIED'));
        const forces = (name: string) => board.querySelector(`[data-forces="${name}"]`)!;

        expect(forces('OCCUPATION_AUTHORITY').getAttribute('aria-label')).toBe('2 occupation forces at Occupation Authority');
        expect(forces('OCCUPATION_AUTHORITY').querySelectorAll('image.occupation-force')).toHaveLength(2);
        expect(forces('BREEDERS_CANYON').getAttribute('aria-label')).toBe("1 occupation force at Breeder's Canyon");
        expect(board.querySelector('[data-forces="SHIPYARD"]')).toBeNull();
    });

    it('takes a click on the forces of any location for an answer about all of them', () => {
        const move = {option: null, followup: null, event: {kind: 'ResistanceBombingsPassEvent'}, submits: true, pick: null} as unknown as Move;
        const onTarget = vi.fn();
        const board = renderBoard({...NO_OFFER, targets: new Map([['piece:all-forces', [move]]])}, newCaprica('OCCUPIED'), onTarget);

        for (const name of ['OCCUPATION_AUTHORITY', 'BREEDERS_CANYON']) {
            fireEvent.click(board.querySelector(`[data-forces="${name}"]`)!);
            expect(onTarget).toHaveBeenLastCalledWith({type: 'piece', piece: 'all-forces'}, expect.anything());
            onTarget.mockClear();
        }
    });

    it('shows the two stacks with their counts, and what the viewer may see of them on hover', () => {
        const board = renderBoard(NO_OFFER, newCaprica('OCCUPIED', {lockedShips: {size: 9, known: [civilian(21)], ships: null}}));
        const stack = (name: string) => board.querySelector(`[data-stack="${name}"]`)!;

        expect(stack('LOCKED').getAttribute('data-pile-size')).toBe('9');
        expect(stack('PREPARED').getAttribute('data-pile-size')).toBe('2');

        fireEvent.pointerEnter(board.querySelector('[data-reveal="stack-LOCKED"]')!);
        const open = useReveal.getState().open!;
        expect(open.title).toBe('Locked Civilian Ships');
        expect(open.sections[0].cards.map((card) => card.label)).toEqual(['Civilian ship: 1 population, 1 morale']);
    });

    it('marks Galactica and Pegasus as away until its return, and says what ends it', () => {
        const board = renderBoard(NO_OFFER, newCaprica('OCCUPIED'));

        expect(board.querySelector('[data-away="galactica"]')!.getAttribute('aria-label')).toBe('Galactica away: returns at the jump track’s end');
        expect(board.querySelector('[data-away="pegasus"]')).not.toBeNull();
        expect(board.querySelector('[data-location="RESEARCH_LAB"] .destroyed-veil')).not.toBeNull();

        const returned = renderBoard(NO_OFFER, newCaprica('GALACTICA_IN_ORBIT'));
        expect(returned.querySelector('.away-plate')).toBeNull();
        expect(returned.querySelector('[data-location="RESEARCH_LAB"] .destroyed-veil')).toBeNull();
    });

    it('lays out no New Caprica board under the other objectives', () => {
        for (const objective of ['KOBOL', 'EARTH', 'IONIAN_NEBULA'] as const) {
            expect(layoutFor(objective).newCaprica, objective).toBeNull();
        }
        expect(renderBoard(NO_OFFER, game).querySelector('[data-piece="new-caprica"]')).toBeNull();
    });
});
