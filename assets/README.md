# frakkin-toasters-assets

The images and rulebooks of [Frakkin Toasters](https://github.com/G2HJei/frakkin-toasters), the Battlestar Galactica
board game online, served by GitHub Pages at `https://assets.frakkintoasters.com/` (`CNAME`). The game's
repository holds the same files in its `assets/` folder, which a local run serves instead (its `agents/assets.md`).

- A folder per enum of the game's `core` module, a file per constant named like it (`CrisisCard/WATER_SABOTAGED.webp`),
  and `Character/`, `Title/`, `TitleIcon/`, `Token/`, `Die/`, `Back/`, `DeckId/`, `AllyToken/` for what no enum names.
- `Board/`: the board's pieces and the scan they were cut from. `Rules/`: the combined rulebook and its Appendix.
  `Site/`: the website's own pictures.
- A changed file is renamed to its next version, `-v2` before the extension, then `-v3`, and its old version removed,
  so no cache serves the old file under the name. The game finds the newest version by itself.

The board game was published by Fantasy Flight Games. Its names, rules, images and artwork belong to their owners, and
this project is not affiliated with or endorsed by Fantasy Flight Games or the owners of Battlestar Galactica.
