# Frontend

`frontend/` is React 19 + TypeScript (strict) + Vite, built by Gradle through node-gradle (its own Node 24, `npm ci`):
`./gradlew build` type checks, lints, builds and tests it, and `bootJar` packs `frontend/dist` under `static/`, with
`AppRoutesController` forwarding the app's routes to `index.html`. The images and rulebooks aren't in it: the pages load
them from GitHub Pages ([assets.md](assets.md)). React Router, TanStack Query for REST (the play page's lists, hosting a
game, the user), Zustand for the game and its room; a game's tab does everything over its socket from the lobby on. The
table is in [frontend-table.md](frontend-table.md).

- **The browser holds no game rules**: a picker only narrows to plausible answers, the engine judges them. What a viewer
  may know is the projections' job ([projections.md](projections.md)): a page shows what it got, and its words and marks
  tell nothing more.
- **How a page looks is in the code alone** (the components and `styles.css`). These two files hold decisions, behavior
  and hidden information, so a change of looks changes nothing here.
- `StaticResources` serves the build: `assets/` (Vite's hashed names) cached for a year as immutable, the rest
  (`index.html`, `public/`) `no-cache` with an ETag of the content, since a file's modification time is the jar's (fixed
  in a reproducible image). Tomcat gzips the scripts, styles and JSON answers (`server.compression`, `CompressionTest`).
- The build stamps its id into `index.html` (`<meta name="frakkin-build">`, `vite.config.ts`: a hash of the names of the
  files it made, each named by its content, so the same sources stamp the same id), which the page (`live/build.ts`) and
  the backend (`FrontendBuild`) read. The dev server stamps none.

## Commands

`npm run dev` (Vite on 5173, proxying `/api`, `/ws`, `/oauth2` to 8080; the `dev` profile allows its origin), `npm test`
(Vitest), `npm run lint` (ESLint, `eslint.config.js`, some rules by the types; a warning fails it too;
`npm run lint -- --fix` fixes what it can), `npm run gen`, `npm run e2e` (Playwright, against the running app with the
`dev` profile, `E2E_BASE_URL` to point elsewhere). `tsc` and ESLint check the e2e specs too.

## Wire schema

`./gradlew :backend:exportSchema` writes `frontend/src/wire/schema.json` (`backend/wire/WireSchema`), and `npm run gen`
turns it into `src/wire/types.ts`. `WireSchemaTest` fails when the checked-in schema is stale, and `tsc` when the UI
uses a field that went away. `GET /api/schema` serves the same JSON. A fact of the game the UI needs comes from the
schema, never copied by hand. It holds:

- every record with its components and type references, unions, enums, the socket messages;
- the `location` of a location's action, the `quorumCard` or `mutinyCard` a card's event plays, the `source` of an event
  (`@Source`) and the `sources` of an enum's constants (`GrantedBy`);
- of the components: the `colors` of `SkillCardType`, the `characters` and the `miracles` (`isMiracle`) of
  `CharacterAbility`, the `types` and `skillSets` of `Character`, the `jumpIcons` of `CrisisCard` (`printsJumpIcon`) and
  the `distances` of `MissionCard` (the ones that count as distance once passed, `missionDistance`);
- of the rules: the `attackTable` (`AttackTable` in `core`, read from the attack results' thresholds), the
  `linesOfSuccession` of the titles (the `DetermineNext*EventProcessor`s' `LINE_OF_SUCCESSION`, highest first) and the
  `autoPass` catalog (`PassToggles` in `core`: the cards, abilities and Quorum Cards a toggle skips, `cardsIntoCheck`,
  the `modes` of the toggles that don't take "Ask" and "Pass", each one's narrower toggles, and the `recommended` modes,
  `PassModes.RECOMMENDED`);
- of the `Achievement`s: the `tiers` (the count each needs, a single 1 for what one game earns);
- of the lobby's options: the `startingResources` (with the `redZone` of each dial), `mostBansPerPlayer` and `practiceOptions` (`PracticeOptions`, by the
  objective);
- the `talk`: the lines the bots say and read back in the chat (`LineText` in `core`, an exception to "all wording is in
  `labels/`"), with the names they take and a sample of each, which `lines.test.ts` holds the chat's helper to;
- a `role` for each int by its name (`ComponentRole` in `core`): `player`, `ship`, `scope` or `count`.

The server leaves out a component at the empty value of its type (`ValueCodec`), and `GameSocket` puts each back from
the schema before anything reads a message (`wire/restore.ts`, `withEmptyValues`: null, false, 0 of a primitive, `[]`,
`{}`; a null list comes as `null`), in the components' order, so the page sees what `types.ts` says. That includes a
deck's cards (`cards`, `card`): a Skill Card, the only record with a `type`, gets its 0 value back ("Bait"), any other
record is a civilian ship.

## Source layout

- `src/api/`: `http.ts` sends the `XSRF-TOKEN` cookie as `X-XSRF-TOKEN`, `queries.ts` the hooks. `devTab.ts`: a tab's
  own dev user (sessionStorage, set by `?as=<name>`, the login page's "This tab only" or the user menu's "Another user
  in this tab"), sent as `X-Dev-User` and the socket's `?devUser=`; its "Log out" forgets it, leaving the browser's
  session alone.
- `src/wire/`: the [schema](#wire-schema), its types and `restore.ts`.
- `src/live/`: the game's socket and its stores, see [The live connection](#the-live-connection).
- `src/labels/`: all wording, see [Labels](#labels).
- `src/input/`: the input panel, see [Answers](#answers).
- `src/table/`: the table ([frontend-table.md](frontend-table.md)). `src/art/`: the images
  ([Art](frontend-table.md#art)).
- `src/pages/`: the website, see [Website](#website). `src/statistics/`: the statistics of its pages. `src/notifications/`: see [Notifications](#notifications).
- `src/sandbox/`: the sandbox's tools, for its user alone: undo, export, restart with the seed, the objective and the
  options, "Let the bot answer" (`botAnswer.ts`), "Abandon and delete" (`DELETE /api/sandbox/{id}`: the server closes
  the tab with `4010`), the inspector, and setup by injecting a `SandboxEvent` that `SetupForm` builds from the schema
  (exactly the codec's JSON). A finished game takes no command, so once it has an `outcome` there is no undo and no
  setup.

## The live connection

`TablePage` opens one `GameSocket` per game tab (`useGameSocket`) above the lobby and the table, so the start keeps it.
The server keeps two connections per user: only the two game tabs opened last are connected.

- **Closed by the server** (`GameSocket.ts`): after `4001` (the seat changed, or the game started) it reconnects at
  once. `4002` means that the server serves another build than the one the handshake named, e.g. after a redeploy: the
  page reloads, once per tab and build (`mayReloadFrom`, in sessionStorage), and should the reload bring the same build
  again (a cache in between), it plays on without naming it. After `4003` to `4007` and `4010` the user is out of the game (`left`,
  `removed`, `banned`, `canceled`, `deleted`, `abandoned`), and the page gives way to one that says why. `4008` leaves it `replaced`
  (the user opened games in two other tabs) and `4009` `idle` (30 minutes without the user, whom each ping tells of:
  `active`).
- **Any other drop**, 50 s without a word (it pings every 20 s) and a try that doesn't open within 10 s leave it
  `reconnecting`: it tries 3 times, after 1, 3 and 6 s (`RETRY_AFTER`, counted anew once one opens), then it is
  `disconnected`. A connection that `isDown` (`disconnected`, `replaced`, `idle`) stops the page with a modal
  (`pages/ConnectionLost.tsx`, which Escape doesn't close) that offers "Reconnect".
- **A page without a socket** asks the server who is logged in as it opens (`useMe`), and tries as often as the socket does
  (`UNTIL_ANSWERED`), then shows the same modal (`ServerLost`): only a 401 means that nobody is logged in
  (`me.data === null`; `undefined` is no answer yet).
- **A new build without a socket** (`newBuild.ts`'s `useReloadOnNewBuild`, in `Site`, and in `TablePage` once
  `disconnected`): the page reads the stamp of `/index.html` as it opens (a browser that restores a tab may take it from
  its cache unasked), when the user comes back to the tab and every 30 s while the tab is visible, and reloads for
  another build, by `mayReloadFrom` too. It waits while a mutation is under way and while a part of the page holds it:
  **a new form calls `useHoldReload(unsaved)`** while it has something unsaved.
- `gameStore` holds the game, its token, the log, the last rejection and the `intent` ([Answers](#answers)). A trace of
  the host's tools comes as an update whose game is the one the table has, so the store keeps that game, its `version`
  and what the asked player picked so far (`onlyTraces`).
- `chatStore` holds the chat from the lobby on: each message once, by id (a `chatLog`'s line in place of the one it had:
  the start gives the lobby's lines the seats their writers play), the writers' names by user id (a line has only the
  id, and keeps its name after its writer left), and the viewer's place in it: `seen`, the last message before the "new"
  mark (from the first `chatLog`'s `lastSeen`; later connections leave it alone), and `read`, the last one that was on
  his screen. A bot's line is never new (`isNewTo`).
- `roomStore` holds the room and the last `refused` command; `act` sends the room's commands, whose answer is the room
  everyone gets. The host's options go out whole with each click, and the page shows a click before the room comes back
  with it.
- `clockStore` runs a live game's clock down between two `clock` messages. `paying` says whose time runs, as the server
  takes it (`SeatClock`, [backend.md](backend.md)) and as the viewer may know it: the asked player's in public,
  everyone's who hasn't picked yet where several pick at once (`picks`), in a secret wait all the others' and the
  viewer's own only when he is asked (`isSecretEvent`).

## Labels

`src/labels/` holds all wording, in plain sentences; only names, never a card's printed text. An answer is an order to
the player it names ("Choose the top option of Riots").

- `overrides.ts` has the names a humanized constant gets wrong (an alternate sheet is named like its character, nowhere
  "alternate"). An event named after its ability goes by the ability's name (`typeLabel`: "Don't Trust Anyone").
- `templates.ts` has a sentence per event and fact, and the words of an answer on a button, of an event a player picked
  in a choice, of an event whose fields are hidden and over a choice among cards. Its language is described at its top.
  A card, a location, a title or a type of Skill Cards that the words mention is always a constant (`{Location:BRIG}`),
  so the table can show it.
- `describe.ts` fills them in by the schema's types, from a context of the table's names (or the log's, as of its line),
  into `Part`s that `art/Words.tsx` shows. A ship is its type, never its id, which means nothing on the table
  (`shipPart`); a player is his character (`playerPart`); a title is named by itself, never by its holder (`titlePart`).
- What the die roll under way comes to (`{$result}`, `{$outcome}`) is worded by the steps it reaches
  (`rollOutcomeParts`), nothing where they are unknown; `rollParts` says what a roll is for.
- `facts.ts` words a scope's facts, bookkeeping left out.
- `pause.ts` words what the game waits for: who, and a line from the decision and the input's `topic`, the same for the
  player asked and whoever waits for him. **It tells a waiting player nothing the choice hides**: only the chooser sees
  a choice's options, which may tell what he holds, so the others read its topic, or what it asks where the topic
  doesn't say (`CHOICES`), led by the abilities and the Quorum Cards in play it offers (`WaitingFor.offers`). A secret
  input says only that someone may play a card, and what for (or that the players ban), by its topic (`SECRET_TOPICS`, `SECRET_WINDOWS`).
- `places.ts`: `withPlaces`, which `fillTemplate` asks for the place the rules put in another's stead, as the events
  name none: "Detention" and the "Medical Center" for a target on New Caprica, and for the "Resurrection Ship" the
  "Medical Center" while Galactica is away, or "Hub Destroyed". It asks the context where the player stands
  (`locationOf`, `resurrectionLocation`): the table answers with the game as it is, the log as it was at the line.
- `newCaprica.ts` words the Admiral's order's detail. The context's `objective` makes `EndGameEvent` "The game ends"
  there, where no final jump ends it.
- `results.ts` words the results, `statistics.ts` a player's counts there and over his games, `rules.ts` the [reference](frontend-table.md#reference), `gameOptions.ts` the options,
  `achievements.ts` the achievements, `connection.ts` a connection that is down, `tips.ts` the tips shown while the game waits for someone else.

## Answers

`input/answers.ts` turns the pending input into `Move`s: one per concrete answer, shape (an example and a `Pick`) or
option of a choice, and an option that asks a decision first into one per answer of that decision. An answer is always
sent as the engine listed it.

- **Narrowing**: `targetsOf(move)` lists what a move names (its kind, the location of a location action, locations,
  ships, other players, held cards, nested records too) and the pieces it is about (`input/pieces.ts`). A list's cards
  are picks and no targets, but for the one card an interrupt window's answer plays: a click on it in the hand asks
  whether it is played or discarded for "Hotshot". Of the other lists, `LISTS` names those whose elements are targets.
  `narrow` keeps the moves that name every pick of the `selection` store (`input/selection.ts`, cleared by each game
  message), which the panel, the board and the mats share ([Board answers](frontend-table.md#board-answers)).
- **Sending**: `plan` says what to send: an answer is submitted, an option chosen, and an option with an answer of its
  decision is chosen with the answer as the `intent`. `TablePage` submits the intent on the next game only when
  `intentDue` (a later game, the same player, a decision whose answers `cover` it).
- **The intent guard** (`gameStore`'s `answeredByTheServer`): the server answers a decision itself, its only answer or
  the pass of the player's toggles, and an option that asks a decision runs nothing before it. So a scope of the
  intent's player that comes before the intent went out drops it: it must not answer a later decision that takes the
  same event.
- **Waiting**: any move sent keeps the panel `aria-busy` until its game or its rejection (`awaiting`): the answers it
  shows meanwhile are the last game's, and the e2e waits on it.
- **Several at once**: a game that only brings another player's pick asks the viewer the same (`asksTheSame`), so he
  keeps what he picked so far.
- **The picker follows from what the answers differ in** (`AnswerPanel`). Answers are grouped by kind (`groupMoves`) and
  worded by what varies in the group (`moveLabels.ts`); a choice's options stay in the engine's order. The Pass comes
  last (a `NoOpEvent`, or an answer that names none of what its group's others do), and is disabled while a picker holds
  a pick (`PassHold`).
  - Only a Skill Card of the hand: a tile per copy, as the engine lists a card once (`input/handCards.ts`).
  - Only cards, each answer naming one of its own (`choiceCards`): those cards, and the ones drawn that can't be picked
    with the reason (`cardsLeft`: "Abuse Power").
  - A draw: a count per color. What every answer draws is picked from the start, a color left no room is disabled, one
    no answer has isn't shown.
  - A shape: a picker (`PickWidget`) with the decision's constraints.
  - Cards put back on a deck (`input/placements.ts`, `PlaceWidget`; the ordered picks in `PLACE_SHAPES`): each on top or
    at the bottom. A choice sends the option whose `top` and `bottom` are the places' cards in order, looked for among
    all the options: `withoutAlike` compares lists as multisets, which would merge two orders.
  - A product of what they differ in (`input/parts.ts`: the "Engine Room"'s two cards, "Make a Deal"'s target,
    destination and drawer): picked part by part, a value open while an answer still fits, and the answer the parts name
    in full is sent. Not where the answers have words of their own (`OPTION_TEMPLATES`: "Primacy"). A part of several
    ships, locations or damage tokens is picked so in any case (`picksByPart`: "Communications"), as the board picks them
    one at a time.
  - Anything else: a row each, with the images of what it names or does (`input/answerArt.ts`).
- **A picker's cards are read where they are picked** (`input/CardRow.tsx`), in the panel as beside a click on the board,
  in one of three views. A button goes over them for every picker at once, and the browser remembers the one picked
  (`input/cardView.tsx`); until then the mobile layout has the carousel and the others the stack:
  - the carousel, one row that scrolls sideways and brings in a card picked out of its sight, e.g. in the hand;
  - small tiles with a preview;
  - the stack (`input/CardStack.tsx`), where the cards lie on one another like a mat's, in piles. In each the card under
    the mouse is in full, else the one used or picked last, else its last one: always one, so that the buttons under it
    stay where they are. What tells a card's state shows while it is covered. A tap on a covered card only opens it, and
    the next one picks it, as does the button under it.
- **Answers that each name a card of their own and something else** (`wordedCards`) are such cards too, with the whole
  answer on each, and a row each in place of the tiles. Images without a text to read, damage tokens, are tiles in every
  view.
- **Ships that read the same are interchangeable**: such answers show once, the first (`withoutAlike`), and two of one
  type are told apart by where they are, then by pilot and damage. A civilian ship in space is never alike: it is its
  number in its area's pile, with its cargo when the deciding player looked at it (`input/shipsApart.ts`).
- **At any time**: `AnytimePanel` shows the game's `anytime` answers (`anytimeMoves`, e.g. the Motive Cards whose
  requirement is met) while a player the viewer acts for has one.
- **Auto-pass** (`input/autoPass.ts`): the toggles are the server's, and the engine passes for them
  ([Engine](engine.md#engine), `AutoPass`), whether the tab is open or not; nothing here judges what passes.
  - `AutoPassDialog` has a toggle per interrupt card (`INTERRUPT_CARDS`) and per card played before a skill check
    (`BEFORE_CHECK_CARDS`), only while the viewer answers for a human, an Infiltrating Cylon Leader included, as
    revealed Cylons play no Skill Card's ability; per ability of his characters that is offered when something happens
    (`skippableAbilities`), where the abilities apply (`PlayerView.hasAbility`: not a revealed Cylon's, a Cylon Leader's
    always); and per Quorum Card in play that asks his players (`skippableQuorumCards`).
  - The "Tiebreak policy" (`TIEBREAK_POLICY`, its `modes` from the catalog) passes none of the cards. A revealed Cylon
    has it too, for the ties of his turn, and so has a game without the option "Wait for interrupt cards", for the ties
    between copies of a card played before a skill check.
  - A card or an ability of the roll windows has narrower toggles (`contextsOf`), keyed `<toggle>|<context>`: per
    `RollKind`, per roll with toggles of its own (`PassToggles.OWN_ROLLS`), after an attack that missed (`MISSED`) and
    on any other roll (`OTHER_ROLL`).
  - "Don't play cards into this skill check" (`SkipCheckCards`) is the "Pass once" of `CARDS_INTO_CHECK`, for any
    player, as a revealed Cylon puts a card in too. It is offered from the start of a check until the viewer's players
    put their cards in, while others are asked. Only this checkbox sets it, and the engine drops it unused when the
    check ends.
  - The store (`useAutoPass`) holds what the server sent (`autoPass {modes}`); a change shows at once and goes out whole
    over the socket. A pass of the server logs as the player's own answer, so the table shows nothing of it.
  - "Auto-pass in the future" beside the input's own Pass (`FuturePass`) sets `togglesToPass`: of each offer in the
    input's `passToggles` (the engine's, the most specific first) none of whose toggles passes yet the first, never
    `CARDS_INTO_CHECK`, nor `OTHER_ROLL`, too many rolls for one Pass to set. The Pass is sent first, then the toggles
    (`usePassSender`), as the server passes at once for a change that passes the input.
  - The settings' defaults (`GET`/`PUT /api/me/auto-pass`) are what the games joined later start with; `RECOMMENDED` is
    the catalog's.
- **Cards ahead** (`input/CardsAhead.tsx`): while the game has `cardsAhead` (the viewer's player waits for others to put
  their cards into the skill check, [Projections](projections.md)) he can pick his with the picker of his turn. The pick
  goes out as `cardsAhead {event}`, no event takes it back. The server holds the cards, and drops them at his turn, at
  the check's end and by "Don't play cards into this skill check", so the picker follows the game.

## Website

Every page but the table is in `SiteFrame` (`src/pages/Site.tsx`), and every page names the browser's tab
(`usePageTitle`). Only the external links and the rulebook's PDF (`RuleLink`) open a new tab, with `rel="noreferrer"`. A
modal with something to hover (the decks, the results, the settings, the auto-pass toggles: `table/TableDialog`) is a
backdrop in the page, not in the top layer (`showModal`, a native popover), so the hover popovers lie over it.

- **Anyone**: `HomePage` (its sections are in `src/home/`; it asks nothing of a third party until the trailer is
  played, so its fonts come with the build, from `@fontsource`), `AboutPage` (`#terms`, `#privacy`, `#credits`;
  registering confirms that the user owns the game), `RoadmapPage` (`WAYPOINTS`: the plans after Kobol, the built ones
  `reached`), `LoginPage` (a provider, or the email and the code mailed to it; `?error=unverified-email` says why a
  provider's login came back).
- **Logged in** (a 401 goes to the login page, a server that doesn't answer never does:
  [The live connection](#the-live-connection)):
  - `PlayPage` (`/play`): my games (the ones I hold a seat of and my sandboxes, not one I only observe), the site's last
    game played to its end, once there is one, and all games
    (open lobbies and active sandboxes, each only while there are any, and running games). A running game says whom it waits for, but nobody while it asks in
    secret (`GameSummary.waitingFor`), as its table doesn't. The practice games among all games show only while no other
    game is open or running, until the user sets it.
  - "Host a game" and "Practice vs bots" (`POST /api/practice`: a lobby of the user and three bots) ask for a name of 8
    characters at least, which only the dialog asks (`GameNameDialog`); the server takes any. A user still named "Pilot
    …" (`SecurityConfiguration.defaultName`) is asked to change it (`NameTip`).
  - Opening a game that isn't over makes a visitor its observer, a lobby until he takes a seat: the tab joins over its
    socket once the room comes, unless the user is in the game (`useJoinOnOpen`; a link's `?join=player` joins a seat).
    Someone else's sandbox is watched without joining, every card visible as to its user. A finished game anyone
    watches.
  - `RoomPage`: the lobby, on the game's socket. The game type, the objective and the options (`GameSettings`) are the
    host's to pick, everyone else sees them disabled; a practice game is always by email, and there "Start Cylon" at
    the host's seat has him start as a Cylon, which the others are told there, and "Clear all options" and the recommended ones leave as it is. The host seats bots
    (`table/session/BotMenu`), removes or bans users, closes seats (the highest free ones, 3 stay at least) and starts:
    never with bots alone, nor a live game while a seated player is away. Everyone seated there shows with his
    portrait, his rank, his bio and the achievements he picked for his page (`Room.files`), an observer with his portrait
    and his rank, and the chat shows the writer's portrait. A person's name or portrait opens his personnel file in a popover
    (`profile/useFilePopover`), so nobody leaves the lobby for it: on a touch screen the first tap opens it and the
    second one follows the link to his page, as does his name in the file, which can cover the link. Its chat is the table's and goes on there: what the viewer read in the lobby stays
    read.
  - `LobbyChat` (everyone's, polled every 10 s while the tab shows) with who is online, `UsersPage` (its address
    names the page and the search, which the server does as he types), `PlayerPage` (a
    user's games and results, and his statistics and his achievements each in a tab, which the address names; a running game tells nothing its table hides), `StatisticsPage` (the site's), `SettingsPage` (the name, the
    providers that log him in and those to link at `#logins` (`LinkedLogins`), the
    [notifications](#notifications) at `#notifications`, which a mail links to, the auto-pass defaults),
    `NewSandboxPage` (players, objective, seed, options, or an exported journal to import).
  - The achievements (`src/achievements/`, worded in `labels/achievements.ts`): on his own page a user sees every one, how
    far he is with what counts, and whether earlier games wait for the next one he finishes to be awarded; on someone
    else's only the unlocked ones, without the progress.
  - What a user chose for his page (`src/profile/`, worded in `labels/profile.ts`): `PersonnelFile` shows it on his page, and
    on his own also what is still empty and what opens the next slot, which nobody else sees. `CustomizePanel` changes a
    draft the file shows at once, saved as a whole. A `ProfileStatistic` reads as the same figure of the statistics, over
    all his games, and says how many times the site's average it is (`Fact.times`), over as much as what the figure is
    counted over (`Figure.source`). The time zone reads as his time now and how far it is from the viewer's.
  - The statistics of both pages (`src/statistics/`): the server sends them per objective, the practice games apart, and
    `summarize` adds up the ones chosen. The words and figures are `labels/statistics.ts`'s, which leaves out what was
    never counted: a figure, a location, a character, an objective to choose, a whole part of the play. "Per game" divides
    what a person did by the games he played in (`playedIn`, on the site a game once for each of its players, and the words
    say so), what a table shares by its games, what only one objective has by that objective's games, a Cylon's hidden
    turns by his reveals, and tells of how many games something is true as their percentage. What only the site counts
    shows on its page alone. The DRADIS compares each part of a game with the site's average of the same choice, and on
    the site's page each objective with the average of all of them. A person's charts mark the same average
    (`Shown.average`, `usual`): a count's over as many games as his, and a part's, e.g. the games won with a character, as
    the same share of his whole. There is no mark where the site has nothing to compare with, nor on the site's own page.

## Notifications

The settings are the user's, on the server (`useNotificationSettings`, one cache for the settings page and the table's
sound): the sound is the open tab's ([Catching up](frontend-table.md#catching-up)), the emails and the pushes the
server's ([backend.md](backend.md), `notify/`). Only the settings page edits them (`NotificationSwitches` in
`src/notifications/`), saved at once; `useNotificationChannels` says what the server sends by, and a channel it lacks
isn't offered.

- **Pushes come to the app installed on a phone or tablet only**: never to a computer, not even with the site installed
  there, nor to a browser's tab. The server can't tell them apart, so the page decides (`place()` in `install.ts`:
  `display-mode: standalone`, or iOS's `navigator.standalone`, on a device that `zoomDevice` (`src/device.ts`) calls
  neither a PC nor a Mac).
  - In the app: switching them on asks for the permission on the tap, registers `public/sw.js`, subscribes with the
    server's key and tells the server (`push.ts`, `subscribe`); switching them off only stops them, the app stays
    subscribed. A refusal says where the phone allows them again; on for another device, a note says that this one
    doesn't receive them yet, with "Receive here".
  - In a phone's browser: the steps to the app. "Install" opens the browser's own dialog, `navigator.install()` or the
    `beforeinstallprompt` event that `main.tsx` waits for before React starts (good for one prompt); without either, the
    way through the browser's menus (`labels/install.ts`). `appinstalled` or `getInstalledRelatedApps()` ticks it off.
    The play page's "Install the mobile app" (`InstallButton`) does the same, points a computer to the phone, and is
    gone in the app and in a phone's browser that knows the app is there.
  - On a computer: a pointer to the phone. Outside the app the switch shows too once an app receives them (`pushApps`),
    with a note that another device gets them and not this one.
  - `syncPush` (`App`, once logged in): the app posts its subscription again, anew when the browser lost it or the
    server's key changed; a tab of Chrome on Android, which shares it, drops an uninstalled app's. `dropPush` takes it
    back before the logout.
- The app is `public/manifest.webmanifest` (it opens at `/play`; itself among its `related_applications`, for
  `getInstalledRelatedApps`) and `public/sw.js`, which shows a push (`{title, body, url, tag}`) and opens its game on a
  tap. No fetch handler: nothing works offline. The server names the manifest's type (`server.mime-mappings`) and sends
  both `no-cache`.

## e2e

`frontend/e2e/`: each spec waits for its page to show the game it opens (`games.ts`). They run in a 1600x900 window
(`playwright.config.ts`): in Desktop Chrome's own 1280x720 the table picks its `mobile` layout, which hides the input
until its panel is picked. They ask for less motion, so the table shows each message at once; `playback.spec.ts`
doesn't.

- `sandbox.spec.ts` plays a seeded sandbox through a turn, undoes, exports, imports and deletes.
- `playback.spec.ts`: a move of several lines plays line by line and asks with the last one, goes to the live game at
  once, pauses, and replays.
- `lobby.spec.ts`: users host, join, observe, leave and start a game with the host's options; nobody sees another
  player's cards, an observer gets no input, two users race for the last seat; the host seats bots.
- `live.spec.ts`: a live game's start waits for who is away; the asked player's time runs on every table while the
  others' stand; the host adds time.
- `bots.spec.ts`: a practice game, which the last person's leave abandons; what the bots say in the chat, a line typed
  with its help, a bot that answers a question, and the bots' lines hidden; a seat left to a bot and taken back.
- `sessions.spec.ts`: presence, chat, the notes, a player who goes away and whose seat a vote and the host hand over to
  the observer (without the notes its player saved), and the host's abandon.
- `autoPass.spec.ts`: the settings' defaults are a new game's toggles.
- `playthrough.spec.ts` plays a seeded four-player sandbox per objective (`PLAYTHROUGH_SEED`, 7 by default;
  `--grep Earth` plays one) to an ending through the answers alone, picked at random from a seeded generator
  (`answering.ts`), so an input without answers fails it. It takes minutes. Each answer waits for the panel to stop
  being `aria-busy`, then for it to change or to mount its answers anew (each game does, so an input like the last still
  counts). An answer that opens a picker leaves it to the next pause, as a quick server may show the next game's by
  then: a seed plays the same game on any machine. Random answers lose early: New Caprica's game ends before the phase
  at 7 distance.
- `new-caprica.spec.ts` and `crossroads.spec.ts` therefore bring a seeded sandbox to their phase by the setups
  (`AddReachedDestinationEvent`) and play it: New Caprica to the Admiral's order to leave and its results, the Ionian
  Nebula through the Crossroads board and the Trial.
