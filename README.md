# Terra Natalis

Choose where your TerraFirmaCraft world begins.

Terra Natalis adds a **Spawn** button to the Game tab of the Create World screen. Each choice is a starting climate,
and the world spawn is placed on land whose yearly average temperature and rainfall fit it. New players can start
somewhere mild instead of on a frozen tundra, and experienced players can pick a hard start on purpose.

| Option | Climate | Difficulty | Yearly average | Yearly rainfall |
|---|---|---|---|---|
| Latium (default) | Temperate | Normal | 12 to 20 °C | 200 to 400 mm |
| Aethiopia | Tropical | Easy | 22 to 32 °C | 300 to 500 mm |
| Aegyptus | Desert | Hard | 20 to 35 °C | 0 to 100 mm |
| Germania | Cold | Hard | -4 to 4 °C | 150 to 450 mm |
| Thule | Polar | Extreme | -30 to -12 °C | 0 to 500 mm |
| Fortuna | Random | Varies | TerraFirmaCraft's own spawn | |

The mod adds no blocks, items or recipes. Everything happens once, when a world is created.

## Requirements

| Minecraft | Loader | TerraFirmaCraft | Branch |
|---|---|---|---|
| 1.21.1 | NeoForge 21.1 | 4.2.16 or later | `1.21.1` |
| 1.20.1 | Forge 47 | 3.2.0 or later | `1.20.1` |

KubeJS is optional (2101.7 on 1.21.1, 2001.6 on 1.20.1). Without it the mod works the same, only the script events
are missing.

## How to use it

1. Open **Create New World** and go to the **Game** tab.
2. Under "Allow Commands" is the **Spawn** button. Click it to cycle through the options; hover over it to read about
   the climate and see its temperature and rainfall ranges.
3. Create the world. Before anyone joins, Terra Natalis finds a fitting spot and makes it the world spawn.

Everyone who joins starts at that spawn, on single player, LAN and servers alike. A dedicated server has no Create
World screen: it uses `default_option` from the config (Latium unless changed). The button is greyed out when the
world type is not TerraFirmaCraft's, because the search needs TFC's world generator.

The spawn is chosen once. An existing world is never moved, and `/spawnpoint`, beds and the like work as usual.

## How the spot is found

- **Climate search (cheap).** Starting at the world preset's spawn center, the search walks outward in square rings
  (every 128 blocks, up to 24000 blocks away; past about 4000 blocks it samples more sparsely). At each sample it
  reads TerraFirmaCraft's own world generation layers: the biome layer (is this land TFC would spawn a player on, so
  no ocean, lake, mountain or shore), the region climate model (yearly average temperature and rainfall) and the height
  noise (roughly how high the ground is). No chunks are generated, so tens of thousands of samples take a few seconds.
- **Friendly land only.** TerraFirmaCraft's own "spawnable" rule still allows volcanoes, mountains, canyons,
  plateaus and ice sheets. Terra Natalis only uses gentle landforms: plains, lowlands, hills, rolling hills, river
  valleys, flat karst land, dunes for deserts and flat glacial ground for polar starts (the tag
  `#terranatalis:spawn_landforms`). The landform must fit at the spot and 96 blocks around it, so the spawn is not
  at the foot of a volcano either.
- **Not on an island.** Most of the ground within 512 blocks must be land, so the spawn is never on a small island.
- **The best spot, not just the nearest.** The search gathers up to 12 matches and tries the best first: plains,
  lowlands, river valleys and rolling hills first, then spots with a river nearby, then spots near the coast.
- **Temperature at height.** The temperature that counts is the yearly average at the spawn's height. TFC makes
  high ground colder (about 1.6 °C per 10 blocks), so the search checks the temperature where you will stand, and
  ground more than 48 blocks above sea level is skipped: a cold start is a cold land, not a cold hilltop.
- **Not on an edge.** The climate must also fit 96 blocks away in each direction, so the spawn is not on the border
  of a climate zone.
- **Real terrain (only the final spot).** The first matches are checked on real terrain: the candidate's chunk and its
  neighbours are generated and searched for solid, dry ground with room to stand (not leaves, ice or water, not a
  marsh or tidal flat). The climate is checked again at the spot's real height.
- **Fallback.** If nothing fits within the search radius or the time limit, TerraFirmaCraft places the spawn as
  usual and the log says so.

Fortuna skips all of this and leaves the spawn to TerraFirmaCraft, so it follows the world preset and TFC's own world
settings (spawn center and distance).

## Commands (operators)

