import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api, ApiError } from './http';
import type { PassModes } from '../input/autoPass';
import type { GameOptions } from '../labels/gameOptions';
import { OPEN_WITHIN, RETRY_AFTER } from '../live/GameSocket';
import { dropPush } from '../notifications/push';
import { withEmptyValues } from '../wire/restore';
import type { Achievement, BotPreset, Character, ObjectiveCard, Pace, ProfileStatistic, Statistics, Team } from '../wire/types';

export interface Me {
  id: string;
  name: string;
  // the address the user logs in with, shown to nobody else; none for the dev login's users
  email: string | null;
  settings: UserSettings;
}

// the user's own settings, in every browser he logs in with: the server keeps them as they are sent
export interface UserSettings {
  // the player in the table's settings; none while missing
  spotify?: boolean;
}

export interface ListedUser {
  id: string;
  name: string;
}

export interface ShownAchievement {
  achievement: Achievement;
  tier: number;
}

/** What a user shows of himself beside his name. */
export interface ShownProfile {
  // the tier of his CHAIN_OF_COMMAND, 0 before his first game
  rank: number;
  portrait: Character | null;
  achievements: ShownAchievement[];
}

/** A user on the users page. */
export interface ListedProfile extends ListedUser, ShownProfile {}

/** What a lobby shows of a person's page. */
export interface FileSummary extends ShownProfile {
  bio: string | null;
}

export interface UserListPage {
  users: ListedProfile[];
  // how many the search finds, on all its pages
  total: number;
  // from 1, the nearest one there is to the one asked for
  page: number;
  pages: number;
  // the one these users were found by, which isn't the asked one while the page before still shows
  search: string;
}

export interface Logins {
  providers: string[];
  devLogin: boolean;
  // the login by a code sent to an email address
  email: boolean;
}

export type GameStatus = 'LOBBY' | 'RUNNING' | 'FINISHED';
export type GameMode = 'STANDARD' | 'SANDBOX';
export type EndReason = 'WON' | 'ABANDONED' | 'CANCELLED';
export type VoteKind = 'VACATE' | 'ABANDON' | 'EXTRA_TIME';
export type LeaveReason = 'LEFT' | 'VOTED_OUT' | 'KICKED' | 'BANNED' | 'REMOVED' | 'TIMED_OUT';

// a game still to play: the play page lists no finished game
export interface GameSummary {
  id: string;
  name: string;
  status: GameStatus;
  mode: GameMode;
  turn: number;
  hostUserId: string;
  hostName: string;
  players: number;
  // a lobby's open seats, the closed ones left out; a running game's, vacant ones too
  seats: number;
  participant: boolean;
  myPlayerNumber: number | null;
  waitingForMe: boolean;
  updatedAt: string;
  openable: boolean;
  // of a lobby or a running standard game, never a closed one
  vacantSeats: number;
  createdAt: string;
  // hosted with "Practice vs bots", or a rematch of one
  practice: boolean;
  // the game type, always PBEM for a practice game and a sandbox
  pace: Pace;
  // its chat has something new since the user, who holds a seat, last had it open; never while he has
  newChat: boolean;
  objective: ObjectiveCard;
  // the one the user's seat plays, none before it picked one, nor without a seat
  character: Character | null;
  // the Trial put the user out of the game: his last character
  eliminated: boolean;
  // whom a running standard game waits for, as its table tells everyone: none while it asks in secret
  waitingFor: AskedSeat | null;
  // how many players the game waits for in the open, 0 while it asks in secret
  waitingForCount: number;
}

export interface AskedSeat {
  playerNumber: number;
  // none for a vacant seat
  userId: string | null;
  name: string | null;
  // none before the seat picked one
  character: Character | null;
}

export interface Games {
  // every lobby, running game and sandbox, the user's own too
  open: GameSummary[];
  // the games he holds a seat of, and his sandboxes: not one he only observes
  mine: GameSummary[];
  running: GameSummary[];
  sandboxes: GameSummary[];
  // the site's last game played to its end, the same for everyone; a user's own are on his page
  lastGame: LastGame | null;
  // who has the play page or a game open, by name, the user himself too
  online: ListedUser[];
}

export interface LastGame {
  id: string;
  name: string;
  objective: ObjectiveCard;
  winnerTeam: Team | null;
  turn: number;
  playerCount: number | null;
  endedAt: string | null;
  seats: LastGameSeat[];
}

// a seat of the last game with its holder at the end
export interface LastGameSeat {
  playerNumber: number;
  // none for a seat left vacant
  userId: string | null;
  name: string | null;
  // none for a game of an older version
  character: Character | null;
  // the Trial put the seat's player out of the game: his last character
  eliminated: boolean;
  won: boolean | null;
  cylon: boolean | null;
}

