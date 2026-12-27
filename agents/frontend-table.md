# Frontend: the table

The game page (`TablePage`) and what it draws. The rest of the frontend is in [frontend.md](frontend.md).

## The table

- Layout (`table/layout.tsx`, `useLayout`, a class on `.table-main`): the board never gives way to the panels. Beside
  them it is as high as the screen: `sides` (a column on each side, 340px and 300px at least, 520px and 440px at most),
  `wide` (the log in a column of its own, 560px at most, the chat open, or in the log), `zoom-board` (the sides at their
  least widths, the board as wide as they leave it, scrolling down its column, `.board-view`, under the gear and the
  glow); past their widths at most the rest goes into margins outside the columns; `mobile` shows one panel at a time across the
  whole screen, scrolling inside it, never the page: the mats, the chat (when it is apart), the log (with the chat in
  it, when it is), the board (as in `zoom-board`'s column, as wide as the screen; the one open when the page loads) and
  the turn with the "At any time" panel. The others stay mounted, `hidden`, so they keep their scroll and draft, and a
  card from one of them doesn't fly (it has no box). A switch floats over the screen's bottom right
  (`table/MobilePanels.tsx`, `PanelSwitch`), two arrows on its face: a tap or click opens a native popover with "Back
  to games" (`/play`) and "Settings" (with the gear's count, `settingsAttention`), which are otherwise only on the
  turn's panel, then under a line the panels in that order (`mobilePanels`) with their icons (the fuel's battlestar for
  the board, a sand clock for the turn), and last a muted hint: "Double tap for previous" ("Double click" when a mouse
  opened it). A double tap, or a mouse's double click as the system times it, goes back to the panel
  open before (`useMobilePanel` keeps it). It is red while
  the game waits for the viewer away from the turn's panel, with the chat's count away from the chat's (`useTalk`'s
  `open` follows that panel). Each panel leaves room for it at its end (`--switch-room`). The panels have no edges or cut
  corners there, but the turn and the decision keep their red edge while the game waits for the viewer. It is Auto's
  choice on a phone, in portrait or landscape, which is how the table plays on a phone. `stacked` lays the board across
  the screen's width with the panels under it, the page scrolling; Auto never picks it, only the user does. The
  settings' "Layout" picks one (`LayoutChoice`, kept in this browser, `frakkin:layout`), or "Auto": `wide` where its
  columns have room to grow, then `sides`, then `mobile`. A layout the screen has no room for beside a board as high as it (`spaceOf`: the screen's width less the
  board's, which no media query can say) can't be picked, and one picked earlier gives way to Auto's until the room
  comes back. The styles are the "table" section of `styles.css`. Without a mouse (`any-pointer: fine` doesn't match),
  a long press opens no menu on the table (`TablePage`'s `noMenuWithoutMouse`, and `-webkit-touch-callout` for iOS).
- The turn, the decision, "At any time", the log, the chat, the mats and the Crossroads seats lift off the space by a
  shadow, which stays the same under the pointer (the turn and the decision cast it as one panel). Their edge is a
  layer of its own (`::after`) rather than the box's background, as a clipped box would cut its shadow off; a mat or a
  seat to pick glows amber (`--pop-glow`). The sides leave room beside the panels for it. Not in `mobile`. The
  website's panels (`.site .panel.cf`) share the rule.
- Left column: one panel for the game, the turn and the decision, the "At any time" panel while there is something to
  do, then the log. The column doesn't scroll as a whole (but in `mobile` and `stacked`): the panel takes what it
  needs and gives way down to 12rem (its content, when that is less), the log keeps at least three of its lines and the
  chat's box to write in (the chat in its place as high) and takes the rest. The panel's first row is `TurnTab`: the
  "←" and the logo, a link back to `/play`, the game's name, the connection while it isn't open, the reference's book
  and the settings' gear. It stays, while the rest of the panel scrolls as a whole under it (`.turn-scroll`), and a new
  input brings the decision's top back under it where it went past it (`InputPanel`). The rest is `TurnPanel`: the
  turn's number, the current character and the acting one, the
  steps, under them the play-by-play's controls (but in `mobile`, [Playback](#playback)), the ally the current player encountered this turn leading the turn's cards until his Movement step ends
  (`TurnProjection.allyEncounter`, Ionian Nebula: its token flips over, with a shadow, on the icon of the result it
  picked, which is lit, at the same place on every Ally Card, a disaster between the two, `EncounterMarks`), in its
  place and on top the ally a player drew while he puts his token on it (`allyToPlaceOn`: the last ally in play without
  a token, in any step), and the skill
  check beside the turn's Crisis Card: the colors that count and what changed how they count (the
  engine's `effects`), the strength against the partial pass and the difficulty with the engine's other marks (Iron
  Will's "no fail" and "−1 morale", A Second Chance's "miracle"), shown in the engine's `standing` ("?" before the
  shuffle, unless cards went in face up: then their strength), then every group of its cards (played before, face up
  until the shuffle, face down until the shuffle, without the face-up ones, matching, not matching, abilities resolved).
  The piles name who put a card in face up (`pilesByPlayer` in `table/skillCards.ts`: his portrait before his cards),
  after the cards nobody is known to have played, the Destiny cards, which have no portrait; the frames before the
  shuffle name each player the same way, all in one line (`PlayerGroups`), which wraps between the players where it
  is out of room, never between a portrait and its cards. The face-down frame names
  who put how many in the same way, his backs (`FaceDownFrame`): the log's placements of the check the table
  shows (`CheckStory.faceDown`, `useFaceDownBy`), as many as its count holds (`faceDownBy`), so it never runs ahead of
  the playback; only the backs where the log knows none. Hovering a frame shows its whole group in the popover
  (`Frame`'s `reveal`, `revealByPlayer`): each player's cards under his portrait and name, large (`RevealSection`'s
  `portrait`), after the ones nobody is known to have played ("Put in face down" in the piles, "Destiny" among the
  face-down backs); the backs of what the viewer may not see, and in a sandbox the faces too. A die roll has its frame
  from the window before it to its result, named by what it is for ("Die roll · Food Rationing", the card on hover:
  `rollParts`), with the die and the cards that changed it. While several players
  pick their draws or discards at once (`picks`, [Projections](projections.md)), a frame lists them all
  (`Picks`): who decided, with a back per color he draws and its count, or "draws nothing", or with the cards he
  discards, named and as tiles (large on hover), and an amber "deciding…" for whom the game still waits for. A row is as high as the cards from the start, so nothing
  moves as a player decides. It shows without any card or check above it too, as at the starting Skill Cards. Its bottom is the decision
  (`InputPanel`) and its prompts, with the auto-pass toggles ([Answers](frontend.md#answers)) and the pause line.
- Settings: a gear over the board (`table/settings/SettingsButton`) opens a modal (`SettingsDialog`, `useSettings`; a
  `table/TableDialog`, as the auto-pass toggles' `AutoPassDialog` is, at the end of `TablePage`'s `main`, as `.table-main`'s size containment would hold a fixed backdrop in it; in the page
  while closed, so the sandbox's open Setup and its pick stay; Escape, a click outside, its ✕, or the results or a drawer opening
  close it; a card's or character's preview and a pile's popover lie over it) with what
  is about the game rather than its play, in two columns, one over the other where the window is narrow: what changes
  the game for everyone (the sandbox's tools, the host's, the seats), which a sandbox's watcher doesn't have, and
  "Display", what only this browser shows, over the user's "Music". Its buttons are 42px high (`.settings-dialog .toolbar`), those that can't be
  taken back red (`.danger`), a column's last ones set apart (`.settings-foot`). In its head the game clock (`GameClock`, the room's `startedAt` to its `endedAt` or the
  browser's now, ticking only while the settings are open; worded by `labels/clock.ts`, days in front of a game played
  over days). Its sections: the sandbox's tools for its user (`sandboxUser`, not for its observers; among them "Let the bot answer"
  while a seat is asked: the `botAnswer` command, and the bot's policy and reason under the tools, `sandbox/botAnswer`),
  the host's in a standard game
  (`table/session/HostToolbar`: "Undo", which `TablePage` sends as the sandbox's does, and "Reveal who the game waits
  for", enabled only while the live game's input is a `Waiting`, a secret pause of others; not once
  the game is over, by the room's status or the game's `outcome`, whichever comes first), the seats of a standard game
  (`table/session/SessionPanel`: each seat's character with his token, and user, "Take this seat" for whoever holds none, votes to
  hand a seat over or to abandon with their tally, the host's "Hand over", "Ban" and "Abandon the game", which pass at
  once, "Leave my seat" and "Leave to a bot…" (a preset, `BotMenu`), "Leave the table", the host's "Give to a bot…" on a
  vacant seat and "Remove bot" on a bot's, which no vote, ban or "Take this seat" reaches, in a live game "Vote for 30
  more minutes" and the host's "Add 30 minutes", and "out of time" in place of "Take this seat" on a vacant seat with
  none left (`Room.outOfTime`), all only while the game runs;
  the confirmation of the last person's leave, and of the host's hand-over or ban of him, says the game is abandoned
  for everyone, the bots not playing on alone (`lastPerson`); sent over the game's socket as room
  commands, `roomStore`'s `act`, whose refusal shows under the seats), "Display" with the table's "Layout" (`LayoutSwitch`:
  Auto, Wide, Sides, Mobile, Stacked, Zoom board, a tile each with a picture of where it puts the board and the panels,
  `LayoutPicture`; Auto's is the layout it picks now), the "Playback" (`PlaybackSpeedSwitch`), the "Chat" (`ChatPlaceSwitch`,
  not in a sandbox, by the room's `mode`, for its watchers neither: Apart or In the log, see [The chat](#the-chat)), each a `Setting` with a line under it on what is chosen, as a phone shows
  no titles, and under them how to
  make the text larger with the browser's own zoom (`ZoomHint`, the device by `zoomDevice` from the user agent and the
  touch points, `src/device.ts`, worded by `labels/zoom.ts`: the keys on a computer, since the table sizes its text in pixels, which a
  browser's font size leaves alone, or the steps through each phone or tablet browser's menus), "Music", only On and Off
  (`SpotifySetting`, off by default; the user's own, on the server: `spotify` in `Me.settings`), then "Report a problem".
  On, it embeds Spotify's player with one playlist, which plays on while the settings are closed, as they stay in the
  page. The click that turns it on also plays it: the embed's address has no autoplay, so the page answers its `ready`
  message with the `play` command of Spotify's iFrame API, without loading Spotify's script. A table opened later has
  the player silent, and asks nothing of Spotify until the settings open (`loading="lazy"`); while it is off, nothing at
  all, which the Privacy Policy says (`AboutPage`).
  The notifications are on the site's settings page ([Notifications](frontend.md#notifications)). The gear counts the vacant seats and open votes, which need the players while the seats are out of sight.
- Right column: the players' mats (`PlayersPanel`; the viewer's own first, then the others in turn order from his):
  title badges (the assets' `TitleIcon/`), the Mutineer's badge with his insignia (`MutineerIcon/`, `MUTINEER_ICON`),
  the nukes beside the Admiral, the sheet's skill set (a revealed Cylon draws 2
  of any colors). Another player's hand is only a count (`SkillCardBack`), like the face down cards of a skill check.
  When the viewer saw one of a player's Loyalty Cards (he looked at it, or its holder showed everyone a Final Five
  card), that player's Loyalty pile is marked as known (`--known`;
  `knowingPlayer`: the viewer, the asked player in a sandbox), and hovering it lists "Loyalty Cards seen": every
  look (a Final Five card once), whether he still holds the card or not, never which of his face down cards it was. A sandbox keeps each
  player's looks out of sight until hovered (`Learned`; a civilian ship by its number and area, with its cargo).
  Under the Ionian Nebula a mat holds its player's trauma tokens (`TraumaPile`): their back with the count, face up to
  him as his cards are. A seat the Trial eliminated stays, dimmed, with an "Eliminated" badge.
- A player is named by his character everywhere (`playerName`), "Player n" before he has one; the user in the seat shows
  on his mat (`userName`, from the room's seats), with whether he is connected, away, a bot (a red light sweeping a dark slot, `.bot-visor`, never
  away) or the seat vacant (`seatState`, `SeatPresence`), a muted grey "host" chip on the host's seat (`hostSeat`;
  none while he only watches, nor in a sandbox), and after the input panel's heading while the game waits for
  his seat (`.input-who .user`, small and muted, giving way before the heading wraps). The input panel says so under the
  pause when the game waits for a seat that is away ("dana (Laura Roslin) is disconnected …"), vacant or a bot's,
  and names the bot it waits for ("Steady Bot 1 decides for …") instead of the user after the heading.

## The log

`table/log/LogPanel.tsx`, the story in `table/log/story.ts`.

- Every turn stays open (named with its current player), grouped by step (`StepChanged`; a step without a line has no
  header), each header with the time the step began in the viewer's zone ("PREPARE FOR JUMP 13:45", the `at` of the
  scope that changed it, `timeOfDay`; the date on hover; none in a game stored before the times were). Each scope is a
  line, led by its player's portrait and name; an event about no player (no `playerNumber`) has no name and an empty
  portrait's place, so its words line up with a player's. The traces of the host's tools are led by a red glyph
  (`art/Glyph.tsx`, `HOST_GLYPHS`) instead of a portrait, whether the host holds a seat or not: an undo by an arrow turning
  back (`UNDO`), a reveal by an eye (`REVEAL`), added time by a timer (`TIMER`), also when the players voted for it.
- The end of a skill check is one line, "The skill check cards are discarded" (`SKILL_CHECK_DISCARDED`), which names
  and pictures none of them: they fly to their discard piles. Its shuffle has no words: its line is the overview's rows
  of the piles it sorts the cards into, "Matching" and "Not matching", each card under the portrait of who put it in
  face up after the cards nobody is known to have played (`withPiles`, `checkPiles`, `LogLine.piles`, `PileRows`).
- The "Engine Room" giving a Crisis Card the "prepare for jump" icon shows the icon in its words (`{!JumpIcon:...}`,
  `jumpIconArt`), and has no line for a card that prints the icon already (`isQuiet`, `printsJumpIcon`).
- A skill check's lines are a group (`CheckGroup`), "Skill check: Crash Landing" over them, from the scope that records
  `SkillCheckStarted` to the one that records `SkillCheckEnded` (or `GameEnded`). The story tags each line with its
  `CheckStory`, built from the viewer's facts: the cards played before it (the reveal's `revealed`, less what a tiebreak
  sends back), how many cards each player put in face down (`faceDown`: his where they leave his hand right before,
  the Destiny deck's and Reckless's by nobody, the ones he shows left out, as the projection leaves them out of its
  count; `followFaceDown`), the matching and not-matching piles, by who put a card in face up as the turn panel's are, all as they
  lay at `ResultDetermined` (the end takes every card out to discard it), the interrupt cards played before
  `ResolveSkillCheckResultEvent`, the strength and the result. The action that starts a location's check stays above
  the group, as does the choice of a Crisis Card's top (or "Moral Compass" changing it), which records nothing but the
  start; the line its facts tell that only says a check begins is the title (`checkPart: 'start'`, `onlyStarts`). The group is open while the
  check runs and can't be closed. Once it is over and its last line has played, it folds on its own after a moment
  (`FOLD_AFTER`) into its overview (`CheckOverview`: the target, "Played before", "Face down" by player with as many
  backs, a thin rule, the piles, the interrupts, the strength and result; its cards lie half over each other, each right
  of the one before it, in the shuffle's line too; hovering a row's cards shows them all in the popover as the turn
  panel's frame of the group does, a player named by the character he had then, `CardsRow`, the face-down backs only
  where a player is known) and, under a rule, every line of what the check did to the game, before its result
  too (`checkPart: 'effect'`). `runsCheck` leaves out what only runs the check: its steps (`CHECK_STEPS`: the reveal
  and tiebreak of the cards played before it, the Destiny cards, the shuffle, "Dradis Contact takes effect", the
  Treachery cards Reckless draws, the total, the result, Political Prowess's, the discard), cards played into it (from
  a hand or a deck, Force Their Hand's face-up card), decks drawn, stacked and shuffled for it about nobody (the Destiny
  deck refilled, Trust Instincts' cards), the interrupt cards of its windows with the pass Change of Plans replaces, and
  a choice the viewer doesn't see. A title that changes hands and a character sent to the Brig always show. A Better
  Machine's line says how many Treachery cards it shuffles into the Destiny deck (`treacheryShuffledParts`), which its
  facts alone tell as cards on top of the deck. The Treachery cards a Reckless card draws into the check are tagged
  "Reckless", the word of the turn panel's chip (`TOLD_SOURCES`), as their facts tell only the draw. Each ability says
  that it takes effect as it resolves ("Iron Will takes effect"), also one that does nothing until the check is totaled,
  and never under the current player who picked it among several. What it does then names its card, which an ability may
  have taken out of the check since: the tags of Iron Will's morale loss, of Install Upgrades' draw and of A Second
  Chance's token (`TOLD_SOURCES`), and "Iron Will prevents the fail result". A log that came whole shows a finished check folded. A click on the title switches between the overview and all the
  lines, holding the title in place (`useFollowBottom`'s `keep`). While it is folded, the chat said during the check
  shows after it, and the red line above it.
- The choice of a character names the user in the seat ("User123 chooses William Adama", `namesUser`, "Player n" in a
  sandbox), and so does the setup's line of who starts, after "The game is set up" ("User123 is the starting player",
  from `StartGameEvent`'s `CurrentPlayerChanged`, which is told nowhere else). An undo's trace (`UndoLog`) is a line of
  its own where the undo went back to: "Host used undo to rollback the game", "Host" in the name's place (`namedAs`);
  the lines of what it undid are gone. A reveal's (`WaitRevealedLog`) is told alike: "Host revealed that the game waits
  for Laura Roslin" (`waitRevealedParts`), and so is a live game's added time (`TimeAddedLog`, `timeAddedWords`): "Host
  added 30 minutes to everyone's time" or "The players voted to add 30 minutes to everyone's time". Either comes as an
  update whose game is the one the table has, so `gameStore` keeps that game and its `version` (`onlyTraces`), and with
  them what the asked player picked so far.
- A title shows its insignia in front of its name, never its holder's portrait ("The [insignia] President draws a
  Quorum Card", `titlePart`). The Mutineer card shows the Mutineer's insignia in front of its name and of the words "the
  Mutineer card" (`{!LoyaltyCard:MUTINEER}`, `mutineerIconArt`). A space area of Galactica's or of the Cylon Fleet
  board has its icon in front of its name wherever a line names it: a hexagon wider than high cut into the six as the
  boards lay them out, the area in dradis blue (in the Cylons' red on the Cylon Fleet board) and the others gray
  (`spaceAreaArt`, `partIcon`'s `Location`; the
  viper's activations, `activationParts`, and the fleet placement's roll, `rollOutcomeParts`, too). A ship's space area is the one at the time of the line: every move names
  where the ship leaves, the area it is in ("Raider moves from Space 3 to Space 4", "moves Viper from Space 2 to Space
  1", "Viper returns from Space 4 to the Reserves", "Civilian ship goes from Space 3 back into the deck", Dee's "moves
  Civilian ship from Space 2 to Space 1", "brings Assault Raptor back from Space 2 to the Reserves") or the Reserves
  ("launches a Viper from the Reserves to Space 2", the fact's "Viper launches from the Reserves to Space 5–6") or the
  supply ("Raider launches from the supply to Space 4"); a ship destroyed says where it was ("2 raiders are destroyed in
  Space 4", "destroys Civilian ship in Space 3", "Viper is destroyed in the Reserves", "Centurion is destroyed aboard
  Galactica"; `destroyedAt`), and a
  viper's escort the area its civilian ship leaves ("escorts Civilian ship from Space 4 with Viper"), which the story follows by
  the `ShipMoved` facts (`followShipAreas`, the context's `shipArea`), as the deck it goes back into places it nowhere.
  An attack names the area of the ship attacked, which a ship it destroys no longer shows ("attacks Raider in Space 4
  with Viper", "Raider attacks Viper in Space 4", "has Galactica fire at Basestar in Space 2", "targets Basestar in
  Space 2 from Pegasus CIC"), and one on Galactica its attacker's ("Basestar attacks Galactica from Space 2").
- A choice is told by the event it picked, under the player who picked it (a tiebreak nobody was asked about under the
  current player, `KEPT_BY_CURRENT_PLAYER`). Left out: a pass (`NoOpEvent`), so a step where nobody did anything has no
  header, a miracle ability left unused (`leavesMiracleUnused`: what "Secret Destiny", "Moral Compass",
  "Modifications" or "Escort" picks when it isn't used is told as when nobody could use it), the scopes that only ask,
  the grant of "Maintenance Engineer" and of an Executive Order (`SAID_GRANTS`: "takes another action", "plays
  Executive Order 1 on ..." and the move or action that follows tell it; the other grants keep their "may take an
  action"), an event about no player that changed nothing, the rest of an effect on ships taken one at a time, queued under it as
  the same event with one less or with the ships done so far (`ONE_AT_A_TIME`: "2 vipers are damaged" says it, never
  "1 viper is damaged" after the first, and Dee's "moves civilian ships" isn't said again after each move, whose choice
  is told by the move it makes first, `firstOfOneAtATime`: "moves Civilian ship from Space 2 to Space 1"), a random
  discard from an empty hand
  (`DiscardRandomSkillCardsEvent` without a `PlayerFact.CardsLost`), the
  answers of several players at once (`TOLD_AFTER`: to an interrupt window, the cards played before a skill check, a draw
  or a discard picked at once with others), even the actor's own: what follows them tells them. A draw whose cards come
  with the pick is told by it (`drawsAtOnce`).
  An event whose facts say everything (the steps, a skill check's mechanics, a roll, a result) is told by them, each
  under the player it is about. A destination is told by its `DestinationReached`, and "Misjump", which has none, by its
  event: "The Destination Card is Misjump, and another one is drawn". The reveal of the cards played before a skill
  check names them by who played them (the fact's `revealed`; no line when it names none), and the close of an
  interrupt window tells each card and ability as its player's play ("plays Strategic Planning 4 for +2", "plays ...,
  which goes back to the hand", "uses FTL Operator", also when it waits for the next roll), a card a tiebreak sends
  back on its own line. A die
  roll's line says what it comes to, not what it is for nor which cards changed it, which the lines above say: "The
  die shows 5, and is modified to 7: success" (`{$result}`, `{$outcome}`; "The roll counts as 8: hit" where "Hotshot"
  or "Longshot" sets it), led by the portrait of the player who rolls it (`DieRollStarted.roller`, `DieRollerChanged`; the actor of its scope in an older journal), without his name
  (`portrait`). The story follows the roll through its facts as the turn panel's die frame shows it (`followRoll`),
  and a card played on it once the die shows ("Calculations") gets a line of what it comes to then, after its play:
  "The roll is modified to 6: success" (`withRoll`). Cards put
  into a skill check face down are counted for whoever doesn't see them ("puts 2 cards into the skill check": the
  `{$count}` of a hidden template, from the facts' `SkillCheckFact.CardsPlaced`, `cardsIntoSkillCheck`), and a play of
  none says so ("puts no cards into the skill check"), among the check's lines, never under its folded overview. Cards
  put back on a deck are counted by place ("puts 2 cards back on top of the Crisis deck, and 1 at the bottom":
  `{$onTop}` and `{$toBottom}`, `cardsPutBack`). The draws in a row are one sentence with where their cards went, also
  across the reshuffle of a pile they emptied, which is told after them (`factSentences`' `pair`). The Destiny deck
  built anew once a draw empties it is
  one sentence, "The Destiny deck is rebuilt" (`factSentences`, `rebuildLength`: its shuffle holds only the cards just
  put on it, unlike Treachery cards shuffled in), told after the draws it comes between, which still say where their
  cards went ("2 Destiny cards go into the skill check"). A Skill Card deck reshuffled to build it says so. The
  setup's first build (`CreateDestinyDeckEvent`) has no line.
- A resource the fleet gains or loses is tagged with why ("The fleet loses 1 morale [Riots]",
  `table/log/resourceCause.ts`): the nearest scope up its parents, within the turn, that names a card, an ability or a
  location, the check's card for a skill check's result; for a loss first what its own scope did, the civilian ship
  destroyed, the damage to Galactica, the execution, the elimination or the Personal Goal. "Major Victory" goes by its
  result (`INTERRUPT_RESULTS`), as the scopes of an interrupt card lead up to what it answers.
  A civilian ship destroyed that carried nothing says so, "The fleet loses nothing [Civilian ship]", by the cargo the
  table shows of it (`carriedNothing`), as no fact records it.
- An only answer the server took is marked "automatic"; a tag names the card or ability a line comes from when its
  words don't. A look at the top card joins the line of what queued it where that line says it already (Recon's
  "looks at the top Crisis Card", Human Fleet's: `SAY_THE_LOOK`), which then flies and names its card ("looks at the
  top Crisis Card: Riots"). A launch
  (`LaunchViperEvent`) is told once (`launchSaid`): its line takes the place of the one before it of what queued it
  where that one says no more (`SAY_LESS_THAN_THE_LAUNCH`: the Hangar Deck's "launches in a viper", an activation, the
  CAG's pilot action, whose "acts again" the action it grants says), and joins the line of a card's or the CAG title's
  that says it with them (`SAY_THE_LAUNCH`: Combat Veteran, Protect the Fleet, the title passed). A ship is named by its type, never its id (it means nothing on the table), and ships that moved alike
  are counted ("2 raiders move to Space 4", `countedShipParts`); Ragnar Anchorage's line counts the ships its repairs put
  back into the "Reserves" ("2 vipers and Raptor are repaired at Ragnar Anchorage", `ragnarAnchorageParts`), and a
  Repair card's the location its fact repairs, which the event leaves to where its player stands ("plays Repair 1 and
  repairs the Engine Room": `{$location}`, `repairedLocation`; an answer says "a location"). The table knows the type of a ship that left the
  board too: the projection lists the Cylon supply's ships (`CylonSupply.ships`) and the destroyed ones. A centurion
  back in its supply or a civilian ship back in the deck, which it doesn't list, is named by the type a typed field
  of the log or its move gave it (`learnedShips`: `centurionId`, a `civilian` field), and "a ship" without one.
  A pilot who launches is the object of his line ("launches herself in an Assault Raptor from the Reserves to Space 2"), and a pilot is
  pictured by his piloting token, not his portrait (`LOG_VALUE_ART`). A draw of allies names only each ally that joins
  the board, not the Ally deck nor the allies set aside (`ALLY_DRAWS`), and leaves its location to its card. An ally named in a
  line has its round token in front of its name, as a character his portrait (`partIcon`), the drawn one named after
  the colon too (`cardNamePart`). An encounter's line takes the words of its `AllyEncountered` fact (`TOLD_BY_FACT`),
  which tell the token it reveals and who placed it ("encounters [ally] Saul Tigh and reveals [token] a benevolent
  token, placed by [portrait] Laura Roslin", "placed by fate" for a pool token, nothing of a token for an ally that
  came without one). The placer keeps his portrait on his own line too (`{placedBy|portrait}`), where a player named
  again otherwise goes without it (`withoutOwnPortrait`). A pilot taken off his ship has no line: the ship
  leaves space with him, which its move tells ("Assault Raptor returns from Space 2 to the Reserves", then "is sent to the Brig"; `isQuiet`).
  Trauma tokens are counted and pictured in the words (`traumaTokenParts`, `{tokens|pictured}`), never beside the line
  (`lineArt`): each one the viewer sees by its face, also where a kind comes more than once, the face-down ones as "3×"
  and their back ("draws 3 starting trauma tokens: 3×[back]"). A disaster splits a draw (`traumaLines`, `traumaRuns`), so
  that its lines add up to the tokens drawn: "draws 1 of 3 trauma tokens", "draws a disaster", and for a Cylon "draws 3
  more trauma tokens, the 1 left and 2 for the disaster" (rule 4.5.3); among the starting tokens the rest are "2 more
  starting trauma tokens". A disaster taken from "Sickbay" or the "Brig" is on the line that takes it. The tokens an
  executed human or an eliminated player discards have a line of their own (`losesTrauma`), and the Trial has a line per
  player, what he shows and what he discards of it (`trialLines`).
  A line that spends miracle tokens ends with one per token (`tokensSpent`): a miracle ability's ("Broadcast" 3), the
  tokens an executed player or a revealed Cylon discards, but not where its words show the token ("activates Hybrid
  Tank for the miracle token"). A roll ability's tokens, spent as its window closes, join its line "uses Longshot"
  instead of a line of their own (`withTokensSpent`).
- A card the viewer sees face up is named, never pictured after the line: the images its words name already go
  (`withoutShownArt`), and the words name the others after a colon ("draws 1 Politics card: Consolidate Power 2", "The
  President draws a Quorum Card: Encourage Mutiny", a card a player puts into a skill check for himself). The back of a
  card nobody sees stays pictured ("draws a Mutiny Card" and its back), and so do the tokens, the ships, the locations
  and a character's sheet for his ability (`isCardFace`). A Skill Card named in the words, a type of them ("Iron
  Will") or a color ("1 Politics card") shows its color as an edge and a tint behind its light name, like the card's
  color band (`Part.skillCard`, `.skill-card`; `Part.skillColor`, `.skill-type`; in the auto-pass dialog and its
  defaults too), so a Leadership card doesn't read as good news nor a Piloting card as bad news, the tones' bold green
  and red words.
- The facts never show under a line, in a sandbox neither: a line told by its facts alone (`toldByFacts`) says those
  that change the table first (`isStoryFact`; a ship destroyed, damaged or launched counts, and a basestar's damage
  token, which stays before the destruction its last damage brings: "suffers Critical Hit", then "is destroyed"). What the fleet gains or
  loses gets a line of its own after the line of its scope ("is executed", then "The fleet loses 1 morale"; a loss that "Preventive Policy" makes smaller first says "Preventive Policy saves 1 morale", which a
  loss of 1 says alone), as does a location hit and a character sent to "Sickbay" where the line's words don't name the
  place (`placeHitOrInjured`: "has Galactica take the damage", then "The Engine Room is hit" and "William Adama · is
  injured and goes to Sickbay"), a ship destroyed by an event whose words say only the hit (`SAY_ONLY_THE_HIT`: "The
  nuke hits Basestar", then "Basestar is destroyed"), an interrupt card a tiebreak sends back, and the Loyalty Cards a player reveals where his
  event doesn't name them ("is executed", then "reveals You Are Not a Cylon and ...", which then names a Final Five card
  among them; the scope's line pictures none of them again, nor the Loyalty Card back of their discard).
- The log follows the newest entry until the user scrolls up (`useFollowBottom`: only a scroll up leaves the end, since
  a scroll event arrives a frame late).
- The log shows the story as far as the table has played it (`table/playback.ts`, see [Playback](#playback)): the lines
  of an update come one after another, each sliding in lit; a log that came whole (a page opened, an undo) shows at
  once. The story is built once, by `TablePlayback`, and each line keeps the facts it tells (`told`).

## The chat

The "Chat" switch (`ChatToggle` in `TablePage`) puts the chat in the log's place and counts what came since it was last
open; a wide screen has no switch, the chat stays open. `table/chat/ChatPanel.tsx`: one chat for everyone at the table;
a message shows the character of the seat its writer held in amber, then his name (or his name and "observer"), and the
time as the log's steps show theirs ("13:45", `timeOfDay`, the date on hover). The character is the one the seat played
when he said it, as the log's lines name theirs (`charactersSaid` in `table/log/withChat.ts`: by the facts that gave and
took it in the entries the log places before the message), so a message said before the setup or between an execution
and the next choice has none, and one said before an execution keeps the executed character. An `admin` line, the site's own (the
warning that a lobby or a game is deleted soon), shows as on the play page: the site's mark, its name in dradis blue and "admin";
so does a seat line, which tells who took a seat or left it, the seat by its character then ("Dee left Laura Roslin's seat.",
`labels/seatChange.ts`), or a lobby's, which has no seat, by the table ("Dee sat down at the table."), and the site's
lines in a row go under its name once (`continues`). It starts in the lobby
(`RoomPage`), where a line names only its writer. Enter sends (500 characters
at most), Shift+Enter breaks the line; whoever only watches a finished game reads it. A refusal (too long, too fast)
shows under it.

The settings' "Chat" (`table/chat/chatPlace.tsx`, kept in this browser for every game, `frakkin:chat`) puts it "Apart",
the default, as above, or "In the log": then there is no switch and no chat panel, on a wide screen either, and the log
shows each message among its lines, with the box (`ChatCompose`) under them. A message goes after the last line
recorded at or before it (`table/log/withChat.ts`, `placeChat`: the message's time against the `at` of each line's
entry, which the server keeps to the second; a line without one, from a game stored before the times were, counts as
before every message), the lobby's before the first line. One said after a line still to come (`hidden`, see
[Playback](#playback)) shows at the end until that line has played, so the lines it came after slide in above it.
The log then has one red line for both (see [Catching up](#catching-up)).

## Catching up

- What is new (`table/useTalk.ts`): a red line, "new" (`table/NewMark.tsx`), goes above the first entry of the log and
  above the first message of the chat that are new to the viewer, never above his own words. Both stay where they are
  while he is there, until he clicks one, which moves it to the end, or makes a decision (choosing his cards ahead for a
  skill check, or taking them back, is one), which moves both with the game that follows it.
  - The log's place is his last decision or click, kept per game and user in `localStorage` (`table/lastSeen.ts`,
    guarded). A browser without one starts where the server last saw him as the page opened (`entriesBy`), and at the
    end of the log when the page comes from the lobby, where he saw the game start.
  - The chat's place is in `chatStore` (`seen`), so it goes on from the lobby to the table. It starts where the server last
    saw him as the page opened, so a reload counts as having seen the chat. It moves only past what was on his screen
    (`read`): a message he didn't open stays new, and in the switch's count.
  - With the chat in the log there is one line, at the later of the two places: above the first new entry or message
    after the last entry or message he has seen, so what comes before that counts as seen. A click moves both.
  - A sandbox has neither.
- "Your move" (`table/notify.tsx`): while the tab is hidden and the viewer is asked, the tab's title flashes "▶ Your move"
  in turn with the page's own (`pages/pageTitle.ts`) until the tab shows, but not in a sandbox. The favicon changes
  wherever the tab is, until the move is made or the viewer leaves the table. An open tab gets no notification of the
  system's: whoever has the game open is there, for the server too, whose emails and pushes reach only who doesn't
  ([Notifications](frontend.md#notifications)).
- The sound (`table/sound.tsx`, `table/your-move.mp3`), on or off for the user in every browser (the settings page): it
  plays as the game begins to wait for the viewer, free to choose his cards ahead for a skill check (not one he passes
  with "Pass once") and again once it asks him, while the page isn't in front: its tab hidden, or its window without the
  focus. If he still looked at the table then, it plays as the table shows him what he is asked (see
  [Playback](#playback)), should he look elsewhere by then. Not when the page opens while the game waits, never in a sandbox; in a practice game too. A browser plays nothing before the page's
  first click.

## The live game's timers

At the end of each mat, left of "Notes" on the viewer's own (`.mat-foot`), `SeatTimer` shows what its player has left in
a live game (`clockStore`, [frontend.md](frontend.md)), bright while it runs and red below 5 minutes. None for a bot or an
eliminated player; a vacant seat's stands still, "out of time" once it has none. An info button beside another player's
explains that his time is only about right, as a secret wait runs everyone's (`useInfoTip`, by hover, focus and tap).
A standee's preview shows the timer without its button.

## Notes

A player's own notes in the game (`table/notes/NotesDrawer.tsx`), which only he sees ([backend.md](backend.md),
`notes/`). "Notes" at the end of his own mat (`NotesButton`, once the server sent them, so neither an observer nor a
sandbox has it, nor a mat in a standee's preview) opens a drawer over the mats, placed in their grid column
(`.table-main > .notes`) and so as wide as it in every layout; stacked, where there is none, it lies at the screen's
side. It lies at the top, half as high again as it is wide, or as high as the screen has room. In the mobile layout it
shows with the mats' panel only, over the whole screen, and the panel switch and the play-by-play's bar give way to it.
No modal: the board and the decision stay in use. The button is amber once there are notes.
A box of 5000 characters at most and "Save", over the game's socket; the server's `notes` for that save closes the
drawer, and a refusal shows in it. The store (`useNotes`) keeps what the box holds while it isn't saved (`draft`), over
a close of the drawer and a reconnect, but not a reload: the button then says "unsaved", in amber. Escape and its ✕
close it.

## Report a problem

"Report a problem" in the settings (`table/problem/ProblemDrawer.tsx`): a box of 1000 characters at most, sent over the
game's socket (`reportProblem`), which answers `problemReported` or `problemRefused` with why.

## Results

Once the game has an `outcome`, the turn panel shows only its tab and the turn's row (no cards, roll or check under
it), and the input panel's heading "The game is over" has the winning team beside it in an amber badge
(`.badge.outcome`, "The Cylons win"), and under it the winners as the play page's last game lists its seats: the
character's token (`CharacterToken`, a Cylon's ringed in red, with room for the ring inside the scrolling body), the
player's name in amber with the trophy, the character; then "Results", a row as wide as the panel and cut like an
answer's (`.results-row`, the trophy in its slot).

`table/results/ResultsDialog.tsx` lies over the table once the game has ended (the `report` in `gameStore`) or was
abandoned, until its ✕ at the top left, and opens again from the input panel's "Results" row (or the settings' seats).
Its head has the ending and its summary, in the middle. Under it the story is a column of its own at the left, and the
rest one at the right, each scrolling for itself. A card, location, ability or character the story or the players name
shows on hover, as in the log (`Words`: a Crisis Card, a destination, an ability's sheet, a character's sheet). The
portrait of a player who ended a Cylon is ringed in red everywhere in it, also before he was revealed; a winner is
marked only in his row of the players. Under New Caprica the story tells Galactica's leaving (`LEFT_NEW_CAPRICA`: who
ordered it, the civilian ships of the stacks it left behind and what they cost, the executions of the humans left there
as lines of their own after it), and a humans' win reads "Galactica led the fleet away from New Caprica":

- **The players**, two in a row: his character (the last he had where he has none at the end) and the ones before, a
  winner's name in amber with a trophy (`WinnerMark`), every user who held the seat (`seatHistory`: "Gaius, then Dee"),
  human or since when a Cylon and when revealed ("Cylon since turn 18, never revealed"), "eliminated" when the Trial put
  him out, which loses whatever his side (`PlayerReport.eliminated`, rule 16.4), his Loyalty and Motive Cards.
- **Their statistics** (`STATISTIC_GROUPS`), a column per player under his token and a row per number, in four groups:
  Skill Cards, actions and crises, ships shot down, "Brig" and "Sickbay".
- **The game's statistics**, a line for each thing they tell of (`gameFigures`), beside them, the game's length first
  ("12 days 4 hours", or hours and minutes within a day: the room's `startedAt` to its `endedAt`, since the report has
  no times), and under these
- **the chart** (`ResourcesChart`): the resources at the start of each turn, a dashed line across them per jump with the
  distance it came to, and under the axis a lane per title with the token of whoever took it, from the setup (left of
  turn 1) on. The story doesn't tell the titles. The tooltip of a turn names its jumps and titles.

An abandoned game names only who held each seat. Its actions: copy the link (the table's URL: anyone logged in watches a finished game),
the host's "Rematch with the same seats" (a room command: the host goes to the rematch once the room names it) and
everyone's "Go to the rematch". The words are in `labels/results.ts`. It is never wider than the window (the backdrop's
column): at 900px and under it is one column that scrolls, the story last, and the statistics' seven columns fit a
phone. A window under 500px high scrolls the whole dialog in its backdrop. The chart draws at its frame's width, so its
text keeps its size; a finger sliding across it picks the turns, one sliding up or down scrolls, and a tap shows a turn.

## Playback

The table plays what happened one log line at a time, behind the live game: each line shows with the game it tells and
with the cards it moves flying. It never jumps ahead or speeds up by itself; "Jump to live" (or L) does.

- Two games. `gameStore` holds the live one, the last received; `usePlayback` (`table/playback.ts`) the shown one, with
  the one before it, the facts told since and a `version` that counts the games shown. The table reads the shown one
  (`useShownGame`, which `TablePage` puts in the table's context; `useShown` for what animates). To the live one belong
  the tokens and all that is sent, the intent, rejections, the notice and the sound, the host's tools, and the names in
  the log, which tells the lines to come too.
- The answers come with the move's last line: a game that isn't the live one asks nothing (`input` is null). What the
  viewer may do unasked (`anytime`, `cardsAhead`) stays while the table plays on and goes as soon as the live game
  withdraws it. What was asked last stays in `useLastInput`, for what must not change before the answer has played: the
  hand a sandbox holds open, the ally a token is put on, the main board during an answer of the Crossroads phase.
- A beat (`beatsOf`) is a line with its cards and its game: the last of the update's interim games
  ([projections.md](projections.md)) up to the facts it tells, an entry's last line up to the entry's end, and the
  message's last beat the message's own game. What an entry without a line changed comes with the next beat; its cards
  fly in a beat of their own.
- The player (`table/player.ts`) is a list of beats and a cursor, without React or the DOM. A line that comes to a table
  with nothing to play shows at once. A message without a line (an answer that only opens the next question) joins the
  line that runs.
- How long a line shows is in what it tells (`table/lengths.ts`): time for its words, or until its pieces and cards have
  arrived and then for a number that floats up or a location that pulses, and a second more to read a die, a card the
  turn resolves or a skill check's cards. `TablePlayback` tells the player once it knows what moves, so no duration is
  written twice but the stylesheet's (`EFFECT`).
- What the line is about glows while it shows, as the line does in the log (`table/spotlight.ts`): `spotsOf` finds the
  pieces, places, players, resources and tracks by the names of the fields of its facts and its event, so a new fact or
  event needs nothing there. An attack (`attackOf`) fires a burst of three tracer rounds from the attacker's hull at the
  target's, with a muzzle flash and sparks for each, that jolts a ship it hits (`trace`, its paint in `ShotDefs`); a
  nuke flies as one big round into its area.
- `TablePlayback` connects the two: it takes the messages in (a run of them, as the bots answer at once, every 200 ms),
  tells the story and shows the beats. A tab in the background plays on; its timers come late, so it shows what is due
  by then. Less motion (`prefers-reduced-motion`), or the speed "Instant", shows each message at once. After a reconnect the lines go on where
  the log only grew (`goneOn` in `gameStore`), and what was missed shows with the last one as one step; an undo drops
  the lines to come and shows the live game as one step.
- The play-by-play's controls (`table/PlaybackBar.tsx`) show while the table plays on, never at the live game: under
  the turn's row (`PlaybackRow`), where they stay as the turn's cards come and go, a pause (or P), a button for each
  speed (0.5×, 1×, 2×, the one it plays at amber) and "Jump to live", and under them how many lines are to come and
  whether it is the viewer's move then. The mobile layout shows them with the line that plays (`PlaybackBar`): over the
  top of the log and the chat, clear of their newest lines, and over the bottom of the other panels, beside the switch;
  not while the notes, which lie over the whole screen, are open.
- A pause holds the player and freezes what plays (`playingNow` in `motion.ts`: the animations that play once, not
  the transitions or what goes on and on); the line then gets the time it had left. The speed is 0.5×, 1×, 2× or
  "Instant" (`table/playbackSpeed.tsx`, the settings' "Display", kept in this browser as `frakkin:playback`): 0.5×
  doubles the lengths and 2× halves them, the running animations playing at that rate; "Instant" works as less motion
  does.
- "Replay from here", after the words of a line the table has played (on the line under the pointer, always without
  one), goes back to the game before it in one step and plays on from it to the live game, with what comes meanwhile.
  The player keeps what it played for that, the last 400 lines (`KEPT`); older lines are for the replay viewer of
  roadmap E.

## Animations

Nothing the game changes on the table changes without an animation, and one rule sees to that (`table/motion.ts`).
**Everything drawn from the game carries a `data-motion` mark** that says what it is and what it shows (`ship:12`,
`where:Brig`, `amount:morale:8`), in a `data-motion-in` scope (the board, a mat, the turn, an open deck). `TablePlayback`
notes the marks right before the table shows a beat and compares them once it does:

- A mark still there glides from where it was, at the size it had there, in 1600 ms (`GLIDE_DURATION`): only on the
  board, where a place means something.
- A new one fades in, and a ship glides out of its pile (`data-home` names the pile's `data-pile-of`).
- For one that is gone a copy fades out where it was. A ship the facts say is destroyed (`isDestroyed`) bursts, another
  one glides to its pile. A copy is only a picture (`.leaving`), out of the layout, which nothing finds or clicks.

What moves goes first, the pieces one after another in the facts' order (100 ms apart, 1200 ms in all at most), and
everything else waits until they and the cards have arrived: the fades by their delay, the stylesheet's animations by
`--after-move`. Only what a card lands on is there before it, and a copy the rest of a panel closed up over goes at once.

So the key names the value: a number that changes is one mark gone and a new one come. Alike marks of a scope count by
their order. A mark inside another one (a pilot on his ship) moves with it and only fades. What has an animation of its
own has an empty mark, and a state that only changes colors (the acting player, a red gauge, the skill check's piles) a
CSS transition, also with reduced motion. The playthroughs fail on a change without any of these
([frontend.md](frontend.md#e2e)).

Beyond that, the floating numbers, the pulse of a hit location, the warning light and the tumbling die (`table/changes.ts`) tell the
difference between the game shown before and the one shown now, once, by the version. Nothing animates on a page just
opened, in a background tab or with reduced motion.

Which cards move: `flights.ts` pairs each fact that takes cards from a place (a draw, a loss from a hand or pile, the
skill check's cards taken off its piles or cleared, the turn's cards cleared) with the next one that puts cards of its
kind somewhere. `beatsOf` gives each card to the line that tells the fact that put it (or took it, or else the first
line of its entry); the cards of an entry without a line (a secret answer's) fly on their own where its line would be. A
deck's cards that go into a deck don't fly, nor do the cards the skill check's shuffle divides, which stay in the check. The face shows to whom the facts show it (in a sandbox to the player it answered for before or after the
message, as the mats do, and on the face-up piles), the back of its deck to the others, in its color for a Skill Card
drawn or discarded.

How they fly (`table/cardFlights.ts`): the elements marked `data-flight` are the places (a deck's draw or discard pile,
for which the decks button stands in, as the board shows no deck: a card drawn flies out of it and a discarded one into
it; a mat's hand and piles, the skill check, the interrupt window, the turn's Crisis Cards, the Bridge and FTL Control
(each location's hitbox, not a standee on it), the destination strips and the board's free space). A Destination Card
flies from FTL Control to the strips ("Misjump" too, at its discard), a Mission Card into the turn, as a Crisis Card
does, and at the jump from the Bridge to the discard pile or back into the deck. A Crisis Card kept in play flies from the turn to the free space, or
to the strips where it counts as distance ("Legendary Discovery", `table/distance.ts`), and a passed distance mission
flies from the turn to the strips at its result (`FlightOptions.mission` names its card), so at the jump it flies
nothing. Either leaves the turn's cards then, even while its check ends (`onTheBoard` in `TurnPanel`). A fact that
moves a card on its own is both moves. A card leaves its place, grows
to full size at a stop between the two, beside the other cards of its move for a moment, then shrinks into its new
place; the moves of a line follow each other, each once the one before has landed. A card that leaves a face-up hand
takes off from its tile, measured right before the table shows the line; one that comes into it lands on its tile, which
is hidden until it lands.

## The board

`src/table/board/`: the board is a starfield with its pieces on it, and `BoardSvg` lays the components on their slots,
in the board's pixels (2003×2317). The starfield is three tiles of coprime sides (`space.webp` 512, `stars.webp` 389,
`stars-far.webp` 283) as SVG patterns, so no stretch of it repeats, under a few hazes that don't repeat at all; it fades
out at the board's edges (`BoardFade`). The pieces are transparent images cut from the board's old picture (`PIECES`, the assets' `Board/`):
Galactica with its launch tubes, the basestar, Colonial One, Pegasus, and the jump and pursuit tracks. The pursuit
track's picture ends at the arrow to its last space: "Auto attack" is red text on the starfield (`PursuitEnd`), lettered
like the jump track's printed "Jump". What lies around
the two ship models is drawn under each (`ShipModelPiece`, `SPACE_MARKS`): its two halos, its sector lines and its
space areas' numbers (`AREA_NUMBERS`, by the lines' ends and halfway down the sides). `board.layout.json`, measured on
the old picture, holds where everything lies; `layout.ts` reads it (a place for every `Location`, which a test checks,
the title panels, the space areas' sectors (`SPACE_SECTORS`), the outlines of the Galactica and basestar models
(`SHIP_OUTLINES`), the tracks, the resources, the launch tubes) and adds the free starfield (`SLOTS`). Name panels are
gray on human locations and the Cylons' red on Cylon ones, in the images. The Cylon locations are an overlay of their
own, as on the table: `cylon-locations.webp`, cut along the cards' outline, measured in its own pixels
(`cylon-locations.layout.json`). Where it lies and its label depend on the objective, and so does the Cylon reserves'
frame, which the board draws as it draws the damaged vipers' and ship reserves' (`ReservesFrame`), with the supply's
piles at offsets inside it (`CYLON_SUPPLY`). `layoutFor(objective)` gives a game's places, the same for all of the
board (under Kobol the frame above the overlay's right end and the overlay on the basestar's center line, under Earth
the overlay at the top and the frame on the Cylon Fleet board), and `layout.test.ts` checks each objective's.
Under Earth the ship box under the overlay (`slots.shipBox`, `ShipBox.tsx`) shows Demetrius or the Rebel Basestar in
full, each at the box's bottom and measured in its own image (`demetrius.layout.json`, `rebel-basestar.layout.json`),
named by a label over its hull (`slots.shipLabel`); its locations work as any other. Demetrius is the ship of its
render (`materials-unsorted/`), whole; the Rebel Basestar shows `rebel-basestar-cylon.webp`, its name panels red,
while it is on the Cylon side. Once the Rebel Basestar is in play, the other board is a button at the box's top left
(`slots.shipButton`), cut on every corner like the decks button: its name, a flip glyph, the Bridge's plate, and
round portraits of everyone aboard, two to a row, the button growing with them, which carry `data-character` so a
standee glides to and from them. A click swaps the two, the board that comes fading in with its locations (keyed by the
board shown, `.ship-swapped`, not as the table opens); the choice is the viewer's, kept per game in the browser
(`shipView.ts`, Demetrius by default), and the table never swaps by itself: the button lights while an answer names a
location on the hidden board. "Hub Destroyed" lays its card over the "Resurrection Ship" the overlay prints.
Section names are labels: `labels/board.ts` names them, drawn where the layout's `labels` say (the Cylon reserves' on
its frame's top edge, the shown ship's over its hull). The ships of Galactica's side areas (7–8, 1) close up above and
below their numbers.

- From 4 damaged Galactica locations (`isCriticallyDamaged`) a "Critical damage" plate shows; hovering it explains that
  6 destroy Galactica.
- Resources (`RESOURCES`, `resources.tsx`) mark their red zone. While "Preventive Policy" makes a resource's next loss
  this turn smaller (`TurnProjection.lossReductions`), armor shows around it: bolted steel plates at its corners on
  rails, explained in the popover.
- The Boarding Party track isn't printed: `boarding-party.png` lies over the hull.
- The Engine Room shows "activated" (`pegasus.engineRoomActivated`) from its action until the next Crisis Card takes
  its icon, or the turn ends.
- Under the Ionian Nebula a location's tokens lie over its name, lifted like the standees and right of them
  (`IonianTokens`, `overName`: two rows centered together, reaching up to 12 past the location's sides, then each item
  over part of the next, never mixing): the face-down token of "Sickbay" or the "Brig", then each ally's round token
  with a small trauma token on its bottom right, face up to a viewer who knows it. Hovering one, or the location, shows
  the location's card with its allies' cards beside it at full size (`LocationBeside`), each with its trauma token under it, face
  up or down as on the board, and who placed it: "Ally token: benevolent, placed by William Adama" ("unknown" face
  down; the placer's portrait before his name, in amber; the kind in its token's blue or red), "placed by fate" for a
  pool token, then "Location token: ..., placed by fate" for the location's own.
- Under New Caprica the Cylon locations lie at the top from the start, as under Earth (`NEW_CAPRICA`'s entries in
  `board.layout.json`). Once its phase begins (`newCaprica.step`), New Caprica's board takes Colonial One's place and
  all the room around it (`slots.newCapricaBoard`, `NewCapricaPiece`, fading in as it comes): from under the Cylon
  locations down to the reserves' labels, between the objective's column (with its distance count) and Pegasus,
  which `layout.test.ts` checks. It is `Board/new-caprica`, composed on the settlement picture of `materials-unsorted/`
  (its edges fading into the starfield), and measured in its own pixels (`new-caprica.layout.json`, placed by
  `layout.ts` as `layout.newCaprica`). Its locations lie in Galactica's frames, flat gray and cut from
  `Board/galactica` (the Research Lab's, and for "Detention" and the "Medical Center" the Brig's hazard frame, its band
  outside the location's box as on Galactica), with the pictures of their `Location/` cards and their names in
  Galactica's printed font (Copperplate Gothic Bold): "Detention", the "Medical Center" and "Resistance HQ" in the top
  row, centered and spaced for the bands, "Occupation Authority", "Breeder's Canyon" and the "Shipyard" under them with
  the Prepared stack above the Locked one at their right, and the occupation forces' empty slots under the bottom row,
  the arrows of their track between them. Its label is a section label like Pegasus', in the middle of its top edge.
  Its locations work as any other, of Colonial One's size; hovering one shows the whole card cut from the scan
  (`Location/`).
  - The occupation forces stand on their slots (`NewCapricaPieces`, `Token/OCCUPATION_FORCE`: the scan's piece, cut
    along its outline, with a red edge so it stands out on the picture: `NewCapricaPieceDefs`), up to 3 a slot, a
    count past one. Attacking them and detaining a human are answers in the turn panel: nothing on the board answers
    them.
  - The stacks are piles of civilian backs with their counts (`CivilianStackPile`), each back with a white edge and
    the standees' two shadows, lifted off the stack's picture (`.stack-ship`). Hovering one shows what the
    viewer may see (`stackSections`: the ships he looked at, or a sandbox every ship top first), and a civilian ship
    that leaves a stack for space, or joins one, glides from or to it (`data-pile-holds` and `data-pile-size`: of the
    piles that hold civilian ships besides their own kind, motion.ts takes the one whose count changed before the
    civilian pile).
  - While Galactica is away (`OCCUPIED`, rule 14.4) Galactica's and Pegasus' locations are veiled as destroyed ones,
    under plates (`AwayPlates`, `AWAY_PLATES`), its space areas dimmed, and the jump track's printed "Jump" is masked
    and reads "Galactica returns" (`JumpTrack`, `JUMP_TRACK_END`); after the return it reads "In orbit", the track
    and its marker dimmed.
- The decks aren't on the board: the decks button at the top of the objective's column (above the Objective Card and
  the destination strips under it), cut on every corner like the table's gear and showing the backs of the Skill,
  Loyalty and Destination Cards fanned out (`BoardButtons`: an SVG at the board's scale over the column's top left
  corner, `BOARD_BUTTONS`, which stays there while the Crossroads board takes the board's place), opens the decks dialog (`DecksDialog`, `useDecks`), over the table until Escape, a
  click outside it or its ✕ (at its top left, `.modal-close`). Its decks lie in the old deck rack's rows (`deckRows`: the Mission deck only under Earth,
  the Motive deck only in a game with a Cylon Leader, the Ally and Crossroads decks only under the Ionian Nebula, the
  Crossroads deck until the phase deals it, the New Caprica Crisis deck beside the Crisis deck until its phase makes it the Crisis
  deck, which shows its back from then on), wrapping where the screen is narrow, each its back with the draw pile's count
  and the top of its discard pile over it, with that pile's count only to a sandbox (`DeckProjection.discardSize`:
  players may not count it, FAQ): a face-down pile (`FACEDOWN_DISCARDS`) shows its back marked "face down", an empty
  one isn't drawn (`discarded`), nor is the Destination deck's, whose only card, "Misjump", lies under the objective.
  Hovering a pile reveals it as anywhere (a sandbox sees the draw piles).
  The allies out of the game lie face up where the Ally deck's discard pile would (`AlliesOut`), and the trauma pool
  beside it shows a token's back with the count, never its make-up (`TraumaPool`).
- Civilian ships lie at the end of the ship reserves, destinations under the objective with their distance (the Mission
  Cards reached after them, as the game keeps the two apart, then a passed one with a distance still on "Active
  Mission", which counts at once (rule 9.9.3.3, the schema's `distances`), and "Legendary Discovery" kept in play after
  those, as its card says), the other Crisis Cards kept in play by the jump track. "Misjump" lies right after the
  destinations though the game discards it and it has no distance (`misjumped`: the Destination deck's discard pile
  never holds another card). A card that counts as distance lies
  only there (`table/distance.ts`): not beside the Bridge, nor among the turn's cards once it counts. The turn panel
  shows no Crisis Cards kept in play: they lie on the board only.
- From a mission's result until the jump the Bridge carries a plate, "mission" over "completed" (amber) or "failed"
  (red), where the Engine Room shows "activated", none while the check runs (the turn panel shows the mission's card
  and check as a Crisis Card's). Hovering the Bridge after a completed mission shows the card beside the Bridge's, but one that counts as distance.
- Left out: the card being resolved, its skill check and the die (the turn panel shows them), the damage token piles
  (only the tokens in play show) and the nukes (the Admiral's mat).
- Hovering a location shows its card, a standee its character sheet with its player's mat (`PlayerMatOf`, the preview's
  `extra`), and a pile of civilian ships what each costs when destroyed, to whoever knows it (a sandbox, the players who
  looked), each led by its number in the pile (`civilianNumber`: by id, from 1 in each space area), which the answers
  name it by, so a player who looked can tell the deciding one which. A pile that holds a civilian ship the viewer
  looked at is marked as known (`--known`).

## Board answers

The board and the mats answer the pending input (`src/input/boardAnswers.ts`, `AnsweringContext`).

- `offerOf(moves, picks)` lights what the moves left name: the locations, ships and standees of one kind of move at a
  time (the only kind left, or the only one naming any; the Action step lights none), but what all of them name while
  each names something else there shows as picked, not lit (the ship Communications moves: its two areas lit, the pass
  in the panel); the "Act" chip of each location action (a click picks its kind, without the popover when its action
  goes on on the board, `goesOnOnBoard`: the panel shows the action and the board lights what it takes next, e.g.
  Communications' civilian ships); and the asked player's cards that start a move (`Playable` on his mat, an
  interrupt card too; a sandbox shows the asked player's own cards face up).
- An ally a move names (an `AllyCard` component: the one to encounter, to put a token on, ...) is a target by its token
  on the board (`BOARD_CARDS` in `answers.ts`), and a trauma token's kind (`TraumaToken`: the token to play, the result
  of a player without one) one by its button on the Crossroads board.
- A space area lights as the sector its lines cut out (`SpaceSector`), cut off at the Galactica or basestar
  model (a clip of the board minus `SHIP_OUTLINES`, so a click there reaches the location under it).
- A stack in a space area (Galactica's or the Cylon fleet board's, `Piles`' `stacks`) with a lit ship is one target
  (`ship-stack`), as its ships lie too close to click one. Any stack but civilian ships is alike (one type, no pilot,
  no damage: unmanned vipers, raiders, undamaged basestars, ...), so a click picks its first lit ship, which the hint
  names; a stack of civilian ships with several lit opens `AnswerPopover` on only those, by number (`onStack`, the
  selection's `stack`), each picked as a click on it would. The piles of the reserves and the damaged vipers keep a
  target per ship.
- A picked ship is outlined (`picked-ring`; in a space area its whole stack, and the panel says which ship); a click on
  it, or on a stack lit by nothing but it, takes the pick back ("Deselect", `onUnpick`, the offer's `unpicks`). What
  only shows picked (what every answer names) takes no click. A player target lights his standee and his mat.
- An open picker of ships (a `ShipPick` shape, `pickOffer`) answers on the board instead of the moves: its ships light
  while it takes more, a click picks one into it (the selection's `pickedShips`, the panel's tiles pressed with them),
  and its picks show picked, a click taking one back. A Boarding Party space's centurions are one target, as a stack's
  alike ships are: a click picks the first lit one.
- A click picks the target: the only move left is sent, a shape opens its picker in the panel (`mobile` goes to the
  turn's panel for it and closes the tap's preview, `useMobilePanel`, but not for a picker of ships, which the board
  takes), and several stay in the panel and in `AnswerPopover` next to the click (e.g. a card's targets), but not when every one but a pass is lit on
  the board (a viper's moves, attacks and escorts: a click there picks it, the pass is in the panel), nor for ships
  that a picker's part takes (`shipPartGroup`, Communications' 2 civilian ships): the panel keeps the picker, and the
  board takes the next one.
- The answers name a ship by its type, and where two in a list (the panel's answers, an open pick, the popover, a
  player's anytime answers) would read the same, by where it is ("Raider · Space 4"), then its pilot and
  damage; ships still alike are interchangeable, so an answer that reads as an earlier one about them shows once, the
  first (`withoutAlike`), e.g. a viper's attack on either of two raiders of an area. A civilian ship in space is never
  alike: it is its number in its area's pile and the area ("Civilian ship #2 in Space 7–8"), with its cargo when
  the deciding player looked at it, and words that say the area it leaves name it without it (`shipNameWithoutPlace`
  and the context's `shipArea`: Dee's and Communications' "Civilian ship #1 moves from Space 2 to Space 1", "Escort
  Civilian ship #1 from Space 4 with Viper"); the answers naming one each are listed as the board lays them out
  (`inBoardOrder`: by area, then number). `input/shipsApart.ts` gives that list's `Table` context these names. Dee's
  option says only its move: the moves left after it (`OPTION_TEMPLATES`' empty `ArrangeCivilianShipsEvent`) are the
  next offer, and an AllOf part that says nothing gets no ", then".
- An answer under the pointer or the focus, in the panel or the popover (`hoverProps`, the selection's `hovered`, let go
  of when the pointer or the focus leaves its row, and, as a row that goes away sends no leave, when the pointer comes
  over anything else on the page, `useHoverRelease`), shows what it names on the board as picked, in blue, not lit
  (`withHovered`): the viper and the area it moves to, the viper and the ship it attacks, a player's mat.
- Hovering a lit target says what clicking does (`TargetHint`, `hintOf`: the move it sends or "n answers"; the offer's
  `hint` where its moves don't say it, "Select" on an open picker's ship), over the
  preview of what is under the pointer (see [Hover](#hover)); the innermost lit target's. A group's row in the panel
  picks its kind, so the board lights its targets.

## The Crossroads

The Ionian Nebula's Crossroads phase plays on a board of its own, in the main board's place in the board's column
(`table/crossroads/`): `CrossroadsPhase` (a region, "The Crossroads": its name and what is happening, `WHAT`, beside
the buttons over the column's corner, then `CrossroadsBoard`), `crossroadsView` (a pure function of the projection, the
sandbox flag and the asked player, unit-tested) and `crossroads.layout.ts` (the seats' places around the oval per
player count, 3 to 7). The main board stays in the page out of sight (`.board-svg.aside`), so its motion and its places
keep up. The mockups are `mockups/ionian-*.png`, drawn when it was a modal over the table.

- When it shows (`crossroadsStore.ts`, `useCrossroadsShown`): it takes the board's place by itself for every viewer as
  the cards are dealt (the battle's lines have played by then) and as the Trial begins (the step turns to `TRIAL`, or to
  `OVER` when the Trial didn't pause). A table opened after the phase shows the main board. Between those it stays as
  the viewer left it. It gives way to the main board while his input needs it (`MAIN_BOARD_ACTIONS`: "Scanned"'s
  raiders, "Miraculous Return"'s basestar and viper) and comes back once what he answered has played. An undo back before the phase
  shows the main board. After the phase it stays until the viewer leaves it: the stage's "Go to main board" or the
  switch. The "Crossroads" switch, right of the decks button and its size (`SLOTS.crossroads`, in `BoardButtons`, so
  it stays in place over either board), swaps the two from the phase's start to the game's end: the Crossroads Card's
  back, a flip glyph and its name, pressed (`aria-pressed`, lit blue) while the Crossroads board shows, and amber while
  an answer of the viewer's waits on the board not shown (one of the phase's, or one the main board takes). Either
  board fades in as it takes the column (the main board only coming back, `.board-svg.back`).
- Its box: the board's own (2003:2317) beside the sides and stacked under nothing, scrolling inside it if it must; in
  the zoom board and mobile layouts as high as the column and growing with what it holds, the column scrolling; stacked,
  as high as the screen. Its sizes follow its own width (the container `crossroads`): the seats a quarter of it (184 to
  232px), each kept inside the table, and the stage clear of the seats on the oval's sides, its card a share of the
  stage's width (the container `stage`), its words closer on a stage under 420px.
- The seats lie around an oval in turn order, clockwise from the bottom: the viewer's, or the current player's for an
  observer and a sandbox. The oval is near-black space, the starfield faint through it and a few stars at its rim,
  fading into the page's starfield. A seat is cut on every corner like a mat (`cf`; the viewer's is `.mine`, as `.you`
  is the table's chip). It shows the
  portrait (the character's art in a circle), the mats' badges (`players/Badge.tsx`: the "you" chip, "Current", the
  President's title, "Cylon" for a revealed Cylon, "Judged human"/"Judged Cylon" for a Cylon Leader's side from `humanLeaders`/`cylonLeaders`), the
  Crossroads Card's slot (back, then face, its result framed on its band), the
  token's slot (empty, face down, face up, or "chooses at the reveal" for a player without trauma at the deal), a line,
  the trauma stack (backs with the count, faces to their owner, the chips closing up where the seat is tight), and its
  state ("deciding", "ready", "resolving", "done"). From the Trial's second step the stack is what is left of it, the
  highest count lit. An eliminated seat is grayed but for its name and its "Eliminated" badge, as his mat.
- The step track: "Battle of the Ionian Nebula" (its ships in short), "Crossroads", "Trial", notched plates with their
  edge along the cuts, the current one lit amber and the done ones brighter, under the board's head, which says what is
  happening (`WHAT`).
- The stage: the picks show the asked player's card large with a button per kind of his tokens (hovering one lights
  the result it picks and names it under them, on a line kept for every kind's hint, so the buttons stay put under the
  pointer); a reveal shows the resolving card (the last revealed from the current player on) with its token
  on the band it picks, the other band dimmed, and under it the log's lines of its resolution as the log reaches them
  (`revealLines`); the Trial lists its six steps, the one it waits at lit, with the tie and the President's pick; after
  the phase, the steps done, who was eliminated, and "Go to main board".
- Its answers are a second way, the panel keeping them: a token kind and a result without a token are `TraumaToken`
  card targets, rows like the panel's answers (`.option.answer-row`, one under the other, as wide); the players a
  result names and the President's pick are player targets, a button on the seat cut and lit like them.
- Hidden information: the board shows the viewer's projection. A sandbox shows the seats as their players see them, the
  asked player's faces up, and the others' cards, tokens and stacks on hover (`Revealing`).
- Motion follows `table.game` as the board does, in CSS: the deal one seat after the other, a face turning up, a token
  laid down, a step coming, the "Eliminated" badge coming down; with reduced motion each only fades in. A board under 700px wide (the 1366×768
  sides' and a phone's) gets the stage on top and the seats as rows, and a stage under 340px its card over its words.

## Hover

`src/table/reveal.tsx`: a pile shows what it holds in one fixed popover (`RevealLayer`), its cards without a preview of
their own; a single image shows its preview (`ArtPreview`), one of the turn's cards, which lie at full size, only while
the column is too narrow for it (`ArtImg`'s `scaled-down`: drawn smaller than its image); a group of face-up cards shows whole too, only its cards
opening it, each without a preview of its own (`Revealing`, `RevealingTiles`, `CardTile`'s `preview={false}`): a
face-up hand, the face-up cards of a mat's pile ("Revealed" apart from the viewer's own; its back keeps its own
popover), the Quorum Cards in play, a skill check's frames (played before, face up, face down, matching, not matching,
resolved: the whole frame, each player's cards under his portrait, large; the portraits in the frame have no tooltip),
the rows of cards of the log's overview of a skill check and of its shuffle's line in the same way (`sectionsByPlayer`
builds both), the cards in an interrupt window and played as interrupts this turn (by player in the same way), the Crisis Cards in
play (on the board), the Objective Card with the cards that count as distance under it (on the board, hovered anywhere
on them), the cards that changed a die roll, and each player's Loyalty and Motive Cards in the
results. A popover opened in a dialog lies over it (`over-dialog`). A lit target's hint is the first popover of the same layer (`.hover-pop`), the preview a second one;
inside a lit target the board's images drop their `<title>` tooltip (`InTarget`). A click anywhere closes the pile's
popover, the hint and the preview, on them too (`art/closeOnClick.ts`: one as large as the window leaves nowhere else to
tap), until the pointer enters again; a click on one does nothing else. On a touch screen a tap is their hover, and opens
them itself on its pointerup (`isTap`: a touch's or a pen's), not by the mouseenter the browser emulates, which comes
only when the tap lands on another element than the last tap did and which React drops after a tap on something that
went away; a mouse opens them by its pointer events, so a tap's emulated mouse events leave them be. Of elements in one
another the innermost's opens (`tapOpener`), as a mouse enters it last. The tap's click keeps what it opened and closes
the rest, but closes them all when what shows for the tapped element (`HoverLayer.showing`, several at once: a lit
civilian ship's hint and the pile of its cargo) all showed for it already. The top card of a face-up discard
pile shows to everyone, the cards under it to no one. A sandbox looks like a live table, every hand and deck face down,
and shows on hover what the players can't see (`hidden` sections: hands, Loyalty and other player cards, draw piles,
the top of a face-down discard pile, a skill check's cards); the cards played before a skill check lie face up there
once revealed (`playedBeforeRevealed`). Its observers (`SandboxObserver`) see it as its user does (`table.sandbox`), the
seat the user answers for face up too (`askedPlayer`: their input's `WaitingFor`), and answer nothing: the answers, the
auto-pass toggles, the anytime moves and the sandbox's tools are its user's alone (`sandboxUser`).

## Reference

`table/reference/ReferenceDrawer.tsx`, opened by the turn panel's "Reference" or the R key outside a field (a mat's
portrait only shows its sheet on hover): every card by deck (the Skill Cards as a hand lies, the others by
name) with a search, the character sheets, the titles' lines of succession (from the
schema's `linesOfSuccession`), the rulebook's sections, cheat sheets (the turn, a skill check, the Attack Table from the
schema, the Crisis Card's icons, the Ionian Nebula in short with the trauma tokens' secrecy, which the table leaves to
the players (rule 3.2.7), New Caprica in short, loyalty) and what left the game (the executed characters' sheets, the destroyed ships
with their cost, Galactica's lost resource tokens). `labels/rules.ts` indexes the in-scope articles of the combined rulebook and its Appendix by page (the
PDFs ship as Vite assets) and gives each kind of input the article to read (`ruleFor`, the link beside the pause line).
It names things and points to the article, never repeats the rulebook's text; section names and cheat sheets are in
our words.

## Art

`src/art/`: the images of the assets ([assets.md](assets.md)), a folder per enum and a file per constant (a Skill Card
as `TYPE_value`, a dial as `RESOURCE_value`; for what no enum names, `Title/`, `TitleIcon/`, `Token/`, `Die/`, `Back/`
and `AllyToken/`, an ally's round token by its card).

- `images.ts` finds them through `assets.ts` (`findAssetUrl`, the newest version), and gives an `ArtRef` per component (`cardArt`, `skillCardArt`, `characterArt` (the standee, the sheet as
  preview), `locationArt`, `shipArt`, `deckBackArt`, `titleArt`, `titleIconArt`, `tokenArt`, `traumaArt` (a null token is the back), `allyTokenArt`, `dieArt`,
  `skillColorBackArt` (drawn: the Skill decks print no back), `spaceAreaArt` (drawn: a space area among the six), ...) or `null` where there is none: the UI then shows the
  name.
- `refs.ts` finds what an event, a fact or an option names through the schema, for the log and the input.
- `Art.tsx`: `CardTile` (a face-up card is a `tile`, a face-down one a `tile back`, which the lobby e2e checks),
  `CardBack`, `ArtStrip`, `SvgArt`, and the hover layer (`ArtPreview`), which an image and a target take with them when
  they go away under the pointer (an image only the preview it showed itself: a standee's preview shows his mat, whose
  portrait is the same image, and StrictMode mounts it twice).
