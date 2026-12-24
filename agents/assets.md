# Assets

The images and documents the pages show: where they live, how the pages load them, and how to change one.

## Where they live

- The assets repository, `frakkin-toasters-assets` (`github.com/G2HJei/frakkin-toasters-assets`), which GitHub Pages
  serves as it is (`.nojekyll`) at its custom domain, `https://assets.frakkintoasters.com/` (`CNAME`; DNS: a CNAME
  record from `assets` to `g2hjei.github.io`): that is where the deployed pages load them from.
- Its mirror, `assets/` at this repository's root: the same files at the same paths. The build lists it, and a local
  server serves it in GitHub Pages' place.
- `materials-unsorted/` stays in this repository and never goes into the assets repository.

The folders:

- A folder per enum of `core`, a file per constant named like it (`CrisisCard/WATER_SABOTAGED.webp`, a Skill Card as
  `SkillCardType/TYPE_value`, a dial as `Resource/RESOURCE_value`), and for what no enum names: `Character/` (`card/`,
  `player-token/`, `piloting-token/`), `Title/`, `TitleIcon/` (the insignia cut out of the title cards), `JumpIcon/`
  (the "prepare for jump" icon cut out of a Crisis Card, `PREPARE_FOR_JUMP`), `MutineerIcon/` (the Mutineer's
  insignia, a brass dog tag with the fleet's emblem cut out of a photo of one, `MUTINEER`), `Token/`,
  `Die/`, `Back/`, `DeckId/` (the decks' backs) and `AllyToken/` (an ally's round token, by its card).
- `Board/`: the board's pieces (`galactica`, `basestar`, `colonial-one`, `pegasus`, `jump-track`, `pursuit-track`,
  `cylon-locations`, `demetrius`, `rebel-basestar`, `rebel-basestar-cylon`, `boarding-party`), and `BOARD.webp`, the
  scan they were cut from, which no page shows. `new-caprica` is New Caprica's board, composed on the settlement picture
  of `materials-unsorted/`: its locations in frames cut from `galactica` holding their `Location/` cards' pictures (the
  cards cut whole from the New Caprica board's scan there), its stacks cut from that scan, whose occupation force
  piece is `Token/OCCUPATION_FORCE`.
- `Rules/`: the combined rulebook and its Appendix (CLAUDE.md "Scope"), which the reference opens (`labels/rules.ts`),
  the FAQ 2.1 (`Battlestar Galactica - Official FAQ.pdf`), which the code cites as "FAQ" and no page opens, and the
  components sheet (`BSG_All_texts_and_components.xls`: every card, token and ship with its copies, before rule A2.7
  removes some), which the code cites for counts the rulebook doesn't give and no page opens.
- `Site/`: the website's own pictures (the trailer's poster).
- The root holds only the repository's own files (`README.md`, `.nojekyll`, `CNAME`, `.gitignore`), which the build
  doesn't list.

What stays in the app: `frontend/public/` (the favicons, the logo, the installed app's icon and the link preview's image,
which browsers and previews ask the site itself for, at fixed URLs; `scripts/app-icon.mjs` renders the icon,
`scripts/og-image.mjs` the preview), the SVG the code draws
(`table/board/icons/`, `table/starfield.svg`, `Glyph.tsx`, `StepIcon`) and the sound (`table/your-move.mp3`).

## How the pages load them

- `src/art/assets.ts` names an asset by its path without its version and extension (`Board/galactica`), and gives the
  URL of its newest version: `assetUrl` for what the code can't do without (it throws, which a test that renders it
  catches), `findAssetUrl` where the UI falls back to the name (`art/images.ts`), `assetNames` for all of them. The
  list is the mirror's at build time (`virtual:asset-files`, `assetFiles` in `vite.config.ts`): a file the mirror
  lacks doesn't exist for the pages, on GitHub Pages either.
- The base is index.html's `<meta name="frakkin-assets">`, GitHub Pages in the build. A server that serves the mirror
  serves it at `/frakkin-toasters-assets/`, named after the repository, and names that path in the meta instead:
  - bootRun (the local run, IntelliJ's "Run DEV") sets `frakkin.assets-location` to the checkout's `assets/`, and
    `StaticResources` serves it (`no-cache`) and rewrites the meta of the index.html it serves (`LocalAssetsTest`).
    Not by the dev profile: the VPS may run with it (ci.yml's `SPRING_PROFILES_ACTIVE`).
  - The Vite dev server (`assetFiles`) serves it the same way, and lists it anew when a file comes or goes.
  - CI's e2e runs the jar with `--frakkin.assets-location=file:assets/`, so the specs don't depend on GitHub Pages.
  - The deployed jar sets none, and holds no image: the pages load them from GitHub Pages.
- GitHub Pages answers with `Access-Control-Allow-Origin: *`, so an image works as a CSS mask too, and with
  `Cache-Control: max-age=600`: browsers and its CDN keep a file up to 10 minutes under its URL.

## Changing an asset

A changed file gets a new name, so no cache serves the old one under it:

1. Name the changed file's next version, `-v2` before the extension (`CrisisCard/WATER_SABOTAGED-v2.webp`), then `-v3`,
   and remove the old version. `assetUrl` takes the newest version by itself, so no code changes for it; a layout
   measured on the image names its file (`table/board/*.layout.json`'s `image`). A new file starts without a version.
2. Make the same change in the assets repository's checkout (where it is on this machine is in Claude's memory). The two
   match file for file: `diff -r --exclude=.git --exclude=.idea assets <checkout>` prints nothing.
3. Commit it there, but never push: the user pushes it if they keep the change, and before this repository's change
   deploys, as the deployed pages ask GitHub Pages for the files the build listed.
4. Tell the user which files changed in the assets repository and that the commit waits for their push.