// A finished game a user played, with how his seat ended.
export interface FinishedGame {
  id: string;
  name: string;
  objective: ObjectiveCard;
  winnerTeam: Team | null;
  turn: number;
  playerCount: number | null;
  endedAt: string | null;
  playerNumber: number;
  // false when he left the seat before the end, to someone else or vacant
  heldToTheEnd: boolean;
  // none where it isn't known: a game of an older version
  character: Character | null;
  eliminated: boolean;
  // the seat's, none where it isn't known
  won: boolean | null;
  cylon: boolean | null;
}

// a running game the user holds a seat of: only what its table shows anyone
export interface OngoingGame {
  id: string;
  name: string;
  objective: ObjectiveCard;
  turn: number;
  playerCount: number | null;
  startedAt: string | null;
  playerNumber: number;
  // none before the seat picked one
  character: Character | null;
  eliminated: boolean;
}

export interface Profile {
  id: string;
  name: string;
  // when he joined the site; the users from before the server stored it have its deploy's time
  createdAt: string;
  // the one moved last first
  ongoing: OngoingGame[];
  // the last ones first
  games: FinishedGame[];
  // over his last ten play-by-email games played to their end; null before the first
  averagePbemResponseSeconds: number | null;
  // what all his finished games add up to
  statistics: Statistics;
  // each of them on the user's own page, only the ones he earned on someone else's
  achievements: Standing[];
  customization: Customization;
  // none on someone else's page
  unlocks: { achievements: Slots; statistics: Slots } | null;
}

/** What a user chose for his page: the achievements and the statistics in the order he shows them. */
export interface Customization {
  portrait: Character | null;
  achievements: Achievement[];
  statistics: ProfileStatistic[];
  // an IANA id
  timeZone: string | null;
  bio: string | null;
}

/** How many a user may show by now. */
export interface Slots {
  open: number;
  // what opens the next one, none once all are open
  nextAt: number | null;
  // what he has of that
  have: number;
}

/** How far a user is with an achievement. */
export interface Standing {
  achievement: Achievement;
  // the last one he earned, 0 before the first
  tier: number;
  at: string | null;
  // toward the next tier, 0 for what a single game earns
  count: number;
}

/** An achievement's tier a finished game earned who held the seat to its end. */
export interface Unlocked {
  playerNumber: number;
  achievement: Achievement;
  tier: number;
}

export interface Participant {
  userId: string;
  name: string;
  playerNumber: number | null;
  // a bot's preset, none for a person
  bot?: BotPreset | null;
}

// a game's room, as its socket sends it from the lobby on
export interface Room {
  id: string;
  name: string;
  status: GameStatus;
  mode: GameMode;
  hostUserId: string;
  // the host's pick in the lobby, which the game starts with
  objective: ObjectiveCard;
  // the host's pick too, with why a game of whoever sits there can't start with them: none when it can or did
  options: GameOptions;
  optionsProblem: string | null;
  // the lobby's seats the host closed, its highest free ones; none once the game started
  closedSeats: number;
  // the host's pick too, always PBEM for a practice game, with what each player of a live game has for the whole of it
  pace: Pace;
  minutesPerPlayer: number;
  practice: boolean;
  players: Participant[];
  observers: Participant[];
  winnerTeam: string | null;
  openable: boolean;
  unavailableReason: string | null;
  seed: number | null;
  endReason: EndReason | null;
  // the game clock's, none before the start; an undo that takes back the ending clears endedAt
  startedAt: string | null;
  endedAt: string | null;
  playerCount: number | null;
  vacantSeats: number[];
  // the vacant seats of a live game with no time left, which only a bot takes
  outOfTime: number[];
  votes: Vote[];
  seatHistory: SeatHolder[];
  // none before the game ended
  achievements: Unlocked[];
  // in the lobby, what shows there of the page of each person in it, by his id; a bot has none
  files: Partial<Record<string, FileSummary>>;
  rematchId: string | null;
  online: string[];
}

// a vote to vacate a seat (its player number), or to abandon the game or for more time (0), with the seated players who
// voted
export interface Vote {
  kind: VoteKind;
  playerNumber: number;
  voters: string[];
  needed: number;
}

export interface SeatHolder {
  playerNumber: number;
  userId: string;
  name: string;
  since: string;
  until: string | null;
  reason: LeaveReason | null;
}

// What a page can't open without asks again as a game's dropped connection does (GameSocket), e.g. while the server
// restarts, before it gives up.
const UNTIL_ANSWERED = { retry: RETRY_AFTER.length, retryDelay: (tries: number) => RETRY_AFTER[tries] };

