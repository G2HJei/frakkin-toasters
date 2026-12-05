import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api, ApiError } from './http';
import type { ObjectiveCard } from '../wire/types';

export interface Me {
  id: string;
  name: string;
  // the address the user logs in with, shown to nobody else; none for the dev login's users
  email: string | null;
  settings: Record<string, unknown>;
}

export interface ListedUser {
  id: string;
  name: string;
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
export type VoteKind = 'VACATE' | 'ABANDON';
export type LeaveReason = 'LEFT' | 'VOTED_OUT' | 'KICKED' | 'BANNED';

export interface GameSummary {
  id: string;
  name: string;
  status: GameStatus;
  mode: GameMode;
  turn: number;
  hostName: string;
  players: number;
  winnerTeam: string | null;
  participant: boolean;
  myPlayerNumber: number | null;
  waitingForMe: boolean;
  updatedAt: string;
  openable: boolean;
  endReason: EndReason | null;
  vacantSeats: number;
}

export interface Games {
  open: GameSummary[];
  mine: GameSummary[];
  running: GameSummary[];
}

export interface Participant {
  userId: string;
  name: string;
  playerNumber: number | null;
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
  votes: Vote[];
  seatHistory: SeatHolder[];
  rematchId: string | null;
  online: string[];
}

// a vote to vacate a seat (its player number), or to abandon the game (0), with the seated players who voted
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

export function useMe() {
  return useQuery<Me | null>({
    queryKey: ['me'],
    queryFn: async () => {
      try {
        return await api<Me>('GET', '/api/me');
      } catch (error) {
        if (error instanceof ApiError && error.status === 401) {
          return null;
        }
        throw error;
      }
    },
  });
}

export function useUsers() {
  return useQuery<ListedUser[]>({ queryKey: ['users'], queryFn: () => api<ListedUser[]>('GET', '/api/users') });
}

export function useLogins() {
  return useQuery<Logins>({ queryKey: ['logins'], queryFn: () => api<Logins>('GET', '/api/login/providers') });
}

// The play page has no socket, so its lists refetch every few seconds. A game's tab has one, from its lobby on.
export function useGames() {
  return useQuery<Games>({ queryKey: ['games'], queryFn: () => api<Games>('GET', '/api/games'), refetchInterval: 4000 });
}

export interface LobbyLine {
  id: number;
  userId: string;
  name: string;
  text: string;
  at: string;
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
    mutationFn: () => api<null>('POST', '/api/logout'),
    onSuccess: () => client.invalidateQueries(),
  });
}

export function useUpdateMe() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: (update: { name: string; settings: Record<string, unknown> }) => api<Me>('PUT', '/api/me', update),
    onSuccess: () => client.invalidateQueries({ queryKey: ['me'] }),
  });
}

export function useCreateSandbox() {
  return useMutation({
    mutationFn: (sandbox: { playerCount: number; seed: number | null; name?: string; objective?: ObjectiveCard }) =>
      api<{ id: string }>('POST', '/api/sandbox', sandbox),
  });
}

export function useImportSandbox() {
  return useMutation({
    mutationFn: (file: string) => api<{ id: string }>('POST', '/api/sandbox/import', file),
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
