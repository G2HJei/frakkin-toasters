# Choices

Where the cards and the rulebook are silent or unclear, the build makes a choice. These are choices, not rulings: a
different answer changes only the code named. The Kobol and the Earth objective are in scope.

## Skill and Quorum Cards

- A card is offered and accepted only when its effect can happen, e.g. "Build Nuke" below 3 nukes, "Repair" with
  something damaged. "Declare Emergency" only when it changes the outcome: the check then passes, or "Iron Will" then
  prevents its fail effect. "Calculations" only when +1 or -1 changes what the roll does, or where any result may count
  (a reroll opens its window again on the new roll). "Scientific Research" not in a check that names Engineering, nor
  "At Any Cost" at the "Airlock", which names Treachery: its Reckless draw goes with it.
- The cards played before a skill check are asked in secret, as an interrupt window is, and "Political Prowess",
  "Declare Emergency" and "Change of Plans" are interrupt windows: only a player who can play one is asked, every such
  player at once, and the others see that someone decides, not who. A card shows once revealed, a pass never does. The
  pause still shows that somebody holds one, and no pause that nobody does. In a game that waits for everyone's
  interrupt cards, two cards of these three types conflict as two interrupt cards do (rule 13.3): the current player
  keeps one.
- An interrupt window asks each player one question, with his cards and his ability on the die roll as its answers. He
  picks one of them, never two at once ("Strategic Planning" and "Best of the Best", "Calculations" and "ECO Officer").
- Once what was played has resolved, whatever is still possible is offered again, to its player and to whoever passed
  too: "ECO Officer" after a "Calculations", but no second "Calculations". The option "Wait for interrupt cards" decides
  only whether everyone answers first, or the first card or ability played closes the window to everyone. So the order
  of play counts: a "Strategic Planning" is spent when "Longshot" or "Hotshot" sets the result after it, but goes back to
  the hand where both were played in the same window, and once one of them has set the result nothing more is offered
  before the roll, "Best of the Best" neither (rule A2.1.1.13).
- A "Change of Plans" taken back beside "Intolerant" leaves the pass to the other holders, who are asked again, but not to
  whoever took his back: two holders could go on forever.
- "Consolidate Power" may draw Treachery, as "Consult the Hybrid" does.
- A draw "from the skill set" other than the Receive Skills step and the starting hand ("Support the People",
  "Politically Adroit", "Treatment", ...) takes any colors of the skill set, as many of one as the player likes, not the
  sheet's counts (the FFG FAQ; rule A2.1.1.4 only keeps it to the skill set).
- A launch from the "Reserves" is the first of "Combat Veteran"'s 3 activations. "Launch Reserves" activates each
  viper once.
- "Unorthodox Plan" works from anywhere. "Negotiation" stops whole launches and activations, not placements.
- "Preventative Policy" reduces the next loss of the resource, whatever causes it.
- An "Executive Order" target may be in the "Brig" (two actions) or in a viper. An "Executive Order" he holds himself is no
  action to him, as a turn takes one (A2.3.8.4).
- "Eulogy" counts any execution earlier in the game that cost morale. "Destroy 3 raiders" destroys all of them when
  fewer are on the board. "Resources for Galactica" repairs a Galactica or a Pegasus location.
- "Consult the Oracle" takes the card decks but Loyalty and Motive, and not an empty one.
- "Presidential Pardon" is discarded like the others. "Accept Prophecy" has no holder and stays in play when the
  presidency changes, but for a President who reveals himself as a Cylon, whose "keep in play" Quorum Cards go
  (rule 6.1.1).
- Role holders are human players, Infiltrating Cylon Leaders included but not as Vice President. "Probation" may go to
  the President himself. "Encourage Mutiny" and "Presidential Order" don't target a character in the "Brig".
- The Arbitrator, like "Cylon Hatred" and "Friends in Low Places", is asked after "Political Prowess", for a check it
  didn't decide, and the Chief of Staff before any card goes into the check (the BoardGameGeek FAQ's sequence).
- Draws of several players who choose the colors themselves (the starting Skill Cards, "Support the People", "Change of
  Plans", "Medical Breakthrough", "Dissent Among Cylons", "Attack on the Power Plant") are picked at once and in the
  open: everyone is told it is his move, and sees who has decided, on which colors, and who hasn't. The unofficial
  BoardGameGeek FAQ draws in turn order, but asking one after the other only makes everyone wait, and the order matters
  only where a deck runs out. So a player gets his cards as he picks them while each deck he picks from holds enough,
  its discard pile included, for whatever the others who wait for their cards could draw from it. Where it doesn't, his
  whole draw waits until everyone has picked, and those draws are made in turn order from the current player. A pick
  reserves nothing: a player whose cards are gone by his turn picks his whole draw again, of the colors he may draw that
  have cards left, before the next one draws (he may draw nothing then too, where the card says "may"). A pick stands
  once made. A player who may draw 2 cards may pick none. "Discards N and draws N Treachery" has no color to choose and
  stays in turn order, discard and draw one player at a time.
- "Support the People" asks its draws before the cards for the skill check: a player it lets draw may choose the cards he
  plays into it ahead as soon as he has drawn (or drawn nothing), while the others still pick, but not while he still
  picks or waits for his cards, as he may hold two more by then. A player it gives no cards (more than 4 in hand, or a
  revealed Cylon) may choose his ahead at once: nothing changes his hand.
- Nobody may play more cards before a skill check once "Support the People" drew. The BoardGameGeek FAQ's sequence allows
  it ("eligible players receive two cards and then more interrupts can be played"), but we ignore that: the answer is
  unofficial, the card and the rulebook don't say so, and it stopped the game once more in a third of the bots' games. A
  card drawn there waits for the next check.
- The current player resolves the skill check abilities "in the order of his choosing" (rule 10.4.2), but isn't asked
  while the order can't matter: the next one of a fixed order then resolves (`SkillCheckAbilityOrder`). He is asked, for
  all the abilities left, while one of these is left to resolve:
  - "Trust Instincts" beside any other ability, so it has no place in the fixed order;
  - "Quick Thinking" with a card it can take (3 or less, not a "Quick Thinking");
  - "Dogfight" with a fighter in space or in the "Reserves" to damage;
  - "Red Tape" beside "Exploit a Weakness" (a 5), or beside a "Protect the Fleet" that counts a piloting 5 or 6;
  - "Force Their Hand" for a human beside "Personal Vices", which gives him a card to play, or, when he holds one, beside
    "Red Tape", which may discard it, and beside "Exploit a Weakness" for Lee Adama, whose "Moral Dilemma" costs him 2;
  - "Protect the Fleet" with 3 piloting strength, beside "Bait", "Dradis Contact", or an ability that may send a pilot or
    Lee "Apollo" Adama ("Alert Viper Pilot") away: "Violent Outbursts" the current player, a Mutiny Card over the limit
    whoever draws it;
  - "Personal Vices" beside "Exploit a Weakness" in a game with Lee Adama ("Moral Dilemma" may discard the Treachery
    Card), or beside "A Better Machine" when the Treachery deck is too short for both.

  What a player only learns or holds for an answer is no reason to ask: the Mutiny Card of "Personal Vices" before he
  names a target for "Exploit a Weakness", or the cards for the die of "Protect the Fleet"'s attack (a Treachery Card for
  "Hotshot", a "Strategic Planning" lost to "Moral Dilemma").
