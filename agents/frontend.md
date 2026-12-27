# Frontend

`frontend/` is React 19 + TypeScript (strict) + Vite, built by Gradle through node-gradle (its own Node 24, `npm ci`):
`./gradlew build` type checks, lints, builds and tests it, and `bootJar` packs `frontend/dist` under `static/`,
with `AppRoutesController` forwarding the app's routes to `index.html`. The images and rulebooks aren't in it: the pages
load them from GitHub Pages ([assets.md](assets.md)). `StaticResources` serves them: `assets/` (Vite's
hashed names) cached for a year as immutable, the rest (`index.html`, `public/`) `no-cache` with an ETag of the content,
since a file's modification time is the jar's (fixed in a reproducible image); Tomcat gzips the scripts, styles and
JSON answers (`server.compression`, `CompressionTest`). The build stamps its id into
`index.html` (`<meta name="frakkin-build">`, `vite.config.ts`: a hash of the names of the files it made, each named by
its content, so the same sources stamp the same id), which the page (`live/build.ts`) and the backend (`FrontendBuild`)
read; the dev server stamps none. React Router, TanStack Query for REST (the play page's lists poll, hosting a game,
the user; a game's tab does everything over its socket from the lobby on, see `src/live/`), Zustand for the game and
its room. The table, the board and the art are in [frontend-table.md](frontend-table.md).

The browser holds no game rules: a picker only narrows to plausible answers, the engine judges them.

## Commands

`npm run dev` (Vite on 5173, proxying `/api`, `/ws`, `/oauth2` to 8080; the `dev` profile allows its origin), `npm test`
(Vitest), `npm run lint` (ESLint, `eslint.config.js`, some rules by the types; a warning fails it too;
`npm run lint -- --fix` fixes what it can), `npm run gen`, `npm run e2e` (Playwright, against the running app with the
`dev` profile, `E2E_BASE_URL` to point elsewhere). `tsc` and ESLint check the e2e specs too.

## Wire schema

`./gradlew :backend:exportSchema` writes `frontend/src/wire/schema.json` (`backend/wire/WireSchema`), and `npm run gen`
turns it into `src/wire/types.ts`. `WireSchemaTest` fails when the checked-in schema is stale, and `tsc` when the UI uses
a field that went away. `GET /api/schema` serves the same JSON. It holds:

- every record with its components and type references, unions, enums, the socket messages;
- the `location` of a location's action, the `quorumCard` or `mutinyCard` a card's event plays, the `source` of an
  event (`@Source`) and the `sources` of an enum's constants (`GrantedBy`);
- the `colors` of `SkillCardType` (a hand lies by color, `table/skillCards.ts`), the `characters` of `CharacterAbility`
  (the sheet that prints each, its art) and its `miracles` (`isMiracle`), the `types` and `skillSets` of `Character`
  (the strip beside a mat's portrait), the `jumpIcons` of `CrisisCard` (the cards that print the "prepare for jump"
  icon, `printsJumpIcon`: the log says nothing of the "Engine Room" giving one of them the icon), the `distances` of
  `MissionCard` (the ones that count as distance once passed, `missionDistance`: the board lays a passed one with the
  destinations at once), the `attackTable` (`AttackTable` in `core`, read from the attack results'
  thresholds, for the cheat sheet), the `linesOfSuccession` of the titles (the `DetermineNext*EventProcessor`s'
  `LINE_OF_SUCCESSION`, highest first, `lineOfSuccession(title)`, for the reference), the `autoPass` catalog
  (`PassToggles` in `core`: the cards, abilities and Quorum Cards a toggle skips, `cardsIntoCheck`, the `modes` of
  the toggles that don't take "Ask" and "Pass", each one's narrower toggles, and the `recommended` modes, `PassModes.RECOMMENDED`);
- the `startingResources`, `mostBansPerPlayer` and `practiceOptions` (`PracticeOptions`, by the objective) of the
  lobby's options;
- a `role` for each int by its name (`ComponentRole` in `core`): `player`, `ship`, `scope` or `count`.

The server leaves out a component at the empty value of its type (`ValueCodec`), and `GameSocket` puts each back from
the schema before anything reads a message (`wire/restore.ts`, `withEmptyValues`: null, false, 0 of a primitive, `[]`,
`{}`; a null list comes as `null`), in the components' order, so the page sees what `types.ts` says. That includes a
deck's cards (`cards`, `card`): a Skill Card, the only record with a `type`, gets its 0 value back (the art of "Bait"
needs it), any other record is a civilian ship.

## Source layout

- `src/api/`: `http.ts` sends the `XSRF-TOKEN` cookie as `X-XSRF-TOKEN`, `queries.ts` the hooks. `devTab.ts`: a
  tab's own dev user (sessionStorage, set by `?as=<name>`, the login page's "This tab only" or the user menu's "Another
  user in this tab"), sent as `X-Dev-User` and the socket's `?devUser=`; its "Log out" forgets it, leaving the
  browser's session alone.
