import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {act, cleanup, fireEvent, render, screen, waitFor, within} from '@testing-library/react';
import {MemoryRouter} from 'react-router';
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest';
import type {Participant, Room} from '../api/queries';
import {DEFAULT_OPTIONS, type GameOptions} from '../labels/gameOptions';
import {useChatStore} from '../live/chatStore';
import type {ConnectionState} from '../live/GameSocket';
import {useRoomStore} from '../live/roomStore';
import {NOTHING_CHOSEN} from '../test/profile';
import {sentStatistics} from '../test/statistics';
import type {Character} from '../wire/types';
import {RoomPage} from './RoomPage';

const host: Participant = {userId: 'host', name: 'Adama', playerNumber: 1};

const room = (changes: Partial<Room> = {}): Room => ({
    id: 'g1',
    name: 'Galactica',
    status: 'LOBBY',
    mode: 'STANDARD',
    hostUserId: 'host',
    objective: 'KOBOL',
    options: DEFAULT_OPTIONS,
    optionsProblem: null,
    closedSeats: 0,
    pace: 'PBEM',
    minutesPerPlayer: 60,
    practice: false,
    players: [host],
    observers: [],
    winnerTeam: null,
    openable: true,
    unavailableReason: null,
    seed: null,
    endReason: null,
    startedAt: null,
    endedAt: null,
    playerCount: null,
    vacantSeats: [],
    outOfTime: [],
    votes: [],
    seatHistory: [],
    achievements: [],
    files: {},
    rematchId: null,
    online: ['host'],
    ...changes,
});

function renderRoom(me: string, shown: Room, onSay = vi.fn(() => true)) {
    vi.stubGlobal(
        'fetch',
        vi.fn(async () => new Response(JSON.stringify({id: me, name: me, settings: {}}), {status: 200})),
    );
    render(
        <QueryClientProvider client={new QueryClient({defaultOptions: {queries: {retry: false}}})}>
            <MemoryRouter>
                <RoomPage room={shown} connection="open" onReconnect={() => {
                }} onSay={onSay}/>
            </MemoryRouter>
        </QueryClientProvider>,
    );
    return onSay;
}

beforeEach(() => {
    useChatStore.getState().reset();
    useRoomStore.getState().reset();
    window.localStorage.clear();
});

afterEach(() => vi.unstubAllGlobals());

