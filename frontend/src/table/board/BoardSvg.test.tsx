import {fireEvent, render} from '@testing-library/react';
import {afterEach, describe, expect, it, vi} from 'vitest';
import {AnsweringContext, NO_OFFER, type Offer} from '../../input/boardAnswers';
import type {Move} from '../../input/answers';
import {BoardSvg, groupShips, layOutGalacticaSpace} from './BoardSvg';
import {ArtPreview, usePreview} from '../../art/Art';
import {RevealLayer, useReveal} from '../reveal';
import {Table, tableContext} from '../tableContext';
import type {GameProjection, LogEntry, ShipProjection} from '../../wire/types';
import {BOARD_LABELS, type BoardLabel} from '../../labels/board';
import {constantLabel, shortName} from '../../labels/describe';
import {
    BOARD_HEIGHT,
    BOARD_WIDTH,
    DECK_SLOTS,
    DISTANCE,
    JUMP_TRACK,
    LABELS,
    LAUNCH_TUBES,
    LAYOUT,
    RESOURCES,
    sectorPoints,
    SHIP_OUTLINES,
    SLOTS,
    SPACE_NUMBERS,
    SPACE_SECTORS,
    TITLES,
    type Box
} from './layout';
import {resourceIconUrl} from './resources';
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
            ...['3', '5', '9', '11', '1'].map((hour) => location(`GALACTICA_SPACE_${hour}_OCLOCK`)),
        ],
        ships: [{
            id: 3,
            type: 'VIPER',
            location: 'GALACTICA_SPACE_5_OCLOCK',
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
    skillCheck: {
        type: 'CYLON_SCREENINGS',
        targetPlayer: null,
        difficulty: 9,
        playedBefore: [],
        playedBeforeRevealed: false,
        cards: {count: 3, cards: null},
        matchingPile: [],
        nonMatchingPile: [],
        resolvedAbilities: [],
        emergencyDeclared: false,
        strength: null,
        totalStrength: null,
        result: null,
    },
    destinations: ['ALGAE_PLANET'],
    distanceTraveled: 2,
    nukes: 2,
} as unknown as GameProjection;

function renderBoard(offer?: Offer, projection: GameProjection = game, sandbox = false, onTarget = vi.fn()) {
    return render(
        <Table.Provider value={tableContext(projection, sandbox, null)}>
            <AnsweringContext.Provider value={{offer: offer ?? NO_OFFER, onTarget}}>
                <BoardSvg/>
                <RevealLayer/>
                <ArtPreview/>
            </AnsweringContext.Provider>
        </Table.Provider>,
    ).container;
}

afterEach(() => {
    useReveal.getState().hide();
    usePreview.setState({art: null, pointer: null, extra: null, hints: []});
    useGameStore.getState().reset();
});

function shipBoxes(board: HTMLElement, location: string) {
    return [...board.querySelectorAll(`[data-location="${location}"] .ship image[data-art^="ShipType/"]`)].map((image) => ({
        art: image.getAttribute('data-art'),
        x: Number(image.getAttribute('x')),
        y: Number(image.getAttribute('y')),
        width: Number(image.getAttribute('width')),
        height: Number(image.getAttribute('height')),
    }));
}

const inSpace = (id: number, type: string, location: string, extra: object = {}) => ({
    id,
    type,
    location,
    pilot: null,
    damage: [],
    cargo: null, ...extra
});

// more ships of a type than the one row of the 11 o'clock area holds apart, so they pile up
const crowd = (first: number, count: number, type: string) =>
    Array.from({length: count}, (_, index) => inSpace(first + index, type, 'GALACTICA_SPACE_11_OCLOCK'));

describe('the board', () => {
    it("lies on the board's image, each character's standee on the printed card of the location the projection puts him", () => {
        const board = renderBoard();

        expect(board.querySelector('.board-image')?.getAttribute('href')).toContain('board');
        expect(board.querySelector('[data-location="RESEARCH_LAB"] [data-character="WILLIAM_ADAMA"] [data-art="Character/player-token/WILLIAM_ADAMA"]')).not.toBeNull();
        expect(board.querySelector('[data-location="AIRLOCK"] [data-character="LAURA_ROSLIN"]')).not.toBeNull();
        expect(board.querySelectorAll('[data-character="WILLIAM_ADAMA"]')).toHaveLength(1);
        // the acting player's standee stands out
        expect(board.querySelector('[data-character="WILLIAM_ADAMA"]')?.classList).toContain('acting');
    });

    it("rings the acting player's standee, not the current player's or a revealed Cylon's", () => {
        const acting = {
            ...game,
            turn: {...game.turn, actingPlayer: 2},
            players: [{number: 1, character: 'WILLIAM_ADAMA'}, {
                number: 2,
                character: 'LAURA_ROSLIN',
                revealedCylon: true
            }],
        } as unknown as GameProjection;
        const board = renderBoard(undefined, acting);

        expect(board.querySelector('[data-character="LAURA_ROSLIN"]')?.classList).toContain('acting');
        expect(board.querySelector('[data-character="WILLIAM_ADAMA"]')?.classList).not.toContain('acting');
        expect(board.querySelectorAll('.character.current, .character.cylon')).toHaveLength(0);
    });

    it("draws each ship in its space area, with its pilot's token, and the reserves and the Cylon supply in their slots", () => {
        const board = renderBoard();

        const viper = board.querySelector('[data-location="GALACTICA_SPACE_5_OCLOCK"] [data-ship="3"]');
        expect(viper?.getAttribute('aria-label')).toBe('Viper · Starbuck');
        expect(viper?.querySelector('[data-art="ShipType/VIPER"]')).not.toBeNull();
        expect(viper?.querySelector('[data-art="Character/piloting-token/KARA_STARBUCK_THRACE"]')).not.toBeNull();
        expect(board.querySelector('[data-location="CYLON_FLEET_SPACE_2"] [data-ship="1019"]')?.getAttribute('aria-label')).toBe('Raider');
        expect(board.querySelector('[data-slot="reserves"] [data-ship="4"]')).not.toBeNull();
        expect(board.querySelector('[data-supply="RAIDER"] .count')?.textContent).toBe('12');
    });

    it('piles up the ships of a type, and sets a piloted or damaged one apart, or piles what it is told to', () => {
        const ship = (id: number, type: string, extra: object = {}) => ({
            id,
            type,
            location: 'X',
            pilot: null,
            damage: [],
            cargo: null, ...extra
        }) as unknown as ShipProjection;
        const ships = [ship(5, 'RAIDER'), ship(1, 'VIPER', {pilot: 'LEE_ADAMA'}), ship(2, 'RAIDER'), ship(9, 'BASESTAR', {damage: ['CRITICAL_HIT']}), ship(3, 'VIPER')];
        const ids = (groups: ReturnType<typeof groupShips>) => groups.map((group) => group.ships.map((one) => one.id));

        expect(ids(groupShips(ships))).toEqual([[9], [2, 5], [3], [1]]);
        expect(ids(groupShips(ships, () => false))).toEqual([[9], [2], [5], [3], [1]]);
        // the piloted viper on top of its pile, where its token shows
        expect(ids(groupShips(ships, () => true))).toEqual([[9], [2, 5], [3, 1]]);
    });

    it("lays a Galactica space area's ships apart while they fit, and piles them up a kind at a time as the room runs out", () => {
        const ship = (id: number, type: string, extra: object = {}) => inSpace(id, type, 'GALACTICA_SPACE_11_OCLOCK', extra) as unknown as ShipProjection;
        // two of each kind, in the order they pile up in: the piloted fighters last, onto their type's pile
        const kinds = [
            [ship(10, 'RAIDER'), ship(11, 'RAIDER')],
            [ship(20, 'HEAVY_RAIDER'), ship(21, 'HEAVY_RAIDER')],
            [ship(30, 'CIVILIAN'), ship(31, 'CIVILIAN')],
            [ship(40, 'VIPER'), ship(41, 'VIPER')],
            [ship(50, 'VIPER_MARK_VII'), ship(51, 'VIPER_MARK_VII')],
            [ship(60, 'ASSAULT_RAPTOR'), ship(61, 'ASSAULT_RAPTOR')],
            [ship(70, 'BASESTAR'), ship(71, 'BASESTAR', {damage: ['CRITICAL_HIT']})],
            [ship(80, 'VIPER', {pilot: 'LEE_ADAMA'}), ship(81, 'VIPER_MARK_VII', {pilot: 'KARA_STARBUCK_THRACE'})],
        ];
        const piled = (box: Box, ships: ShipProjection[]) =>
            layOutGalacticaSpace(box, ships).filter((placed) => placed.group.ships.length > 1).flatMap((placed) => placed.group.ships.map((one) => one.id));
        // the kinds piled in a box of the 11 o'clock area's height, as wide as given
        const kindsPiled = (width: number) => {
            const ids = piled({x: 0, y: 0, width, height: LAYOUT.GALACTICA_SPACE_11_OCLOCK.height}, kinds.flat());
            return kinds.flatMap((kind, index) => (kind.every((one) => ids.includes(one.id)) ? [index] : []));
        };

        // a box narrowing from room for all of them apart to none for even their piles: one more kind piles at a time
        const seen: number[][] = [];
        for (let width = 3000; width >= 100; width -= 5) {
            const now = kindsPiled(width);
            if (JSON.stringify(now) !== JSON.stringify(seen[seen.length - 1])) {
                seen.push(now);
            }
        }
        expect(seen).toEqual(Array.from({length: kinds.length + 1}, (_, count) => [...Array(count).keys()]));

        // the areas themselves: a row along the strip at 11 o'clock, rows down the one at 9 o'clock
        expect(piled(LAYOUT.GALACTICA_SPACE_11_OCLOCK, [...kinds[0], ...kinds[2], ...kinds[3], ...kinds[7]])).toEqual([]);
        expect(piled(LAYOUT.GALACTICA_SPACE_9_OCLOCK, [...kinds[0], ...kinds[1], ...kinds[2], ...kinds[6]])).toEqual([]);
    });

    it('veils the locations of a destroyed Pegasus', () => {
        const destroyed = {...game, pegasus: {...game.pegasus, destroyed: true}} as unknown as GameProjection;
        expect(renderBoard().querySelector('[data-location="AIRLOCK"]')?.classList).not.toContain('destroyed');
        const board = renderBoard(undefined, destroyed);
        expect(board.querySelector('[data-location="AIRLOCK"]')?.classList).toContain('destroyed');
        expect(board.querySelector('[data-location="AIRLOCK"] .destroyed-veil')).not.toBeNull();
        expect(board.querySelector('[data-location="RESEARCH_LAB"]')?.classList).not.toContain('destroyed');
    });

    it('labels a damaged location inside it, under its printed name, and puts the markers on the tracks', () => {
        const board = renderBoard();

        expect(board.querySelector('[data-location="ARMORY"]')?.classList).toContain('damaged');
        // a chip like the Engine Room's "activated", at the bottom of the panel the name is printed in
        const label = board.querySelector('[data-location="ARMORY"] .count.damaged-label')!;
        expect(label.textContent).toBe('damaged');
        const ys = label.querySelector('polygon')!.getAttribute('points')!.split(' ').map((point) => Number(point.split(',')[1]));
        const title = TITLES.ARMORY!;
        expect(Math.min(...ys)).toBeGreaterThan(title.y + title.height / 2 + 15);
        expect(Math.max(...ys)).toBeLessThanOrEqual(title.y + title.height);
        expect(board.querySelector('[data-location="RESEARCH_LAB"] .damaged-label')).toBeNull();
        expect(board.querySelector('[data-track="JumpPreparation"]')?.getAttribute('data-position')).toBe('POSITION_2');
        expect(board.querySelector('[data-track="Pursuit"]')?.getAttribute('data-position')).toBe('START');
        // the highlights' corners are cut, as the spaces' are
        for (const track of ['JumpPreparation', 'Pursuit']) {
            expect(board.querySelector(`[data-track="${track}"] polygon`)?.getAttribute('points')?.split(' ')).toHaveLength(8);
        }
        expect(board.querySelector('[data-track="BoardingParty"] [data-position="POSITION_1"]')?.getAttribute('aria-label')).toBe('1 centurion at Position 1');
    });

    it('warns of critical damage from 4 damaged Galactica locations on, on the hull between the Research Lab, the Armory and the Brig', () => {
        const damaged = (names: string[]) =>
            ({
                ...game,
                galactica: {...game.galactica!, locations: names.map((name) => location(name, [], true))}
            }) as unknown as GameProjection;

        expect(renderBoard().querySelector('.critical-damage')).toBeNull();
        expect(renderBoard(undefined, damaged(['ARMORY', 'BRIG', 'COMMAND'])).querySelector('.critical-damage')).toBeNull();

        const board = renderBoard(undefined, damaged(['ARMORY', 'BRIG', 'COMMAND', 'SICKBAY']));
        const plate = board.querySelector('.critical-damage')!;
        expect(plate.textContent).toContain('CRITICAL DAMAGE');
        // a snapshot doesn't flicker it on
        expect(plate.classList).not.toContain('just-critical');
        // hovering it explains what it warns of
        fireEvent.mouseEnter(board.querySelector('[data-reveal="critical-damage"]')!);
        expect(board.querySelector('.reveal-pop .reveal-title')?.textContent).toBe('Critical damage');
        expect([...board.querySelectorAll('.reveal-pop ol.pile li')].map((line) => line.textContent)).toEqual([
            'Galactica is destroyed when 6 of its locations are damaged, and the Cylons win.',
        ]);
        expect(plate.getAttribute('aria-label')).toBe('Galactica is destroyed when 6 of its locations are damaged, and the Cylons win.');
        const points = plate.querySelector('.rim')!.getAttribute('points')!.split(' ').map((point) => point.split(',').map(Number));
        const [xs, ys] = [points.map(([x]) => x), points.map(([, y]) => y)];
        expect(Math.min(...xs)).toBeGreaterThan(LAYOUT.RESEARCH_LAB.x + LAYOUT.RESEARCH_LAB.width);
        expect(Math.max(...xs)).toBeLessThan(LAYOUT.BRIG.x);
        expect(Math.max(...ys)).toBeLessThan(LAYOUT.ARMORY.y);
        expect(Math.min(...ys)).toBeGreaterThan(LAYOUT.RESEARCH_LAB.y);
    });

    const shielded = (lossReductions: Record<string, number>, number = 3) =>
        ({...game, turn: {...game.turn!, number, lossReductions}}) as unknown as GameProjection;

    it("shields a resource while Preventive Policy makes its next loss this turn smaller, and explains it on hover", () => {
        expect(renderBoard().querySelector('[data-shield]')).toBeNull();
        expect(renderBoard().querySelector('[data-reveal^="loss-reduction"]')).toBeNull();

        const board = renderBoard(undefined, shielded({FOOD: 1}));
        expect([...board.querySelectorAll('[data-shield]')].map((shield) => shield.getAttribute('data-shield'))).toEqual(['food']);
        const shield = board.querySelector('[data-shield="food"]')!;
        // a snapshot doesn't raise it
        expect(shield.classList).not.toContain('raised');
        expect(shield.getAttribute('aria-label')).toBe('The next food loss this turn is reduced by 1.');
        fireEvent.mouseEnter(board.querySelector('[data-reveal="loss-reduction-food"]')!);
        expect(board.querySelector('.reveal-pop .reveal-title')?.textContent).toBe('Preventive Policy');
        expect([...board.querySelectorAll('.reveal-pop ol.pile li')].map((line) => line.textContent)).toEqual([
            'The next food loss this turn is reduced by 1.',
        ]);

        // around its gauge, short of the gauges beside it
        // the outline starts where its left end's arc meets the top, then runs to where the right end's arc begins
        const [, from, top, to, radius] = /^M([\d.]+),([\d.]+) H([\d.]+) A([\d.]+),/.exec(shield.querySelector('.shield-rim')!.getAttribute('d')!)!.map(Number);
        const [left, right, bottom] = [from - radius, to + radius, top + 2 * radius];
        const food = RESOURCES.food;
        expect(left).toBeLessThan(food.x);
        expect(right).toBeGreaterThan(food.x + food.width);
        expect(top).toBeLessThan(food.y);
        expect(bottom).toBeGreaterThan(food.y + food.height);
        expect(left).toBeGreaterThan(RESOURCES.fuel.x + RESOURCES.fuel.width);
        expect(right).toBeLessThan(RESOURCES.morale.x);
    });

    it('fades a shield in with the message that played the card, and out with the loss it took', () => {
        useGameStore.setState({previous: shielded({}), game: shielded({MORALE: 1}), version: 4});
        expect(renderBoard(undefined, shielded({MORALE: 1})).querySelector('[data-shield="morale"]')?.classList).toContain('raised');

        // the loss it took, and the end of the turn in the same message
        const reduced = [{
            kind: 'ScopeLog', scopeId: 9, parentId: 0, actor: 1, event: null, details: null, automatic: false,
            facts: [{kind: 'Shown', fact: {kind: 'GameFact.LossReduced', resource: 'MORALE'}}],
        }] as unknown as LogEntry[];
        useGameStore.setState({previous: shielded({MORALE: 1}), game: shielded({}, 4), fresh: reduced, version: 5});
        const spent = renderBoard(undefined, shielded({}, 4)).querySelector('[data-shield="morale"]')!;
        expect(spent.classList).toContain('spent');
        // nothing left to explain
        expect(spent.getAttribute('aria-hidden')).toBe('true');
        expect(spent.closest('[data-reveal]')).toBeNull();

        // the end of the turn takes it down unspent
        useGameStore.setState({previous: shielded({MORALE: 1}), game: shielded({}, 4), fresh: [], version: 6});
        expect(renderBoard(undefined, shielded({}, 4)).querySelector('[data-shield]')).toBeNull();
    });

    it('fades a moved marker out of the space it left and in on its new one, with no delta', () => {
        const before = {...game, galactica: {...game.galactica!, jumpPreparation: 'POSITION_1'}} as GameProjection;
        useGameStore.setState({previous: before, game, version: 4});
        const board = renderBoard();

        const leaving = board.querySelectorAll('.marker-jumppreparation.leaving');
        expect(leaving).toHaveLength(1);
        // the space it left, and nothing that names it
        expect(leaving[0].getAttribute('data-track')).toBeNull();
        expect(leaving[0].querySelector('polygon')?.getAttribute('points')).toContain(`${JUMP_TRACK.POSITION_1.x - 44},`);
        expect(board.querySelector('[data-track="JumpPreparation"]')?.classList).toContain('arriving');
        expect(board.querySelector('[data-track="JumpPreparation"]')?.getAttribute('data-position')).toBe('POSITION_2');
        // the track that didn't move stays as it is
        expect(board.querySelector('[data-track="Pursuit"]')?.classList).not.toContain('arriving');
        expect(board.querySelector('.marker-pursuit.leaving')).toBeNull();
        expect(board.querySelector('.deltas text')).toBeNull();
    });

    it('lays the Boarding Party track over the hull only while a centurion is on it', () => {
        const boarded = renderBoard().querySelector('[data-track="BoardingParty"]')!;
        const track = boarded.querySelector(':scope > image')!;
        expect(track.getAttribute('href')).toContain('boarding-party');
        expect(Number(track.getAttribute('x'))).toBe(SLOTS.boardingParty.x);
        expect(boarded.querySelector('[data-position="POSITION_1"] .centurion')).not.toBeNull();

        const nobody = {...game, galactica: {...game.galactica!, boardingParty: []}} as GameProjection;
        expect(renderBoard(undefined, nobody).querySelector('[data-track="BoardingParty"]')).toBeNull();
    });

    it('shows each resource as its icon, a strip of pips and its amount, its name only on hover', () => {
        const board = renderBoard();
        const gauge = (resource: string) => board.querySelector(`[data-gauge="${resource}"]`)!;

        expect(['fuel', 'food', 'morale', 'population'].map((resource) => gauge(resource).getAttribute('aria-label'))).toEqual(['Fuel: 8', 'Food: 7', 'Morale: 9', 'Population: 12']);
        // the amount in a chip off the box's bottom left corner, as a deck's count: left of where the narrow icons start,
        // under the middle where the wide one ends, and clear of the gauge before
        const amount = (resource: string) => gauge(resource).querySelector('.resource-amount')!;
        expect(['fuel', 'food', 'morale', 'population'].map((resource) => amount(resource).textContent)).toEqual(['8', '7', '9', '12']);
        const corners = amount('population').querySelector('polygon')!.getAttribute('points')!.split(' ').map((point) => point.split(',').map(Number));
        const [xs, ys] = [corners.map(([x]) => x), corners.map(([, y]) => y)];
        const box = RESOURCES.population;
        expect(Math.max(...xs)).toBeLessThan(box.x + 19);
        expect(Math.min(...xs)).toBeGreaterThan(RESOURCES.morale.x + RESOURCES.morale.width + 14);
        expect(Math.min(...ys)).toBeGreaterThan(box.y + box.height / 2);
        expect(Math.max(...ys)).toBeGreaterThan(box.y + box.height);
        // the name only on hover
        const texts = [...board.querySelectorAll('.resources text')];
        expect(texts.map((text) => text.closest('.count')!.classList.contains('resource-tip') || text.closest('.count')!.classList.contains('resource-amount'))).toEqual(Array(8).fill(true));
        expect(gauge('population').querySelector('.resource-tip')?.textContent).toBe('Population 12');
        // the icon first, the strip after it, all inside the resource's box, which takes the hover
        const icon = gauge('fuel').querySelector('image')!;
        expect(icon.getAttribute('href')).toBe(resourceIconUrl('fuel'));
        expect(Number(icon.getAttribute('x'))).toBe(RESOURCES.fuel.x);
        const hit = gauge('fuel').querySelector('.gauge-hit')!;
        expect(Number(hit.getAttribute('x'))).toBeLessThan(RESOURCES.fuel.x);
        expect(Number(hit.getAttribute('width'))).toBeGreaterThan(RESOURCES.fuel.width);
    });

    it("labels each section where the picture printed its name, a chip like the mats' badges", () => {
        const board = renderBoard();
        for (const key of Object.keys(BOARD_LABELS) as BoardLabel[]) {
            const label = board.querySelector(`[data-label="${key}"]`)!;
            const text = label.querySelector('text')!;
            expect(text.textContent).toBe(BOARD_LABELS[key].toUpperCase());
            expect([Number(text.getAttribute('x')), text.getAttribute('text-anchor')]).toEqual([LABELS[key].x, 'middle']);
            // the chip's top left and bottom right corners are cut, as a badge's
            expect(label.querySelector('polygon')!.getAttribute('points')!.split(' ')).toHaveLength(6);
        }
        expect(board.querySelectorAll('.section-label')).toHaveLength(8);
    });

    it('puts a pip after each icon for each of its amount, the red zone in red', () => {
        const board = renderBoard();
        const resources = ['fuel', 'food', 'morale', 'population'];
        const pips = (resource: string, root: ParentNode = board) => [...root.querySelectorAll(`[data-gauge="${resource}"] .pip`)];
        const red = (resource: string, root?: ParentNode) => pips(resource, root).filter((pip) => pip.classList.contains('red')).length;

        expect(resources.map((resource) => pips(resource).length)).toEqual([8, 7, 9, 12]);
        // the red zones: fuel and food under 5, morale under 6, population under 7, the first pips
        expect(resources.map((resource) => red(resource))).toEqual([4, 4, 5, 6]);
        expect(pips('fuel').map((pip) => pip.classList.contains('red'))).toEqual([...Array(4).fill(true), ...Array(4).fill(false)]);
        expect(board.querySelectorAll('.gauge.red-zone')).toHaveLength(0);

        // at 15 the pips run after the icon to the end of the box, as high as it, and the box is level with the jump track
        const full = renderBoard(undefined, {...game, galactica: {...game.galactica!, food: 15}} as GameProjection);
        const [first, last] = [pips('food', full)[0], pips('food', full)[14]];
        const box = RESOURCES.food;
        expect(pips('food', full)).toHaveLength(15);
        expect(Number(first.getAttribute('x'))).toBeGreaterThan(box.x + 50);
        expect(Number(last.getAttribute('x')) + Number(last.getAttribute('width'))).toBeCloseTo(box.x + box.width);
        expect([Number(first.getAttribute('y')), Number(first.getAttribute('height'))]).toEqual([box.y, box.height]);
        expect(box.y + box.height / 2).toBeCloseTo(JUMP_TRACK.START.y, 0);

        // none at 0, and the box still takes the hover
        const low = renderBoard(undefined, {
            ...game,
            galactica: {...game.galactica!, fuel: 0, food: 5, morale: 5, population: 7}
        } as GameProjection);
        expect([...low.querySelectorAll('.gauge.red-zone')].map((gauge) => gauge.getAttribute('data-gauge'))).toEqual(['fuel', 'morale']);
        expect(pips('fuel', low)).toHaveLength(0);
        expect(low.querySelector('[data-gauge="fuel"] .resource-amount')?.textContent).toBe('0');
        expect(low.querySelector('[data-gauge="fuel"] .gauge-hit')).not.toBeNull();
        expect(red('morale', low)).toBe(5);
    });

    it('stands each character on the printed name of his location, reaching a little into its picture', () => {
        const board = renderBoard();

        const standee = board.querySelector('[data-location="RESEARCH_LAB"] [data-character="WILLIAM_ADAMA"] image')!;
        const top = Number(standee.getAttribute('y'));
        const bottom = top + Number(standee.getAttribute('height'));
        const title = TITLES.RESEARCH_LAB!;
        expect(bottom).toBeLessThanOrEqual(title.y + title.height);
        expect(bottom).toBeGreaterThan(title.y + title.height - 10);
        expect(top).toBeLessThan(title.y);
        expect(top).toBeGreaterThan(title.y - 30);
    });

    it("shows the player's mat beside the character sheet while the pointer is on his standee", () => {
        const board = renderBoard();

        const standee = board.querySelector('[data-character="WILLIAM_ADAMA"] image')!;
        fireEvent.mouseEnter(standee);
        expect(document.querySelector('.art-preview .art-preview-art img')?.getAttribute('src')).toContain('WILLIAM_ADAMA');
        expect(document.querySelector('.art-preview .art-preview-extra .mat')?.getAttribute('data-player')).toBe('1');
        fireEvent.mouseLeave(standee);
        expect(document.querySelector('.art-preview')).toBeNull();
    });

    it("shows a location's card on hover, and a standee's character sheet over it", () => {
        const board = renderBoard();

        fireEvent.mouseEnter(board.querySelector('[data-location="RESEARCH_LAB"] .location-hotspot')!);
        expect(usePreview.getState().art?.key).toBe('Location/RESEARCH_LAB');
        fireEvent.mouseEnter(board.querySelector('[data-character="WILLIAM_ADAMA"] image')!);
        expect(usePreview.getState().art?.key).toBe('Character/player-token/WILLIAM_ADAMA');
        // a space area has no card
        expect(board.querySelector('[data-location="GALACTICA_SPACE_5_OCLOCK"] .location-hotspot')).toBeNull();
    });

    it('lays the ships of a space area in its middle, the Cylon ships first, each as large as anywhere on its board', () => {
        const ships = [
            inSpace(20, 'VIPER', 'GALACTICA_SPACE_9_OCLOCK'),
            inSpace(21, 'RAIDER', 'GALACTICA_SPACE_9_OCLOCK'),
            inSpace(22, 'RAIDER', 'GALACTICA_SPACE_9_OCLOCK'),
            inSpace(23, 'BASESTAR', 'GALACTICA_SPACE_9_OCLOCK'),
            inSpace(24, 'VIPER', 'GALACTICA_SPACE_1_OCLOCK'),
            inSpace(25, 'VIPER', 'GALACTICA_SPACE_11_OCLOCK'),
            inSpace(26, 'VIPER', 'GALACTICA_SPACE_11_OCLOCK'),
        ];
        const board = renderBoard(undefined, {
            ...game,
            galactica: {...game.galactica!, ships}
        } as unknown as GameProjection);

        // a lone ship in the middle of its area
        const [lone] = shipBoxes(board, 'GALACTICA_SPACE_1_OCLOCK');
        const area = LAYOUT.GALACTICA_SPACE_1_OCLOCK;
        expect(lone.x + lone.width / 2).toBeCloseTo(area.x + area.width / 2);
        expect(lone.y + lone.height / 2).toBeCloseTo(area.y + area.height / 2);

        // the basestar first, then the raiders, then the viper, the whole lot in the middle of the strip
        const strip = shipBoxes(board, 'GALACTICA_SPACE_9_OCLOCK');
        expect(strip.map((ship) => ship.art)).toEqual(['ShipType/BASESTAR', 'ShipType/RAIDER', 'ShipType/RAIDER', 'ShipType/VIPER']);
        const narrow = LAYOUT.GALACTICA_SPACE_9_OCLOCK;
        const top = Math.min(...strip.map((ship) => ship.y));
        const bottom = Math.max(...strip.map((ship) => ship.y + ship.height));
        expect(Math.abs(top - narrow.y - (narrow.y + narrow.height - bottom))).toBeLessThan(10);

        // a viper is as large alone, beside another and in the narrow strip
        const vipers = [lone, ...shipBoxes(board, 'GALACTICA_SPACE_11_OCLOCK'), strip[3]];
        expect(new Set(vipers.map((viper) => `${viper.width}×${viper.height}`)).size).toBe(1);
    });

    it("draws the Cylon Fleet board's raiders and heavy raiders as in the reserves and a basestar larger, each area's within its sector, clear of its printed number", () => {
        const several = (first: number, count: number, type: string, location: string) => Array.from({length: count}, (_, index) => inSpace(first + index, type, location));
        const areas = ['CYLON_FLEET_SPACE_5_6', 'CYLON_FLEET_SPACE_3', 'CYLON_FLEET_SPACE_1', 'CYLON_FLEET_SPACE_2', 'CYLON_FLEET_SPACE_4', 'CYLON_FLEET_SPACE_7_8'] as const;
        const fleet = (ships: ReturnType<typeof inSpace>[]) => renderBoard(undefined, {
            ...game,
            cylonFleet: {...game.cylonFleet!, locations: areas.map((name) => location(name)), ships},
        } as unknown as GameProjection);
        // a basestar beside a pile of raiders in every area, a heavy raider too at 1
        const board = fleet([
            ...areas.flatMap((name, index) => [inSpace(100 * index + 1, 'BASESTAR', name), ...several(100 * index + 2, 3, 'RAIDER', name)]),
            inSpace(700, 'HEAVY_RAIDER', 'CYLON_FLEET_SPACE_1'),
        ]);
        const size = (on: HTMLElement, selector: string) => ['width', 'height'].map((side) => Number(on.querySelector(selector)!.getAttribute(side)));
        const corners = (element: Element) => {
            if (element.tagName === 'polygon') {
                return element.getAttribute('points')!.split(' ').map((pair) => pair.split(',').map(Number) as [number, number]);
            }
            const [x, y, width, height] = ['x', 'y', 'width', 'height'].map((name) => Number(element.getAttribute(name)));
            return [[x, y], [x + width, y], [x, y + height], [x + width, y + height]] as [number, number][];
        };
        // inside a convex polygon: on the same side of each of its edges
        const insideSector = ([x, y]: [number, number], sector: {x: number; y: number}[]) =>
            new Set(sector.map((from, index) => {
                const to = sector[(index + 1) % sector.length];
                return Math.sign((to.x - from.x) * (y - from.y) - (to.y - from.y) * (x - from.x));
            }).filter((side) => side !== 0)).size <= 1;

        for (const name of areas) {
            const sector = sectorPoints(name);
            const number = SPACE_NUMBERS[name];
            const drawn = [...board.querySelectorAll(`[data-location="${name}"] .ship image, [data-location="${name}"] .ship-group > .count polygon`)];
            expect(drawn.length, name).toBeGreaterThan(0);
            for (const element of drawn) {
                for (const corner of corners(element)) {
                    expect(insideSector(corner, sector), `${name} ${element.getAttribute('data-art') ?? 'count'} ${corner}`).toBe(true);
                    if (number) {
                        const [x, y] = corner;
                        expect(x >= number.x && x <= number.x + number.width && y >= number.y && y <= number.y + number.height, `${name} ${element.getAttribute('data-art') ?? 'count'} ${corner}`).toBe(false);
                    }
                }
            }
        }
        const ship = (id: number) => `[data-ship="${id}"] image[data-art^="ShipType/"]`;
        for (const [id, type] of [[2, 'RAIDER'], [700, 'HEAVY_RAIDER']] as const) {
            const [width, height] = size(board, ship(id));
            const [inReserves, tall] = size(board, `[data-supply="${type}"] image`);
            expect(width).toBeCloseTo(inReserves, 0);
            expect(height).toBeCloseTo(tall, 0);
        }
        const [basestar] = size(board, ship(1));
        expect(basestar).toBeGreaterThan(size(board, '[data-supply="BASESTAR"] image')[0]);
        expect(basestar).toBeLessThanOrEqual(214 * 0.8);
        // the side areas' numbers lie between their ships and the board's edge
        expect(Math.min(...[501, 502].map((id) => Number(board.querySelector(ship(id))!.getAttribute('x'))))).toBeGreaterThan(SPACE_NUMBERS.CYLON_FLEET_SPACE_7_8!.x + SPACE_NUMBERS.CYLON_FLEET_SPACE_7_8!.width);

        // a crowd too large for its area closes up rather than leaves it
        const crowded = fleet([inSpace(1, 'BASESTAR', 'CYLON_FLEET_SPACE_2'), ...several(2, 2, 'HEAVY_RAIDER', 'CYLON_FLEET_SPACE_2'), ...several(4, 6, 'RAIDER', 'CYLON_FLEET_SPACE_2')]);
        const images = [...crowded.querySelectorAll(`[data-location="CYLON_FLEET_SPACE_2"] ${ship(0).replace('[data-ship="0"] ', '')}`)];
        expect(images).toHaveLength(1 + 2 + 6);
        for (const image of images) {
            const [[left, top], , , [right, bottom]] = corners(image);
            expect(insideSector([(left + right) / 2, (top + bottom) / 2], sectorPoints('CYLON_FLEET_SPACE_2'))).toBe(true);
        }
    });

    it('shows no count for a kind the Cylon reserves have none of', () => {
        const board = renderBoard(undefined, {...game, cylonSupply: {...game.cylonSupply!, basestars: 0}} as unknown as GameProjection);

        expect(board.querySelector('[data-supply="BASESTAR"] .count')).toBeNull();
        expect(board.querySelector('[data-supply="BASESTAR"] image')).toBeNull();
        expect(board.querySelector('[data-supply="RAIDER"] .count')?.textContent).toBe('12');
    });

    it("lays each ship of a Galactica space area a little askew, by its id, and the Cylon fleet's and the reserves' straight", () => {
        const projection = {
            ...game,
            galactica: {...game.galactica!, ships: [...crowd(1016, 3, 'RAIDER'), inSpace(20, 'VIPER', 'GALACTICA_SPACE_5_OCLOCK')]},
        } as unknown as GameProjection;
        const picked: Offer = {targets: new Map(), acts: new Map(), picked: new Set(['ship:20'])};
        const board = renderBoard(picked, projection);
        // on a group inside the ship, as a glide animates the ship's own transform
        const tilt = (on: HTMLElement, id: number) => on.querySelector(`[data-ship="${id}"] > g`)?.getAttribute('transform') ?? null;

        const turns = [1016, 1017, 1018, 20].map((id) => {
            const [, dx, dy, turn] = /^translate\((\S+) (\S+)\) rotate\((\S+) /.exec(tilt(board, id) ?? '')!.map(Number);
            expect(Math.max(Math.abs(dx), Math.abs(dy))).toBeLessThanOrEqual(3);
            expect(Math.abs(turn)).toBeLessThanOrEqual(3);
            return turn;
        });
        expect(new Set(turns).size).toBe(4);
        // the same on every render
        expect(tilt(renderBoard(picked, projection), 1016)).toBe(tilt(board, 1016));
        // a picked ship's outline lies as it does
        expect(board.querySelector('.picked-ring[data-picked="20"]')?.getAttribute('transform')).toBe(tilt(board, 20));

        expect(tilt(board, 1019)).toBeNull();
        expect(tilt(board, 4)).toBeNull();
    });

    it("shows what a civilian ship costs when destroyed on hover, in a sandbox, and to no one who doesn't know it", () => {
        const civilians = [
            inSpace(30, 'CIVILIAN', 'GALACTICA_SPACE_3_OCLOCK', {cargo: {fuel: 1, morale: 0, population: 1}}),
            inSpace(31, 'CIVILIAN', 'GALACTICA_SPACE_3_OCLOCK', {cargo: {fuel: 0, morale: 0, population: 0}}),
        ];
        const sandbox = {
            ...game,
            viewer: {kind: 'Sandbox'},
            galactica: {...game.galactica!, ships: civilians}
        } as unknown as GameProjection;
        const board = renderBoard(undefined, sandbox, true);

        fireEvent.mouseEnter(board.querySelector('[data-reveal="cargo-30"]')!);
        const lines = [...document.querySelectorAll('.reveal-pop ol.pile li')];
        // each by its number in its area, which the answers name it by
        expect(lines.map((line) => line.textContent)).toEqual(['1.11Civilian ship']);
        expect(lines[0].querySelector('.cargo')?.getAttribute('aria-label')).toBe('1 population, 1 fuel');
        expect([...lines[0].querySelectorAll('.cargo-amount')].map((amount) => amount.getAttribute('data-resource'))).toEqual(['population', 'fuel']);
        expect(document.querySelector('.reveal-pop .sandbox-only')).not.toBeNull();
        // the other one lies apart, with room for both in the area
        fireEvent.mouseEnter(board.querySelector('[data-reveal="cargo-31"]')!);
        expect([...document.querySelectorAll('.reveal-pop ol.pile li')].map((line) => line.textContent)).toEqual(['2.nothingCivilian ship']);
        // the ship's own preview would cover the costs
        fireEvent.mouseEnter(board.querySelector('[data-ship="30"] image')!);
        expect(usePreview.getState().art).toBeNull();

        const unknown = {
            ...game,
            galactica: {...game.galactica!, ships: civilians.map((ship) => ({...ship, cargo: null}))}
        } as unknown as GameProjection;
        const table = renderBoard(undefined, unknown);
        expect(table.querySelector('[data-reveal^="cargo-"]')).toBeNull();
    });

    it('lays a halo under a civilian ship the viewer looked at, or the pile that holds one, and still shows its cost on hover', () => {
        const pile = crowd(40, 14, 'CIVILIAN').map((ship) => (ship.id === 41 ? {...ship, cargo: {fuel: 0, morale: 1, population: 0}} : ship));
        const civilians = [
            inSpace(30, 'CIVILIAN', 'GALACTICA_SPACE_3_OCLOCK'),
            inSpace(31, 'CIVILIAN', 'GALACTICA_SPACE_3_OCLOCK', {cargo: {fuel: 1, morale: 0, population: 1}}),
            inSpace(32, 'CIVILIAN', 'GALACTICA_SPACE_9_OCLOCK'),
            ...pile,
        ];
        const looked = {
            ...game,
            viewer: {kind: 'PlayerViewer', playerNumber: 1},
            players: [{number: 1, character: 'WILLIAM_ADAMA', knownCivilianShips: [31, 41]}],
            galactica: {...game.galactica!, ships: civilians},
        } as unknown as GameProjection;
        const board = renderBoard(undefined, looked);

        const halo = (shipId: number) => board.querySelector(`[data-ship="${shipId}"]`)!.closest('.ship-group')!.querySelector('.known-halo');
        expect(halo(31)).not.toBeNull();
        expect(halo(30)).toBeNull();
        expect(halo(32)).toBeNull();
        expect(halo(40)).not.toBeNull();
        fireEvent.mouseEnter(board.querySelector('[data-reveal="cargo-31"]')!);
        // the second of its area, whatever else the viewer knows of it
        expect([...document.querySelectorAll('.reveal-pop ol.pile li')].map((line) => line.textContent)).toEqual(['2.11Civilian ship']);
        // a pile lists the ones the viewer knows of it
        fireEvent.mouseEnter(board.querySelector('[data-reveal="cargo-40"]')!);
        expect([...document.querySelectorAll('.reveal-pop ol.pile li')].map((line) => line.textContent)).toEqual(['2.1Civilian ship']);

        // an observer looked at none
        const observer = renderBoard(undefined, {...looked, viewer: {kind: 'Observer'}} as unknown as GameProjection);
        expect(observer.querySelector('.known-halo')).toBeNull();
    });

    it("names what each civilian ship of the deck costs, in a sandbox's draw pile", () => {
        const decks = [{
            deck: 'CIVILIAN_SHIPS',
            size: 1,
            discardSize: 0,
            discardTop: null,
            drawPile: [{id: 40, fuelCost: 0, moraleCost: 1, populationCost: 1}]
        }];
        const board = renderBoard(undefined, {
            ...game,
            viewer: {kind: 'Sandbox'},
            decks
        } as unknown as GameProjection, true);

        fireEvent.mouseEnter(board.querySelector('[data-reveal="deck-CIVILIAN_SHIPS"]')!);
        expect(document.querySelector('.reveal-pop ol.pile li')?.textContent).toBe('Civilian ship: 1 population, 1 morale');
    });

    it('tucks the destinations under the objective, the later ones under the earlier, each showing a strip', () => {
        const board = renderBoard(undefined, {
            ...game,
            destinations: ['ALGAE_PLANET', 'ASTEROID_FIELD'],
            distanceTraveled: 3
        } as GameProjection);

        const cards = [...board.querySelectorAll('[data-slot="distance"] image')].map((card) => card.getAttribute('data-art'));
        // drawn first is lowest: the second destination, then the first, then the objective on top
        expect(cards).toEqual(['DestinationCard/ASTEROID_FIELD', 'DestinationCard/ALGAE_PLANET', 'ObjectiveCard/KOBOL']);
        const bottoms = [...board.querySelectorAll('[data-slot="distance"] image')].map((card) => Number(card.getAttribute('y')) + Number(card.getAttribute('height')));
        expect(bottoms).toEqual([DISTANCE.y + 2 * DISTANCE.strip, DISTANCE.y + DISTANCE.strip, SLOTS.objective.y + SLOTS.objective.height]);
        expect(board.querySelector('[data-slot="distance"]')?.textContent).toContain('3');
    });

    it('lays every deck of the rack in its printed slot with its back, a Skill Card back where the deck has none', () => {
        const decks = ['DESTINATION', 'CRISIS', 'DESTINY', 'TACTICS'].map((deck) => ({
            deck,
            size: 5,
            discardSize: 0,
            discardTop: null,
            drawPile: null
        }));
        const board = renderBoard(undefined, {...game, decks} as unknown as GameProjection);

        expect(board.querySelector('[data-deck="CRISIS"][data-pile="draw"] [data-art="DeckId/CRISIS"]')).not.toBeNull();
        expect(board.querySelector('[data-deck="DESTINY"][data-pile="draw"] [data-art="Back/SKILL"]')).not.toBeNull();
        const tactics = board.querySelector('[data-deck="TACTICS"][data-pile="draw"] .hotspot')!;
        expect([tactics.getAttribute('x'), tactics.getAttribute('y')]).toEqual([String(DECK_SLOTS.TACTICS.x), String(DECK_SLOTS.TACTICS.y)]);
    });

    it('keeps the ships of a space area off its printed launch tube', () => {
        const vipers = Array.from({length: 3}, (_, index) => ({
            id: 10 + index,
            type: 'VIPER',
            location: 'GALACTICA_SPACE_5_OCLOCK',
            pilot: ['LEE_ADAMA', 'KARA_STARBUCK_THRACE', 'KARL_HELO_AGATHON'][index],
            damage: [],
            cargo: null
        }));
        const board = renderBoard(undefined, {
            ...game,
            galactica: {...game.galactica!, ships: vipers}
        } as unknown as GameProjection);

        const tube = LAUNCH_TUBES.GALACTICA_SPACE_5_OCLOCK!;
        for (const viper of board.querySelectorAll('[data-location="GALACTICA_SPACE_5_OCLOCK"] [data-art="ShipType/VIPER"]')) {
            const left = Number(viper.getAttribute('x'));
            const right = left + Number(viper.getAttribute('width'));
            expect(right <= tube.x || left >= tube.x + tube.width).toBe(true);
        }
    });

    it('lays the decks in the rack with their counts and the top of the discard pile over the deck, clear of the next', () => {
        const board = renderBoard();

        expect(board.querySelector('[data-deck="CRISIS"][data-pile="draw"]')?.textContent).toContain('70');
        const discard = board.querySelector('[data-deck="CRISIS"][data-pile="discard"] [data-art="CrisisCard/WATER_SABOTAGED"]')!;
        const right = Number(discard.getAttribute('x')) + Number(discard.getAttribute('width'));
        expect(right).toBeLessThan(DECK_SLOTS.SUPER_CRISIS.x);
        expect(board.querySelector('[data-deck="POLITICS"][data-pile="discard"] [data-art="SkillCardType/RED_TAPE_0"]')).not.toBeNull();
        expect(board.querySelector('[data-slot="distance"] [data-art="DestinationCard/ALGAE_PLANET"]')).not.toBeNull();
    });

    it("leaves the card being resolved, its skill check and the die to the turn panel, and the nukes to the Admiral's mat", () => {
        const board = renderBoard();

        // the turn's Crisis Card lies only in its discard pile, the skill check's card nowhere
        expect(board.querySelectorAll('[data-art="CrisisCard/WATER_SABOTAGED"]')).toHaveLength(1);
        expect(board.querySelector('[data-art="CrisisCard/CYLON_SCREENINGS"]')).toBeNull();
        expect(board.querySelector('[data-pile="skill-check"]')).toBeNull();
        expect(board.querySelector('[data-art^="Die/"]')).toBeNull();
        expect(board.querySelector('[data-art="Token/NUKE"]')).toBeNull();
    });

    it('lays the Crisis Cards kept in play by the jump track, the civilian ships in the ship reserves, and no damage decks', () => {
        const decks = ['CIVILIAN_SHIPS', 'GALACTICA_DAMAGE', 'PEGASUS_DAMAGE', 'BASESTAR_DAMAGE'].map((deck) => ({
            deck,
            size: 10,
            discardSize: 0,
            discardTop: null,
            drawPile: null
        }));
        const board = renderBoard(undefined, {
            ...game,
            decks,
            crisisCardsInPlay: ['LEGENDARY_DISCOVERY']
        } as unknown as GameProjection);

        const kept = board.querySelector('[data-slot="in-play"] image')!;
        expect(kept.getAttribute('data-art')).toBe('CrisisCard/LEGENDARY_DISCOVERY');
        expect(Number(kept.getAttribute('x'))).toBeGreaterThan(JUMP_TRACK.MINUS_1.x);
        const civilians = board.querySelector('[data-slot="reserves"] [data-deck="CIVILIAN_SHIPS"]')!;
        expect(civilians.querySelectorAll('[data-art="ShipType/CIVILIAN"]')).toHaveLength(3);
        expect(civilians.textContent).toContain('10');
        const ships = [...civilians.querySelectorAll('image')].map((ship) => Number(ship.getAttribute('x')) + Number(ship.getAttribute('width')));
        expect(Math.max(...ships)).toBeLessThanOrEqual(SLOTS.shipReserves.x + SLOTS.shipReserves.width);
        expect(board.querySelector('[data-deck$="_DAMAGE"]')).toBeNull();
    });

    it('shows the top of a face-up discard pile on hover, but never a draw pile at a live table', () => {
        const board = renderBoard();

        fireEvent.mouseEnter(board.querySelector('[data-reveal="discard-CRISIS"]')!);
        expect(document.querySelector('.reveal-pop .reveal-title')?.textContent).toBe('Top of discard pile');
        // the heading counts the whole pile
        expect([...document.querySelectorAll('.reveal-section-title')].map((title) => title.textContent)).toEqual(['Discarded cards · 2']);
        const cards = [...document.querySelectorAll('.reveal-pop ol.pile li')];
        expect(cards.map((card) => card.querySelector('img')?.getAttribute('alt'))).toEqual(['Water Sabotaged']);
        // no name under the images
        expect(cards.map((card) => card.textContent)).toEqual(['']);
        // the cards are large enough to read, so they have no preview of their own
        fireEvent.mouseEnter(document.querySelector('.reveal-pop ol.pile.cards li .art')!);
        expect(usePreview.getState().art).toBeNull();

        // the deck shows the top of its discard pile too, and nothing of the draw pile
        fireEvent.mouseEnter(board.querySelector('[data-reveal="deck-CRISIS"]')!);
        expect([...document.querySelectorAll('.reveal-section-title')].map((title) => title.textContent)).toEqual(['Crisis: top of discard pile · 2']);
        expect(document.querySelector('.reveal-pop .sandbox-only')).toBeNull();
    });

    it('shows in a sandbox what the table hides, on hover: the draw pile top first', () => {
        const sandbox = {
            ...game,
            viewer: {kind: 'Sandbox'},
            decks: [{
                deck: 'CRISIS',
                size: 2,
                discardSize: 0,
                discardTop: null,
                drawPile: ['RIOTS_NO_JUMP', 'FOOD_SHORTAGE']
            }],
        } as unknown as GameProjection;
        const board = renderBoard(undefined, sandbox, true);

        fireEvent.mouseEnter(board.querySelector('[data-reveal="deck-CRISIS"]')!);
        expect(document.querySelector('.reveal-pop ol.pile li img')?.getAttribute('alt')).toBe('Riots No Jump');
        expect(document.querySelector('.reveal-pop .sandbox-only')).not.toBeNull();
    });

    it('keeps an open popover up to date with a game that changes under the pointer', () => {
        const withPile = (drawPile: string[]) => ({
            ...game,
            viewer: {kind: 'Sandbox'},
            decks: [{deck: 'CRISIS', size: drawPile.length, discardSize: 0, discardTop: null, drawPile}],
        } as unknown as GameProjection);
        const board = (projection: GameProjection) => (
            <Table.Provider value={tableContext(projection, true, null)}>
                <AnsweringContext.Provider value={{offer: NO_OFFER, onTarget: vi.fn()}}>
                    <BoardSvg/>
                    <RevealLayer/>
                </AnsweringContext.Provider>
            </Table.Provider>
        );
        const {container, rerender} = render(board(withPile(['FOOD_SHORTAGE'])));
        fireEvent.mouseEnter(container.querySelector('[data-reveal="deck-CRISIS"]')!);
        expect(document.querySelector('.reveal-pop ol.pile li img')?.getAttribute('alt')).toBe('Food Shortage');

        // a card put on top while the pointer rests on the deck
        rerender(board(withPile(['RIOTS_NO_JUMP', 'FOOD_SHORTAGE'])));
        expect([...document.querySelectorAll('.reveal-pop ol.pile li img')].map((card) => card.getAttribute('alt'))).toEqual(['Riots No Jump', 'Food Shortage']);

        // the last card drawn: nothing left to show
        rerender(board(withPile([])));
        expect(document.querySelector('.reveal-pop')).toBeNull();
    });

    it('lights up the locations, ships and standees an input can be answered with, and the Act chip', () => {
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
                // two answers that read apart: one that reads as another would count once
                ['ship:3', [move, {...move, event: {...move.event!, destination: 'COMMAND'}}]],
                ['player:1', [move]],
            ]),
            acts: new Map([['RESEARCH_LAB', {kind: 'ResearchLabEvent', moves: [move]}]]),
            picked: new Set(),
        };
        const onTarget = vi.fn();
        const board = renderBoard(offer, game, false, onTarget);

        const armory = board.querySelector('[data-location="ARMORY"]')!;
        expect(armory.getAttribute('role')).toBe('button');
        // the hint describes it, and comes up at once instead of a tooltip
        expect(armory.querySelector('desc')?.textContent).toBe('Move to the Armory');
        expect(armory.querySelector('title')).toBeNull();
        expect(board.querySelector('[data-location="RESEARCH_LAB"]')?.getAttribute('role')).toBeNull();
        fireEvent.click(armory);
        expect(onTarget).toHaveBeenLastCalledWith({type: 'location', location: 'ARMORY'}, expect.anything());

        const viper = board.querySelector('[data-ship="3"]')!;
        expect(viper.classList).toContain('target');
        expect(viper.querySelector('desc')?.textContent).toBe('2 answers');
        // the images in it name themselves without a tooltip
        expect(viper.querySelector('title')).toBeNull();
        expect(viper.querySelector('image')?.getAttribute('aria-label')).toBe('Viper · Starbuck');
        fireEvent.click(viper);
        expect(onTarget).toHaveBeenLastCalledWith({type: 'ship', id: 3}, expect.anything());

        fireEvent.click(board.querySelector('[data-character="WILLIAM_ADAMA"]')!);
        expect(onTarget).toHaveBeenLastCalledWith({type: 'player', playerNumber: 1}, expect.anything());

        fireEvent.click(board.querySelector('[data-location="RESEARCH_LAB"] .act')!);
        expect(onTarget).toHaveBeenLastCalledWith({type: 'kind', kind: 'ResearchLabEvent'}, expect.anything());
    });

    it('rings a stack of civilian ships with a lit one whole, as one target: its one lit ship by its number, or the pick of one', () => {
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

        // one ring around the stack, none on its ships, which take no click of their own
        expect(stack.classList).toContain('target');
        expect(stack.querySelectorAll(':scope > .target-ring')).toHaveLength(1);
        expect(stack.querySelectorAll('.ship .target-ring')).toHaveLength(0);
        expect(stack.querySelector('[data-ship="30"]')?.getAttribute('role')).toBeNull();
        expect(stack.querySelector(':scope > desc')?.textContent).toBe('Pick one of 2 ships');
        // a click anywhere on it offers its lit ships
        fireEvent.click(stack.querySelector('[data-ship="31"]')!);
        expect(onStack).toHaveBeenCalledWith([30, 32], expect.anything());
        expect(onTarget).not.toHaveBeenCalled();

        // one lit ship: the click picks it, and the hint names it by its number in the stack
        view.rerender(board(offerOf([32])));
        expect(stack.querySelector(':scope > desc')?.textContent).toBe("3. Civilian ship · Space 11 o'clock is destroyed");
        fireEvent.click(stack.querySelector('[data-ship="30"]')!);
        expect(onTarget).toHaveBeenCalledWith({type: 'ship', id: 32}, expect.anything());

        // nothing lit: no target
        view.rerender(board(NO_OFFER));
        expect(stack.classList).not.toContain('target');
        expect(stack.querySelector('.target-ring')).toBeNull();
    });

    it("outlines a stack in a space area whole once a ship of it is picked, still lit inside its amber ring, a reserves' ship alone", () => {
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
            galactica: {...game.galactica!, ships: crowd(30, 14, 'CIVILIAN'), reserves: [reserve(4), reserve(5)]},
        } as unknown as GameProjection;
        const board = renderBoard({targets: new Map([['ship:30', [destroy(30)]]]), acts: new Map(), picked: new Set(['ship:31', 'ship:5'])}, projection);
        const xs = (element: Element) => element.getAttribute('points')!.split(' ').map((pair) => Number(pair.split(',')[0]));
        const span = (element: Element) => Math.max(...xs(element)) - Math.min(...xs(element));

        const stack = board.querySelector('[data-stack="30"]')!;
        const rings = stack.querySelectorAll(':scope > .picked-ring');
        expect(rings).toHaveLength(1);
        expect(rings[0].getAttribute('data-picked')).toBe('31');
        // around the whole stack, wider than a ship, over every ship of it
        const shipWidth = Number(stack.querySelector('[data-ship] image')!.getAttribute('width'));
        expect(span(rings[0])).toBeGreaterThan(shipWidth + 8);
        expect([...stack.querySelectorAll('[data-ship]')].every((ship) => ship.compareDocumentPosition(rings[0]) & Node.DOCUMENT_POSITION_FOLLOWING)).toBe(true);
        // still lit: the amber ring goes around the blue one
        expect(span(stack.querySelector(':scope > .target-ring')!)).toBeGreaterThan(span(rings[0]));

        // the reserves' pile outlines its picked ship alone
        const reserves = board.querySelector('[data-stack="4"]')!;
        expect(reserves.querySelector('.picked-ring')?.getAttribute('data-picked')).toBe('5');
        expect(span(reserves.querySelector('.picked-ring')!)).toBeCloseTo(Number(reserves.querySelector('[data-ship] image')!.getAttribute('width')) + 8);
    });

    it("rings every stack in a space area whole, and picks the first of a stack of alike ships; the reserves' ships are a target each", () => {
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

        const raiders = board.querySelector('[data-stack="1016"]')!;
        expect(raiders.classList).toContain('target');
        expect(raiders.querySelectorAll('.ship .target-ring')).toHaveLength(0);
        // raiders are alike: no list, the click is on the first, which the hint names
        expect(raiders.querySelector(':scope > desc')?.textContent).toBe('Galactica attacks Raider');
        fireEvent.click(raiders.querySelector('[data-ship="1017"]')!);
        expect(onStack).not.toHaveBeenCalled();
        expect(onTarget).toHaveBeenLastCalledWith({type: 'ship', id: 1016}, expect.anything());

        // the reserves aren't space: a click on a viper there is on it
        expect(board.querySelector('[data-stack="4"]')?.classList).not.toContain('target');
        expect(board.querySelector('[data-ship="5"]')?.classList).toContain('target');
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
        expect(at('[data-stack="20"]').classList).toContain('unpick');
        expect(at('[data-stack="20"] > desc').textContent).toBe('Deselect');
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

    it('piles even the piloted vipers of a crowded area onto its vipers, and lists the lit ships of a stack that differ, alike ones once', () => {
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
                    ...pilots.map((pilot, index) => inSpace(134 + index, 'VIPER', 'GALACTICA_SPACE_11_OCLOCK', {pilot})),
                    ...crowd(140, 3, 'VIPER_MARK_VII'),
                    ...crowd(150, 2, 'ASSAULT_RAPTOR'),
                    inSpace(160, 'BASESTAR', 'GALACTICA_SPACE_11_OCLOCK'),
                    inSpace(161, 'BASESTAR', 'GALACTICA_SPACE_11_OCLOCK', {damage: ['CRITICAL_HIT']}),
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
        const area = view.container.querySelector('[data-location="GALACTICA_SPACE_11_OCLOCK"]')!;

        // basestars, heavy raiders, raiders, vipers, Mk VIIs, assault raptors, civilian ships: each kind one pile
        expect([...area.querySelectorAll('.ship-group')].map((group) => group.querySelectorAll('[data-ship]').length)).toEqual([2, 4, 8, 7, 3, 2, 6]);
        const vipers = area.querySelector('[data-stack="130"]')!;
        // the piloted vipers on top, where their tokens show
        expect([...vipers.querySelectorAll('[data-ship]')].map((ship) => ship.getAttribute('data-ship'))).toEqual(['130', '131', '132', '133', '134', '135', '136']);
        // the two lit unpiloted vipers are one choice, each piloted one another
        expect(vipers.querySelector(':scope > desc')?.textContent).toBe('Pick one of 3 ships');
        fireEvent.click(vipers.querySelector('[data-ship="136"]')!);
        expect(onStack).toHaveBeenLastCalledWith([130, 134, 135], expect.anything());

        // lit unpiloted vipers alone are alike: the click picks the first
        view.rerender(board([131, 132]));
        fireEvent.click(vipers.querySelector('[data-ship="136"]')!);
        expect(onTarget).toHaveBeenLastCalledWith({type: 'ship', id: 131}, expect.anything());
        expect(onStack).toHaveBeenCalledTimes(1);
    });

    it('says at once on hover what a click on a target does, over the preview of what is under the pointer', () => {
        const move = (destination: string) => ({
            option: null,
            followup: null,
            event: {kind: 'MoveEvent', playerNumber: 1, destination, discardCard: null},
            submits: true,
            pick: null
        }) as Move;
        const offerOfLab = (lit: boolean): Offer => ({
            targets: new Map(lit ? [['location:RESEARCH_LAB', [move('RESEARCH_LAB')]], ['player:1', [move('ARMORY'), move('BRIG')]]] : []),
            acts: new Map(),
            picked: new Set(),
        });
        const board = (offer: Offer) => (
            <Table.Provider value={tableContext(game, false, null)}>
                <AnsweringContext.Provider value={{offer, onTarget: vi.fn()}}>
                    <BoardSvg/>
                    <ArtPreview/>
                </AnsweringContext.Provider>
            </Table.Provider>
        );
        const view = render(board(offerOfLab(true)));
        const lab = view.container.querySelector('[data-location="RESEARCH_LAB"]')!;
        const hotspot = lab.querySelector('.location-hotspot')!;
        const standee = lab.querySelector('[data-character="WILLIAM_ADAMA"]')!;
        const popovers = () => [...document.querySelectorAll('.hover-pop > *')].map((popover) =>
            popover.classList.contains('target-hint') ? popover.textContent : popover.querySelector('img')?.getAttribute('src'));

        // the pointer enters the location and its card: the hint, and the card's preview under it
        fireEvent.mouseEnter(lab, {clientX: 10, clientY: 10});
        expect(popovers()).toEqual(['Move to the Research Lab']);
        fireEvent.mouseEnter(hotspot, {clientX: 10, clientY: 10});
        expect(popovers()).toEqual(['Move to the Research Lab', expect.stringContaining('RESEARCH_LAB')]);

        // onto the standee in it, which takes the click: its hint, over the character sheet; its name is no tooltip
        fireEvent.mouseLeave(hotspot);
        fireEvent.mouseEnter(standee, {clientX: 12, clientY: 12});
        fireEvent.mouseEnter(standee.querySelector('image')!, {clientX: 12, clientY: 12});
        expect(popovers()).toEqual(['2 answers', expect.stringContaining('WILLIAM_ADAMA')]);
        expect(lab.querySelector('title')).toBeNull();
        fireEvent.mouseLeave(standee.querySelector('image')!);
        fireEvent.mouseLeave(standee);
        expect(popovers()).toEqual(['Move to the Research Lab']);

        // a target that stops being one takes its hint with it, and the tooltips are back
        view.rerender(board(offerOfLab(false)));
        expect(document.querySelector('.hover-pop')).toBeNull();
        expect(standee.querySelector('title')?.textContent).toBe('William Adama');
    });

    it('lights a space area as the whole of it the sector lines cut out, fading towards the centre, cut off at the ship model, and only while lit', () => {
        const move = {
            option: null,
            followup: null,
            event: {kind: 'LaunchNukeEvent', playerNumber: 1, area: 'GALACTICA_SPACE_9_OCLOCK'},
            submits: true,
            pick: null
        } as Move;
        const offer: Offer = {
            targets: new Map([['location:GALACTICA_SPACE_9_OCLOCK', [move]], ['location:CYLON_FLEET_SPACE_2', [move]]]),
            acts: new Map(),
            picked: new Set(),
        };
        const onTarget = vi.fn();
        const board = renderBoard(offer, game, false, onTarget);

        const area = board.querySelector('[data-location="GALACTICA_SPACE_9_OCLOCK"]')!;
        expect(area.querySelector('.sector-fill')?.getAttribute('points')).toBe(SPACE_SECTORS.GALACTICA_SPACE_9_OCLOCK);
        expect(area.querySelector('.space-sector')?.getAttribute('clip-path')).toBe('url(#ship-cut-galactica)');
        expect(board.querySelector('[data-location="CYLON_FLEET_SPACE_2"] .space-sector')?.getAttribute('clip-path')).toBe('url(#ship-cut-basestar)');
        expect(board.querySelector('#ship-cut-galactica path')?.getAttribute('d')).toContain(SHIP_OUTLINES.galactica);
        // from the board's left edge, square across the outer side, to where the lines converge
        const fade = area.querySelector('linearGradient')!;
        expect(area.querySelector('.sector-fill')?.getAttribute('fill')).toBe(`url(#${fade.id})`);
        expect(['x1', 'y1', 'x2', 'y2'].map((name) => Number(fade.getAttribute(name)))).toEqual([0, 1845, 1001.5, 1845]);
        const opacities = [...fade.querySelectorAll('stop')].map((stop) => Number(stop.getAttribute('stop-opacity')));
        expect(opacities[0]).toBe(1);
        expect(opacities[opacities.length - 1]).toBe(0);
        expect(area.querySelector('.frame')).toBeNull();
        expect(board.querySelector('[data-location="GALACTICA_SPACE_5_OCLOCK"] .space-sector')).toBeNull();

        fireEvent.click(area.querySelector('.sector-fill')!);
        expect(onTarget).toHaveBeenLastCalledWith({type: 'location', location: 'GALACTICA_SPACE_9_OCLOCK'}, expect.anything());
    });

    it("draws each space area's sector around the middle of the box its ships lie in, its corners on the board", () => {
        const inside = ([x, y]: number[], polygon: number[][]) =>
            polygon.reduce((odd, [x1, y1], index) => {
                const [x2, y2] = polygon[(index + 1) % polygon.length];
                return (y1 > y) !== (y2 > y) && x < x1 + ((y - y1) * (x2 - x1)) / (y2 - y1) ? !odd : odd;
            }, false);
        const spaceAreas = Object.entries(LAYOUT).filter(([, place]) => place.area === 'galacticaSpace' || place.area === 'cylonFleetSpace');
        expect(spaceAreas).toHaveLength(12);
        for (const [name, place] of spaceAreas) {
            const polygon = SPACE_SECTORS[name as keyof typeof SPACE_SECTORS]!.split(' ').map((point) => point.split(',').map(Number));
            expect(inside([place.x + place.width / 2, place.y + place.height / 2], polygon), name).toBe(true);
            for (const [x, y] of polygon) {
                expect(x >= 0 && x <= BOARD_WIDTH && y >= 0 && y <= BOARD_HEIGHT, name).toBe(true);
            }
        }
    });

    it('puts a nickname, or the last name, on a token', () => {
        expect(shortName('Kara "Starbuck" Thrace')).toBe('Starbuck');
        expect(shortName('William Adama')).toBe('Adama');
        expect(shortName(constantLabel('Character', 'GAIUS_BALTAR_ALT'))).toBe('Baltar');
    });
});