- The Mission Specialist's two other cards go to the bottom in the order drawn.
- "Popular Influence" played by someone who isn't President: "you" means its player. His "Resignation" gives the title to
  another character than his for good (the consensus of the BoardGameGeek FAQ) and discards no Quorum Cards, as the hand
  is the President's; he may let the President stay, which changes nothing.
- "Administration" may choose the President there is, "a useless action" (BoardGameGeek FAQ): its player may pass.
- A Quorum Card without a legal target may be played, but not one that has one (Corey Konieczka in the BoardGameGeek FAQ).
  What else the card does happens: the 2 Politics Cards of the "Assign" cards, the die of "Release Cylon Mugshots" and
  "Authorization of Brutal Force". "Eulogy" and "Resources for Galactica" with nothing to do go the same way.
  "Resignation" then exchanges no Quorum Cards. "Civilian Self Defense" takes any civilian ship while none has a raider or
  a heavy raider beside it, and rolls for it.
- The bots, and the chat's quick lines, tell the strength of a Skill Card as "high" (5 and 6), "mid" (3 and 4) or "low" (0
  to 2). That goes past the rules, which allow "high" and "low" alone (3.2.1, 3.2.3) and don't say where they begin. No
  line names a color, an exact strength, or whose a card in a check was.

## Titles and Mutiny Cards

- A title given to the next in line ("Suspicious Election Results", "Haunted by the Past", the Mutineer card) stays with
  its holder when he is the last human, the others eliminated or revealed: the rules name nobody else, and the cards go
  on naming the title's holder. It is vacant only with nobody left who can hold it.
- The nuke follows rule 11.6.1 and Exodus' Admiral Title Card, the one the table shows (a space area; the token is
  discarded), not the base game's card. A 7 with no basestar in the area still destroys up to 3 raiders.
- The CAG's first action needs an unmanned viper to activate: the card says "activate, then give". The title passes
  before what the activation brings resolves (the launch, an attack's roll, "Alert Viper Pilot"'s action), so that
  action can't pass it again.
- "Weapons Armed" prints no fate; it is discarded like the others. It needs an assault raptor left to build, as the
  components limit. "Unauthorized Usage" discards the nukes (errata A2.3.3.2), so nothing limits "Build Nuke"
  afterwards, and the card's player picks the basestar the nuke hits.
- "Make a Deal" moves the prisoner to any Galactica location, "Sickbay" included: the card says any location on
  Galactica. "Presidential Pardon" and "Attorney" keep to locations that aren't hazardous.
- The Mutiny Card for discarding Treachery is once a turn per player.
- A Crisis Card resolves in the order it prints, and names whoever fits when it gets there. When its "-1 morale"
  executes Dee ("Emotionally Fragile"), "the Admiral discards 2 Skill Cards" is the next Admiral's discard, and "all
  characters in the "Command" location" leaves out the character who replaces her.
- A title holder who is also the current player makes both of a Crisis Card's discards at once, as A2.3.9.1 adds up a
  President's on "Food Shortage": the CAG on "Review Camera Footage", the Admiral on "Interrogation" and "Consult the
  Prisoner". On "Assassination Plot" such an Admiral discards 6 Skill Cards, then draws 6 Treachery, so he never
  discards the Treachery the card gave him.

## Cylons and Loyalty Cards

- The reveal does rule 6.1.1's step 1 (the discards) before the card's power, because "Draw Treachery Cards" makes its
  player discard down to 3 first; steps 2 to 7 follow the power. The titles pass before the Loyalty Cards and the
  Mutineer card, in the rule's order, on an execution too.
- "Damage Galactica" draws as many tokens as are left, up to 5. While Pegasus is in play the current player chooses the
  pile of each (FAQ): as he doesn't see what the revealer draws, he chooses how many of them come from Pegasus' pile,
  before any is drawn. The revealer resolves Galactica's tokens before Pegasus'. "Send to Brig" and "Send to Sickbay"
  target characters on a Galactica location.
- A Cylon Leader who starts on a location of the humans starts Infiltrating, D'Anna Biers at the "Press Room" too, and
  draws 3 starting Skill Cards as Athena does (A3.9 gives the reason: she starts Infiltrating).
- Motive Cards are revealed at a pause: a requirement met only between two pauses can't be caught. Four cards can be
  revealed during the game; the ten that only count once the game is over wait for the end.
- The Motive Card "Remove the Threat" counts vipers as "Sacrifice" does, so the 4 Mark VIIs that start damaged meet it
  until one is repaired.
- Several Final Five cards seen at once resolve in the order the current player picks. "You Are Executed" leaves the
  game before the execution, so that execution doesn't resolve it again. A look at one's own cards triggers nothing.
- The unrevealed Personal Goals take their resources at every ending, also when the Cylons have already won: the cards
  say "by the end of the game", while rule 16.2 has them examined "if the humans may have won". It changes no winning
  team, only the resources a Cylon Leader's Motive Cards read after it (rule 16.3.1).