- `src/live/`: one `GameSocket` per game tab, from its lobby on: `TablePage` opens it (`useGameSocket`) above the lobby
  and the table, so the start keeps the tab's socket. The server keeps two connections per user, so only the two game
  tabs opened last are connected. It reconnects at once after a `4001` (the seat changed, or the game started). Any other
  drop, a connection that heard nothing for 50 s (it pings every 20 s) and a try that doesn't open within 10 s leave
  it `reconnecting`: it tries again 3 times, after 1, 3 and 6 s (`RETRY_AFTER`, counted anew once one opens), the turn
  panel and the room page say "reconnecting", and then it is `disconnected`. A `4008` leaves it `replaced` at once (the
  user opened games in two other tabs or windows) and a `4009` `idle` (30 minutes without the user: each ping says
  whether he used the page since the last, `active`, from `pointerdown`, `pointermove`, `keydown` and `wheel`). These
  are `isDown`: a modal dialog over the lobby or the table (`pages/ConnectionLost.tsx`, which Escape doesn't close)
  says why (`labels/connection.ts`), its backdrop grays out the page, which stands still meanwhile, and it offers
  "Reconnect" (`connect()`, which tries 3 times again) and the way back to the games. After `4003`,
  `4004`, `4005`, `4006` or `4007` the user is out of the game (`left`, `removed`, `banned`, `canceled`, `deleted`: a
  lobby that didn't start within two days, a running game seven days without a move, a sandbox its user deleted; the
  notice words it by the room's last mode and status, and a sandbox's by whether the viewer is its user), and the page
  gives way to one that says why. Its
  handshake names the
  page's build, and a `4002` (the server serves another one, e.g. after a redeploy) reloads the page, once per tab and
  build (`mayReloadFrom`, in sessionStorage): should the reload bring the same build again (a cache in between), it
  plays on without naming it. A page without an open game socket asks itself (`newBuild.ts`'s `useReloadOnNewBuild`, in
  `Site`, and in `TablePage` once its socket is `disconnected`, as a redeploy may take longer than it tries; a
  `replaced` or `idle` one stays down until the user connects, which gets the `4002`): it reads the stamp of
  `/index.html` as it opens (a browser that restores a tab may take it from its cache unasked), when the user comes
  back to the tab and every 30 s while the tab is visible, and reloads for another build, by `mayReloadFrom` too. It
  waits while a mutation is under way and while a part of the page holds it with `useHoldReload(unsaved)`: the login's
  email and code, a game's name, the lobby chat's draft, the settings' name, a new sandbox's form, the playing trailer.
  A new form of the site holds it while it has something unsaved; `gameStore` holds the
  game, its token, the log, the last rejection and the `intent` (an answer to submit once the option just chosen asks
  its decision); `chatStore` the chat's messages from the lobby on (each once, by id, a `chatLog`'s line in place of
  the one it had: the start gives the lobby's lines the seats their writers play), the writers' names by user id (a
  line has only the id: from each `chatLog`'s `names` and each room's users, kept once learned, so a line keeps its
  name after its writer left), the last refusal and the viewer's place in it: `seen`, the last message before the "new"
  mark, which starts where the server last saw him (the first `chatLog`'s `lastSeen`) and which the page's next
  connections leave alone, and `read`, the last one that was on his screen (`useChatOnScreen`); it is fed the `chat`, `chatLog`, `chatRejected` and `room` messages by
  `TablePage`; `roomStore` the room (`room` messages; none until the
  first, which is the first message in a lobby, after the game at the table) and the last `refused` command of the
  room, until the next: its `act` sends the room's commands (`join`, `leave`, `start`, `kick`, `cancel`, `objective`
  (the host's pick in `GameSettings`, a button per Objective Card with its picture, every constant of
  `ObjectiveCard`, as `NewSandboxPage` lists them; everyone else has the same panel disabled), `options` (the game options, sent whole with each
  click: `GameOptionsPicker`, a sandbox's form too, and `GameOptionsList` for the settings at the
  table, worded in `labels/gameOptions.ts`; the page shows a click before the room comes back with it), `pace` (the game type, picked
  there alike, and shown before the room comes back too), `closeSeats`, `takeSeat`, `vote`, `withdrawVote`,
  `rematch`) over the socket, whose answer is the room everyone gets; `clockStore` a live game's clock: what the last
  `clock` message said each seat has left, which the page runs down until the next. `paying` says whose time runs, by the
  live game's input as the viewer sees it: the asked player's in public, everyone's who hasn't picked yet where several
  pick at once (`picks`), in a secret wait all the others' and the
  viewer's own only when he is asked (`isSecretEvent`), as the server takes it (`SeatClock`, [backend.md](backend.md)).
- `src/labels/`: all wording, see [Labels](#labels).
- `src/input/`: the input panel, see [Answers](#answers). Under it the `AnytimePanel`: the game's `anytime` answers as
  moves (`anytimeMoves`) in the answers' `Groups` (e.g. the Motive Cards whose requirement is met), shown only while a
  player the viewer acts for has one, sent as listed.
- `src/table/`: the board and the panels around it ([frontend-table.md](frontend-table.md)).
- `src/notifications/`: the settings page's notification switches, the install of the app and its pushes
  ([Notifications](#notifications)).
- `src/sandbox/`: undo, export, restart with the seed, the objective and the options, "Abandon and delete" (after the browser's
  `confirm`, `DELETE /api/sandbox/{id}`: the server closes the tab with `4007`, so the page says "You deleted this
  sandbox."; a refusal shows under the tools), setup by injecting a `SandboxEvent` that `SetupForm` builds from
  the schema (exactly the codec's JSON), the inspector; once the game has an `outcome`, no undo and no setup, as a
  finished game takes no command. The host of a standard game has the same undo, and the reveal of a secret
  pause (`table/session/HostToolbar`).
- `src/art/`: the images ([Art](frontend-table.md#art)). `src/pages/`: the website.

## Labels

`src/labels/` holds all wording, in plain sentences; only names, never a card's printed text. An answer is an order to
the player it names ("Choose the top option of Riots").

- A humanized fallback, and `overrides.ts` for names (an alternate sheet is named like its character, nowhere
  "alternate"). An event named after its ability goes by the ability's name (`typeLabel`: "Don't Trust Anyone").
- `templates.ts`: a sentence per event and fact, the words of an answer on a button, of an event a player picked in a
  choice, of an event whose fields are hidden and over a choice among cards. Its template language has optional parts, plurals, words per constant,
  "the" in front of a location, a named constant, an icon alone, a die's face, and tone markers (`<+…>` good news for
  the fleet, `<-…>` bad news, e.g. a resource gained or lost, a skill check's result).
  - A location the words mention is a constant (`{Location:BRIG}`) so it shows its card; so is a Quorum Card
    (`{QuorumCard:PROBATION}`) and a type of Skill Cards (`{SkillCardColor:TREACHERY}`).
  - `{field|damage}` words Galactica's damage tokens, `{field|count}` counts ships by name ("2 vipers"), `{field|a}`
    puts "a" or "an" in front ("an Assault Raptor"), `{field|self}` is a character's "himself" or "herself"
    (`reflexivePronoun`, by the female characters of `describe.ts`), `{field|area}` the space area a ship was in where
    the log knows it (the context's `shipArea`), in an optional part that goes without it: "[ in {raiderId|area}]";
    where it has one, `{field}` names the ship without its place (the context's `shipNameWithoutPlace`).
  - A ship is its type, never its id (`shipPart`, the context's `shipName`): "Raider", "a ship" when its type is unknown.
  - A placement of ships (`PlaceShipsEvent`, "Derelict Basestar") builds its template in `describe.ts`
    (`placementTemplate`): it names each kind it places and where, and leaves out the kinds it places none of, which a
    template of fixed words can't.
  - `{field|signed}` and `signed()` write a change with its sign, a rise too ("by +1", "by −3", the turn panel's
    modifier). An answer's change says what it changes (`componentValueLabel`: "+1 to the roll" of "Calculations",
    "+2 to the difficulty"), and a part whose component's name says too little has its own name, words for none and
    for its values, by its component or by its event and component (`PART_LABELS`, `partLabels`: "Calculations",
    "not played"; "Intimate"'s "Take a random Skill Card from", "Basestar Bridge"'s "3 raiders").
  - `{Title:PRESIDENT}` names a title with its insignia (`titlePart`, the title's card on hover), never by its holder's
    portrait; so do the words of a label that say "the President", "the Admiral" or "the CAG" (`titlesNamed`).
  - `{$result}` and `{$outcome}` are what the die roll under way comes to (the context's `rollFor`: the turn's roll at
    the table, in the log the roll as its facts up to the line leave it): the result where the cards on it change the
    face, and what that result does (`rollOutcomeParts`, by the steps it reaches: "success" or "fail" for a card's or a
    location's roll of two outcomes, "hit" or "miss" for an attack, the Cylon Fleet board's area, the nuke's effect),
    nothing where the steps are unknown: "The die shows 5[, and is modified to {$result}][: {$outcome}]". What a roll
    is for (`rollParts`: "Food Rationing", "the Armory", `RollSource`'s source in the wire schema,
    `CONSTANT_LABELS.RollSource` where the card doesn't name it, or the attack) names the turn panel's die frame and
    the interrupt windows around it.
- `facts.ts`: a scope's facts as sentences (a card drawn into a hand "draws …", one lost to a discard pile "discards …", moves of a kind in a row and ships that moved alike are one sentence, bookkeeping left out).
- They fill in as `Part`s, which `art/Words.tsx` shows: a named card, character or location on hover (`artOf`:
  `partArt`); the icon of a resource, a ship (by type, `shipType`), a title, the Mutineer card (its insignia, also in
  `cardParts`), a token, the die or a character's portrait (`iconOf`: `partIcon`, only the log passes it); a player with his sheet on hover where the context knows his
  character (`playerPart`, the log's `characterOf`; a `Part` keeps the `player` it names); a type of Skill Cards, the
  count of hidden cards and a Skill Card deck's name in the deck's color (`skillColor`; a named card stays a name to
  hover); a part's tone.
- `labels/pause.ts` words what the game waits for: the heading ("Laura Roslin decides", "Waiting for …", "Waiting for …
  to choose") and a line from the decision and the input's `topic` ("Draw Skill Cards · Receive Skills step", "Crisis:
  Riots"), the same for the player asked and whoever waits for him, led by the card or ability the topic comes from when
  its words don't name it (`unnamedSource`: "Forward Thinker: Lee Adama may activate his location"). Only the chooser
  sees a choice's options, which may tell what he holds, so whoever waits for it reads its topic, or what it asks where
  the topic doesn't say (`CHOICES`: "Move or pass" for the Movement step's), led by the abilities and the Quorum Cards
  in play it offers (`WaitingFor.offers`), where the topic doesn't name them: "May use Secret Destiny · Crisis step", or
  "Religious Visions · Crisis step" where he can't go on without it. The Movement step's pauses also show where
  their player stands (`PLACED_TOPICS`, `Pause.location` from the context's `locationOf`), which the input panel draws
  after the line as the mats do, at the map pin, its card on hover. A secret input says only that someone may play a card, and what for by its topic (`SECRET_TOPICS`:
  an interrupt card or an ability, or the cards before a skill check;
  `SECRET_WINDOWS`: the windows of a skill check,
  "Political Prowess", "Declare Emergency", "Change of Plans"). Where several players pick at once in the open, the heading counts them ("Waiting for 3
  players"), and names the last one. An interrupt window says which it is, and one before or
  after a die roll what the roll is for (`windowParts`: "Interrupt cards may be played before the die roll for Food
  Rationing", "Someone may play an interrupt card or use an ability after the die roll for the Armory"); the window
  before carries its `RollFor`, the one after reads the turn's. The player's own question names the ability only where an
  answer uses one (`asksForAbility`: "Play an interrupt card or use an ability").
- `results.ts`: the words of the results (the ending, each `Moment` and title change, the statistics' names and groups).
  A moment is `Part`s (`momentParts`, `momentLabel` its text for the chart's tooltip): each card, location, ability and
  character it names is a `namedPart`, its image on hover where the context pictures it (`artOf`), as in the log.
- `tips.ts`: static tips about the site, the table and the game (some from the bots' policies). While the game waits
  for someone else (a `WaitingFor` or a `Waiting`, not in a sandbox) the input panel's body ends with one
  (`input/WaitingTip.tsx`): the next in an order shuffled once per page, each wait and every 20 seconds of it.
- `rules.ts`: see [Reference](frontend-table.md#reference). `board.ts`: the board's section names, and the words
  Galactica away puts on the board (`AWAY_PLATES`, `JUMP_TRACK_END`).
- `newCaprica.ts`: New Caprica's locations, the Admiral's order's detail (`leftBehindText`, from the context's
  `leftOnNewCaprica`: "leaves 3 ships and 2 humans on New Caprica"), and `sentTo`, which `fillTemplate` asks so that the
  words of a send name "Detention" and the "Medical Center" for a target on New Caprica (an option names no place
  before it runs). The context's `objective` makes `EndGameEvent` "The game ends" under New Caprica, where no final
  jump ends it.

## Answers

`input/answers.ts` turns the pending input into `Move`s: one per concrete answer, shape (an example and a `Pick`) or
option of a choice, and an option that asks a decision first into one per answer of that decision.

- `targetsOf(move)` lists what a move names (its kind, the location of a location action, locations, ships, other
  players, held cards, nested records too). A list's cards are picks and no targets, but for the one card an interrupt
  window's answer plays: a click on it in the hand asks whether it is played or discarded for "Hotshot". `narrow` keeps
  the moves that name every pick of the `selection` store (`input/selection.ts`, cleared by each game message; "Back"
  and "Clear").
- `plan` says what to send: an answer is submitted, an option chosen, and an option with an answer of its decision is
  chosen with the answer as the `intent`. `TablePage` submits the intent on the next game only when `intentDue` (a later
  game, the same player, a decision whose answers `cover` it), then keeps it as `sent` until the game after (the input
  panel is `aria-busy` meanwhile). An update with an `automatic` scope of its player drops it: the server took that only
  answer itself. Any move sent keeps the panel `aria-busy` until its game or its rejection (`awaiting`): the answers it
  shows meanwhile are the last game's, and the e2e waits on it. While several pick at once, a game that brings another
  player's pick asks the viewer the same (`asksTheSame`): `asked` stays, on which the answers mount and the selection
  clears, so he keeps what he picked so far, and `awaiting` stays for his own move.
- `AnswerPanel` shows a choice's options in order, an option's decision as a section of its answers (all closed
  until clicked, or until the board's picks narrow to one), the answers grouped by kind (`groupMoves`; a group's moves differ in `varyingComponents`, worded by
  `moveLabels.ts`; a location's action is named by its location, by what it does where the location has several:
  `TYPE_LABELS`, the Human Fleet's "Infiltrate Galactica"). A group among other answers is one row (`GroupRow`: what every answer shows, its name and a
  chevron for the step still to come) that picks its kind, so the panel shows only its answers, and the board
  lights its targets; "Back to the answers" over them, the one way back, clears every pick, the board's too; a group alone shows its answers at once. The popover keeps its anchor when it
  opens one, and the anytime panel, which the picks don't narrow, opens it in place (`openInPlace`). The characters to
  choose (`SelectCharacterEvent`), or to ban before (`BanCharacterEvent`), lie by pool: military leader, political leader, pilot, support, Cylon Leader; a click
  picks one, "Random character" any of them, and "Confirm", which stays in sight under them, sends it (`CharacterPools`).
  The Pass is last (a
  `NoOpEvent`, or an answer that names none of what its group's others do, e.g. no interrupt card, a product's too;
  its group then names the answer left by what told them apart).
- The pause line (`pauseOf`) and the titles: a group's or a picker's title that the line says already is left out
  (`GroupTitle`, `SaidAbove` with `pauseTitles`; the popover and the anytime panel have no line above them, so they keep
  theirs). What says what to do is bold and amber: the title, or the pause line's first span where there is none, the
  action without its topic (`.asking` in `styles.css`), but a choice among cards' title isn't bold, and the line of the
  cards before a skill check keeps its color around the blue "before". To whoever chooses the line also names the ability
  or the Quorum Card all his options but the pass come from ("Politically Adroit: The Movement step ends", `chooserLine`).
- The pickers share their parts (`input/PickerParts.tsx`): the button that sends says "Confirm", "Activate" for a
  location, or its own word (`SEND_LABELS`: "Look", "Resolve"; a draw its name); after "Clear" a count says how many of
  the most are picked ("1 of 3 selected", "returned" for cards put back), muted until they are enough, then green
  (`PickCount`), so the constraints that only say how many (`COUNTED`) don't show; and while a picker holds a pick, the
  Pass of its input is disabled, with its "Auto-pass in the future" (`PassHold`, `useHoldsPass`). A decision with one
  shape to answer it opens its picker at once (`solePickOf`; not one of ships, which the board picks too once opened).
- Answers that differ only in a Skill Card of the hand (the card "Politically Adroit" gives, the value of a card played,
  an interrupt card, a list of one each) lie as that hand: a tile per card, sorted as a hand lies, and each copy a tile of its own that
  picks the same answer, as the engine lists a card once (`input/handCards.ts`), and a button that sends it
  (`OneCardPicker`). Where all go to one player, the section's name says whom by his portrait (`TARGET_WORDS`: "Give a
  Skill Card to Laura Roslin"). A part of Skill Cards shows each copy
  too. Cards the hand doesn't hold, or that lie face up in the skill check, where some answers take theirs ("Quick
  Fix", "Dogfight"), stay rows.
- A choice among cards: options or answers that differ only in cards, each naming one of its own (`choiceCards`:
  "Religious Visions", "Caprica", the destination, "Skilled Politician", "Abuse Power", "Popular Influence",
  Aaron Doral's Quorum Cards), lie as those cards (`CardChoice`): tiles across the panel in equal columns, one picked
  and sent by the button under them (`OneCardPicker`), under what is done with it (`CARD_CHOICE_TITLES`; the group's
  name for a kind without one), and full size alike. The cards drawn that can't be picked ("Abuse Power" offers only those that can be
  played) lie dimmed after them, with the reason (`cardsLeft`, `CARD_LEFT_NOTES`). The strip of what every option names
  above a choice (`choiceArt`) leaves all those cards and a part's damage tokens out (`choiceCardKeys`), and the ally the
  turn panel shows as the card being resolved (`activeAllyArt`): no card shows twice. Answers that differ in more than
  cards (a target too) stay rows.
- "Full size" (`input/FullHand.tsx`) opens the cards of a picker in a modal `<dialog>` (the top layer, which the
  panel's chamfer doesn't cut), each as wide as lets the most cards of a section lie in one row and every section fit
  the window (`--cards`, `--sections`), up to 460px but never narrower than the widest cards print (275px; the window's
  width on a phone), the rest wrapping and scrolling: the hand's tiles, a shape's cards, a part's cards or damage
  tokens, the cards of a placement, and answers or options that each name a card of their own (`cardAnswers`: the
  first card component that differs in every answer, e.g. the destination chosen, the Crisis Card "Caprica" resolves).
  A click there picks or sends as its tile does, the picks are the panel's, and the picker's own actions lie under
  them; a send or its ✕ at the top left closes it.
- Every other answer is a row with its images in a slot (`ArtSlot`), and every answer has one. `input/answerArt.ts`
  picks them: what the answer names (`recordArt` with a `ValueArt`), the event's `@Source` and the Quorum or Mutiny
  Card it plays, a location's action at its pin, what its kind does where its fields don't say (`KIND_ART`), the cards
  a choice shows once above its options (`choiceArt`), the steps' icons (`stepIconArt`), a decision an option asks by
  the kind it asks for, and the miracle token on every answer of a miracle ability that spends it ("Meticulous" back to
  the Resurrection Ship spends none). Neither the token nor the Movement
  step's icon moves to the group's name (`staysOnEachAnswer`), and nothing does where an answer would be left without
  an image, but the portrait of the ability the group uses, where each answer keeps an image of its own ("Primacy"'s
  ships). Our own line icons are in `art/Glyph.tsx`.
- A draw is a card per color that a click takes one more of, back to what every answer draws once it has the most an
  answer leaves it. What every answer draws is picked from the start (e.g. a skill set's one-color options), a color
  every answer draws as many of comes first and fixed, a color left no room is disabled in place, one no answer has isn't
  shown.
- A shape is a picker: sorted cards, their count, the strength against `minStrength` ("Selfish": "2 selected, strength 7
  of 20", under what it asks, `strengthAsk`), the click order when ordered; the decision's constraints above it. The pending input's picker of ships ("Authorization of Brutal Force", "Sacrifice")
  is the board's too: its picks are the selection's `pickedShips`, which narrow no move, and a tile picks or lets go of
  its ship on the board ([Board answers](frontend-table.md#board-answers)).
- A skill check's two plays of cards name their pause line, answers and full size view with the word that tells them
  apart bold and in its color (`CHECK_STAGE_WORDS`, `stagedPart`): "before" in the dradis blue, "into" in amber. Their
  Pass lies under their picker's row of buttons (`PickWidget`'s `below`), so a player who looked at his cards passes from
  there.
- Cards put back on a deck are placed on the cards (`input/placements.ts`, `PlaceWidget`): a choice of
  `Place{Crisis,Destination,Mission}CardsEvent`s, which the engine offers as every placement of the cards ("Gas Cloud",
  "Raptor Pilot", a look at the top card; its cards are the first option's, so equal cards count apart), and an
  ordered pick whose list goes on a deck (`PLACE_SHAPES`: on top for "Hybrid Tank", "Influential" and "Glimpse the
  Face of God", at the bottom for "Set the Agenda"). A click on a card puts it in the next place it may go, past the
  last back to undecided. The top's place shows above the card and the bottom's below it, with the deck's glyph, an
  undecided card says so on both sides; each place numbers its cards from the top of the deck down ("Top 1" is drawn
  next; a single card says "Top" or "Bottom"), a new one under the ones before, and a "Result" line shows the deck. A
  pick sends its list, a choice the option whose `top` and `bottom` are the places' cards in order (`placingOption`,
  from all the options: `withoutAlike` compares lists as multisets, which would merge two orders).
- A group whose answers are a product of what they differ in (`input/parts.ts`: more ways than its largest part has
  values, e.g. the "Engine Room"'s two cards, "Make a Deal"'s target, destination and drawer, every pair of damage
  tokens) is picked part by part (`PartsWidget`), unless its answers have words of their own (`OPTION_TEMPLATES`,
  `answeredWhole`: "Primacy"'s, whose parts alone would read "none" and "yes"): a row of values per part (a list's elements, or numbered siblings such
  as `discardCard1`/`discardCard2` as one pool in any order) under what to pick of it (`partHeading`, `PART_LABELS`:
  "Discard 2 cards to activate", none where the line above says it), without those the others settle
  (`SETTLED_COMPONENTS`: the damage tokens returned), each open while an answer still fits, and the answer they
  name in full is sent as the engine listed it (a part left unpicked names none of it: "Evasive Maneuvers" without the
  +1 or -1 of "Calculations"); a pair in either order is one answer. An interrupt card is a click, but two
  "Calculations" are picked so, their pass apart. The player's ability on the roll lies under the cards as a group of its
  own (`cardsOrAbility`, "Use an ability on the roll"), each picked as where he has it alone. A part of several ships is
  picked
  so even when there are no more ways than ships (`picksByPart`: the 2 civilian ships "Communications" looks at out of
  3), as the board picks them one at a time; in the input's panel its picks are the board's ship picks (`BoardPicks`),
  and a chip picks or lets go of its ship on the board too.
- The board and the mats answer too ([Board answers](frontend-table.md#board-answers)).
- Auto-pass (`input/autoPass.ts`, `AutoPassButton`, `AutoPassDialog`, `AutoPassToggles`): the toggles are the server's,
  and the engine passes for them ([Engine](engine.md#engine), `AutoPass`), whether the tab is open or not; nothing here
  judges what passes. The "Auto-pass" button at the right of the input's heading (a player's or a sandbox's user's, not
  an observer's) opens a modal of toggles (`AutoPassDialog`, a `TableDialog` like the settings, every section open; the
  store's `open`), each a switch of one box (`ModeSwitch`), gray with "Ask" or amber with "Pass", which a click changes
  to the other. The dialog has three columns, fewer where the window has no room: the interrupt cards run across all of
  them (`Section.wide`) and the other sections stand side by side under them; without the cards it is narrow. A
  section's cards lie as a hand does, but the two with a toggle for every roll last, "Strategic Planning" right before
  "Calculations" (`cardToggles`). Each name shows its card on hover
  (the Skill Card, the sheet that prints an ability, the Quorum Card): one per interrupt card (`INTERRUPT_CARDS`) and
  per card played before a skill check (`BEFORE_CHECK_CARDS`), both from the schema's `autoPass` catalog (each section
  by color, as a hand lies; only while the viewer answers for a human, an Infiltrating Cylon Leader included, as
  revealed Cylons play no Skill Card's ability), one per ability of the characters the viewer answers for that the
  catalog lists (`skippableAbilities`: offered when something happens, a miracle one marked with the token), where the
  abilities apply (`PlayerView.hasAbility`: not a revealed Cylon's, a Cylon Leader's always), and one per Quorum Card in
  play that asks his players (`skippableQuorumCards`: "Assign Arbitrator" and "Assign Chief of Staff" their holder,
  "Probation" the President). First under "Interrupt cards" stands the "Tiebreak policy" (`TIEBREAK_POLICY`, `Section.policy`),
  "Ask" or an amber "Keep first" (`passModeOf`, from the catalog's `modes`), which its name explains on hover (`TIEBREAK_TIP`): it passes none of the cards, so the section's
  switch leaves it alone, and a revealed Cylon has it too, without the cards, for the ties of his turn. In a game without
  the option "Wait for interrupt cards" it is shown but disabled, and its hover says why (`NO_TIES_TIP`). Without a toggle the button isn't shown. Under the input's heading, from the start of a
  skill check until the viewer's players put their cards in (`SkipCheckCards`: no `PlayCardsIntoSkillCheckEvent` of
  theirs in the log since its `SkillCheckStarted`), while others are asked (not while the viewer is), "Don't play cards
  **into** this skill check" (a button like "Auto-play cards into the skill check", its checkbox inside, amber while
  checked) is the "Pass once" of `CARDS_INTO_CHECK`, for any player, as a revealed Cylon puts a card in too. Only this
  checkbox sets it, and no other toggle has one: neither the dialog nor the settings show it. The engine drops it
  unused when the check ends (it and the cards chosen ahead drop each other on the server, see below). A card or an ability of the roll windows has
  narrower toggles always shown under its row ("Pass only…", the catalog's `contexts`, `contextsOf`), keyed
  `<toggle>|<context>`: per `RollKind`, per roll with toggles of its own ("on Launch Scout", "on Main Batteries", ...,
  `PassToggles.OWN_ROLLS`), after an attack that missed (`MISSED`); "on any other roll" names the rolls it covers on
  hover (`OTHER_ROLL_TIP`, `useInfoTip`). A narrower row is dimmed while its
  card's own toggle passes anyway. Each section's heading has a box like theirs for all its options (`setAll`): "Pass"
  while every card or ability passes, which covers its narrower toggles, "Ask" while none passes, the narrower ones
  included, and otherwise blank (a checkbox to a screen reader, as a switch has no mixed state). A click passes them
  all, or asks for them all where they pass already, and clears the narrower toggles then.
  The store (`useAutoPass`) holds what the server sent
  (`autoPass {modes}`: at the table's connection, and after each change, a "Pass once" used up too); a change
  shows at once and goes out whole over the socket (`setSender`, `TablePage`). Under the dialog's hint, "Your
  defaults" (the settings', `GET /api/me/auto-pass`, `fetchAutoPassDefaults`) and "Recommended defaults" (the catalog's `recommended`,
  `RECOMMENDED`, its toggles listed in the button's title) replace every toggle of the dialog at once (`replace`), each
  after the browser's `confirm`; the skill check's checkbox stays as it is. A pass of the server logs as the
  player's own answer, so the table shows nothing of it. The input's own Pass (not one in an option's section, the
  anytime panel or the board's popover: `FuturePass`) holds "Auto-pass in the future" inside its frame, at its right
  (`PassRow`: a checkbox laid over the button, not in it), where the toggles could pass the input (a player's only):
  `togglesToPass`, of each offer in the input's `passToggles` (the engine's, the most specific first) none of whose
  toggles passes yet the first, none where one of them passes only once (`CARDS_INTO_CHECK`) or is for any other roll
  (`OTHER_ROLL`: a Crisis Card's, FTL Control's, a nuke's, ..., too many for one Pass to set, so never offered for it;
  a roll with toggles of its own is offered). Its label checks it too,
  and its title names those toggles and the dialog. Checking it sends nothing, as the server passes at once for a
  change that passes the input: the click on that Pass sends the pass, then sets them to "Pass" (`usePassSender`). It
  starts unchecked with each input (the panel is keyed by the game's version). The settings' "Auto-pass defaults" (`SettingsPage`, `GET`/`PUT /api/me/auto-pass`) show the same toggles for
  every card, every character's abilities by character (the name showing his sheet) and every Quorum Card that asks,
  the abilities and the Quorum Cards closed until their name is clicked (`collapsed`), their box for all at hand
  meanwhile; a change is saved at once, and only the games joined later start with it. Their "Recommended defaults"
  replaces every default with `RECOMMENDED` after the browser's `confirm`.
- Cards ahead (`input/CardsAhead.tsx`): while the game has `cardsAhead` (the viewer's player waits for others to put
  their cards into the skill check, [Projections](projections.md)) and the viewer isn't asked, the input's body shows
  "Auto-play cards into the skill check". It opens the picker of his turn (`PickWidget` on the shape of
  `cardsAheadMove`), with a note that he can pre-select the cards, "Confirm" and "Cancel". The pick goes out as `cardsAhead {event}` (`cardsAheadMessage`, through `InputPanel`'s `onCardsAhead`).
  While the server holds cards the picker stays, whatever else changes: an amber edge, a line that says what goes in,
  each held card marked "Will be played" on its tile (and full size), "Change" (once the picks differ) and "Don't
  auto-play" (no event). His turn, the check's end and "Don't play cards into this skill check" drop them on the
  server, so the picker follows the game.
- The intent guard (`gameStore`'s `answeredByTheServer`): the server answers a decision itself, its only answer or the
  pass of the player's toggles, and an option that asks a decision runs nothing before it, so a scope of the intent's
  player that comes before the intent went out drops it: it must not answer a later decision that takes the same event.

## Website

Every page but the table is in `SiteFrame` (`src/pages/Site.tsx`): the header (Play, Users, Roadmap, About, and the user's menu
with "Profile", his own page `/users/{id}`, "Settings", the dev profile's "Another user in this tab" and the logout, or "Log in" while nobody is) and the
footer (About, GitHub, and Contact: the Discord, `DISCORD_URL`, which the policy's "Your rights" links too). A game's room has it, the table doesn't. The website shares the table's styles (`styles.css`); a new page
follows them. Every page names the browser's tab `Frakkin Toasters - {its name}` (`usePageTitle` in `pages/pageTitle.ts`),
a game's tab the game, from its lobby on. A modal has a ✕ first in its head, at the top left (`.modal-close`), but
`ConnectionLost`, which only connecting again or leaving ends. A hover popover (a card's preview, a pile's, a button's
tip) closes on any click, on it too (`art/closeOnClick.ts`); the popovers with controls (the board's answers) and the
modals don't.
A modal with something to hover (the decks, the results, the settings and the auto-pass toggles, both a
`table/TableDialog`) is a backdrop in the page, not in the top layer (`showModal`, a native popover), so the hover
popovers lie over it. A page a link opens starts at its top (`ScrollToTop` in `Site`); back and forward are the browser's, and a
page opened at an anchor scrolls to it itself. The home page and the roadmap show the board's pieces
(the assets' `Board/`), not a picture of the whole board.

- Anyone: `HomePage` (`/`: the way in (register or log in, or Play when logged in) and what the site offers),
  `AboutPage` (`/about`: what the site is, `#terms`, `#privacy` and `#credits`; registering confirms the user owns the game),
  `RoadmapPage` (`/roadmap`: the plans after Kobol as a course of jumps, each a card of its details beside a scene
  from the game's art; an entry of `WAYPOINTS`, where the built ones (`reached`: the bots, play by email, the app) come
  first after Kobol, amber and checked off like it, the next plan has the logo for its number, and the others are
  numbered after it),
  `LoginPage` (each provider's button with its mark from its brand kit, `public/icons/<provider>.svg`; then the email
  login: the address, then the code mailed to it; a provider login that came back says why,
  `?error=unverified-email`; a login lands on `/play`).
- Logged in (a 401 goes to the login page): `PlayPage` (`/play`, the lobby, of the games still to play only: each time
  it opens while the user's name starts with "Pilot", in any case (a new user's, `SecurityConfiguration.defaultName`),
  a modal tip asks him to change it, with "Go to settings" (`NameTip`, closed until the page opens again); under the
  title the notices in notched labels of one fill: the announcements together in one, a rule between them, the beta's
  warning that a game may be deleted unfinished and the invitation to the Discord to find games or help test, and under
  it in its own the site's last game played to its end. The color is only in their kickers: the beta in red, the
  Discord in blue, the last game in amber (`LastGameAnnouncement`: its ending and its players by their character
  tokens, a Cylon's ringed in red, the winners' names in amber with a trophy, `WinnerMark` in `art/Glyph.tsx`), my games
  (the ones I hold a seat of, not one I only observe, and my sandboxes, each with a "sandbox" chip beside its name; the
  token of the character I play leads each, an empty ring where I play none, his name not among its facts; an
  envelope in a red chip, "new chat message", marks one whose chat has something new, `newChat`) with
  "Practice vs bots" (`PracticeButton`: `POST /api/practice` opens a lobby of the user and two bots) and "New sandbox"
  beside it, each explained by a tip under it while hovered or focused (`useInfoTip` in `pages/InfoTip.tsx`), and all
  games, mine too: the open lobbies, the newest first, with "Host a game" (`HostButton`), under a rule the running
  games, the live ones first and each by its last move, and under another the active sandboxes, everyone's. "Hide practice games" beside the
  title "All games" (small gray text, amber under the pointer, that turns into "Show practice games") hides the
  practice games among the lobbies and the running games: until the user sets it, they show only while no other game
  is open or running. Every standard game has a chip of its type beside its name, in my games too (`TypeChip`): "pbem",
  "live" with the green dot of a user who is there, or "practice" for a practice game, which is always played by email. "Host a game" and "Practice vs
  bots" ask for the game's name first, in a modal (`GameNameDialog`, the name tip's frame, `.site-modal`), which suggests
  none: a name of 8 characters at least, the spaces around it not counted (only the dialog asks, the server takes any);
  the server's refusal shows in it, and Escape, its ✕ or a click outside (one that started there) close it. A game is a row: its
  objective, its players (a lobby's of its seats, the closed ones left out: "3/6 players"), the host's name of a lobby or
  a sandbox, never of a running game, its turn, how long ago a lobby was created or a game or sandbox was last active (its
  last move), and whom a running game waits for, by his character's small token and his name ("Seat 3" while it is
  vacant, "waiting for 3 players" where several pick at once, `waitingForCount`, "someone" while the game asks in secret:
  `GameSummary.waitingFor` names nobody then, as its table doesn't). At
  the right of its name "your move", its vacant seats (a lobby's too, never a closed one)
  and its status, last; on a phone under its facts. The facts are 13.5px. Its name links to the game, and the rest of the row with it (lit under the pointer,
  but the host's name and the name of whom it waits for, which open their pages); someone else's sandbox too, which a visitor watches without joining it,
  seeing every card as its user does.
  Opening a game that isn't over makes a visitor its observer, a lobby until he takes a seat: the tab joins over its
  socket once the room comes, unless the user is in the game (`useJoinOnOpen`; a link's `?join=player` joins a seat, a
  word the tab drops from its address), and `LobbyChat`: everyone's chat, polled every 10 s while the tab shows
  (`useLobbyChat`), Enter sends, each line led by its writer's initial in a circle as in a game's chat; the server's
  `admin` line, its welcome after a deploy, by the site's mark, in dradis blue with an "admin" badge, its name no
  link), with who is online over it (the list's `online`: how many in its head, then each by a green dot and his name,
  the user's own in amber, three lines before it scrolls), `UsersPage` (`/users`, `GET /api/users`), `PlayerPage` (`/users/:id`, `GET
  /api/users/{id}`: his name with the day he joined, the count of his games and wins and, once he has one, his "Average PBEM response time" beside it, the games he plays (`OngoingGameItem`:
  the character his seat plays, nothing the table hides), then his finished games, the last first, each a
  `FinishedGameItem` (`pages/FinishedGames.tsx`): how it ended, his seat's character with its token (ringed in
  red for a Cylon) and side, and how the seat ended, won (with the trophy), lost or left before the end
  (`labels/results.ts`), its name a
  link to the table; his own page leads to `/settings`). A user's name opens his page
  in the users, the play page's chat and who is online, hosts and players waited for, and a game's lobby,
  `SettingsPage` (`/settings`: the name, and the email read only, with the [notifications](#notifications) under them
  (`#notifications`, which a notification mail links to and the page scrolls to), beside the auto-pass defaults, above
  them on a narrow screen; a hover layer of its own, `ArtPreview`, which the site has only here, in the lobby and in the new sandbox), `NewSandboxPage` (players, objective, seed, options; a sandbox started, restarted or imported is named "Boyan's Greasy
  Toaster", `labels/sandboxName.ts`), and in a game's page `RoomPage` (the
  lobby, on the game's socket, in two columns: the seats over the chat, and the game's settings beside both; one column
  on a narrow screen: seats, settings, chat. The settings (`GameSettings`) are the game type ("Play by email" or "Live",
  with the picked one's text under it and a live game's time per player on a button beside the text; a practice game,
  always by email, doesn't show it), the objective (two buttons to a row, one on a phone) and the options, at the right
  of their heading the host's "Clear all options" (the switches, the resources and the bans, whose portraits close;
  disabled while none is set) and before it in a practice game "Recommended practice settings" (the schema's
  `practiceOptions` for the picked objective, all of the options at once; disabled while they are the ones set, as
  "Applied recommended options"), in `GameOptionsPicker`: a tile per resource, two to
  a row, with the level it starts with, green above the default and red below it, which a click moves from +1 to +3, then
  from -3 back to nothing, as a scale under its name shows; a
  row per option with a picture cut out of its card or standees in CSS (the players' bans' with one struck out), its name, what it does and a switch, all of it one
  checkbox, but the words "interrupt cards" in the text of "Wait for interrupt cards", which list the 9 cards on hover
  (`InterruptCardsText`, at the table too), each marked in its color as in the log; the players' bans per player on a button beside their name, from 1 to 5 and again; "Character bans", over the whole row, names up to three
  banned characters and counts more, and opens the portraits, which stay open until "Clear the bans": the faces alone, two types to a row, one on a phone. A
  face shows its character sheet, which names it, on hover and bans on a click; a tap opens the sheet in a dialog with
  the ban's button under it (`CharacterSheetDialog`). A mouse's sheet is capped to fit beside the pointer, as one over
  the portrait would take the click (`closeOnClick.ts`). A button that turns over its values is a
  `CycleButton`. Everyone but the host has it all in a disabled `fieldset`, with the portraits open while anyone is banned
  and without the buttons over them. At the right of the game's name are leave, start and cancel, and under them what
  holds up the start. The page also has the seats ("Take a seat" at the right of their heading) and observers with a
  dot for who has the game open, a bot with a "bot" chip instead, leave (a player's seat, to observe; an observer's the game), start (no "Observe":
  opening it made the visitor an observer; "Start with n players (k bots)", never with bots alone, nor a live game while
  a seated player is away, whom a line names); the host removes or
  bans a user, seats a bot of a preset in the first open seat ("Add a bot…", `table/session/BotMenu`) and removes one,
  closes seats to cap the game ("Close" on the last open seat, "Open" on the first closed one: the closed seats are the
  highest free ones, hatched, 3 seats at least; "Take a seat" is disabled while none is open), and cancels the game; and the game's chat, the
  table's `ChatPanel`, where a line names only its writer: anyone with the lobby open reads it, its players and observers
  write, and it goes on at the table, where what the viewer read in the lobby stays read, and the "new" mark stays where it was). A seat line
  shows as the site's own, as an admin line does, worded by `labels/seatChange.ts`: a running game's by the seat's
  character ("… took Laura Roslin's seat."), a lobby's, which has no seat, by the table ("… sat down at the table.",
  "… left the table.").

The table page shows why it doesn't open a game: the server's refusal (no such game, saved by
another version) or its close (canceled by the host, banned). A running game the user isn't in shows only its room,
"Joining as an observer…" until the tab has joined it (or why the server refused; a finished one anyone watches).
Only the external links (GitHub, the Discord, the publisher) and the rulebook's PDF (`RuleLink`) open a new tab
(`target="_blank"`, `rel="noreferrer"`): the links to a game, hosting, a new or imported sandbox and a sandbox's
"Restart with this seed" go to the game in this tab, and the logo on the turn panel, after a "←", leads back to `/play`.

## Notifications

The settings are the user's, on the server (`useNotificationSettings`, one cache for the settings page and the table's
sound): the sound is the open tab's ([Catching up](frontend-table.md#catching-up)), the emails and the pushes the
server's ([backend.md](backend.md), `notify/`). Only the settings page edits them (`NotificationSwitches` in
`src/notifications/`), a row per channel, its name and the lobby options' switch (`.option-switch`) one checkbox,
saved at once; `useNotificationChannels` says what the server sends by, and a channel it lacks has no row.

- **Pushes come to the app installed on a phone or tablet only**: never to a computer, not even with the site installed
  there, nor to a browser's tab. The server can't tell them apart, so the page decides (`place()` in `install.ts`:
  `display-mode: standalone`, or iOS's `navigator.standalone`, on a device that `zoomDevice` (`src/device.ts`, the zoom
  hint's too) calls neither a PC nor a Mac).
  - In the app: switching them on asks for the permission on the tap, registers `public/sw.js`, subscribes with the
    server's key and tells the server (`push.ts`, `subscribe`); switching them off only stops them, the app stays
    subscribed. A refusal reads "Blocked", with where the phone allows them again; on for another device, an info note
    says so ("This phone doesn't receive them yet"), with "Receive here".
  - In a phone's browser: three steps to the app. "Install" opens the browser's own dialog, `navigator.install()` or the
    `beforeinstallprompt` event that `main.tsx` waits for before React starts (good for one prompt); without either, the
    way through the browser's menus (`labels/install.ts`). `appinstalled` or `getInstalledRelatedApps()` ticks it off.
  - On a computer: a pointer to the phone. Outside the app the switch shows too once an app receives them (`pushApps`),
    and while they are on, an info note that another device gets them and not this one.
  - `syncPush` (`App`, once logged in): the app posts its subscription again, anew when the browser lost it or the
    server's key changed; a tab of Chrome on Android, which shares it, drops an uninstalled app's. `dropPush` takes it
    back before the logout.
- The app is `public/manifest.webmanifest` (it opens at `/play`; itself among its `related_applications`, for
  `getInstalledRelatedApps`) and `public/sw.js`, which shows a push (`{title, body, url, tag}`) and opens its game on a
  tap. No fetch handler: nothing works offline. The server names the manifest's type (`server.mime-mappings`) and sends
  both `no-cache`. Its icon `logo-512.png` is rendered by `npm run app-icon`
  (`scripts/app-icon.mjs`), with room around the helmet for Android's round mask.

## e2e

`frontend/e2e/`: each spec waits for its page to show the game it opens (`games.ts`). They run in a 1600x900 window
(`playwright.config.ts`), which Auto lays out as `sides`: Desktop Chrome's own 1280x720 is `mobile`, where the turn, the
input and the log are hidden behind the panel switch. They ask for less motion, so the table shows each message at once;
`playback.spec.ts` doesn't.

- `sandbox.spec.ts` plays a seeded sandbox through a turn (reading the stacked Crisis Card from the Crisis deck's
  hover, Starbuck's "Secret Destiny" letting it resolve; the seed seats the first player), undoes, exports and imports.
- `playback.spec.ts`: a move of several lines plays line by line and asks with the last one, and "Jump to live" and L go
  there at once; a pause holds the line and its animations, and "Replay from here" plays the last two lines again.
- `lobby.spec.ts`: five users host, join, observe, leave and start a New Caprica game (the host's pick after
  Earth and his options, which the others see disabled, and its Objective Card and Colonial One on every table), and the fifth opens it running from the play page, which makes him its
  observer; nobody sees another player's cards, an observer gets no input, two users race for the last seat; the host
  seats a bot, removes it, and starts an Ionian Nebula game with two (its Objective Card on the board).
- `live.spec.ts`: three users start a live game once the one who was away is back; the asked player's time runs on every
  table while the others' stand, the host's 30 minutes show on every mat and in every log, and the play page lists the
  game first.
- `bots.spec.ts`: a practice game, opened as a lobby with two bots and started, where the user picks a character without
  a setup decision of its own (not Apollo or Helena Cain) and the bots theirs by themselves, and her leave, as its last
  person, abandons it; a player leaves his seat to a bot, the host removes the bot, and the player takes the seat back.
- `sessions.spec.ts`: four users and a session: who is there in the room and on the mats, the chat from the lobby on
  with a player's and an observer's message, the envelope and the "new" mark of a message to a player on the play page, a player who goes away, a vote and the host's hand-over of the seat to the
  observer, who sees it as hers without the notes its player saved, and the host's abandon, which shows everyone the results.
- `playthrough.spec.ts` plays a seeded four-player sandbox per objective, Kobol, Earth, the Ionian Nebula and New Caprica (`PLAYTHROUGH_SEED`, 7 by
  default; `--grep Earth` plays one) to an ending through the answers alone, picked at random from a seeded generator
  (a choice's sections, which start closed, options, cards to choose, answers by kind, counters, parts, pickers, placements), so an input without
  answers fails it. Each answer waits for the panel to stop being `aria-busy`, then for it to change or to mount its
  answers anew (each game does, so an input like the last still counts). An answer that opens a picker leaves it to the
  next pause, never filling one that a quick server's next game already shows: a seed plays the same game on any
  machine. Before each answer `unanimated.ts` compares the table with the one before: what changed outside a
  `data-motion` mark, under a mark that stayed the same, or in its color without a transition fails the spec at its end
  ([frontend-table.md](frontend-table.md#animations)). It takes minutes. Its answerer is `answering.ts`, which clicks an
  answer or a tile at its middle as a point, so Playwright scrolls that point into view: a card can be taller than what
  shows of the turn's panel under its tab at its least height. The Crossroads board takes the main board's
  place, never the panel's, so it answers through it. Random answers lose early: New Caprica's game ends before the
  phase at 7 distance (none of seeds 1 to 13 reaches it), which `new-caprica.spec.ts` plays through the setups.
- `new-caprica.spec.ts`: a seeded New Caprica sandbox, brought to 7 distance by the setups: Colonial One and the
  set-aside deck before the phase, then the board in Colonial One's place with Galactica and Pegasus away and the
  Crisis deck New Caprica's, the occupation forces on their slot (`SetOccupationForcesEvent`), the Locked stack's
  popover, Galactica back in orbit (`BringGalacticaBackEvent`), and the current player made the Admiral
  (`AssignTitleEvent`), whose order to leave says what it leaves behind and ends the game with the leaving in the
  results.
- `crossroads.spec.ts`: a seeded Ionian Nebula sandbox, brought to 7 distance by the setups (`AddReachedDestinationEvent`),
  goes past 8 with the next and into the Crossroads phase. Its board takes the main board's place by itself as the
  cards are dealt, takes answers by its buttons and their keys (the others go through the panel, `answering.ts`), comes
  again as the Trial begins, shows the phase's last picture, and its switch beside the decks button swaps it with the
  main board and back.
