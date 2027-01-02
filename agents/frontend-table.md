# Frontend: the table

The game page (`TablePage`): what it shows to whom, the log, the playback and the board's answers. The rest of the
frontend is in [frontend.md](frontend.md). Places, sizes, colors and what an animation looks like are in the code alone.

## What it shows to whom

The table draws the viewer's projection ([projections.md](projections.md)). What it tells of hidden things:

- **A sandbox looks like a live table**, every hand and deck face down, and shows on hover what the players can't see
  (the `hidden` sections of `table/reveal.tsx`: hands, Loyalty and other player cards, draw piles, the top of a
  face-down discard pile, a skill check's cards). The seat its user answers for is face up (`askedPlayer`). Its
  observers (`SandboxObserver`) see the same and answer nothing: the answers, the auto-pass toggles, the anytime moves
  and the sandbox's tools are its user's alone (`sandboxUser`).
- **Hidden cards are counts**: another player's hand, a skill check's face-down cards. The log tells everyone who put
  how many in, so the check names them (`faceDownBy`), never more than its count holds.
- **A discard pile** shows its top card to everyone when it lies face up, and the cards under it to no one. Its count
  shows only to a sandbox (`DeckProjection.discardSize`): players may not count it (FAQ).
- **What the viewer learned stays at hand**: the Loyalty Cards of another player he saw, every look, whether that player
  still holds the card or not, and never which of his face-down cards it was: a mark on the back in his closed mat, the
  cards in the open one; the cost of a civilian ship he looked at.
  `knowingPlayer` is the viewer, in a sandbox the asked player; a sandbox keeps each player's looks out of sight until
  hovered (`Learned`).
- **A civilian ship** is its number in its area's pile (`civilianNumber`: by id, from 1 in each space area), in the
  pile's popover and in the answers, so a player who looked can tell the deciding one which.
- **Trauma tokens** lie face up to their owner and are a count to the others; the pool shows its size, never its
  make-up. An ally's token says who placed it, or "fate" for a pool token, and its kind only to who knows it.
- **New Caprica's stacks** show their counts, and on hover the ships the viewer looked at, without their places, as
  another Cylon may have moved one since (`stackSections`); a sandbox sees every ship, top first.
- **A secret wait** names nobody and runs everyone's time ([Labels](frontend.md#labels), `clockStore`), so `SeatTimer`
  says beside another player's time that it is only about right.
- **Names**: a player is his character everywhere (`playerName`), an eliminated one his last, "Player n" before he has one. The user in the seat
  shows only on his mat (`userName`), with whether he is connected, away, a bot or the seat vacant (`seatState`), and in
  the input panel while the game waits for him.

## The panels

- **Layout** (`table/layout.tsx`): by the room beside a board as high as the screen (`spaceOf`, which no media query can
  say), or as the user picked (`LayoutChoice`). In the `mobile` layout one panel shows at a time (`useMobilePanel`): the
  others stay mounted, `hidden`, so they keep their scroll and drafts, and the turn's panel comes by itself when a
  picker opens that only it shows (`opensBeside`), but not for one of ships, which the board takes too.
- **The turn's panel** (`turn/TurnPanel.tsx`) holds what is being resolved: the turn's card with its skill check, a die
  roll from the window before it to its result, an ally encountered, what several players pick at once (`picks`), and
  the decision (`InputPanel`). A check shows the engine's `effects` and its `standing` ("?" before the shuffle, unless
  cards went in face up: then their strength). The Crisis Cards kept in play and the cards that count as distance lie on
  the board only (`table/distance.ts`).