- A hidden Cylon may reveal a Personal Goal, a revealed one can't. "Selfish" takes at least 20 strength. "Sacrifice"
  counts the damaged vipers and the destroyed vipers and assault raptors, the Mark VIIs that start damaged included.
- "Each revealed Cylon" on a card includes a Cylon Leader who isn't Infiltrating (rule 6.2.1): "Footage Transmitted"
  and "Psychological Warfare". "Footage Transmitted" draws no Super Crisis Card when none is left.
- Where "each player", or the current player at "Caprica", discards Skill Cards on a Crisis Card, a Cylon player keeps his
  cards (rule 6.1.2.1) and always draws the Treachery that comes with it: "each human player" is other cards' wording. FFG
  lets him take the discard (the BoardGameGeek FAQ: "The Cylon may choose to apply any negative effect he desires"), but
  we don't ask: he would hardly ever, and the question slowed play. Nor is he asked about "Sickbay", the "Brig", a Mutiny
  Card or an execution: only humans are ever there, and only they hold Mutiny Cards.
- "Hub Destroyed"'s action needs only the 3 Skill Cards to discard: with no Super Crisis Card left, the player still
  discards them and moves to the "Cylon Fleet". "Heretic" keeps to the literal "Resurrection Ship", as D'Anna Biers'
  sheet says, though rule 9.5.1 reads every other "Resurrection Ship" as "Hub Destroyed" once the overlay is flipped.
- The "Cylon Fleet"'s "Activate all Cylon ships of one type" may pick the basestars, which attack Galactica, as the
  game's designer ruled.

## Ships, boards and setup