/** Who is logged in: null is nobody, as only the server's 401 says. Without an answer there is no data. */
export function useMe() {
  return useQuery<Me | null>({
    ...UNTIL_ANSWERED,
    queryKey: ['me'],
    queryFn: async () => {
      try {
        return await api<Me>('GET', '/api/me', undefined, AbortSignal.timeout(OPEN_WITHIN));
      } catch (error) {
        if (error instanceof ApiError && error.status === 401) {
          return null;
        }
        throw error;
      }
    },
  });
}

/** A page of the users whose names have the search in them. The page before shows until it comes. */
export function useUsers(search: string, page: number) {
  return useQuery<UserListPage>({
    queryKey: ['users', search, page],
    queryFn: async () => ({
      ...(await api<Omit<UserListPage, 'search'>>('GET', `/api/users?${new URLSearchParams({ search, page: String(page) })}`)),
      search,
    }),
    placeholderData: keepPreviousData,
  });
}

export function useProfile(id: string) {
  return useQuery<Profile>({
    queryKey: ['profile', id],
    queryFn: async () => {
      const profile = await api<Profile>('GET', `/api/users/${id}`);
      return { ...profile, statistics: withEmptyValues(profile.statistics, 'Statistics') };
    },
  });
}

/** Saves the user's own page, all he chose for it at once. */
export function useCustomize(id: string) {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (chosen: Customization) => api<Customization>('PUT', '/api/me/profile', chosen),
    onSuccess: (customization) => {
      client.setQueryData<Profile>(['profile', id], (profile) => profile && { ...profile, customization });
      return client.invalidateQueries({ queryKey: ['users'] });
    },
  });
}

/** The whole site's. */
export function useStatistics() {
  return useQuery<Statistics>({
    queryKey: ['statistics'],
    queryFn: async () => withEmptyValues(await api<Statistics>('GET', '/api/statistics'), 'Statistics'),
  });
}

export function useLogins() {
  return useQuery<Logins>({
    ...UNTIL_ANSWERED,
    queryKey: ['logins'],
    queryFn: () => api<Logins>('GET', '/api/login/providers', undefined, AbortSignal.timeout(OPEN_WITHIN)),
  });
}

/** The providers that log the user in. */
export function useLinkedLogins() {
  return useQuery<string[]>({ queryKey: ['linkedLogins'], queryFn: () => api<string[]>('GET', '/api/me/logins') });
}

/** Leaves the page for the provider, whose login then logs this user in from now on. */
export function useLinkLogin() {
  return useMutation({
    mutationFn: async (provider: string) => {
      await api<null>('POST', '/api/me/logins');
      window.location.assign(`/oauth2/authorization/${provider}`);
    },
  });
}

// The play page has no socket, so its lists refetch every few seconds, which also tells the server that the user is
// online. A game's tab has one, from its lobby on.
export function useGames() {
  return useQuery<Games>({ queryKey: ['games'], queryFn: () => api<Games>('GET', '/api/games'), refetchInterval: 4000 });
}

export interface LobbyLine {
  id: number;
  // none on an admin line: the site's own, e.g. its welcome after a restart
  userId: string | null;
  name: string;
  text: string;
  at: string;
  admin: boolean;
}

export const LOBBY_CHAT_MAX_LENGTH = 500;
const LOBBY_CHAT = ['lobbyChat'];

// The play page's chat has no socket either: it asks every 10 seconds while the tab shows (TanStack Query stops the
// interval while the tab is hidden, and asks again when it shows).
export function useLobbyChat() {
  return useQuery<LobbyLine[]>({ queryKey: LOBBY_CHAT, queryFn: () => api<LobbyLine[]>('GET', '/api/lobby/chat'), refetchInterval: 10_000, refetchIntervalInBackground: false });
}

// A message shows at once, and the others' since the last ask come with it.
export function useSayInLobby() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (text: string) => api<LobbyLine>('POST', '/api/lobby/chat', { text }),
    onSuccess: (line) => {
      client.setQueryData<LobbyLine[]>(LOBBY_CHAT, (lines = []) => [...lines.filter((one) => one.id !== line.id), line]);
      return client.invalidateQueries({ queryKey: LOBBY_CHAT });
    },
  });
}

export function useDevLogin() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (name: string) => api<Me>('POST', '/api/dev/login', { name }),
    onSuccess: () => client.invalidateQueries(),
  });
}

export function useRequestLoginCode() {
  return useMutation({
    mutationFn: (email: string) => api<null>('POST', '/api/login/email', { email }),
  });
}

export function useEmailLogin() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (login: { email: string; code: string }) => api<Me>('POST', '/api/login/email/verify', login),
    onSuccess: () => client.invalidateQueries(),
  });
}

