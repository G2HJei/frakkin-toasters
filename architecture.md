# Architecture

## Overview

The `core` module holds the rules and the engine, the `backend` runs one engine per game and stores its journal, and
the `frontend` draws what the backend sends each viewer. Only `core` knows the rules.

```text
+--------------------------------------------------+
| frontend: React in the browser                   |
| the website and the table, no game rules         |
+-----+-------------------------------------^------+
      | REST: logins, users, hosting,       | game, update, log,
      | practice, sandboxes                 | report, room, chat
      | web socket /ws/games/{id}: room     |
      | commands, submit, choose, undo, say |
      v                                     |
+-----+-------------------------------------+------+          +--------------+
| backend: Spring Boot                             |  rows    | Postgres     |
| GameSessions runs one GameEngine per game; the   +--------->| journals,    |
| lobby, seats, votes, chat, logins and bots       |<---------+ games, users |
+-----+-------------------------------------^------+ restore  +--------------+
      | start, restore, submit, choose,     | status, new journal entries,
      | undo, inject                        | each viewer's projection
      v                                     |
+-----+-------------------------------------+------+
| core: plain Java, no libraries but Lombok        |
| GameEngine, events and processors, game ops,     |
| journal, projection/ (what each viewer may see), |
| bot/ (the bots, which read only projections)     |
+--------------------------------------------------+
```

## Engine

`GameEngine` runs a game. A player answers what the game waits for with `submit` (a concrete event) or `choose` (an
option of a `OneOf`), and the engine runs the game forward until a player has to act again. Every event has a
processor that reads the game through `GameView` and changes it only through game ops, and every change is a fact in
the journal, so a game can be restored from its journal alone. Before it stops at an input, the engine answers it
itself where it can: the only legal answer, the cards a player chose ahead for a skill check, or a pass his auto-pass
toggles ask for.

```text
                 backend (GameSessions), tests, fuzzer, arena
                                    |
         submit(player, event)      |      status(player)  Waiting | Finished
         choose(player, option)     |      view()          GameView
         undo, inject, restore      |      journal()
                                    v
+-----------------------------------+--------------------------------------+
|                                GameEngine                                |
|                                                                          |
|  +----------------------------+  accepted  +-------------------------+   |
|  | Input check                +----------->|        Run loop         |   |
|  | player, type, constraints  |            |                         |   |
|  +----------------------------+            | 1 take the top frame:   |   |
|                                            |   an event: prepare it  |   |
|  +----------------------------+    next    |   an input: answer it   |   |
|  | Agenda                     +----------->|   or stop               |   |
|  | stack of pending followups |<-----------+ 2 open scope            |   |
|  +----------------------------+  followup  | 3 run(ops)              |   |
|                                            | 4 win checks, ability   |   |
|  +----------------------------+   create   |   triggers              |   |
|  | Processor registry         |<-----------+ 5 close scope           |   |
|  +----------------------------+            | 6 push the followup     |   |
|                                            |                         |   |
|  +----------------------------+  answers   | stops at an input left  |   |
|  | Automatic answers          +----------->| to a player, or when    |   |
|  | only answers, cards ahead, |            | the game ends           |   |
|  | auto-pass toggles per seat |            +---+-----------------+---+   |
|  +----------------------------+                |                 |       |
|                                                |                 |       |
|  +----------------------------+  scopes,       |                 |       |
|  | Journal                    |  followups,    |                 |       |
|  | scopes, facts, followups,  |  choices,      |                 |       |
|  | choices, input markers     |<---------------+                 |       |
|  +-------------^--------------+  markers                         |       |
|                | append                                          |       |
|  +-------------+--------------+                                  |       |
|  | FactRecorder               |                                  |       |
|  | apply, then append         |                                  |       |
|  +----+-----------------^-----+                                  |       |
|       |                 |                                        |       |
+-------+-----------------+----------------------------------------+-------+
        |                 |                                        |
        | apply           | record(fact)                           | event
        | (FactApplier)   |                                        v
        |    +------------+-------------+  calls   +---------------+-------+
        |    | GameOps                  |<---------+ XxxEventProcessor     |
        |    | PlayerOps, ShipOps, ...  |          | prepare(): view only  |
        |    +--------------------------+          | run(ops): view + ops  |
        v                                          +---------------+-------+
+-------+----------------------------------+                       |
| Game                                     |  reads                |
| players, boards, decks, Cylon ships,     |<----------------------+
| titles, skill check, missions            |  GameView
| +--------------------------------------+ |
| | Turn                                 | |
| | number, step, current, acting player | |
| +--------------------------------------+ |
+------------------------------------------+
```

