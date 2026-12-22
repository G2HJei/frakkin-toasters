# Frakkin Toasters

The Battlestar Galactica board game in the browser, free and open source. Play it at
**[frakkintoasters.com](https://frakkintoasters.com)**.

- **The full game** to the Kobol, the Earth or the Ionian Nebula objective, for 3 to 7 players: every Crisis, Super
  Crisis, Quorum, Mutiny, Loyalty and Motive Card, the 99 character abilities, Cylon Leaders, the Final Five, Pegasus,
  Demetrius, the Rebel Basestar, the Mission Cards, and the Ionian Nebula's trauma, allies, Crossroads and Trial. The rules engine judges every move; the table offers only legal answers.
- **Online play**: log in with Google, Discord or an emailed code, host or join a game, or watch one. Seats change
  hands, players vote, chat, and turn on auto-pass for the cards they don't want to be asked about.
- **Bots**: practice against bots, seat a bot in a game you host, or hand your seat to one.
- **Sandbox**: one user plays every seat and sees every card. Undo, restart with the same seed, set up a scenario
  (stack a card, move a character, place a ship, ...), and export or import the game's journal.

How it is built: [architecture.md](architecture.md). What is left to do: [roadmap.md](roadmap.md). Choices made where
the cards and rules are silent: [choices.md](choices.md).

## Develop locally

Install:

- **JDK 21** (the Gradle wrapper brings Gradle itself)
- **Docker**, for Postgres and the backend's tests (Testcontainers)
- **Node.js 24**, only to run `npm` yourself: the Gradle build downloads its own Node
- **IntelliJ IDEA** is the IDE the project is set up for: the "Run DEV" run configuration and
  `code-style-intellij.xml`. Any IDE works with Lombok's plugin.

**Run the app**:

```bash
git clone https://github.com/G2HJei/frakkin-toasters.git
cd frakkin-toasters
docker compose up -d                                              # Postgres on port 5433
./gradlew :backend:bootRun --args='--spring.profiles.active=dev'  # builds the frontend, serves the app on 8080
```

Open http://localhost:8080 and log in by name: the `dev` profile needs no client secrets. Start a sandbox to play
every seat, or open `/?as=<name>` in other tabs to play as several users in one browser. On Windows, use `gradlew.bat`
in place of `./gradlew`.

To work on the frontend with hot reload, keep the backend running and in `frontend/` run `npm ci` once, then
`npm run dev`: http://localhost:5173 proxies the API and the socket to 8080.

The real logins and the settings of a deployment are listed in the `Dockerfile`'s header, and the CI's secrets in
`.github/workflows/ci.yml`'s.

## Tests


| Tests                                                           | Command                      | Needs                                                                         |
| --------------------------------------------------------------- | ---------------------------- | ----------------------------------------------------------------------------- |
| everything but e2e                                              | `./gradlew build`            | Docker                                                                        |
| `core`: rules, engine, journal, projections, bots, architecture | `./gradlew :core:test`       |                                                                               |
| `backend`: sessions, sockets, lobby, codec, migrations          | `./gradlew :backend:test`    | Docker                                                                        |
| frontend unit tests (Vitest)                                    | `npm test` in `frontend/`    |                                                                               |
| frontend lint (ESLint)                                          | `npm run lint` in `frontend/` |                                                                              |
| e2e (Playwright)                                                | `npm run e2e` in `frontend/` | the app running with the`dev` profile, `npx playwright install chromium` once |

The e2e specs run against http://localhost:8080 (`E2E_BASE_URL` for another address). `playthrough.spec.ts` plays a
Kobol, an Earth and an Ionian Nebula game to the end and takes minutes: `--grep Earth` plays one, `PLAYTHROUGH_SEED`
another seed.

## On demand


| What                                                                                         | Command                                                                        |
| -------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------ |
| **Fuzzer**: bot games with every answer of every pause tried, written to `fuzzer-report.md`  | `./gradlew :core:fuzz -Pgames=100 -Pplayers=3-7`                               |
| one fuzzed game, traced in`core/build/fuzz`                                                  | `./gradlew :core:fuzz -Pplayers=4 -Pseed=117`                                  |
| **Bot arena**: bots against bots, written to `bot-report.md`                                 | `./gradlew :core:arena -Pgames=200 -Phumans=steady -Pcylons=default`           |
| one bot game, its answers and turns traced in`core/build/arena`                              | `./gradlew :core:arena -Pplayers=4 -Pseed=3`                                   |
| a fuzzer finding as a regression journal                                                     | `./gradlew :backend:test --tests '*FuzzJournalExportTest' -DfuzzJournal=4:117` |
| the wire schema and its TypeScript types, after a change to an event, a fact or a projection | `./gradlew :backend:exportSchema`, then `npm run gen` in `frontend/`           |
| the journal format lock, after a new`FORMAT_VERSION`                                         | `./gradlew :backend:test --tests '*FormatLockTest' -DupdateFormatLock=true`    |
| the bots' effect table, after a card's effects change                                        | `./gradlew :core:test --tests '*EffectTableTest' -DupdateEffects=true`         |

`-Pgames` is the number of seeds per player count (100 by default, players `3-7`). Both runs also take
`-Pobjective=EARTH` (or `IONIAN_NEBULA`, or `all`: the three by turns, by seed), `-PfirstSeed`, `-Pthreads` and `-Prounds`.
The fuzzer plays each game with options drawn from its seed (`-Poptions=default`: the lobby's defaults), and takes
`-Pfillings` (how many ways to pick cards or ships it tries at a pause, 32 by default, `all` for each),
`-Pdigests` (random answers, and each game's digest in `core/build/fuzz/digests.txt`, to show a change leaves the games
alone) and `-PautoPass` (random auto-pass toggles). The arena's sides take a preset (`steady`, `bold`, `wary`,
`rookie`), `default` or `random` (the fuzzer's answers), `-PhumanTuning`/`-PcylonTuning` move a side's weights for a
run (`helpRate=0.5,value.jump=0.5`), and `-Preport` writes the report elsewhere.

## Rights

A free, non-commercial fan project, so the people who own the game can play it together when they can't sit at one
table. You need your own copy of the game and its expansions. The board game was published by
Fantasy Flight Games. Its names, rules, images and artwork, including those in
assets/ and the frakkin-toasters-assets repository, belong to their owners, and this project is not affiliated with or endorsed by Fantasy Flight
Games or the owners of Battlestar Galactica. The code is licensed under the GPL-3.0.