describe("the game's options", () => {
    const sent = () => {
        const sender = vi.fn((_message: unknown) => true);
        useRoomStore.getState().setSender(sender);
        return () => sender.mock.calls.map(([message]) => (message as { options: GameOptions }).options);
    };
    const region = () => screen.findByRole('region', {name: 'game settings'});
    const resource = async (name: string) => within(await region()).getByRole('button', {name: new RegExp(`^${name} starts at`)});

    it('go out whole, each click on top of the one before', async () => {
        const options = sent();
        renderRoom('host', room());

        fireEvent.click(await within(await region()).findByRole('checkbox', {name: 'Personal Goals'}));
        fireEvent.click(await resource('Fuel'));
        fireEvent.click(await resource('Fuel'));
        fireEvent.click(await resource('Morale'));

        expect(options().at(-1)).toEqual({
            ...DEFAULT_OPTIONS,
            personalGoals: true,
            resources: {fuel: 2, food: 0, morale: 1, population: 0}
        });
        // what he clicked shows before the room comes back
        expect(await resource('Fuel')).toHaveTextContent(/^Fuel10$/);
        expect(await resource('Fuel')).toHaveAccessibleName('Fuel starts at 10 instead of 8');
        expect(await resource('Morale')).toHaveTextContent(/^Morale11$/);
        expect(await resource('Food')).toHaveAccessibleName('Food starts at 8');
    });

    it('move a resource from nothing to 3 more, then from 3 less back to nothing', async () => {
        const options = sent();
        renderRoom('host', room());

        await within(await region()).findByRole('checkbox', {name: 'Personal Goals'});
        for (let click = 0; click < 7; click++) {
            fireEvent.click(await resource('Population'));
        }

        expect(options().map(({resources}) => resources.population)).toEqual([1, 2, 3, -3, -2, -1, 0]);
        expect(await resource('Population')).toHaveTextContent(/^Population12$/);
    });

    it('count the bans of each player on one button, from 1 to 5 and again', async () => {
        const options = sent();
        renderRoom('host', room());
        const bans = (count: number) => screen.getByRole('button', {name: new RegExp(`^Bans per player: ${count}\\.`)});

        const ban = await within(await region()).findByRole('checkbox', {name: 'Player bans'});
        expect(screen.queryByRole('button', {name: /^Bans per player/})).toBeNull();
        fireEvent.click(ban);
        for (const count of [1, 2, 3, 4, 5]) {
            expect(ban).toHaveAccessibleDescription(new RegExp(`everyone secretly bans ${count === 1 ? 'one character' : `${count} characters`}\\.$`));
            fireEvent.click(bans(count));
        }
        fireEvent.click(ban);

        expect(options().map(({bansPerPlayer}) => bansPerPlayer)).toEqual([1, 2, 3, 4, 5, 1, 0]);
        expect(screen.queryByRole('button', {name: /^Bans per player/})).toBeNull();
    });

    it('wait for interrupt cards only when asked to', async () => {
        const options = sent();
        renderRoom('host', room());

        const wait = await within(await region()).findByRole('checkbox', {name: 'Wait for interrupt cards'});
        expect(wait).not.toBeChecked();
        fireEvent.click(wait);
        expect(options()).toEqual([{...DEFAULT_OPTIONS, waitForInterrupts: true}]);
    });

    it('open the character bans, which stay open until they are cleared', async () => {
        const options = sent();
        renderRoom('host', room());
        const opener = await within(await region()).findByRole('button', {name: 'Character bans Nobody is banned'});
        expect(screen.queryByRole('region', {name: 'Character bans'})).toBeNull();

        fireEvent.click(opener);
        fireEvent.click(opener);
        fireEvent.click(screen.getByRole('checkbox', {name: 'Ban Cavil'}));
        expect(opener).toHaveAccessibleName('Character bans Cavil');
        fireEvent.click(screen.getByRole('button', {name: 'Clear the bans'}));

        expect(options().map(({bannedCharacters}) => bannedCharacters)).toEqual([['CAVIL'], []]);
        expect(screen.queryByRole('region', {name: 'Character bans'})).toBeNull();
        expect(opener).toHaveAccessibleName('Character bans Nobody is banned');
    });

    it('ban characters one by one, and all Cylon Leaders with one click', async () => {
        const options = sent();
        renderRoom('host', room({options: {...DEFAULT_OPTIONS, bannedCharacters: ['SAUL_TIGH']}}));

        fireEvent.click(await within(await region()).findByRole('button', {name: 'Ban all Cylon Leaders'}));
        expect(options().at(-1)?.bannedCharacters).toEqual([
            'AARON_DORAL', 'CAPRICA_SIX', 'CAVIL', 'DANNA_BIERS', 'LEOBEN_CONOY', 'SAUL_TIGH', 'SHARON_ATHENA_AGATHON', 'SIMON_ONEIL',
        ]);
        fireEvent.click(within(await region()).getByRole('checkbox', {name: /^Ban .*Tigh/, checked: true}));
        expect(options().at(-1)?.bannedCharacters).not.toContain('SAUL_TIGH');
        fireEvent.click(within(await region()).getByRole('button', {name: 'Unban all Cylon Leaders'}));
        expect(options().at(-1)?.bannedCharacters).toEqual([]);
    });

    const LEADERS: Character[] = ['AARON_DORAL', 'CAPRICA_SIX', 'CAVIL', 'DANNA_BIERS', 'LEOBEN_CONOY', 'SHARON_ATHENA_AGATHON', 'SIMON_ONEIL'];
    const recommend = () => screen.findByRole('button', {name: 'Recommended practice settings'});
    const applied = () => screen.findByRole('button', {name: 'Applied recommended options'});
    const clear = () => screen.findByRole('button', {name: 'Clear all options'});

    it.each([
        ['KOBOL', {fuel: 0, food: 1, morale: 1, population: 2}],
        ['EARTH', {fuel: 1, food: 1, morale: 1, population: 2}],
        ['IONIAN_NEBULA', {fuel: 0, food: 1, morale: 2, population: 2}],
        ['NEW_CAPRICA', {fuel: 0, food: 1, morale: 2, population: 3}],
    ] as const)('are all set to the ones recommended for a practice game with one click: %s', async (objective, resources) => {
        const options = sent();
        const own: GameOptions = {
            bannedCharacters: ['CAVIL', 'SAUL_TIGH'],
            bansPerPlayer: 2,
            resources: {fuel: -3, food: 3, morale: -1, population: 0},
            trulyBlindJump: true,
            cylonHandicap: true,
            balancedMotives: true,
            personalGoals: true,
            finalFive: true,
            waitForInterrupts: true,
            startAsCylon: false,
        };
        renderRoom('host', room({practice: true, objective, options: own}));

        fireEvent.click(await recommend());

        expect(options()).toEqual([{...DEFAULT_OPTIONS, bannedCharacters: LEADERS, resources}]);
        expect(await applied()).toBeDisabled();
    });

    it('are recommended while anything differs from the ones for the objective', async () => {
        sent();
        const kobol: GameOptions = {
            ...DEFAULT_OPTIONS,
            bannedCharacters: LEADERS,
            resources: {fuel: 0, food: 1, morale: 1, population: 2}
        };
        const differ: Partial<Room>[] = [
            {objective: 'EARTH'},
            {options: {...kobol, finalFive: true}},
            {options: {...kobol, waitForInterrupts: true}},
            {options: {...kobol, bansPerPlayer: 1}},
            {options: {...kobol, resources: {...kobol.resources, fuel: 1}}},
            {options: {...kobol, bannedCharacters: [...LEADERS, 'SAUL_TIGH']}},
            {options: {...kobol, bannedCharacters: LEADERS.slice(1)}},
        ];
        renderRoom('host', room({practice: true, options: kobol}));
        expect(await applied()).toBeDisabled();

        for (const changes of differ) {
            cleanup();
            renderRoom('host', room({practice: true, options: kobol, ...changes}));
            expect(await recommend()).toBeEnabled();
        }
    });

    it('are recommended only to the host of a practice game', async () => {
        renderRoom('host', room());
        await screen.findByRole('button', {name: /^Start with/});
        expect(screen.queryByRole('button', {name: 'Recommended practice settings'})).toBeNull();
        cleanup();

        renderRoom('dee', room({practice: true, observers: [{userId: 'dee', name: 'Dualla', playerNumber: null}]}));
        await screen.findByRole('button', {name: 'Leave'});
        expect(screen.queryByRole('button', {name: 'Recommended practice settings'})).toBeNull();
    });

    it.each([true, false])('are all cleared with one click, the recommended ones too, in a practice game: %s', async (practice) => {
        const options = sent();
        const resources = {fuel: 0, food: 1, morale: 1, population: 2};
        renderRoom('host', room({
            practice,
            options: {...DEFAULT_OPTIONS, finalFive: true, bansPerPlayer: 2, bannedCharacters: LEADERS, resources}
        }));
        expect(await screen.findByRole('region', {name: 'Character bans'})).toBeVisible();

        fireEvent.click(await clear());

        expect(options()).toEqual([DEFAULT_OPTIONS]);
        expect(await clear()).toBeDisabled();
        expect(screen.queryByRole('region', {name: 'Character bans'})).toBeNull();
        if (practice) {
            expect(await recommend()).toBeEnabled();
        }
    });

    it('are cleared by the host alone', async () => {
        renderRoom('guest', room({options: {...DEFAULT_OPTIONS, finalFive: true}}));
        await within(await region()).findByRole('checkbox', {name: 'The Final Five'});
        expect(screen.queryByRole('button', {name: 'Clear all options'})).toBeNull();
    });

    it('go back to the room when the server refuses them, and say why', async () => {
        sent();
        renderRoom('host', room());
        fireEvent.click(await within(await region()).findByRole('checkbox', {name: 'The Final Five'}));
        expect(within(await region()).getByRole('checkbox', {name: 'The Final Five'})).toBeChecked();

        act(() => useRoomStore.getState().receive({type: 'refused', message: 'A pilot has to stay unbanned'}));

        expect(within(await region()).getByRole('checkbox', {name: 'The Final Five'})).not.toBeChecked();
        expect(screen.getAllByText('A pilot has to stay unbanned')).toEqual([within(await region()).getByRole('alert')]);
    });

    it('show what the server holds again once the connection drops, as the click may be lost', async () => {
        sent();
        vi.stubGlobal('fetch', vi.fn(async () => new Response(JSON.stringify({
            id: 'host',
            name: 'host',
            settings: {}
        }), {status: 200})));
        const client = new QueryClient({defaultOptions: {queries: {retry: false}}});
        const page = (connection: ConnectionState) => (
            <QueryClientProvider client={client}>
                <MemoryRouter>
                    <RoomPage room={room()} connection={connection} onReconnect={() => {
                    }} onSay={() => true}/>
                </MemoryRouter>
            </QueryClientProvider>
        );
        const {rerender} = render(page('open'));
        fireEvent.click(await within(await region()).findByRole('checkbox', {name: 'Personal Goals'}));
        expect(within(await region()).getByRole('checkbox', {name: 'Personal Goals'})).toBeChecked();

        rerender(page('reconnecting'));
        rerender(page('open'));

        expect(within(await region()).getByRole('checkbox', {name: 'Personal Goals'})).not.toBeChecked();
    });

    it('are the same for the others, who can change nothing', async () => {
        const options = sent();
        renderRoom('guest', room({
            options: {
                ...DEFAULT_OPTIONS,
                finalFive: true,
                bansPerPlayer: 2,
                bannedCharacters: ['CAVIL'],
                resources: {fuel: -2, food: 0, morale: 0, population: 0}
            }
        }));

        const panel = within(await region());
        expect(await panel.findByRole('checkbox', {name: 'The Final Five'})).toBeChecked();
        expect(panel.getByRole('checkbox', {name: 'Personal Goals'})).not.toBeChecked();
        expect(panel.getByRole('checkbox', {name: 'Personal Goals'})).toHaveAccessibleDescription('Add the 8 Personal Goals to the "You Are Not a Cylon" cards.');
        expect(await resource('Fuel')).toHaveTextContent(/^Fuel6$/);
        expect(panel.getByRole('button', {name: /^Bans per player: 2/})).toBeVisible();
        // the bans are open for him, as he can't open them
        const cavil = panel.getByRole('checkbox', {name: 'Ban Cavil'});
        expect(cavil).toBeChecked();
        expect(panel.queryByRole('button', {name: 'Ban all Cylon Leaders'})).toBeNull();
        expect(panel.queryByRole('button', {name: 'Clear the bans'})).toBeNull();
        const controls = [...panel.getAllByRole('checkbox'), ...panel.getAllByRole('radio'), ...panel.getAllByRole('button')];
        controls.forEach((control) => expect(control).toBeDisabled());
        controls.forEach((control) => control.click());
        expect(options()).toEqual([]);
    });

    it('hold up the start while they leave a player without a character', async () => {
        const three = [host, {...host, userId: 'two', playerNumber: 2}, {...host, userId: 'three', playerNumber: 3}];
        renderRoom('host', room({
            players: three,
            optionsProblem: 'The bans leave characters for 2 players, and there are 3'
        }));

        expect(await screen.findByRole('button', {name: 'Start with 3 players'})).toBeDisabled();
        expect(screen.getByText(/The bans leave characters for 2 players/)).toBeInTheDocument();
    });
});