| Command | What it does |
|---|---|
| `/terranatalis info` | The option this world was created with, how the spawn was placed and its climate. |
| `/terranatalis climate` | Yearly average and current temperature and rainfall where you stand, the landform, its score and whether it is mainland. |
| `/terranatalis options` | The options in effect (after config and scripts) and their ranges. |
| `/terranatalis find <option>` | Runs the climate search in this world (no chunks generated) and prints the first column that fits, with a click-to-teleport command. Handy for tuning ranges. |

## Config

`config/terranatalis-spawn-options.json` is written on first start. It is read again every time it is used, so
changes apply to the next world created, without a restart. It is a JSON file rather than a TOML config because the
option list is a list of objects.

Global settings:

| Key | Default | Meaning |
|---|---|---|
| `default_option` | `latium` | The option the button starts on, and the one a dedicated server uses. |
| `show_button` | `true` | `false` hides the Spawn button, so every new world uses `default_option`. |
| `search_radius` | `24000` | How far from the center the search looks, in blocks (at least 256). |
| `search_step` | `128` | Distance between climate samples, in blocks (at least 16). |
| `full_detail_rings` | `32` | Rings of samples searched in full before the walk thins out (32 x 128 = 4096 blocks). |
| `edge_margin` | `96` | The climate must also fit this many blocks away in each direction. 0 turns it off. |
| `max_search_seconds` | `30` | Time limit for one search. |
| `max_candidates` | `12` | Climate matches checked on real terrain before giving up. |
| `min_height_above_sea` | `1` | Lowest ground allowed, in blocks above sea level (y 63). |
| `max_height_above_sea` | `48` | Highest ground allowed, in blocks above sea level. |
| `max_water_columns` | `51` | A chunk with more water columns than this (of 256) is not used for the spawn. |
| `reject_radius` | `384` | Candidates this close to one that failed on real terrain are skipped. |
| `landforms` | `["#terranatalis:spawn_landforms"]` | TFC landforms (biome ids or `#tags`) a spawn may be on. |
| `preferred_landforms` | `["#terranatalis:preferred_spawn_landforms"]` | Landforms tried first among the matches. |
| `candidate_pool` | `12` | Climate matches gathered (at least 256 blocks apart) before the best are tried. |
| `pool_window` | `2048` | The pool only takes matches this many blocks beyond the first one, so rare climates stay fast. |
| `land_check_radius` | `512` | Most ground within this radius must be land (16 points at half and full radius). 0 turns it off. |
| `min_land_fraction` | `0.75` | Share of those points that must be land. |
| `water_bonus_radius` | `128` | A river within this distance, or the coast within twice it, makes a spot preferred. |

Each entry of `options`:

| Key | Required | Meaning |
|---|---|---|
| `id` | yes | Unique id. Also the lang key `terranatalis.option.<id>`. |
| `mode` | no | `climate` (default) or `tfc_default` (leave the spawn to TFC, like Fortuna). |
| `difficulty` | no | `easy`, `normal`, `hard`, `extreme` or `varies` (coloured on the button); any other word shows grey. |
| `temperature` | no | `[min, max]` yearly average in °C at the spawn's height. Missing means any. |
| `rainfall` | no | `[min, max]` yearly rainfall in mm. Missing means any. |
| `enabled` | no | `false` keeps the entry in the file but leaves it off the button. |
| `name`, `climate`, `description` | no | Literal text instead of the lang keys `terranatalis.option.<id>`, `.climate` and `.tooltip`. |
| `center_x`, `center_z` | no | Where the search starts, instead of the world preset's spawn center. |
| `search_radius`, `edge_margin`, `min_height_above_sea`, `max_height_above_sea`, `landforms` | no | Per option values of the global settings. |
| `biomes` | no | Biome ids or `#tags` the final spot must be in, for example `["#tfc:is_forest"]` or `["tfc:plains"]`. |
| `exclude_biomes` | no | Biome ids or `#tags` the final spot must not be in. |

Example: a warm, dry start in the south, offered as the default.

```json
{
  "default_option": "baetica",
  "options": [
    { "id": "baetica", "name": "Baetica", "climate": "Warm", "difficulty": "easy",
      "description": "Olive country: warm summers, mild winters and little rain.",
      "temperature": [16, 24], "rainfall": [100, 250], "center_z": 6000 },
    { "id": "latium", "difficulty": "normal", "temperature": [12, 20], "rainfall": [200, 400] },
    { "id": "fortuna", "mode": "tfc_default", "difficulty": "varies" }
  ]
}
```

## For modpack makers

Everything a pack might want to change, in one place.

### Config file