- The Skill decks follow the strengths Appendix A2.3.8 lists (each color 35 cards, Treachery 26, 201 in all,
  `AllCardsProviderTest`). The set symbols tell the Exodus 0 cards (three copies, "Red Tape" in Politics) from the
  Daybreak ones (two copies). Treachery's twelve 0 cards and eight 3 cards split evenly between their two cards
  ("Bait" and "Dradis Contact" 6 each, "A Better Machine" and "Personal Vices" 4 each), as the components sheet
  (`assets/Rules/BSG_All_texts_and_components.xls`) and players' card lists give them
  (https://forums.somethingawful.com/showthread.php?threadid=3765570).
- The Crisis deck has 141 cards (Appendix A2.3.9): the 136 different ones, 4 "Food Shortage" and 3 "Water Shortage"
  with the basestar and the jump icon. The official component lists (70 base, 20 Pegasus, 40 Exodus, 30 Daybreak, less
  the 19 Cylon attack cards) leave the 5 extra copies in the base game, and a sort of the base deck names them
  (https://ffg-forum-archive.entropicdreams.com/topic/6351-complete-card-list). No official list names the copies.
- The Destination deck has 33 cards (Appendix A2.3.14): 4 each of "Tylium Planet" and "Barren Planet", 3 each of "Remote
  Planet" and "Deep Space", 2 each of "Icy Moon" and "Asteroid Field", one of the others. The counts are a player's
  (https://ffg-forum-archive.entropicdreams.com/topic/6351-complete-card-list), and they give the Appendix's shares of
  each distance and its 0.7 fuel per distance.
- The Quorum deck has 29 cards: 4 "Inspirational Speech", 2 each of "Authorization of Brutal Force", "Arrest Order" and
  "Food Rationing", one of the others. A4.6.1 names the two "Arrest Order", a play-by-forum deck list the rest
  (https://forum.quartertothree.com/t/battlestar-galactica-28-i-swear-this-has-happened-before/139020), and an FFG forum
  thread the second "Authorization of Brutal Force"
  (https://ffg-forum-archive.entropicdreams.com/topic/9774-possible-loophole-with-recycling-quorum-cards).
- The jump track has no constant for its "Auto Jump" space: moving past `MINUS_1` jumps the fleet at once and puts the
  token back at the start, which is what the space does (rule 12.1, `IncreaseJumpPreparationEventProcessor`).
- The Pursuit track's spaces are in the order the board prints them (`board.layout.json`, measured from the image):
  start, one civilian ship, an empty space, two civilian ships, "Auto Attack".
- Every effect that damages Galactica offers Pegasus while it is in play (rule 11.7.2), not only attacks.
- Damaged vipers are picked one at a time by the player taking an action, the current player otherwise; an assault
  raptor counts as a viper and is destroyed.
- The Loyalty deck has the 18 plain "You Are Not a Cylon" cards of the Appendix's component list.
- The game options (`GameOptions`), which the rulebook doesn't have:
  - Counting the characters left by the bans, both versions of a character (Baltar, Helo, Tom Zarek, Lee Adama) are one
    as the Cylon Leaders are, since only one of them can be in a game. A 3 player game has no Leader (rule A3.7.2.2), so
    there they count for none, and a 7 player game needs one, so one stays unbanned.
  - The banned characters count for the most plentiful type, and a type with nobody left to choose is passed over for
    the next, or a player could find no character.
  - A banned character, by the host or by a player, stays banned after an execution as long as another one is left to
    choose. Once none is, the banned ones may be chosen, so the humans lose for want of a character (rule 7.2) only when
    those are used up too. A Cylon Leader never replaces an executed character, banned or not.
  - The players ban all at once and in secret, so several may ban the same character, which then is one ban fewer. A
    player may ban a character of any type, but the last one his own bans and the host's leave of what everyone needs.
  - A resource starts at most 3 above or below the rulebook's level: population's dial ends at 15, 3 above its 12.
  - Each player bans no more characters than the host's bans leave to spare. Where the bans together would still leave
    somebody without a character, the ones that do don't count: everyone's first ban comes before anyone's second,
    clockwise from the first player. The reveal tells them all, also which don't count.
  - The handicap is asked once the Personal Goals took their resources, and only where the humans win otherwise. The
    "You Are a Cylon" card has to be in the Loyalty deck's draw pile.
  - The balanced Motive Cards are the two of the setup. The one the Sleeper Agent phase deals is any.
  - "Truly blind jump" buries the 2 cards as they lie, unseen.
  - The host who starts as a Cylon (practice games) gets a random "You Are a Cylon" card as his first Loyalty Card;
    Baltar's second one is any, as always. The deck keeps its cards, so in a game of 2 such cards another player may be
    dealt the other.
  - He chooses no Cylon Leader, and he is the first player, not a random one: he chooses before the others can take the
    last human or, in a 7 player game, leave him to be the Leader it needs.
  - The lobby shows it to everyone there, the table to nobody, the bots included.
- Raiders activate one space area at a time in the current player's order; basestars and heavy raiders clockwise,
  where the order can't change the outcome: he is only asked which heavy raiders board when there are fewer centurions
  left than heavy raiders at the viper launch icons. The raiders' order is asked only where it can change what a raider does: an
  area's raiders may destroy the last civilian ship of their area, and another area's would then move toward a
  different one or attack Galactica; or "Escort" may destroy a viper of another area. Otherwise the first area
  clockwise goes without a question, as the order then only changes which roll comes first.
- "Psychological Warfare" rebuilds the Destiny deck from as many Treachery cards as are left, up to 6.
- Who may enter and activate the Rebel Basestar is `isHuman()`'s answer: an Infiltrating Cylon Leader counts as human,
  as he does for the Crisis step (rule 6.2.3.4), and one who isn't Infiltrating as a Cylon.
- A second "Cylon Civil War" (the card can come back after a reshuffle) turns the marker to its new result. Whoever is
  aboard stays: the side the marker no longer shows can't activate its locations, and leaves with the usual discard.
- "Raider Bay" places what the supply has left and activates those (rule 13.4): raiders from the supply, then from the
  Cylon Fleet board as every placement does (rule 11.4.2); plain vipers first, then Mark VIIs, then assault raptors,
  so the event needs no pick of types.
- "Datastream" may name Treachery, as "Consolidate Power" and "Consult the Hybrid" may draw it. A card it takes from
  the deck's discard pile is a copy the discard pile holds, since equal cards are alike.
- "Hybrid Tank" with fewer than 5 Crisis Cards left in both piles shows and reorders those.
- A Mission Card's check keeps the limits on how many cards a player puts in ("Vanity", "Calculating", "Misguided",
  "Impulsive", the "Brig", a Cylon player, an Infiltrating Cylon Leader) and drops every other ability that touches a
  check. No Skill Card is played before it: each of them acts on the check, and rule 9.9.3.1 names three. The audit is in
  `agents/skill-checks.md`.
- Inside a Mission Card's effects the current player chooses, as on a Crisis Card that names no chooser: the location
  "Needs of the People" repairs, Galactica's or Pegasus'.
- "Gas Giant" destroys a viper or an assault raptor in the "Reserves" or in space, not one in the "Damaged Vipers" box,
  which can't be used until it's repaired (rule 11.7.1.2).
- "Ragnar Anchorage": the Admiral picks how many vipers and raptors he repairs, none too, not which ones: of a kind the
  best go first (Mark VIIs, then assault raptors, then vipers), damaged or destroyed alike. "Miraculous Return" brings
  the destroyed one back in the same order.
- "Destroy the Hub"'s fail sends the piloted vipers back too, their pilots to the "Hangar Deck", as a jump does.
- "Attack on the Colony" and "The Red Stripes" clear the main board into the supply first, then take the ships out of
  the game from the supply, fewer when it holds fewer. The Cylon Fleet board keeps its ships (errata A2.3.12).
- A face down Mission Card goes back into the draw pile alone: the discard pile stays as it is.
- A passed distance mission starts the Sleeper Agent phase at once when it crosses 4, as "Legendary Discovery" does;
  reaching the final distance still waits for the next jump.
- The "Engine Room"'s "next Crisis Card drawn this turn" is the next one that comes into the turn to resolve (the one
  "Religious Visions" keeps, one chosen at "Caprica"), not one only looked at ("Gas Cloud"). A card printed with the
  icon still has one. A card "Secret Destiny" discards takes the icon with it: the new one has only its own. An
  activation no card took ends with the turn (`PrepareForJumpStepEventProcessor`, `GameOps.playCrisisCard`).
- "Captain's Cabin" deals from the player who activated it clockwise (FFG in the BoardGameGeek FAQ), a card each while the
  deck has one, and may name Treachery.
  The "Bridge" is offered while the Mission deck or its discards hold a card.

## Character abilities

- An ability that answers something is offered only to a player who can use it, so a game without its character
  pauses where it did. The negative abilities don't bind a Super Crisis Card's check either.
- Die rolls: one reroll a window; "Longshot" and "Hotshot" fix the result (a "Strategic Planning" another player plays with
  them goes back to the hand, one that resolved before them is spent). They may take the place of a reroll too, whoever
  rerolls (Gaeta's "FTL Operator" on Kat's or Anders' turn), as the die would be rolled then. The cards kept from the
  first roll, the -2 of "Evasive Maneuvers" too, don't modify the result.
- Who rolls a die ("Hotshot" is for Kat's own rolls in her Action step): whoever plays the Quorum, Mutiny or Skill Card,
  "Major Victory" and "Best of the Best" too, which its player rolls instead of the one who attacks; whoever activates
  the viper or the location, attacks the occupation forces or detains a human; the President for his "Detention" after a
  Quorum Card; the Admiral for a destination, also one the Mission Specialist chose; and the current player for "FTL
  Control", whoever activates it (rule 12.2), the Cylon ships' attacks, the placement on the Cylon Fleet board, a Crisis
  Card and an ally, whoever acts. While a Crossroads Card resolves, its player rolls the current player's dice.
- Kat's "Hotshot" on an attack goes back to her hand when another player's "Best of the Best" takes the roll.
- "Resolute" takes any undamaged location with an action, Cylon locations included; "Organized" 3 different ones, no
  Cylon location. Both may take the check of the "Brig" or "Detention" from outside, whose pass then moves him within
  that board (Tim Uren of Hoshi, in the BoardGameGeek FAQ). "Treatment" gives its 2 cards as fixed pairs, of colors in the target's skill set.
- "Blind Jump": the Admiral draws 1 Destination Card and the Mission Specialist keeps his card, also as a game option's
  "truly blind jump".
- "Alert Viper Pilot" during a skill check (a viper "Protect the Fleet" launched): Lee "Apollo" Adama boards it but
  takes no action, which could start another skill check before this one is resolved.
- "Moral Dilemma"'s 2 cards come after what the Mutiny Card brings, the "Brig" and the Mutiny Card discards
  (`DrawMutinyCardEventProcessor.afterDrawing`, the "Press Room"): a "Bait" among them draws another Mutiny Card, which
  then finds them done.
- "Cult Leader"'s "a player in the same location" is another player, as "Intimate"'s and "Treatment"'s "a player" are
  after their errata (A2.1.1.2, A2.1.1.16).
- "Human Delusion"'s cards are part of the check: "Quick Fix" may discard one, and their abilities resolve and trigger the
  "consequence" (the BoardGameGeek FAQ's sequence). "Logic-Bound" isn't optional.
  "Vanity", "Impulsive", "Misguided" and "Headstrong" don't bind a Super Crisis Card's check (rule 6.1.2.5).
- "Moral Compass" and "Choose a Different Path" act on the choice of a section, not on the targets a card asks for.
  "Moral Compass" may follow "Choose a Different Path" (FAQ), to the section Helo picks of the two.
  "Inspirational Leader" is for the player who drew the Crisis Card in his Crisis step; "Delusional Intuition" follows
  every Crisis Card Baltar draws, the Gas Cloud's too, once for the draw.
- "Deceitful" reduces Romo Lampkin's first discard of a card's effects, "Choose a Different Path"'s discard included
  (it is the card's result); a whole hand becomes "keep 1".
- Discards that several players choose at once (BoardGameGeek FAQ): how many cards each discards is settled first,
  player by player from the current one ("Deceitful", "For Love"), then everyone picks, then all are discarded. The picks
  are open, as the draws picked at once are: everyone sees who has picked, which cards, and who hasn't. A later player may
  so choose by what the others discard, as he could at a table that discards one by one; the cards end up face up on the
  discard piles anyway. "Headstrong"'s random cards come last, so nobody sees them before he picks,
  and so do the President's Quorum Cards over the limit.
- "For Love" reduces any Skill Card discard but the FAQ's three: the hand limit, a Super Crisis Card, and a discard that
  uses the discarder's own sheet ("Hotshot", "Dutiful", "Star Player"). Only positive abilities count for the third, as
  the BoardGameGeek FAQ says of "Alcoholic", "Terminal Illness" and "Reluctant", so it reduces "Conflicted Loyalties",
  "Kleptomania", "Moral Dilemma" and "Lies and Secrets" too. He still has to hold the whole cost. Costs a
  player chooses are reduced too (moving to another ship, the "Engine Room", "Hub Destroyed", "Assume Command",
  "Impeachment", "Selfish"): he then keeps 1 of the cards he named, of his choice, so a cost of any size, e.g. 9 cards
  for "Selfish"'s 20 strength, stays a choice among those cards. A discard down to 3 becomes one down to 4, an
  execution's hand "keep 1". An eliminated player's hand leaves the game with him: no discard to reduce. "Escort"
  doesn't act on a nuke's 8, but does on Kat's "Sacrifice". "Headstrong" applies at the hand limit too, but not to a
  cost or a discard down to 3.
- "Resolute" can't take the "Hangar Deck" from the "Brig", nor Infiltrate again (errata A2.1.1.1). "Visions" waits while
  "Detector Sabotage" is in play, and from the "Brig" ends without the discard down to 3 (FAQ), as Athena's "Hub
  Destroyed" does: only the return action discards (rule 6.2.3.5). "Primacy" places its basestar from
  the Cylon Fleet board when the supply is out (rule 11.4.2), and may take one off the main board only then.
- "Dutiful" follows an activation from anywhere, inside "Organized" too: "Organized"'s "same location more than once"
  limits only its own 3 locations. "Organized" goes on once he is in the "Brig", e.g. after a Treachery Card he
  discarded for "Dutiful" drew him a Mutiny Card (BoardGameGeek FAQ). "Modifications" is asked in every Activate Cylon Ships step, one without a
  Crisis Card too. "Alert Viper Pilot" is offered when "Launch Reserves" places its vipers, before it activates them.
  "Clouded" forbids the return to an occupied "Resurrection Ship". "Efficient" always shows every civilian ship.
- "Kleptomania"'s "Brig" comes at the end of the turn, after the discards. "Manipulative" gives a title its previous
  holder can't hold to the highest in line, who may be Ellen Tigh herself (rule A2.1.1.4).
- "Nothing But Trouble"'s note bans nothing: no Treachery Card has an action.
- A cost ("Terminal Illness", "Conflicted Loyalties", "Reluctant") is paid before the action, which then runs; the log
  shows the event twice.

## The Ionian Nebula

- The game has the rulebook's 35 Ally Cards; the 24 of the other print set stay out.
- The trauma pool is a bag of counts: a draw is random by the counts, and its fact names the token drawn. The box
  holds 38 tokens, 18 benevolent, 18 antagonistic and 2 disasters (`TraumaToken.inBox`): the rulebook gives the 38
  and the 2 disasters, the components sheet (`assets/Rules/BSG_All_texts_and_components.xls`) how the other 36 split.
- At setup, and for a new character after an execution, a disaster drawn is shown, set aside and drawn again, then goes
  back into the pool after the draw (rules A3.10, 7.6). It executes nobody there.
- "Human" in the trauma rules is `isHuman()`: an unrevealed Cylon who draws a disaster is executed, and so revealed;
  so is an Infiltrating Cylon Leader. A revealed Cylon, and a Leader who isn't Infiltrating, draw two more, the
  disaster kept aside until the draw is over, so the other one may come up.
- A draw of several tokens stops at an execution: the new character draws his own 3 (rule 7.6), not the rest of the
  draw that hit the old one.
- Who knows a token: its owner knows his own; nobody knows a pool token or the tokens on "Sickbay" and the "Brig"
  (until a player takes one); everyone knows a revealed one. An executed human discards his tokens face down.
- The token that replaces the one taken from "Sickbay" goes on "Sickbay": rule 8.2.1 says the location where the
  player started his turn, and the "Brig" of rule 9.3.1 is a misprint. It is placed as the old one is taken, before
  that one resolves.
- The encounter with an ally comes at the end of the player's own Movement step, at the same time as the abilities that
  end it, so he chooses the order ("Politically Adroit", Tim Uren in the BoardGameGeek FAQ; "Kleptomania" alike), and an
  ally may take him to a player for "Politically Adroit". It is one per turn because that step comes once; no other move encounters.
  With several allies on his location, he picks one. A revealed Cylon never encounters; an Infiltrating Cylon Leader
  does, as a human.
- "Strange Music" can't have an Infiltrating Cylon Leader draw the Loyalty Card: he would disregard the draw (rule
  6.2.1.3), so the player picks a human who can take it. The lower result of Gaius Baltar's Ally Card does nothing for
  such a Leader, the card for the Loyalty deck included.
- An ally drawn whose character a player has (in any version), who was executed, or whose location is out of play
  leaves the game, and the draw goes on; an empty deck draws nothing. At setup, a card for a chosen character goes
  back to the box.
- An ally's "4 or less" is a die roll of its own, open to the roll interrupts like any other.
- An encountered ally's token goes back into the pool and the ally leaves the board before its result resolves, so a
  result that draws trauma may draw that token, and a result that damages the ally's location removes no ally twice.
- With the pool empty, an ally goes on the board without a token; an encounter with it resolves nothing.
- A "Cylon player" of the replacement rule (7.5.1) is a player who isn't `isHuman()`. The one with the most trauma
  draws and places a token of his choice, the current player picking among the tied; with no Cylon holding trauma, the
  current player draws, with an unseen pool token. A damaged location's allies all leave first, then one replacement
  each; a new ally may stand in the damaged location. After an execution, the new character draws his trauma first,
  then his ally is replaced.
- Samuel T. Anders' lower result takes no assault raptor, though it counts as a viper (rule 11.3.2.2): the card moves
  the vipers to the "Damaged Vipers" box, where an assault raptor can't go. "Training a Rookie" says the same and takes
  none either.
- The "may" results are a choice with a decline. Lee "Apollo" Adama's upper result is one choice for all the unmanned
  vipers: they strike together, each destroying a raider in its area, or none does.
- Aaron Doral's upper result keeps a card and plays it at once through its event, as a card "Popular Influence" hands
  him, also without a legal target; the others go to the bottom in his order.
- Kara "Starbuck" Thrace's upper result takes an unmanned viper in space, or launches one from the "Reserves" as its
  first activation. Chief Galen Tyrol's and Diana "Hardball" Seelix's repairs take the damaged vipers with the lowest
  ids first.
- "Damage Galactica" on an ally is `damageGalactica()`: while Pegasus is in play, the current player may draw a
  Pegasus damage token instead (rule 11.7.2), as for a Crisis Card.
- A lost resource token leaves the game once resolved (rule 11.7.2.1), so the Galactica damage pile can hold a single
  token: "Basestar Bridge"'s draw of 2 then resolves that one, as "Damage Galactica" does.
- The basestar damage deck is built per objective: Kobol and Earth keep the four core tokens in their order, the Ionian
  Nebula has the six.
- "Collateral Damage" and "Damage to Personnel" resolve as they are attached, before a third damage destroys the
  basestar. "Collateral Damage"'s attacking player is the one acting as the damage comes: the pilot or the player who
  activates the fighter, Galactica or the nuke. Nobody attacks at "Derelict Basestar", so its current player picks.
  Raiders are alike, so he picks how many, not which ones.
- The Crossroads phase comes once, as the distance first reaches 8; a later 8 or more begins nothing. The deck is
  shuffled at setup and the phase deals from its top, since its own shuffle adds nothing; the sandbox can stack it.
- The final jump is any jump at 8 distance or more, as for Kobol: the phase always comes first, so that jump is the
  next one after the phase (rule 15.4.2).
- The token pick is one secret decision per player with trauma, all at once, so nobody sees who was asked or how fast
  an only answer came. A player with no trauma picks his result as his card is revealed.
- The cards are revealed clockwise from the current player.
- The phase interrupts the current player's turn (rule 15.1), so from its start to its end it is nobody's turn: no
  ability "during your turn" or "once per turn" can be used ("ECO Officer", "Longshot", "Hotshot", "Quick Fix",
  "Dutiful", "Maintenance Engineer", "Memento", "For Love"), not even by the current player resolving his own card, and
  "Preventative Policy" and "Negotiation", which last "this turn", don't apply in it: they wait for the turn to resume.
  Once-per-game abilities, such as "Escort", can be used.
- The player whose card resolves makes the choices the rules give the current player, e.g. the order of the raiders'
  areas, and is the acting player, e.g. for "Collateral Damage". From the Trial on, the current player makes them
  again. A current player executed in the phase still loses his turn, once the phase is over (rule 15.4.1's step 6).
- When too few basestars, raiders or vipers are left for both areas of the battle, the current player says how many go to
  each (rule 13.4, and Corey Konieczka's answer in the BoardGameGeek FAQ for New Caprica's battle), one kind of ship at a
  time. All that are left go. The vipers still come from the "Reserves" alternating between the two launch areas: the
  plain ones, then the Mark VIIs, then the assault raptors, as on "Raider Bay". Lee "Apollo" Adama's "Alert Viper Pilot" may put him in one of them, and his action
  comes at once, before the fleet marker goes back to the start.
- "Detector Sabotage" stops every player's look at Loyalty Cards, a revealed Cylon's too ("Strange Music"); without it,
  a revealed Cylon looks at a human's cards as anyone does.
- In the Trial, the President picks among the tied humans, also when he is one of them; with no President, the
  current player picks. Several eliminated players go in turn order from the current player. Nobody is eliminated
  when nobody holds a token after step 3.
- An eliminated player discards his Skill, Mutiny, Quorum and Super Crisis Cards, his miracle tokens, the Quorum Cards
  given to him and his trauma. An unrevealed Cylon reveals his first "You Are a Cylon" card. A human's execution costs
  the morale and resolves a Final Five card, but he picks no new character.
- No human left after an elimination: nobody takes the titles, and the Cylons win as the Trial ends, since nobody
  would draw a Crisis Card or bring the fleet to its last jump.
- The trauma, the allies and the Crossroads Cards leave the game at the Trial: the table then shows none of them, only
  the Crossroads board's last picture.
- The secrecy rule (3.2.7) isn't enforced: the chat stays free, and the reference states the rule.

## New Caprica

- The New Caprica phase begins once, the first time the distance reaches 7, wherever that happens: at a jump, through
  "Legendary Discovery", or in the sandbox. At a jump the setup's jump track reset (rule 14.2 step 7) takes the place
  of the jump's own, and "Lion's Head Nebula"'s +2 comes after it (A2.3.14.2). Away from a jump the setup resets the
  track all the same, and the turn goes on.
- The setup's "human players" are the `isHuman()` ones, so an unrevealed Cylon and an Infiltrating Cylon Leader go to
  "Resistance HQ", from wherever they are, the "Brig" and "Sickbay" too. A pilot leaves his viper in the Reserves, as at
  a reveal. Everyone else, the revealed Cylons and the Leaders who aren't Infiltrating, goes to "Occupation Authority".
  A "Stranded" Karl "Helo" Agathon stays off the board and arrives at "Resistance HQ" at the start of his second turn.
- The whole "Brig" empties at once, so its titles stay where they are: their holders were the highest in line among
  all the humans, every one of whom was in it, as `BrigTitles.afterLeaving` finds.
- The Locked Civilian Ships take every civilian ship not destroyed, from the pile and from space, in a random order
  that nobody knows. As after a shuffle of the pile, the ids are dealt anew and whoever looked at a ship forgets it.
- What lies in space when the phase begins stays there until Galactica returns (rule 14.2 step 2), unmanned vipers
  too; assault raptors go back to the Reserves with the pilots' vipers.
- New Caprica's locations are open to humans and Cylons alike (rule 9.8), the hazardous two ("Medical Center" and
  "Detention") only through effects. While Galactica is away they are the only locations a character may move to; a
  move among them takes no discard, as they are one area.
- Both stacks lie face down: everyone sees how many ships each holds, nobody which ones; the sandbox sees them. A ship
  destroyed off a stack shows its costs to everyone, and an evacuated one lies face down in space like any civilian ship.
- While Galactica is away (rule 14.4) an effect that does only what is ignored isn't offered, so nobody wastes an action
  on it: the nuke, "Panic", "Command". Only a Quorum Card is, as one without a legal target. A larger effect goes on without the ignored part: "Necessary Risk" gains its food
  and asks for no space area, "Clipped Wings" still needs a viper in space, leaves it there, repairs the damaged ones and
  draws its cards, "Negotiation" draws its card, and "damage 2 vipers" takes them from the "Reserves" alone.
- The Cylon Fleet board and the Pursuit track stand still while Galactica is away. Rule 14.4 names only the space areas
  around Galactica, but what moves the two are the ignored Cylon ship icons, and what "Detente", "Review Camera Footage"
  and the "Basestar Bridge" would do to them ends in those space areas. So these skip that part too.
- The Locked and the Prepared ships are neither the pile nor in space, so "draw and destroy a civilian ship" finds none
  while Galactica is away.
- The "Brig" is "Detention" for a character on New Caprica (rule 9.8.2) and "Sickbay" the "Medical Center" (FAQ errata),
  for every effect that sends him there. The two "You Are a Cylon" powers that send someone there reach only "a character
  on Galactica", as their text says, and nobody on New Caprica (Corey Konieczka in the BoardGameGeek FAQ). What else names the "Brig" or "Sickbay" reads the two as well: "Make an Ally", "Political Intrigue",
  "Self Destruction", "Convicted Criminal", "Spiritual Crisis", "Assume Command".
- A prisoner of "Detention" draws a Crisis Card in his turn and keeps his titles: the rules take these from the "Brig"'s
  prisoners alone.
- "Calculating" and "Impulsive" are disregarded in "Detention", as in the "Brig": its limit of two cards is the only one.
- The "Airlock"'s −4 for a target in the "Brig" doesn't reach a target in "Detention": it is the location's own
  rule, not an ability that names the "Brig".
- While the President is on New Caprica, the prisoners a Quorum Card names ("Execute Prisoner", "Presidential Pardon") are
  those of "Detention" (rule 9.8.2.1); with the President elsewhere after Galactica's return they are those of the "Brig".
  "Arrest Order" follows its target instead, to "Detention" from New Caprica and to the "Brig" from anywhere else (Corey
  Konieczka in the BoardGameGeek FAQ), though the letter of that rule would carry someone on Galactica to "Detention".
- The President rolls after the Quorum Card's effect and before "Adaptable" puts it back, for where he was as he played it.
  No roll for a President who is in "Detention" already, or whom the card itself executed or revealed. Only the President
  rolls, for a card of the President's hand: not the player of "Popular Influence" (FAQ), nor for "Skilled Politician".
- "Make a Deal" moves a prisoner of "Detention" to any New Caprica location, the "Medical Center" too, as on Galactica it
  takes "Sickbay". "Attorney", "Meticulous" and "Presidential Pardon" take only those that aren't hazardous: the FAQ's "any
  New Caprica location" for the first two meets its own rule that nobody moves to a hazardous location unless told to.
- An executed Cylon player discards his miracle tokens with his hand, as rule 7.1's first step says, and keeps his Super
  Crisis Cards (FAQ).
- A Cylon Leader who returns, or a Cylon who reveals, in the "Medical Center" stays where he is: no move, so nothing that
  a move would trigger.
- Lee "Apollo" Adama, chosen while Galactica is away, starts at "Resistance HQ" like everyone (rule 14.4.7), without a
  viper, as nobody launches then.
- While Galactica is away only New Caprica's locations can be activated, from afar too. The FAQ says so of "Organized" and
  "Resolute"; "Unorthodox Plan" follows them.
- "Resistance HQ" chooses another character on New Caprica, one in "Detention" too: nobody asks for his own execution.
  A Cylon player may be chosen, and is executed as rule 7.1 says: the location names "a character on New Caprica, human
  or Cylon", and "Resistance Bombing"'s execution is one a revealed Cylon may not ignore either (A2.3.11.1).
- "Detention"'s pass moves the player who took the action to a New Caprica location that isn't hazardous: the "Medical
  Center" is no place he chose to go. If someone freed him during the check, the pass does nothing, nor for
  Leoben ("Clouded") with others at all four open locations: he stays.
- An activation of the occupation forces places a token only on a board that has none when it begins, not on one its
  moves emptied. "Occupation Authority"'s Cylon Action on an empty board so leaves 2 tokens there, and with tokens on it
  activates one of them, its player's pick, not all as rule 8.6.1.2 says (FFG in the BoardGameGeek FAQ).
- "Breeder's Canyon"'s Cylon Action draws the turn's Crisis Card, whoever's turn it is: in a Cylon player's turn, which
  has no Activate Cylon Ships step, its icon activates all the same, and no turn has a Prepare for Jump step after it.
  The "Human Action" is for while Galactica is away, as the jump track is.
- The "Shipyard"'s Cylon Action shows the ship to him alone, and only he learns where he put it: the others see that he
  looked and put it back. Each player is shown the ships he looked at without their places, as another Cylon may have
  moved one since.
- The "Shipyard"'s evacuation goes to a viper launch area its player picks, and the move to Galactica it offers takes
  no discard and goes to a location that isn't hazardous.
- "Resolute" takes a New Caprica location's "Human Action" or its "Cylon Action" (FAQ), from afar or where Athena
  stands; without it she takes her side's. After an evacuation it offers the move to Galactica only to a human on New
  Caprica: a Cylon player isn't let on board, and one elsewhere has nowhere to come from.
- "Maximum Firepower" rerolls only its player's own attack on the occupation forces, in the window after the roll, which
  opens again on the new roll for another copy (FFG in the BoardGameGeek FAQ), and the cards played on the roll stay on
  the new one (rule 8.4.2). No auto-pass toggle passes it.
- A Cylon player detains a human only where both stand with a token; 4 to 7 sends him to the "Medical Center" (FAQ
  errata), whatever the "Sickbay" text of an older printing says.
- The New Caprica Crisis deck replaces the Crisis deck, it doesn't join it (rule 14.2 step 6): the old draw and discard
  piles leave the game, and the set-aside deck becomes the draw pile in the order it was shuffled. A card of the old deck
  that is in play when the phase begins, the turn's or one kept in play, stays until it is discarded, and then leaves the
  game too.
- At the jump that begins the phase, "Gas Cloud" and the looks at the top of the Crisis deck ("Raptor Pilot", a look at
  the top card) see the set-aside New Caprica deck, and the cards go back on it (A2.3.14.1): it is the deck the next
  Crisis Card comes from.
- A Crisis Card's occupation forces icon activates the tokens after its Cylon ships, in the Activate Cylon Ships step,
  also in a Cylon player's turn whose card "Breeder's Canyon" drew, and still after Galactica's return: rule 14.5.1
  lifts the ban on the ships' icons and says nothing of the tokens'.
- "Prepare or evacuate" offers only what can happen: nobody is asked when nothing can, and a single way is taken
  without asking. While Galactica is away only preparing can happen.
- "A human player on New Caprica" is an `isHuman()` player on a New Caprica location who isn't in "Detention" already
  (or in the "Medical Center", for a send there); with none, nobody is asked. "If the current player is on New
  Caprica" reads where he is as the effect resolves, and a revealed Cylon as current player ignores it (rule 6.1.2.1).
  "A Cylon Ally"'s first section isn't offered while the current player is elsewhere: its card says so.
- "Resistance Bombings"' pass lets the Admiral pay 1 morale to execute any player who isn't human, a Cylon Leader too
  (rule 6.2 treats Leaders as revealed Cylons), wherever he is, or to destroy 2 occupation forces, or neither. The
  second destruction is picked after the first, and with one token on the board the destruction takes only that one; with
  none it isn't offered.
- "Intra-Atmos Entry"'s fail damages Galactica only while it is in orbit: while it is away only the fuel is lost. Its
  check has Engineering beside Leadership, Tactics and Piloting, as the enlarged scan shows.
- "Rescue Detainees" and "Second Thoughts" let the current player move any one prisoner of "Detention", himself or
  another, to a New Caprica location that isn't hazardous, as every way out of "Detention" does; or nobody.
- "Marine Reinforcements"' destruction is the Admiral's, who picks the token's location before the discards.
- "Auto Jump" while Galactica is away brings it back in the jump's place: no Destination Card, the distance stays, and
  the token goes back to the start as after any "Auto Jump". The return places its ships as rule 14.5 lists them and
  doesn't reset the track, which is no longer used.
- Once Galactica is back the jump track isn't used at all (rule 8.7.2): nothing moves it, "FTL Control" has no action,
  and a jump icon does nothing, so the Mutineer draws no Mutiny Card for it (rule 8.7.1 ties the draw to the icons
  resolved). Each evacuation icon evacuates one ship in the Prepare for Jump step, which happens for it alone; the
  current player picks the viper launch area, and with no Prepared ship nothing happens. While Galactica is away the
  icon is ignored.
- In orbit the Pursuit track places no civilian ship (rule 14.5.4); its other spaces work as always.
- The Admiral may order Galactica to leave from anywhere, "Detention" too: rule 14.6 names no place, and he is left
  behind with the others.
- The order takes what it loses in this order: the Locked ships from the top, then the Prepared ones, then the humans on
  New Caprica, executed clockwise from the current player, and then the end of the game with its Personal Goals, its
  resource check and its Motive Cards. The executed players choose no new character, as the game ends, so rule 7.2's
  lack of characters can't end it first; they win or lose with their side. An unrevealed Cylon among them reveals as
  at any execution, and an Infiltrating Leader's Infiltration ends.
- The Admiral's Title Card keeps the later print, whose nuke the code follows (rule 11.6.1); the Pegasus print isn't
  used. The order to leave is rule 14.6's action, which the turn panel and the reference name.
- The journal's format 72 carries the games of the other objectives over; a New Caprica game saved before it has no
  set-aside deck, so the deploy abandons it. Format 73 carries every game over, a New Caprica one too.

## Out of scope

The BSG Campaign (see `CLAUDE.md`).