describe('the room', () => {
    it('lets the host pick any of the four objectives', async () => {
        const sender = vi.fn(() => true);
        useRoomStore.getState().setSender(sender);
        renderRoom('host', room());

        const objective = await screen.findByRole('radiogroup', {name: 'Objective'});
        const earth = within(objective).getByRole('radio', {name: 'Earth'});
        expect(within(objective).getAllByRole('radio')).toHaveLength(4);
        expect(within(objective).getByRole('radio', {name: 'Kobol'})).toBeChecked();

        fireEvent.click(earth);
        expect(sender).toHaveBeenCalledWith({type: 'objective', objective: 'EARTH'});
        fireEvent.click(within(objective).getByRole('radio', {name: 'Ionian Nebula'}));
        expect(sender).toHaveBeenCalledWith({type: 'objective', objective: 'IONIAN_NEBULA'});
        fireEvent.click(within(objective).getByRole('radio', {name: 'New Caprica'}));
        expect(sender).toHaveBeenCalledWith({type: 'objective', objective: 'NEW_CAPRICA'});
    });

    it("shows everyone else the four, with the host's pick", async () => {
        renderRoom('dee', room({objective: 'EARTH', observers: [{userId: 'dee', name: 'Dualla', playerNumber: null}]}));

        const objective = within(await screen.findByRole('radiogroup', {name: 'Objective'}));
        expect(objective.getAllByRole('radio')).toHaveLength(4);
        expect(objective.getByRole('radio', {name: 'Earth'})).toBeChecked();
        expect(objective.getByRole('radio', {name: 'Kobol'})).toBeDisabled();
    });

    describe('the game type', () => {
        const panel = () => within(screen.getByRole('region', {name: 'game settings'}));
        const time = (each: string) => panel().getByRole('button', {name: new RegExp(`^Time per player: ${each}\\.`)});

        it('is the host\'s to pick, with the time per player of a live game', async () => {
            const sender = vi.fn(() => true);
            useRoomStore.getState().setSender(sender);
            renderRoom('host', room());

            const live = await panel().findByRole('radio', {name: 'Live'});
            expect(panel().getByRole('radio', {name: 'Play by email'})).toBeChecked();
            // the text of the picked one alone
            expect(panel().getByText(/^No time limit\./)).toBeVisible();
            expect(panel().queryByText(/^Each player has a limited/)).toBeNull();
            expect(panel().queryByRole('button', {name: /^Time per player/})).toBeNull();
            fireEvent.click(live);
            expect(sender).toHaveBeenLastCalledWith({type: 'pace', pace: 'LIVE', minutesPerPlayer: 60});

            // the pick shows before the room comes back
            expect(panel().getByText(/^Each player has a limited/)).toBeVisible();
            expect(time('1 hour')).toBeVisible();
        });

        it('turns over the time per player on one button, each click on top of the one before', async () => {
            const sender = vi.fn((_message: unknown) => true);
            useRoomStore.getState().setSender(sender);
            renderRoom('host', room({pace: 'LIVE', minutesPerPlayer: 30}));

            await screen.findByRole('button', {name: /^Start with/});
            for (const each of ['30 minutes', '1 hour', '2 hours', '3 hours']) {
                expect(time(each)).toHaveTextContent(each);
                fireEvent.click(time(each));
            }
            expect(time('30 minutes')).toBeVisible();
            expect(sender.mock.calls.map(([message]) => message)).toEqual(
                [60, 120, 180, 30].map((minutesPerPlayer) => ({type: 'pace', pace: 'LIVE', minutesPerPlayer})),
            );
        });

        it('goes back to the room when the server refuses it, and says why', async () => {
            useRoomStore.getState().setSender(() => true);
            renderRoom('host', room({pace: 'LIVE'}));
            await screen.findByRole('button', {name: /^Start with/});
            fireEvent.click(time('1 hour'));
            expect(time('2 hours')).toBeVisible();

            act(() => useRoomStore.getState().receive({type: 'refused', message: 'The game has started'}));

            expect(time('1 hour')).toBeVisible();
            expect(screen.getAllByText('The game has started')).toEqual([panel().getByRole('alert')]);
        });

        it("shows everyone else the host's pick and the time per player, disabled", async () => {
            renderRoom('dee', room({
                pace: 'LIVE',
                minutesPerPlayer: 120,
                observers: [{userId: 'dee', name: 'Dualla', playerNumber: null}]
            }));

            expect(panel().getByRole('radio', {name: 'Live'})).toBeChecked();
            expect(time('2 hours')).toBeDisabled();
            for (const name of ['Live', 'Play by email']) {
                expect(panel().getByRole('radio', {name})).toBeDisabled();
            }
        });

        it('is not shown in a practice game, which is always by email', async () => {
            renderRoom('host', room({practice: true}));

            await screen.findByRole('button', {name: /^Start with/});
            expect(panel().queryByRole('heading', {name: 'Game type'})).toBeNull();
            expect(panel().queryByRole('radiogroup', {name: 'Game type'})).toBeNull();
            expect(panel().queryByText(/email/)).toBeNull();
            expect(panel().getByRole('radio', {name: 'Kobol'})).toBeChecked();
        });

        it('starts a live game only once every person seated is here, and says who is away', async () => {
            const players: Participant[] = [host, {userId: 'laura', name: 'Roslin', playerNumber: 2}, {
                userId: 'b1',
                name: 'Steady Bot 1',
                playerNumber: 3,
                bot: 'STEADY'
            }];
            const observers: Participant[] = [{userId: 'dee', name: 'Dualla', playerNumber: null}];
            renderRoom('host', room({pace: 'LIVE', players, observers}));

            expect(await screen.findByRole('button', {name: /^Start with/})).toBeDisabled();
            expect(screen.getByText('A live game starts with everyone here. Away: Roslin')).toBeVisible();

            cleanup();
            renderRoom('host', room({pace: 'LIVE', players, observers, online: ['host', 'laura']}));
            expect(await screen.findByRole('button', {name: /^Start with/})).toBeEnabled();
            expect(screen.queryByText(/Away:/)).toBeNull();

            cleanup();
            renderRoom('host', room({players, observers}));
            expect(await screen.findByRole('button', {name: /^Start with/})).toBeEnabled();
        });
    });

    it("has the game's chat beside the seats, which the players and observers write in and which the table counts as read", async () => {
        useChatStore.setState({
            messages: [{
                id: 7,
                userId: 'host',
                playerNumber: 1,
                text: 'Welcome aboard',
                at: '2026-12-05T12:00:00Z',
                admin: false,
                bot: false,
                understood: false,
                seatChange: null,
                after: null
            }]
        });
        const onSay = renderRoom('dee', room({observers: [{userId: 'dee', name: 'Dualla', playerNumber: null}]}));

        const chat = screen.getByRole('region', {name: 'chat'});
        expect(within(chat).getByText('Welcome aboard')).toBeVisible();
        const field = await within(chat).findByLabelText('message');
        fireEvent.change(field, {target: {value: 'Good hunting'}});
        fireEvent.keyDown(field, {key: 'Enter'});

        expect(onSay).toHaveBeenCalledWith('Good hunting');
        expect(useChatStore.getState().read).toBe(7);
    });

    it('shows what each person seated has in the file, and the rank of who observes', async () => {
        const players: Participant[] = [host, {userId: 'laura', name: 'Roslin', playerNumber: 2}, {
            userId: 'b1', name: 'Steady Bot 1', playerNumber: 3, bot: 'STEADY'
        }];
        renderRoom('dee', room({
            players,
            observers: [{userId: 'dee', name: 'Dualla', playerNumber: null}],
            files: {
                host: {rank: 7, portrait: 'WILLIAM_ADAMA', bio: 'So say we all', achievements: [{achievement: 'FALLING_STARS', tier: 2}]},
                laura: {rank: 0, portrait: null, bio: null, achievements: []},
                dee: {rank: 1, portrait: null, bio: 'Dradis contact', achievements: []},
            },
        }));

        const row = async (name: string) => (await screen.findByRole('link', {name})).closest('li')!;
        expect(await row('Adama')).toHaveTextContent('Commander');
        expect(await row('Adama')).toHaveTextContent('So say we all');
        expect(within(await row('Adama')).getByRole('list', {name: "Adama's achievements"}).children).toHaveLength(1);
        expect(await row('Roslin')).toHaveTextContent(/No rank yet$/);
        expect(within(await row('Roslin')).queryByRole('list')).toBeNull();
        expect(await row('Steady Bot 1')).toHaveTextContent(/^Steady Bot 1$/);
        expect(await row('Dualla')).toHaveTextContent('Ensign');
        expect(await row('Dualla')).not.toHaveTextContent('Dradis contact');
    });

    describe('the personnel file beside a name', () => {
        const laura: Participant = {userId: 'laura', name: 'Roslin', playerNumber: 2};
        const players: Participant[] = [host, laura, {userId: 'b1', name: 'Steady Bot 1', playerNumber: 3, bot: 'STEADY'}];
        const file = () => screen.findByRole('region', {name: 'Personnel file'});

        function renderFiles() {
            renderRoom('dee', room({players}));
            vi.stubGlobal('fetch', vi.fn(async (path: string) => new Response(JSON.stringify(path === '/api/me'
                ? {id: 'dee', name: 'Dualla', settings: {}}
                : {
                    id: path.split('/').at(-1), name: path.endsWith('laura') ? 'Roslin' : 'Adama', createdAt: '2026-11-02T10:00:00Z',
                    ongoing: [], games: [], averagePbemResponseSeconds: null, statistics: sentStatistics({}), achievements: [],
                    customization: {...NOTHING_CHOSEN, bio: 'So say we all'}, unlocks: null,
                }), {status: 200})));
        }

        it('opens on hover, follows the pointer to another name and closes once it leaves both the name and the file', async () => {
            renderFiles();
            fireEvent.pointerEnter(screen.getByRole('link', {name: 'Roslin'}), {pointerType: 'mouse'});
            expect(within(await file()).getByRole('heading', {name: 'Roslin'})).toBeVisible();
            expect(within(await file()).getByText('So say we all')).toBeVisible();

            const adama = screen.getByRole('link', {name: 'Adama'});
            fireEvent.pointerEnter(adama, {pointerType: 'mouse'});
            expect(await screen.findByRole('heading', {name: 'Adama'})).toBeVisible();
            expect(screen.queryByRole('heading', {name: 'Roslin'})).toBeNull();

            fireEvent.pointerLeave(adama, {pointerType: 'mouse'});
            fireEvent.pointerEnter(await file(), {pointerType: 'mouse'});
            await new Promise((done) => setTimeout(done, 250));
            expect(await file()).toBeVisible();
            fireEvent.pointerLeave(await file(), {pointerType: 'mouse'});
            await waitFor(() => expect(screen.queryByRole('region', {name: 'Personnel file'})).toBeNull());
        });

        it('opens on the first tap, whose click leaves the lobby open, and lets the second one follow the link', async () => {
            renderFiles();
            const link = screen.getByRole('link', {name: 'Roslin'});
            // whether the click is left to the link
            const tap = () => {
                for (const type of ['pointerdown', 'pointerup']) {
                    // jsdom has no PointerEvent
                    const event = new MouseEvent(type, {bubbles: true});
                    Object.defineProperty(event, 'pointerType', {value: 'touch'});
                    fireEvent(link, event);
                }
                const click = new MouseEvent('click', {bubbles: true, cancelable: true, detail: 1, clientX: 500, clientY: 500});
                let left = true;
                const read = (event: Event) => (left = !event.defaultPrevented);
                link.addEventListener('click', read, {once: true});
                fireEvent(link, click);
                return left;
            };

            expect(tap()).toBe(false);
            expect(await file()).toBeVisible();
            expect(tap()).toBe(true);
            expect(screen.queryByRole('region', {name: 'Personnel file'})).toBeNull();
        });

        it("leads to the person's page by the name in it, which a tap on the rest of the file only closes", async () => {
            renderFiles();
            fireEvent.pointerEnter(screen.getByRole('link', {name: 'Roslin'}), {pointerType: 'mouse'});
            expect(within(await file()).getByRole('link', {name: 'Roslin'})).toHaveAttribute('href', '/users/laura');

            fireEvent.pointerDown(screen.getByText('So say we all'));
            fireEvent.click(screen.getByText('So say we all'), {detail: 1});
            expect(screen.queryByRole('region', {name: 'Personnel file'})).toBeNull();
        });

        it('is not there for a bot', () => {
            renderFiles();
            fireEvent.pointerEnter(screen.getByRole('link', {name: 'Steady Bot 1'}), {pointerType: 'mouse'});
            expect(vi.mocked(fetch).mock.calls.map(([path]) => path)).not.toContain('/api/users/b1');
        });
    });

    it('offers an observer a seat', async () => {
        const sender = vi.fn(() => true);
        useRoomStore.getState().setSender(sender);
        renderRoom('dee', room({observers: [{userId: 'dee', name: 'Dualla', playerNumber: null}]}));

        fireEvent.click(await within(screen.getByRole('region', {name: 'seats'})).findByRole('button', {name: 'Take a seat'}));
        expect(sender).toHaveBeenCalledWith({type: 'join', as: 'PLAYER'});
    });

    it('has no seat to offer the players', async () => {
        renderRoom('host', room());

        await screen.findByRole('button', {name: 'Start with 1 players'});
        expect(screen.queryByRole('button', {name: 'Take a seat'})).toBeNull();
    });

    it('lets a visitor read the chat, not write in it', async () => {
        renderRoom('gaeta', room());

        await screen.findByRole('button', {name: 'Take a seat'});
        expect(within(screen.getByRole('region', {name: 'chat'})).queryByLabelText('message')).toBeNull();
    });

    it('lets the host seat a bot of a preset in a free seat and remove it, and shows a bot as a bot, never away', async () => {
        const sender = vi.fn(() => true);
        useRoomStore.getState().setSender(sender);
        const bold: Participant = {userId: 'b1', name: 'Bold Bot 1', playerNumber: 3, bot: 'BOLD'};
        renderRoom('host', room({players: [host, bold]}));

        const seats = screen.getByRole('region', {name: 'seats'});
        const third = within(seats).getByText('Bold Bot 1').closest('li')!;
        expect(within(third).getByRole('img', {name: 'bot'})).toBeVisible();
        expect(within(third).queryByRole('img', {name: 'away'})).toBeNull();
        expect(within(third).queryByRole('button', {name: 'Ban'})).toBeNull();
        expect(await screen.findByRole('button', {name: 'Start with 2 players (1 bot)'})).toBeDisabled();

        // one menu, for the first free seat
        fireEvent.change(within(seats).getByLabelText('Add a bot'), {target: {value: 'STEADY'}});
        fireEvent.click(within(third).getByRole('button', {name: 'Remove'}));

        expect(sender).toHaveBeenCalledWith({type: 'addBot', preset: 'STEADY', playerNumber: 2});
        expect(sender).toHaveBeenCalledWith({type: 'removeBot', playerNumber: 3});
    });

    it('offers the bot tools to the host alone, and starts no game of bots alone', async () => {
        const bots: Participant[] = [1, 2, 3].map((seat) => ({
            userId: `b${seat}`,
            name: `Wary Bot ${seat}`,
            playerNumber: seat,
            bot: 'WARY'
        }));
        renderRoom('host', room({players: bots, observers: [{...host, playerNumber: null}]}));

        expect(await screen.findByRole('button', {name: 'Start with 3 players (3 bots)'})).toBeDisabled();
    });

    it('gives a player no bot tools', async () => {
        renderRoom('tigh', room({players: [host, {userId: 'tigh', name: 'Tigh', playerNumber: 2}]}));

        await screen.findByRole('button', {name: 'Leave'});
        expect(screen.queryByLabelText('Add a bot')).toBeNull();
    });

    describe('starting as a Cylon', () => {
        const tigh: Participant = {userId: 'tigh', name: 'Tigh', playerNumber: 2};
        const start = {name: 'Start Cylon'};

        it('is the host\'s to pick in a practice game, whatever he does to the options', async () => {
            const sender = vi.fn((_message: unknown) => true);
            useRoomStore.getState().setSender(sender);
            renderRoom('host', room({practice: true, players: [host, tigh]}));

            await screen.findByRole('button', {name: 'Cancel the game'});
            fireEvent.click(screen.getByRole('button', start));
            expect(screen.getByRole('button', start)).toHaveAttribute('aria-pressed', 'true');
            fireEvent.click(screen.getByRole('button', {name: 'Recommended practice settings'}));
            fireEvent.click(screen.getByRole('button', start));

            expect(sender.mock.calls.map(([message]) => (message as { options: GameOptions }).options.startAsCylon))
                .toEqual([true, true, false]);
        });

        it.each([true, false])('is told to the others, who can\'t pick it: %s', async (startAsCylon) => {
            renderRoom('tigh', room({practice: true, players: [host, tigh], options: {...DEFAULT_OPTIONS, startAsCylon}}));

            await screen.findByRole('button', {name: 'Leave'});
            expect(screen.queryAllByText('Starts as a Cylon')).toHaveLength(startAsCylon ? 1 : 0);
            expect(screen.queryByRole('button', start)).toBeNull();
        });

        it('is nobody\'s in any other game', async () => {
            renderRoom('host', room({players: [host, tigh]}));

            await screen.findByRole('button', {name: 'Start with 2 players'});
            expect(screen.queryByRole('button', start)).toBeNull();
        });
    });

    it('lets the host close the last open seat and open the first closed one, the highest free seats', async () => {
        const sender = vi.fn(() => true);
        useRoomStore.getState().setSender(sender);
        const tigh: Participant = {userId: 'tigh', name: 'Tigh', playerNumber: 7};
        renderRoom('host', room({players: [host, tigh], closedSeats: 2}));

        const seats = screen.getByRole('region', {name: 'seats'});
        await screen.findByRole('button', {name: 'Start with 2 players'});
        const rows = within(seats).getAllByRole('listitem');
        expect(rows.map((row) => row.className)).toEqual(['taken', 'free', 'free', 'free', 'closed', 'closed', 'taken']);
        expect(within(rows[4]).getByText('closed')).toBeVisible();
        // one of each, at the edge between the open seats and the closed ones
        expect(within(seats).getAllByRole('button', {name: /^Close seat/})).toHaveLength(1);
        expect(within(seats).getAllByRole('button', {name: /^Open seat/})).toHaveLength(1);

        fireEvent.click(within(rows[3]).getByRole('button', {name: 'Close seat 4'}));
        fireEvent.click(within(rows[4]).getByRole('button', {name: 'Open seat 5'}));
        fireEvent.change(within(seats).getByLabelText('Add a bot'), {target: {value: 'STEADY'}});

        expect(sender).toHaveBeenCalledWith({type: 'closeSeats', count: 3});
        expect(sender).toHaveBeenCalledWith({type: 'closeSeats', count: 1});
        expect(sender).toHaveBeenCalledWith({type: 'addBot', preset: 'STEADY', playerNumber: 2});
    });

    it('closes no seat past 3 seats, and a full lobby offers neither a bot nor a seat', async () => {
        const players: Participant[] = [host, {userId: 'tigh', name: 'Tigh', playerNumber: 2}, {
            userId: 'b3',
            name: 'Wary Bot 3',
            playerNumber: 3,
            bot: 'WARY'
        }];
        renderRoom('host', room({players, closedSeats: 4}));

        await screen.findByRole('button', {name: 'Start with 3 players (1 bot)'});
        expect(screen.queryByRole('button', {name: /^Close seat/})).toBeNull();
        expect(screen.getByRole('button', {name: 'Open seat 4'})).toBeVisible();
        expect(screen.queryByLabelText('Add a bot')).toBeNull();
        cleanup();

        renderRoom('dee', room({
            players,
            closedSeats: 4,
            observers: [{userId: 'dee', name: 'Dualla', playerNumber: null}]
        }));
        expect(await screen.findByRole('button', {name: 'Take a seat'})).toBeDisabled();
        expect(screen.getAllByText('closed')).toHaveLength(4);
        expect(screen.queryByRole('button', {name: /^(Open|Close) seat/})).toBeNull();
    });

    it('offers no bot once every seat is taken', async () => {
        const bots: Participant[] = [2, 3, 4, 5, 6, 7].map((seat) => ({
            userId: `b${seat}`,
            name: `Wary Bot ${seat}`,
            playerNumber: seat,
            bot: 'WARY'
        }));
        renderRoom('host', room({players: [host, ...bots]}));

        await screen.findByRole('button', {name: 'Start with 7 players (6 bots)'});
        expect(screen.queryByLabelText('Add a bot')).toBeNull();
    });
});