The input markers are the journal's `EventInjected` (a sandbox setup or an anytime event run ahead), `OnlyAnswerTaken`,
`AutoPassed` and the traces for the log, the undo's `Undone`, the reveal's `WaitRevealed` and the added time's
`TimeAdded`.

## Turn cycle

The turn sequence is ordinary events on the agenda (rule 8.1). The engine knows nothing about steps.

```text
StartGameEvent --> setup followups
                         |
                         v
                  StartTurnEvent <--------------------------+
                         |                                  |
                         v                                  |
                   Receive Skills                           |
                         |                                  |
                         v                                  |
                      Movement                              |
                         |                                  |
                         v                                  |
                       Action                               |
                         |                                  |
                         v                                  |
                       Crisis  <------------+               |
                         |                  |               |
                         v                  |               |
              Activate Cylon Ships (icon) --+               |
                         |   "Fulfiller of Prophecy":       |
                         |   another Crisis Card            |
                         v                                  |
                Prepare for Jump (icon)                     |
                         |                                  |
                         v                                  |
                      Discard                               |
                         |                                  |
                         v                                  |
                    EndTurnEvent ------ next player --------+
                         |
                         | a resource is at 0
                         v
                     Cylons win
```

The other endings don't wait for the end of the turn: the win checks after every event (Galactica destroyed, the
boarding party through) and the jump that reaches the objective's distance.

## Agenda

The followups waiting to run. It is a stack, because followups run depth first: if `all(A, B)` is queued and `A`
queues `C`, then `C` runs before `B`.

The engine reads its status from the top of the agenda: the game is finished, or it waits for a player's decision, a
set of decisions of several players, all secret or all open, or a choice.

## Journal scopes

Here is the scope logic, traced through one example. Event `A` is the first event: it starts the game and queues
`all(B, one(C, D))`, and the player then picks `C`.

1. The journal is a flat list, written in this order:

```text
 #   entry                                       open scope   currentScope()
---  ------------------------------------------  ----------   --------------
 1   ScopeOpened(1, parent=0, A, actor=1)            1         1
 2   FactRecorded(1, GameStarted)                    1         1
 3   FactRecorded(1, f1)                             1         1
 4   ScopeClosed(1, all(B, one(C, D)))               -         0
 5   ScopeOpened(2, parent=1, B, actor=2)            2         2
 6   FactRecorded(2, f2)                             2         2
 7   ScopeClosed(2, NONE)                            -         0
 8   ChoiceMade(1, chooser=1, C)                     -         0     <- between events
 9   ScopeOpened(3, parent=1, C, actor=1)            3         3
10   FactRecorded(3, f3)                             3         3
11   ScopeClosed(3, NONE)                            -         0
```

`A` and `C` are plain events, so their actor is the acting player (1). `B` is a `PlayerEvent` of player 2, so it is
logged under player 2. The chooser is 1 because the options name no player, so it is the current player.

2. Over time, at most one scope is open:

```text
time ------------------------------------------------------------------------>

         +--- scope 1: A ---+     +--- scope 2: B ---+         +--- scope 3: C ---+
ROOT ----+  GameStarted, f1 +-----+  f2              +----+----+  f3              +---- ROOT
         +------------------+     +------------------+    |    +------------------+
          closes with                                     |
          all(B, one(C, D))                         ChoiceMade(1, 1, C)
          no scope open here
```