- **The mats** (`players/PlayersPanel.tsx`): the others in turn order, then the viewer's own, last. A seat the Trial
  eliminated stays, with the character its player left with.
  - A closed mat is a strip that tells by icons and counts what its player has (`Insignias`); the cards themselves, the
    titles' among them, are in the open one (`OpenPart` in `players/PlayerMat.tsx`), under what he is and his tokens
    (`Chips`).
  - One mat is open at a time (`players/openMat.ts`): the one under the mouse, else the one a click or a tap keeps, else
    the viewer's own (in a sandbox the asked player's, for an observer none). A click on the strip of a kept one and its
    "Close" close it; a click in its open part doesn't, as it can be one that missed a card. None opens or closes under
    the mouse while a question about the board waits (`asking`) or the notes are open.
  - An open mat is as high as what it holds, so the mats under it move as another opens. The one that opens under a mouse
    that came from above reaches down to the mouse (`reach`), or the next one would open in turn.
  - The cards lie on one another (`players/Cascade.tsx`): the one under the mouse shows in full, and a click or a tap
    keeps it so. A tap only ever does that, as the card has to be read first: what a click answers is then on a button
    under it.
  - The character sheet shows on a click on the portrait, not on hover.
- **The settings** (`settings/SettingsDialog.tsx`) hold what changes the game for everyone, which a sandbox's watcher
  doesn't have, and what only this browser does (the layout, the playback's speed, the chat's place, the bots' lines).
  - The host's tools in a standard game (`session/HostToolbar.tsx`): the undo, and the reveal of who the game waits for,
    only while the live game's input is a `Waiting`, a secret pause of others. Neither once the game is over.
  - The seats (`session/SessionPanel.tsx`), while the game runs, send room commands (`roomStore`'s `act`): take a vacant
    seat (not one without time left, `Room.outOfTime`), leave one, also to a bot, vote to hand one over, to abandon the
    game or for more time; what the host asks for passes at once. No vote, ban or "Take this seat" reaches a bot's seat,
    which only the host frees. Whoever is about to leave the bots alone is told that this abandons the game,
    which deletes it (`lastPerson`).
  - "Music" (`SpotifySetting`, the user's own, on the server) embeds Spotify's player only while it is on: otherwise the
    page asks nothing of Spotify, which the Privacy Policy says (`AboutPage`).
- **Hotkeys** (`table/hotkey.ts`): R the reference, S the settings, Q the quick lines, L the live game, P a pause; none
  typed into a field.
- **A live game's timers** (`players/SeatTimer.tsx`, from `clockStore`): none for a bot or an eliminated player; a
  vacant seat's stands still.
- **Notes** (`notes/Notes.tsx`) are only their player's ([backend.md](backend.md), `notes/`), on his own mat once the
  server sent them: neither an observer nor a sandbox has any. They open in the mat, in the place of what it holds, and
  close as another mat is opened. The store (`useNotes`) keeps what isn't saved over a close and a reconnect, not over a
  reload.
- **Report a problem** (`problem/ProblemDrawer.tsx`) goes over the game's socket (`reportProblem`), which answers
  `problemReported`, or `problemRefused` with why.
- **Results** (`results/ResultsDialog.tsx`) show once the game has ended (its `report`): the players beside two tabs,
  the story first. The table's URL is the link to share: anyone logged in watches a finished game. "Rematch with the
  same seats" is the host's, a room command.
  - The players: an eliminated one loses whatever his side (`PlayerReport.eliminated`, rule 16.4). Each has the
    achievements the game unlocked for him (`room.achievements`, each once at its last tier), four at most and how many
    more, as a first game after the achievements came can unlock dozens; hovering them tells of all. A Cylon Leader has
    his Motive Cards; the Loyalty Cards are told only by the story, as they are revealed.
  - The story (`results/chapters.ts`) has a chapter per jump, to the end of the turn of the jump, and one more for the
    turns after the last: what the turns told, the titles that changed hands, and what the resources lost and gained.
    The jump names its chapter and has no line of its own, but for an early one, which costs something. A title that is
    back with its holder by the end of the turn never changed hands.
  - The chapters and the chart of the resources under them share one axis of turns (`axisOf`), so a chapter stands over
    its turns. One too short for its words gets more than its turns' share, and the others less.
  - The statistics are the ones the profiles add up, and one nobody has a count of is left out.

## The log

`table/log/story.ts` tells the journal's scopes as lines, by turn and step, each under the player it is about;
`LogPanel.tsx` shows them as far as the table has played them. The story is built once, by `TablePlayback`, and each
line keeps the facts it tells (`told`). For a new event or fact:

- **What tells a line**: a choice is told by the event it picked, under the player who picked it (a tiebreak nobody was
  asked about and "Quick Thinking"'s card under the current player, `DECIDED_BY_CURRENT_PLAYER`). An event whose
  facts say everything (the steps, a skill check's mechanics, a roll, a result) is told by them (`toldByFacts`), those
  that change the table first (`isStoryFact`). Facts never show under a line: what its words don't say gets a line of its
  own after it, as what the fleet gains or loses, a ship destroyed (`SAY_ONLY_THE_HIT`), the Loyalty Cards an
  execution reveals or the trauma tokens it discards. The place a hit lands on goes on the line of who had the ship take
  it (`TAKES_THE_DAMAGE`), and has a line of its own where nobody chose (`placeHitOrInjured`).
- **What is left out**: a pass, so a step where nobody did anything has no header; a miracle ability left unused
  (`leavesMiracleUnused`), told as when nobody could use it; a scope that only asks; an event about no player that
  changed nothing; a send that came too late to do anything (`comesTooLate`); the jump preparation track that starts over after a jump; what the lines around it tell already: a
  launch (`SAY_THE_LAUNCH`), a look at the top card (`SAY_THE_LOOK`), a send to the "Brig" or "Sickbay" that the line of
  what sent him named (`sendSaid`), a battlestar hit after the roll that says so (`hitSaid`), the raiders of an area
  that activate, unless a player is asked what they do (`areaSaid`), the rest of an effect on ships taken one at a time
  (`ONE_AT_A_TIME`), and the answers of several players at once (`TOLD_AFTER`), which the reveal, the window's close or
  the draws after them tell. What only lets a player act (`LETS_ACT`: a move or an action granted, the order of an
  "Executive Order"'s two, "Command") has no line either: what he does with it is tagged with it, and one who passes
  leaves no trace of it.
- **Lines told together** (`table/log/joins.ts`): what several players get or lose alike (`SHARED_TEMPLATES`), with the
  cards the viewer sees; what one cause does to the fleet, on the line of the civilian ship that cost it or of the
  choice of it; the destination chosen and reached; the ships a jump takes off the board; a ship put on the Cylon Fleet
  board and the pursuit it advances. The Cylon fleet's arrival is one line of its scope. A line that has shown doesn't
  change with a later update, so nothing joins across an answer or an interrupt window (`parts`), but a launch, which
  takes the place of the "Hangar Deck"'s line once its player has said where to. A window parts the lines around it
  whether or not anyone could play there: whether he was asked is hidden from the others, and the join would tell.
- **The raiders' attacks** (`table/log/raiderAttacks.ts`, its words in `labels/raiderAttacks.ts`) that played out are one
  line each with their roll, the cards played on it and what it did, and the ones alike in a row are one together, up to
  the first that does more than miss. A click on it opens the lines it stands for. The story and the playback keep every
  line: `LogPanel.tsx` folds what it shows, each time anew, an attack only once a line after it shows, so a line folded
  never comes apart. It goes by the lines alone, never by whether anyone was asked between them. A replay from the line
  starts at its first one. The attacks in a skill check stay in its group as they are.
- **Names are as of the line**: the story follows the facts, so a line names the character a player had then, the area a
  ship was in (`followShipAreas`), who rolled the die, and the type of a ship the table no longer has (`learnedShips`).
  A ship is its type, never its id, and ships that moved alike are counted. A player shows as a revealed Cylon from the
  line of his reveal on (`cylonRevealed`), never in the lines before it.
- **Hidden cards are counted** ("puts 2 cards into the skill check": the `{$count}` of a hidden template, from the
  event's facts), by place where they go back on a deck; a card the viewer sees face up is named, as often as it is
  there.
- **Why**: what the fleet gains or loses is tagged with its cause (`table/log/resourceCause.ts`): what its own scope did
  (a civilian ship destroyed, the damage, an execution), else the nearest scope up its parents, within the turn, that
  names a card, an ability or a location. A line's tag names the card or ability it comes from when its words don't,
  also of what a card does long after it took effect in a skill check (`TOLD_SOURCES`). An only answer the server took
  is marked "automatic".
- **An ability that acts by itself** is named from its `AbilityUsed`: on the line of the event it was used in
  (`unnamedAbility`), on the line of what it moved (`NAMED_BY_THE_MOVE`) or of the event it queued
  (`NAMED_BY_THE_NEXT`), or, when nothing else shows what it did, on a line of its own (`ABILITY_EFFECTS` in
  `labels/templates.ts`).
- **A die roll** is followed through its facts as the turn's panel shows it (`followRoll`): its line says what it comes
  to, and a card played on it once the die shows gets a line of what it comes to then (`withRoll`).
- **A skill check** is a group of lines (`CheckStory`, from the viewer's facts), which folds into an overview once it is
  over: its cards as they lay at `ResultDetermined`, since the end takes them all out, and every line of what the check
  did to the game. `runsCheck` leaves out what only runs it (`CHECK_STEPS`). A title that changes hands and a character
  sent to the "Brig" always show.
- **Trauma**: a disaster splits a draw, so that its lines add up to the tokens drawn (`traumaLines`, rule 4.5.3). The
  Trial has a line per player (`trialLines`).
- **The host's tools** leave traces: an undo (`UndoLog`, the lines of what it undid are gone), a secret wait revealed
  (`WaitRevealedLog`), time added (`TimeAddedLog`).

## The chat

One chat for everyone at the table (`table/chat/ChatPanel.tsx`), from the lobby on; whoever only watches a finished game
reads it. A line names its writer by the character his seat played when he said it (`speakersOf` in
`table/log/withChat.ts`, by the facts of the entries before it), so one said before an execution keeps the executed
character, and shows him as a revealed Cylon only if he said it after his reveal. The site's own lines (`admin`: a
warning, a seat taken or left, `labels/seatChange.ts`) name no writer.

It shows apart or in the log, as the user picked (`chat/chatPlace.tsx`). In the log a message goes after the last line
of the entries that came before it (`placeChat`, by its `after`; one without a place, of the lobby or from before an
undo, by the server's times), and a person's, said after a line still to come, shows at the end until that line has
played.

- **The bots' lines** ([bots.md](bots.md#talk)) are said while the table still plays up to them, so each waits until the
  entries before it have played, or it would tell what comes (`useShownMessages` in `chat/botLines.tsx`,
  `usePlayedEntries`), and then a moment more, several one after another (`bring` in `live/chatStore.ts`): the bots
  answer at once, and who waits for an answer would miss it. What was said before the page opened shows at once. It adds
  no time to the playback or the game. They are never new or unread, and each player may hide them in this browser.
- **Talking to the bots** is for a player they listen to: not a revealed Cylon, nor an eliminated player, nor an observer
  (`useSpeaker`; `chat/tableTalk.tsx` holds what the chat's parts share). A line the bots at the table took for one of
  theirs is marked, whoever said it (`ChatLine.understood`, judged by the server as it was said).
- **The quick lines** (`chat/QuickLines.tsx`), a modal the chat's button and Q open, say one of the lines the bots
  understand, sent as any message: he picks one, reads it as it will be said and confirms it. A choice he makes in a
  line picks that line. They hold only what fits now (`momentOf` in `chat/lines.ts`), from what the player sees: a line
  about a skill check from its Crisis Card on until his cards are in, one about a card before the check until those are
  revealed (an offer only where he holds one, though it may then name another), "Strategic Planning" to who asked for
  it while he holds it, "Strategic Planning" for his own roll, a claim after his look at a Loyalty Card, a denial to
  who calls him a Cylon. An "Executive Order" he may ask for at any time ([bots.md](bots.md#answers-to-people)). A
  pledge starts from the cards he has picked for the check, on his turn or ahead of it (`input/cardsForCheck.ts`), as
  far as their colors count; the cards he is playing, which take its place once he is asked for them, from all he has
  picked.
- **The questions for the bots** end the quick lines where a bot answers: to everyone or to one bot,
  also from a click on the bot's portrait in the chat; those about a skill check only while one can still be helped
  (`questionsNow`).
- **The type-ahead** (`completionOf` in `chat/typeAhead.ts`) offers the line he most likely began to type in the message box,
  which Tab or a tap on it puts there, still to be sent. It takes the beginning of a line, some of its words in their
  order, a slip in a longer one, and the counts of a pledge in short ("hi 1", "1h 2m"). It knows the lines that fit now,
  and besides those of the quick lines the refusals, the "Executive Order" he may give, and at any time an accusation, a
  suspicion and a denial. A word that isn't in a line rules it out, and a question completes to no statement, so it never
  turns around what he typed.
- **"Say it in the chat"** (`chat/SayCards.tsx`) stands in the picker of the cards for a skill check, where a bot that
  speaks is at the table: confirming the cards says first what they are, "I'm playing ..." in his turn and "I'll add ..."
  for cards ahead. It is checked until he unchecks it, and this browser keeps the choice for every game. He may change
  the words, for these cards only: a hidden Cylon lies.
- **The answers under a bot's line** (`repliesTo` in `chat/replies.ts`): the order it asked for or its refusal in his own
  turn, a card it asked for that he holds, "I'm human" or the accusation back, and "We can pass this" to a "save". They
  stand while they fit the moment (an accusation's until answered) and he hasn't given one.

## Catching up

- **What is new** (`table/useTalk.ts`): a mark above the first entry of the log and the first message of the chat that
  are new to the viewer, never above his own words. Both stay where they are while he is there, until he clicks one or
  makes a decision (choosing his cards ahead is one), which moves both with the game that follows it. A sandbox has
  none.
  - The log's place is his last decision or click, kept per game and user in this browser (`table/lastSeen.ts`). A
    browser without one starts where the server last saw him (`entriesBy`), or at the end when the page comes from the
    lobby, where he saw the game start.
  - The chat's place is in `chatStore`, so it goes on from the lobby to the table. It moves only past what was on his
    screen: a message he didn't open stays new.
  - With the chat in the log there is one mark, at the later of the two places.
- **"Your move"** (`table/notify.tsx`): the tab's title and icon tell of it, not in a sandbox. An open tab gets no
  notification of the system's: whoever has the game open is there, for the server too, whose emails and pushes reach
  only who doesn't ([Notifications](frontend.md#notifications)).
- **The sound** (`table/sound.tsx`) plays as the game begins to wait for the viewer, as he can choose his cards ahead
  for a skill check (not one he passes with "Pass once") and again once it asks him, only while the page isn't in front.
  If he still looked at the table then, it plays as the table shows him what he is asked, should he look elsewhere by
  then. Not when the page opens while the game waits, never in a sandbox.

## Playback

The table plays what happened one log line at a time, behind the live game: each line shows with the game it tells and
the cards it moves. It never jumps ahead or speeds up by itself; "Jump to live" (or L) does.

- **Two games**: `gameStore` holds the live one, the last received; `usePlayback` (`table/playback.ts`) the shown one,
  with the one before it, the facts told since and a `version` that counts the games shown. The table reads the shown
  one (`useShownGame`, which `TablePage` puts in the table's context; `useShown` for what animates). To the live one
  belong the tokens and all that is sent, the intent, rejections, the sound and the host's tools.
- **The answers come with the move's last line**: a game that isn't the live one asks nothing (`input` is null). What
  the viewer may do unasked (`anytime`, `cardsAhead`) stays while the table plays on, and goes as soon as the live game
  withdraws it. What was asked last stays in `useLastInput`, for what must not change before the answer has played (the
  hand a sandbox holds open, the main board during an answer of the Crossroads phase).
- **A beat** (`beatsOf`) is a line with its cards and its game: the last of the update's interim games
  ([projections.md](projections.md)) up to the facts it tells, and the message's own game for its last beat. What an
  entry without a line changed comes with the next beat; its cards move in a beat of their own.
- **The player** (`table/player.ts`) is a list of beats and a cursor, without React or the DOM; how long a beat takes
  follows from what it tells (`table/lengths.ts`). It keeps what it played, the last 400 lines (`KEPT`), for "Replay
  from here", which goes back to the game before a line and plays on from it; older ones are for the replay viewer of
  roadmap E.
- **`TablePlayback`** connects the two. A tab in the background plays on; its timers come late, so it shows what is due
  by then. Less motion (`prefers-reduced-motion`), or the speed "Instant" (`table/playbackSpeed.tsx`), shows each
  message at once. After a reconnect the lines go on where the log only grew (`goneOn` in `gameStore`), and what was
  missed shows with the last one as one step; an undo drops the lines to come and shows the live game as one step.
- `table/spotlight.ts` finds what a line is about by the names of the fields of its facts and its event, so a new fact
  or event needs nothing there.

## Animations

What the game changes on the table moves or fades by one rule (`table/motion.ts`): **everything drawn from the game
carries a `data-motion` mark** that says what it is and what it shows (`ship:12`, `amount:morale:8`), in a
`data-motion-in` scope (the board, a mat, the turn, an open deck). `TablePlayback` notes the marks right before a beat
and compares them after it: a mark still there glides, a new one fades in, a copy of one that is gone fades out. So the
key names the value, and what has an animation of its own has an empty mark. A new widget needs a mark; no test asks for
it.

`flights.ts` reads which cards move from the facts: it pairs each fact that takes cards from a place with the next one
that puts cards of its kind somewhere (the Destiny deck takes the cards taken last, as a draw that empties it builds it
anew before the drawn cards go where they go), and the elements marked `data-flight` are the places (`cardFlights.ts`).
A card moves face up only for whom the facts show it. Nothing animates on a page just opened, in a background tab or
with reduced motion.

## The board

`table/board/BoardSvg.tsx` lays the components on their slots, in the board's own pixels. The `*.layout.json` files,
measured on the images, hold where everything lies, and `layout.ts` reads them: `layoutFor(objective)` gives a game's
places (`boardAnswers.test.ts` checks that every `Location` has one).

- **Earth**: Demetrius and, once it is in play, the Rebel Basestar share one box (`ShipBox.tsx`). Which of the two shows
  is the viewer's choice, kept per game in this browser (`shipView.ts`), and the table never swaps them by itself, as a
  click on its way would hit the other; the button that swaps them says when an answer names a location on the hidden
  one.
- **New Caprica**: its board takes Colonial One's place from its phase on (`newCaprica.step`). While Galactica is away
  (`OCCUPIED`, rule 14.4) its locations and Pegasus' are out of use (`AwayPlates`).
- **Distance**: the destinations lie with the Objective Card and count with everything else that counts as distance: a
  passed mission from its result on, though it is still the active one (rule 9.9.3.3, the schema's `distances`), and
  "Legendary Discovery" kept in play. "Misjump" lies there too, though it is discarded and has no distance
  (`misjumped`). A card that counts as distance lies only there.
- **Marks for the rules**: the red zone of a resource; "Critical damage" from 4 damaged Galactica locations
  (`isCriticallyDamaged`), as 6 destroy her; the loss "Preventive Policy" makes smaller
  (`TurnProjection.lossReductions`); the "Engine Room" activated, until the next Crisis Card takes its icon or the turn
  ends (`pegasus.engineRoomActivated`); a mission's result on the "Bridge" until the jump.
- **The decks** are in a dialog of their own (`DecksDialog.tsx`), only the ones the game has: the Mission deck under
  Earth, the Motive deck with a Cylon Leader or Motive Cards in the game, the Ally and Crossroads decks under the Ionian
  Nebula, the New Caprica Crisis deck beside the Crisis deck until its phase makes it the Crisis deck. The Destination
  deck shows no discard pile: its only card is "Misjump".
- **Left out**: the card being resolved, its skill check and the die (the turn's panel shows them), the damage token
  piles (only the tokens in play show) and the nukes (the Admiral's mat).

## Board answers

The board and the mats answer the pending input (`src/input/boardAnswers.ts`, `AnsweringContext`) with the same moves as
the panel ([Answers](frontend.md#answers)), and with the plays that wait for no input (`tableMoves`, the `anytime` ones).

- **Everything the moves name lights at once** (`offerOf(moves, picks)`), whatever they do: locations, ships, players,
  the cards and trauma tokens on the mats, and the pieces no field of an answer names (`input/pieces.ts`: a resource, the
  ships of a type in the Reserves, a pile, a title, the nukes, the character whose ability it is, the unmanned vipers in
  space, the occupation forces of every location). So every kind of answer about something on the board or a mat can be
  clicked there; `pieces.test.ts` lists the kinds that can't, as they are about cards and decks that lie on neither, and
  a new one goes on the list or gets its place. A location's own action is its
  "Act" chip. What every move left names while each names something else there shows as picked, not lit (the ship
  "Communications" moves, its two areas lit). An ally is a target by its token, a trauma token's kind by its button on
  the Crossroads board (`BOARD_CARDS`).
- **A click picks the target** (`clickTarget` in `input/boardClicks.ts`): the only move left is asked about, also where
  the engine takes the same answer in two orders. Of several, `AnswerPopover` beside the click lists what is left, unless
  the board asks the next part itself (`boardAsks`: they all do the same, and each has something lit). So a place that
  a viper could move to or launch to always asks which is meant. A click on a picked ship takes the pick back
  (`onUnpick`).
- **A click on a mat picks its player** only once a player is what is asked for (`asksForPlayer`): something is picked
  already, or nothing but players is lit. Until then it opens the mat, e.g. as an action starts with an "Executive
  Order" in the hand, and a button in the open mat picks him. Where the click picks him, his icons and counts open the
  mat (`.mat-has`), on a phone the only way to.
- **What is lit in a closed mat** lights its icon there, which answers nothing itself.
- **What is picked while the answer wants another component** can be reset where it is (`ResetPicks`): by the button on
  the component clicked last, or with Escape, which clear every pick. Where the popover is open its "Back" and "Clear" do
  that. Escape leaves the picks alone while the player writes or a dialog is open, and with the ships of a stack listed
  it closes only those.
- **Nothing is sent on a click alone**: the move waits in the selection's `asking` until `ConfirmMove` confirms it, by
  its button or Enter; an answer picked in the popover waits too (`answerBeside`). Escape, "Cancel" and a click anywhere
  else take it back to the picks there were; a click on another target asks about that one, and a new question clears
  it. An answer of the panel is sent at once.
- **A click that sends a character to a location shows the location** (`Destination`) beside what asks about the move,
  the confirmation or the picker of the card it costs: what hovering it shows (`locationPreview`: its card, the allies and
  trauma tokens on it as far as the viewer knows them), as the click closes the hover's own and a tap is both. It is part
  of the question: never over its buttons, and a click on it takes nothing back. Hovering the location meanwhile doesn't
  show it twice (`pinned`).
- **What it does is drawn before it is sent** (`outcomeOf` in `input/outcome.ts`, each effect found a place on the
  screen by `boardDrawing.ts`): while it waits for its confirmation, while the pointer or the focus is on its row in the
  panel or the popover (`PreviewMove`; not on a phone, where nothing hovers), and while a picker holds it whole
  (`chosen`). Only what is certain is drawn: no effect of a die, a skill check or the face of a card drawn, though a card
  that is sure to come to a mat is, face down unless the player knows it. The mats scroll to whom it is about where
  nothing in sight stands for him (`scrollMatsTo`). Words tell the rest: a move with no outcome,
  and one that does more than is drawn (a card played or discarded). Every event that gets its answers on the board has
  its line in `OUTCOMES`, or is on `pieces.test.ts`'s lists by why nothing certain shows: what is decided later, what the
  player chooses next, what only cards change.
- **A stack** of a space area with a lit ship is one target, as its ships lie too close to click one. Any stack but
  civilian ships is alike (one type, no pilot, no damage), so a click picks its first lit ship; one of civilian ships
  with several lit asks which, by number.
- **The parts an answer takes besides are picked there too**: a picker's ships, and its cards of the asked player's hand
  or the President's Quorum Cards (`pickOffer`), each copy of a card its own. A click on a ship starts its picker with
  it. The picks are the selection's `filled`, which the panel's picker and the one beside the click share, and which
  narrow no move. Cards drawn or laid aside are only in the picker. The elements of a part of several (the ships
  "Communications" looks at, the damage tokens to resolve) are picks like any other, which both pickers show
  (`boardPartGroup`).
- **An answer under the pointer or the focus** (`hoverProps`, the selection's `hovered`) also shows what it names as
  picked (`withHovered`). A row that goes away sends no leave, so whatever the pointer comes over next lets go of it
  (`useHoverRelease`). A lit target says what clicking does (`litHint`).

## The Crossroads

The Ionian Nebula's Crossroads phase plays on a board of its own in the main board's place (`table/crossroads/`):
`CrossroadsPhase`, `CrossroadsBoard`, and `crossroadsView`, a pure function of the projection, the sandbox flag and the
asked player.

- **When it shows** (`crossroadsStore.ts`): it takes the board's place by itself as the cards are dealt, once the
  battle's lines have played, and as the Trial begins; between those it stays as the viewer left it, by the "Crossroads"
  switch. It gives way to the main board while his input needs that one (`MAIN_BOARD_ACTIONS`: "Scanned"'s raiders,
  "Miraculous Return"'s basestar and viper) and comes back once what he answered has played. After the phase it stays
  until he leaves it; a table opened then shows the main board, as does an undo back before the phase. The main board
  stays mounted, so its motion and its places keep up.
- **Its answers are a second way** to the same moves, the panel keeping them: a token kind and a result without a token
  are `TraumaToken` targets, the players a result names and the President's pick player targets.
- **Hidden information**: a player's card, token and trauma lie face down to the others until the phase reveals them. A
  sandbox shows the seats as their players see them, the asked player's face up and the others' on hover.

## Hover

A pile shows what it holds in a popover (`RevealLayer` in `table/reveal.tsx`), an image its preview (`ArtPreview` in
`art/Art.tsx`). A click anywhere closes them, and one on them does nothing else (`art/closeOnClick.ts`), but for a mouse's
on what the popover shows for: a character's sheet can lie over his portrait, which is there to click. The popovers with
controls (the board's answers) and the modals stay.

On a touch screen a tap is the hover. It opens on its pointerup (`isTap`), not by the mouseenter the browser emulates,
which comes only when the tap lands on another element than the last tap did, and which React drops after a tap on
something that went away. Of elements in one another the innermost's opens (`tapOpener`), as a mouse enters it last.

## Reference

`reference/ReferenceDrawer.tsx`: every card by deck with a search, the character sheets, the lines of succession (the
schema's), the rulebook's sections, cheat sheets and what left the game. The trauma tokens' secrecy is a rule the table
leaves to the players (rule 3.2.7), so it says it here. `labels/rules.ts` indexes the in-scope articles of the combined
rulebook and its Appendix by page, and gives each kind of input the article to read (`ruleFor`). It names things and
points to the article, never repeats the rulebook's text; section names and cheat sheets are in our words.

## Art

`src/art/`: the images of the assets ([assets.md](assets.md)), a folder per enum and a file per constant (a Skill Card
as `TYPE_value`, a dial as `RESOURCE_value`), and folders for what no enum names (`Title/`, `Token/`, `Back/`, ...).

- `images.ts` finds them through `assets.ts` (`findAssetUrl`, the newest version) and gives an `ArtRef` per component
  (`cardArt`, `skillCardArt`, `characterArt`, `locationArt`, ...), or `null` where there is none: the UI then shows the
  name. `refs.ts` finds what an event, a fact or an option names through the schema, for the log and the input.
- `Art.tsx`: `CardTile` is a `tile` for a face-up card and a `tile back` for a face-down one, by which the lobby's e2e
  checks that nobody sees another player's cards.