See [Config](#config). Ship `config/terranatalis-spawn-options.json` with the pack to set your own options and
default. Set `show_button` to `false` to make every world start in your chosen climate. Translate or rename options
with a resource pack (`terranatalis.option.<id>`, `.climate`, `.tooltip`) or with the `name`, `climate` and
`description` keys.

### Data pack tags

| Tag | Default | Meaning |
|---|---|---|
| `#terranatalis:spawn_landforms` (biome) | plains, hills, lowlands, rolling hills, river valley, salt flats, dunes, flat karst land, drumlins, patterned ground and similar | The landforms a spawn may be on (the default of `landforms`). |
| `#terranatalis:preferred_spawn_landforms` (biome) | plains, lowlands, river valley, rolling hills, karst plains | Landforms tried first. |
| `#terranatalis:not_spawn_biomes` (biome) | empty | No spawn is ever placed in these biomes, for every option. |
| `#terranatalis:not_spawn_ground` (block) | leaves, ice, sea ice, magma, powder snow | A player is never spawned standing on these blocks. |

Entries for landforms that only exist on one TFC version are optional, so the same tags work on both. Files:
`data/terranatalis/tags/worldgen/biome/spawn_landforms.json`, `preferred_spawn_landforms.json`, `not_spawn_biomes.json` and
`data/terranatalis/tags/block/not_spawn_ground.json` (`tags/blocks/` on 1.20.1).

### KubeJS (optional)

With KubeJS installed, Terra Natalis adds the event group `TerraNatalisEvents` and the binding `TerraNatalis`.

| Event | Script type | When | What it can do |
|---|---|---|---|
| `modifyOptions` | startup | Every time the options are loaded (Create World screen, world creation, commands) | Add, edit, remove and reorder options; change the default and any global setting. Uses the config file's keys. |
| `selectOption` | server | A new world's spawn is about to be placed | Read the option (`event.option`, `event.fromButton`, `event.options`) and pick another with `event.setOption(id)`. |
| `checkSpot` | server | For each spot found on real terrain | Read `event.pos`, `event.ground`, `event.biomeId`, `event.averageTemperature`, `event.rainfall`; `event.reject()` makes the search go on. |
| `spawnChosen` | server | The spawn was placed (by Terra Natalis or TFC) | Read `event.option`, `event.outcome` (`found`, `tfc_default`, `not_found`), `event.pos` and its climate; `event.setPos(x, y, z)` moves it. |

`modifyOptions` methods: `add(id, {...})` (adds, or replaces an option with that id), `edit(id, {...})` (changes
some keys), `remove(id)`, `clear()`, `move(id, index)`, `has(id)`, `getIds()`, `setDefault(id)`, `getDefault()`,
`set(key, value)` for global settings, and `get(key)` / `get(id, key)` to read values as JSON text.

The `TerraNatalis` binding (also usable from Java as `TerraNatalisAPI`):

| Method | Returns |
|---|---|
| `getOptions()` | The option ids in effect, in button order. |
| `getDefaultOption()` | The default option's id. |
| `isTfcWorld(level)` | True if the level uses TFC's generator. |
| `getAverageTemperature(level, x, z)` | Yearly average in °C at the column's estimated surface (no chunks generated). |
| `getAverageTemperature(level, x, y, z)` | The same at a given height. |
| `getRainfall(level, x, z)` | Yearly rainfall in mm. |
| `getEstimatedSurface(level, x, z)` | TFC's estimate of the ground height. |
| `findClimate(level, optionId)` | The first column that fits the option's climate (estimated height), or null. |
| `getWorldOption(server)`, `getWorldOutcome(server)` | What this world was created with. |

Climate methods return `NaN` in a world without TFC's generator.

Example scripts:

```js
// kubejs/startup_scripts/spawn_options.js
TerraNatalisEvents.modifyOptions(event => {
  event.add('baetica', { name: 'Baetica', climate: 'Warm', difficulty: 'easy',
    temperature: [16, 24], rainfall: [100, 250], biomes: ['#tfc:is_forest'] })
  event.edit('latium', { temperature: [14, 20] })
  event.remove('thule')
  event.move('baetica', 0)
  event.setDefault('baetica')
})
```

```js
// kubejs/server_scripts/spawn.js
TerraNatalisEvents.selectOption(event => {
  // A server without a Create World screen: pick a random mild start
  if (!event.fromButton) event.setOption(Math.random() < 0.5 ? 'latium' : 'aethiopia')
})

TerraNatalisEvents.checkSpot(event => {
  // Never start on sand
  if (event.ground.block.id == 'minecraft:sand' || event.ground.block.id.startsWith('tfc:sand/')) event.reject()
})

TerraNatalisEvents.spawnChosen(event => {
  console.info(`Spawn for ${event.option} (${event.outcome}) at ${event.pos.x} ${event.pos.y} ${event.pos.z}, ${event.averageTemperature} C`)
})
```

### Java API

Other mods can register a `dev.travelboy.terranatalis.api.NatalisListener` with `TerraNatalisAPI.register(...)`.
It has the same four hooks as the KubeJS events (`modifyOptions`, `selectOption`, `checkSpot`, `spawnChosen`), with
context objects in the `api` package.

### Notes

- The choice is stored in the overworld's `data/terranatalis_spawn.dat`.
- Terra Natalis places the spawn in `LevelEvent.CreateSpawnPosition` at high priority, before TerraFirmaCraft's own
  listener, and cancels the event when it found a spot. Mods that place the spawn in the same event at normal or
  lower priority are skipped then.
- The spawn is set before the first player joins, so there is no teleport on first join.

## Compatibility

- **TerraFirmaCraft world presets:** the search uses the preset's spawn center and climate scales, so it works with
  presets that change the temperature or rainfall scale (it was tested with the TerraFormaRoma preset).
- **TFC GenViewer and other world setting screens:** fine. Fortuna keeps TFC's own spawn settings.
- **Cold Sweat with TFC Cold Sweat:** the default Latium start stays inside Cold Sweat's habitable range through the
  first night. Cold Sweat's "Inhospitable" advancement can still appear a few seconds after joining even in a warm
  spot; it does not mean the spawn is cold.

- **TerraFirmaCraft 3.x (1.20.1):** TFC's own "average temperature" (F3 screen) is the sea level value there; the
  temperature you actually feel is lower on high ground. Terra Natalis, `/terranatalis info` and
  `/terranatalis climate` always use the average at your height, on both versions.

## Tested

1.0.1, TerraFormaRoma world preset, every spawn checked with `/terranatalis info` (landform at the spawn):

| Option | Seed 12345 | Seed 777 | Seed 2026 |
|---|---|---|---|
| Latium | rolling hills, river near | river valley | river valley |
| Aethiopia | plains (search only) | river valley | river valley |
| Aegyptus | plains (search only) | rolling hills | plains |
| Germania | plains (search only) | river valley | rolling hills |
| Thule | river valley (search only) | river valley | river valley |

All on the mainland, searches 1 to 6 seconds. A further random Latium world spawned in a grassy river valley.

1.0.0, in dev clients:

| Version | What | Result |
|---|---|---|
| 1.21.1, TFC 4.2.16, TerraFormaRoma world preset | All six options, button and commands | Latium 136 75 5000 (16.3 °C), Aethiopia 1016 65 7048 (22.4 °C), Aegyptus -5752 76 11399 (20.4 °C, desert), Germania -1016 70 -136 (2.7 °C), Thule 2312 90 -5496 (-15.0 °C), Fortuna left to TFC. Searches take 1 to 10 seconds. |
| 1.21.1, with Cold Sweat 2.4.5 and TFC Cold Sweat | Latium's first night | World temperature 68.8 °F, inside the habitable 41 to 100 °F. |
| 1.21.1, KubeJS 2101.7.2 | Every event and the binding | A script option shows on the button; selectOption, checkSpot (reject), spawnChosen (move) and the binding all work. |
| 1.20.1, TFC 3.2.30, default preset | Button, Latium, Thule, Fortuna, commands | Thule -4600 85 -5880 (-13.2 °C); Fortuna recorded TFC's own spawn. |
| 1.20.1, KubeJS 2001.6.5 | Every event and the binding | Same script as 1.21.1, same results. |
| Both, without KubeJS | Loading, GameTests | Loads on a dedicated server (GameTest server) and in the client; 9 of 9 GameTests pass. |

Not tested: a real dedicated server with players joining.

## Building from source

- `1.21.1` branch: Java 21. `gradlew build` puts the jar in `build/libs`.
- `1.20.1` branch: Java 17. `gradlew build`; the reobfuscated jar is in `build/libs`.
- Dev runs: `gradlew runClient`. Add `-PwithKubeJS` to run with KubeJS. On 1.21.1, Cold Sweat and TFC Cold Sweat are in
  the dev runs; `-PnoColdSweat` leaves them out.
- GameTests: `gradlew runGameTestServer`.

The repository has two branches, `1.21.1` (NeoForge) and `1.20.1` (Forge). The 1.20.1 branch is usually checked out as
a worktree in a sibling folder.

## License

MIT. Made by Travelboy22. You are welcome to include Terra Natalis in modpacks.