3. The tree that `parentId` rebuilds:

```text
ROOT (0)
 `-- scope 1  A                         queued all(B, one(C, D))
      |-- GameStarted
      |-- f1
      |-- scope 2  B                    parent = 1
      |    `-- f2
      |-- choice: player 1 picks C      ChoiceMade under 1, the scope that queued the OneOf
      `-- scope 3  C                    parent = 1
           `-- f3
```

## Backend

The `backend` module serves the engine to browsers. Users log in through Google,
Discord or an emailed code, host games and practice games against bots over REST, and from a game's lobby on do
everything over its web socket. Each game runs one `GameEngine`, its journal is stored in Postgres, and every viewer
gets only what he may see: the `projection/` package of `core` builds the game and the log per viewer.

```text
                                         browser
            |                               |                                  ^
            | REST /api                     | web socket /ws/games/{id}        | web socket
            | logins, me, users, games,     | room commands, status, submit,   | game, update, log, report,
            | host, practice, sandbox       | choose, undo, inject, say, ...   | room, chat, autoPass, ...
            v                               v                                  |
+-----------+-----------+   +---------------+----------+       +---------------+----------+
| Controllers           |   | LiveConnection           |<------+ ConnectionPool           |
| Google, Discord,      |   | user, viewer, game,      |       | game -> connections,     |
| email and dev logins  |   | its own send queue       |       | presence                 |
+---+---------------+---+   +----+----------------+----+       +---------------^----------+
    | sandbox,      | host,      | room           | table                      | push in order
    | import        | practice   | commands       | commands                   |
    |               v            v                |                            |
    |    +----------+------------+---------+      |                            |
    |    | Lobby                           |      |                            |
    |    | seats, votes, bots, rematch     |      |                            |
    |    +----------+----------------------+      |                            |
    |               | start, seats changed,       |                            |
    |               | extra time, abandon         |                            |
    v               v                             v                            |
+---+---------------+-----------------------------+----------------------------+----------+
| GameSessions                                                                            |
| lock the game, get the session, check the token, run the engine, store the entries and  |
| the summary in one transaction, queue each viewer's projections, publish GameAdvanced,  |
| unlock                                                                                  |
+------+--------------------------------+-------------------------------+-------^---------+
       | cache-aside                    | JournalCodec (JSON)           |       |
       v                                v                  GameAdvanced v       | botView, submit, choose
+------+--------------+   +-------------+----------------------+   +----+-------+---------+
| GameSession         |   | Postgres                           |   | BotDriver            |
| in memory           |   | journal_entry, game_bundle,        |   | a task per bot seat: |
| GameEngine          |   | participant, seat_holder, vote,    |   | look, think, answer  |
| start / restore     |   | chat_message, app_user,            |   |                      |
|                     |   | push_subscription, ...             |   |                      |
+---------------------+   +------------------------------------+   +----------------------+
```

The same events tell whoever is away:

```text
  GameSessions                                            Presence
       |                                                      |
       | GameAdvanced: who is                                 | Left: a user's last connection
       | asked, who may choose                                | to the game closed
       | his cards ahead                                      |
       v                                                      v
+------+------------------------------------------------------+------+
| Notifier                                                           |
| after a delay: whose seat is it, is he away, was he last seen      |
| before it, and not told yet?  A sweep finds what a restart lost    |
+------+---------------------------------------------+---------------+
       | NotificationMail                            | PushSender (Web Push)
       v                                             v
  SMTP server -> his email              his browser's push service -> the app on his phone
```

## Frontend

The `frontend` module is a React app: the website (login, the lobby with its games, game rooms, settings) and the
table, where a game is played over the web socket. The table shows exactly what the server's projection holds: the board
as our own schematic, the players, the turn, the skill check, the decks and the log. A pending input comes with its
legal answers, which the input panel lists by what they do; many are answered on the board too (a move by clicking a
location, an action by the "Act" button on your location). The browser holds no game rules: the engine judges every
answer.
