# Terra Natalis 1.0.2 for 1.21.1 and 1.20.1

## 1.0.2

- `/terranatalis info` and `/terranatalis climate` now say how many of the 16 land check points are land, and call a spot "mainland", "coastal land" or "mostly sea around". Before, a spot a few blocks from the chosen candidate could fall just under the 75% line near a coast and be reported as "island or coast", which read like the island bug had come back. The search itself is unchanged.

## 1.0.1

A fix for bad starting spots. A temperate start could put you on a volcano on a small island. Spawns are now always on gentle, open land, never on islands, and the search prefers plains, river valleys and rolling hills near a river or the coast.

## Fixed

- **No more volcano, mountain or island starts.** TerraFirmaCraft's own "spawnable" rule only rules out oceans, lakes, rivers and shores. It still allows shield volcanoes, volcanic and other mountains, canyons, plateaus, badlands and ice sheets. Version 1.0.0 relied on that rule plus the climate and a height limit, so a spot on the lower slopes of a volcano island could pass. The search now checks the landform itself.

## Changed

- **Allowed landforms.** A spawn may only be on a landform in the biome tag `#terranatalis:spawn_landforms`. The default list is plains, hills, lowlands, rolling hills, river valley, salt flats, grassy dunes, dune sea, flat and hilly karst land (tower karst, burren, shilin, doline and cenote plains and hills), drumlins, knob and kettle, patterned ground and stone circles. Entries for landforms that only exist on one TFC version are optional, so the same tag works on both. The landform is checked at the sample, at its four edge margin points (96 blocks away) and at the final spot.
- **Not on an island.** Of 16 points around a candidate (8 directions at 256 and 512 blocks), at least 75% must be land (not a salty TFC biome).
- **Best spot first.** The search gathers up to 12 climate matches, at least 256 blocks apart and within 2048 blocks of the first match. It then tries them in order of score: +4 for a preferred landform (`#terranatalis:preferred_spawn_landforms`: plains, lowlands, river valley, rolling hills and karst plains), +3 for a river within 128 blocks, and +1 for the coast within 256 blocks. Equal scores go to the nearer spot.
- `/terranatalis info` and `/terranatalis climate` now also show the landform, its score and whether the spot is mainland. `/terranatalis find` shows the best-ranked match and its landform.
- The log line for a new world names the landform and score of the chosen spot.

## New config keys

In `config/terranatalis-spawn-options.json`. Old files still load; missing keys take their defaults.

- `landforms` (default `["#terranatalis:spawn_landforms"]`): landforms a spawn may be on, as biome ids or `#tags`. Also available per option.
- `preferred_landforms` (default `["#terranatalis:preferred_spawn_landforms"]`): landforms tried first.
- `candidate_pool` (12): how many matches are gathered before the best are tried.
- `pool_window` (2048): the pool only takes matches this many blocks beyond the first one, so rare climates stay fast.
- `land_check_radius` (512) and `min_land_fraction` (0.75): the island check. Set the radius to 0 to turn it off.
- `water_bonus_radius` (128): how close a river must be to count (the coast counts within twice this distance).

## Tested

TerraFormaRoma world preset on 1.21.1. Every option was tested on seeds 777 and 2026, and Latium also on seed 12345 and a random seed. Every spawn was on plains, rolling hills or a river valley, on the mainland, found in 1 to 6 seconds. On 1.20.1 (TFC 3.2.30), Latium spawned on rolling hills and on plains, and the Thule and Aegyptus searches picked rolling hills.

## Requirements

- 1.21.1: NeoForge 21.1, TerraFirmaCraft 4.2.16 or newer.
- 1.20.1: Forge 47, TerraFirmaCraft 3.2 or newer.
- Optional: KubeJS.

Made by Travelboy22. MIT license.