export function useLogout() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: async () => {
      await dropPush(); // while the server still knows whose app it is
      return api<null>('POST', '/api/logout');
    },
    onSuccess: () => client.invalidateQueries(),
  });
}

export function useUpdateMe() {
  const client = useQueryClient();
  return useMutation({
    scope: { id: 'me' },
    // the PUT replaces the name and every setting: what doesn't change is read anew, as another tab may have saved it
    mutationFn: async (change: { name?: string; settings?: UserSettings }) => {
      const { name, settings } = await api<Me>('GET', '/api/me');
      return api<Me>('PUT', '/api/me', { name: change.name ?? name, settings: { ...settings, ...change.settings } });
    },
    onSuccess: () => client.invalidateQueries({ queryKey: ['me'] }),
  });
}

// the auto-pass toggles each game the user joins from now on starts with: the games he is in keep their own
export const fetchAutoPassDefaults = () => api<PassModes>('GET', '/api/me/auto-pass');

export function useAutoPassDefaults() {
  return useQuery<PassModes>({
    queryKey: ['me', 'auto-pass'],
    queryFn: fetchAutoPassDefaults,
  });
}

export function useUpdateAutoPassDefaults() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (modes: PassModes) => api<PassModes>('PUT', '/api/me/auto-pass', modes),
    onSuccess: (modes) => client.setQueryData(['me', 'auto-pass'], modes),
  });
}

export interface NotificationSettings {
  sound: boolean;
  push: boolean;
  email: boolean;
  // how many installed apps receive the user's pushes
  pushApps: number;
}

// what the server sends by: emails, and pushes to the apps that subscribe with its key (null while it sends none)
export interface NotificationChannels {
  email: boolean;
  pushKey: string | null;
}

export const NOTIFICATIONS = ['me', 'notifications'];

// The table plays the sound by it too: asked again when its tab comes to the front, as another tab may have changed it.
export function useNotificationSettings() {
  return useQuery<NotificationSettings>({
    queryKey: NOTIFICATIONS,
    queryFn: () => api<NotificationSettings>('GET', '/api/me/notifications'),
    refetchOnWindowFocus: true,
  });
}

export function useNotificationChannels() {
  return useQuery<NotificationChannels>({
    queryKey: ['notification-channels'],
    queryFn: () => api<NotificationChannels>('GET', '/api/notifications/channels'),
  });
}

// Shown at once, and taken back if the server refuses. One at a time, each saving all three as they are by then.
export function useUpdateNotificationSettings() {
  const client = useQueryClient();
  return useMutation({
    scope: { id: 'notifications' },
    mutationFn: (_change: Partial<Omit<NotificationSettings, 'pushApps'>>) => {
      const { sound, push, email } = client.getQueryData<NotificationSettings>(NOTIFICATIONS)!;
      return api<NotificationSettings>('PUT', '/api/me/notifications', { sound, push, email });
    },
    onMutate: async (change) => {
      await client.cancelQueries({ queryKey: NOTIFICATIONS });
      const before = client.getQueryData<NotificationSettings>(NOTIFICATIONS);
      client.setQueryData<NotificationSettings>(NOTIFICATIONS, (now) => now && { ...now, ...change });
      return before;
    },
    onError: (_error, _change, before) => client.setQueryData(NOTIFICATIONS, before),
    onSuccess: (saved) => client.setQueryData(NOTIFICATIONS, saved),
  });
}

export function useCreateSandbox() {
  return useMutation({
    mutationFn: (sandbox: { playerCount: number; seed: number | null; name?: string; objective?: ObjectiveCard; options?: GameOptions }) =>
      api<{ id: string }>('POST', '/api/sandbox', sandbox),
  });
}

export function useImportSandbox() {
  return useMutation({
    mutationFn: async ({ file, name }: { file: File; name?: string }) =>
      api<{ id: string }>('POST', name ? `/api/sandbox/import?name=${encodeURIComponent(name)}` : '/api/sandbox/import', await file.text()),
  });
}

// Its user abandons the sandbox and the server deletes it: every tab that has it open is closed out of it, his own too.
export function useDeleteSandbox() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => api<null>('DELETE', `/api/sandbox/${id}`),
    onSuccess: () => client.invalidateQueries({ queryKey: ['games'] }),
  });
}

// The game opens in a tab of its own, whose socket does everything from the lobby on.
export function useHostGame() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (game: { name: string }) => api<Room>('POST', '/api/games', game),
    onSuccess: () => client.invalidateQueries({ queryKey: ['games'] }),
  });
}

// A lobby of the user and three bots: the lobby's page opens on it.
export function usePractice() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (practice: { name: string }) => api<Room>('POST', '/api/practice', practice),
    onSuccess: () => client.invalidateQueries({ queryKey: ['games'] }),
  });
}
