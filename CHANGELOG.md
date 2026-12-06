# Terra Natalis 1.0.0 for 1.21.1 and 1.20.1

First release, for Minecraft 1.21.1 (NeoForge, TerraFirmaCraft 4.2.16 or newer) and 1.20.1 (Forge, TerraFirmaCraft 3.2 or newer). Both versions have the same features.

## New: Spawn button

- A "Spawn" cycle button on the Game tab of the Create World screen, under Allow Commands. Each value shows the option's name, climate and difficulty (coloured), and its tooltip shows a description, the difficulty and the temperature and rainfall ranges.
- The button is greyed out when the world type is not TerraFirmaCraft's, and for debug worlds.
- Default options: Latium (temperate, normal, the default), Aethiopia (tropical, easy), Aegyptus (desert, hard), Germania (cold, hard), Thule (polar, extreme) and Fortuna (TerraFirmaCraft's own spawn).
- The choice is used once, when the world is created, and stored in the overworld's `data/terranatalis_spawn.dat`.

## How the spawn is placed

- Terra Natalis listens to `LevelEvent.CreateSpawnPosition` at high priority, before TerraFirmaCraft's own listener. When it finds a spot it sets the spawn and cancels the event; otherwise TerraFirmaCraft places the spawn as usual.
- Climate search: square rings of samples around the world preset's spawn center (every 128 blocks, up to 24000 blocks; past 32 rings the rings and points are thinned). Each sample reads TFC's biome layer (`BiomeExtension.isSpawnable`, the same rule TFC uses for its own spawn), partial chunk data from the region climate model (yearly average sea level temperature and rainfall) and the height noise (`getBaseHeight`). No chunks are generated during the search.
- The temperature that counts is the yearly average at the spawn's height, using TFC's own elevation rule (0.16225 °C per block above y 63, at most 17.8 °C).
- Ground must be between 1 and 48 blocks above sea level, and the climate must also fit 96 blocks away in each direction.
- The first matches are checked on real terrain: the candidate's chunk and its 8 neighbours are generated and searched from the middle outward for ground that is solid (or a thin layer on solid ground), not fluid, not in `#terranatalis:not_spawn_ground`, with two blocks of air above. A chunk with more than 51 water columns (of 256) is skipped. The climate is checked again at the spot's real height. Candidates near one that failed are skipped.
- The spawn TFC places (Fortuna, or when nothing fits) is recorded too, with its climate, for `/terranatalis info`.

## New: commands (operators)

- `/terranatalis info`, `/terranatalis climate`, `/terranatalis options`, `/terranatalis find <option>`. `find` runs the climate search only and prints a click-to-teleport position.

## Config

`config/terranatalis-spawn-options.json`, written on first start and read again every time it is used (Create World screen, world creation, commands), so edits apply to the next world without a restart.

Global keys: `default_option` (latium), `show_button` (true), `search_radius` (24000), `search_step` (128), `full_detail_rings` (32), `edge_margin` (96), `max_search_seconds` (30), `max_candidates` (12), `min_height_above_sea` (1), `max_height_above_sea` (48), `max_water_columns` (51), `reject_radius` (384).

Per option: `id`, `mode` (`climate` or `tfc_default`), `difficulty`, `temperature` [min, max], `rainfall` [min, max], and optionally `enabled`, `name`, `climate`, `description`, `center_x`, `center_z`, `search_radius`, `edge_margin`, `min_height_above_sea`, `max_height_above_sea`, `biomes` and `exclude_biomes` (biome ids or `#tags`). Names and tooltips can also come from lang keys `terranatalis.option.<id>`, `.climate` and `.tooltip`.

## Data pack tags

- `#terranatalis:not_spawn_biomes` (biome): no spawn is placed in these biomes. Empty by default.
- `#terranatalis:not_spawn_ground` (block): never stand on these. Default: `#minecraft:leaves`, `#minecraft:ice` (includes TFC sea ice and ice piles), magma blocks and powder snow.

## KubeJS (optional)

KubeJS 2101.7 on 1.21.1, KubeJS 2001.6 on 1.20.1. The plugin is loaded by KubeJS itself (`kubejs.plugins.txt`); without KubeJS none of it is loaded.

- `TerraNatalisEvents.modifyOptions` (startup): `add(id, {...})`, `edit(id, {...})`, `remove(id)`, `clear()`, `move(id, index)`, `has(id)`, `getIds()`, `setDefault(id)`, `getDefault()`, `set(key, value)`, `get(key)`, `get(id, key)`. Uses the config file's keys. Runs every time the options are loaded, so the button shows script options too.
- `TerraNatalisEvents.selectOption` (server): `option`, `fromButton`, `options`, `setOption(id)`.
- `TerraNatalisEvents.checkSpot` (server): `option`, `pos`, `ground`, `biomeId`, `averageTemperature`, `rainfall`, `reject()`.
- `TerraNatalisEvents.spawnChosen` (server): `option`, `outcome` (`found`, `tfc_default`, `not_found`), `pos`, `averageTemperature`, `rainfall`, `setPos(x, y, z)`.
- Binding `TerraNatalis`: `getOptions()`, `getDefaultOption()`, `isTfcWorld(level)`, `getAverageTemperature(level, x, z)`, `getAverageTemperature(level, x, y, z)`, `getRainfall(level, x, z)`, `getEstimatedSurface(level, x, z)`, `findClimate(level, optionId)`, `getWorldOption(server)`, `getWorldOutcome(server)`.

Example:

```js
// startup_scripts
TerraNatalisEvents.modifyOptions(event => {
  event.add('baetica', { name: 'Baetica', climate: 'Warm', difficulty: 'easy', temperature: [16, 24], rainfall: [100, 250] })
  event.setDefault('baetica')
})
// server_scripts
TerraNatalisEvents.checkSpot(event => {
  if (event.biomeId == 'tfc:lowlands') event.reject()
})
```

## Java API

`dev.travelboy.terranatalis.api`: register a `NatalisListener` with `TerraNatalisAPI.register(...)` for the same four hooks (`modifyOptions`, `selectOption`, `checkSpot`, `spawnChosen`). A listener that throws is logged and skipped.

## Version notes

- 1.21.1: the Game tab button is added through a mixin into `CreateWorldScreen$GameTab` using MixinExtras `@Local` (bundled with NeoForge).
- 1.20.1: Forge 1.20.1 has no MixinExtras, so the mixin redirects the tab's first `createRowHelper` call to keep the row helper. TFC 3.x calls: `ChunkDataProvider.createAndGeneratePartial`, `ChunkData.getAverageTemp`, `OverworldClimateModel.getAdjustedAverageTempByElevation`. TFC 3's own "average temperature" is the sea level value; `/terranatalis climate` shows the average at your height so it matches the search.

## Compatibility

- Works with TerraFirmaCraft world presets that change the climate scales or the spawn center (tested with the TerraFormaRoma preset).
- Cold Sweat with TFC Cold Sweat: the default Latium start stays inside Cold Sweat's habitable range through the first night. Cold Sweat's "Inhospitable" advancement can still appear a few seconds after joining; it does not mean the spawn is cold.
- Another mod that places the world spawn in the same event at normal or lower priority is skipped when Terra Natalis finds a spot.

## Requirements

- 1.21.1: NeoForge 21.1, TerraFirmaCraft 4.2.16 or newer.
- 1.20.1: Forge 47, TerraFirmaCraft 3.2 or newer.
- Optional: KubeJS.

Made by Travelboy22. MIT license.
