# Terra Natalis

Choose where your TerraFirmaCraft world begins.

Terra Natalis adds a **Spawn** button to the Game tab of the Create World screen. Each choice is a starting
climate, and the world spawn is placed on land whose yearly average temperature and rainfall fit it:

| Option | Climate | Difficulty | Yearly average | Yearly rainfall |
|---|---|---|---|---|
| Latium (default) | Temperate | Normal | 12 to 20 °C | 200 to 400 mm |
| Aethiopia | Tropical | Easy | 22 to 32 °C | 300 to 500 mm |
| Aegyptus | Desert | Hard | 20 to 35 °C | 0 to 100 mm |
| Germania | Cold | Hard | -4 to 4 °C | 150 to 450 mm |
| Thule | Polar | Extreme | -30 to -12 °C | 0 to 500 mm |
| Fortuna | Random | Varies | TerraFirmaCraft's own spawn | |

For Minecraft 1.21.1 (NeoForge). Needs TerraFirmaCraft 4.2.16 or later.

## How it works
- The search starts at the world preset's spawn center and walks outward. It reads TerraFirmaCraft's own world
  generation layers (the biome layer and the region climate model), which are cheap: no chunks are generated
  while searching.
- A column counts when TFC would spawn a player on its biome (no ocean, lake, mountain or shore), and when
  its climate, and the climate `edge_margin` blocks away in each direction, is in range.
- Only the final spot is generated: the candidate's chunk and its neighbours, looking for solid ground (not
  leaves or water) with room to stand. The temperature at the spot's real height must still be in range;
  otherwise the next candidate is tried.
- The world spawn is set before any player joins, so everyone, on single player or a server, starts there.
- If nothing fits within the search radius, TerraFirmaCraft places the spawn as usual and the log says so.
- Fortuna and worlds that don't use TerraFirmaCraft's generator are left alone.

## Config
`config/terranatalis-spawn-options.json` is written on first start. It is read again every time it is used,
so changes apply to the next world created, without a restart.

- `default_option`: the option the button starts on, and the one a dedicated server uses.
- `search_radius` (24000), `search_step` (128), `edge_margin` (96), `max_search_seconds` (30), `max_candidates` (12), `max_height_above_sea` (48: ground at y 111 or lower, so a cold start is a cold land rather than a cold hilltop). Past 32 rings (about 4000 blocks) the search samples more sparsely.
- `options`: each has `id`, `mode` (`climate` or `tfc_default`), `difficulty` (`easy`, `normal`, `hard`,
  `extreme`, `varies`), `temperature` [min, max] in °C and `rainfall` [min, max] in mm. Optional: `name`,
  `climate`, `description` (text instead of the lang keys `terranatalis.option.<id>`, `.climate` and
  `.tooltip`), `center_x`, `center_z`, `search_radius` and `max_height_above_sea`.

## Commands (operators)
- `/terranatalis info`: the option this world was created with, and its spawn's climate.
- `/terranatalis climate`: yearly average, current temperature and rainfall where you stand.
- `/terranatalis options`: the options and their ranges.
- `/terranatalis find <option>`: runs the climate search in this world (no chunks generated) and prints the
  first column that fits, with a click-to-teleport command. Handy for tuning the ranges.

## Tested (1.0.0, dev client, TFC 4.2.16, Cold Sweat 2.4.5 + TFC Cold Sweat 2.1.3)
With the TerraFormaRoma world preset (temperature and rainfall scale 20000, spawn center 0, 5000), seed 12345:

| Option | Spawn | Yearly average | Rainfall | Search |
|---|---|---|---|---|
| Latium | 136 75 5000, temperate woodland | 16.3 °C | 218 mm | 2.8 s |
| Aethiopia | 1016 65 7048 | 22.4 °C | 327 mm | 1.2 s |
| Aegyptus | -5752 76 11399, cactus desert | 20.4 °C | 83 mm | 3.3 s |
| Germania | -1016 70 -136, dark forest | 2.7 °C | 257 mm | 9.1 s |
| Thule | 2312 90 -5496, snowy tundra | -15.0 °C | 315 mm | 7.2 s |
| Fortuna | 983 68 5860 (TFC's own) | 19.3 °C | 291 mm | |

- Latium's first midnight (worlds start on June 1): Cold Sweat world temperature 68.8 °F, inside the 41 to 100 °F range.
- Cold Sweat's "Inhospitable" advancement was granted a few seconds after joining in most test worlds, even at 62 to
  75 °F; it is not a sign of a cold spawn.
- Not tested: a dedicated server, and the tooltips on screen (the test bridge cannot hover).

## Building
`gradlew build`. Dev runs: `gradlew runClient`; Cold Sweat and TFC Cold Sweat are in the dev runs; `-PnoColdSweat` leaves them out.
GameTests: `gradlew runGameTestServer`.

## License
MIT © 2026 Travelboy22
