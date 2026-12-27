# Doomgate 1.0.1 - Doom-lore variant display names (DOOMNAMES)

Date: 2026-12-27. Fork repo: `doomgate-sj`. Release commit: `f59aaec0214ae5c13fe548f9367ca7848f6cca43` (main HEAD `f59aaec`), GitHub release `v1.0.1` (https://github.com/lo3chan/doomgate-sj/releases/tag/v1.0.1).

## Scheme (user-approved)

Display names only, `lang` values and README/docs display text. Internal IDs, registry keys, lang keys, JSON keys, and resource paths are unchanged.

| Old variant name | New Doom-lore name |
|---|---|
| Classic | Doom Prime |
| Milky Way | Latverian |
| Pegasus | Battleworld |
| Tollan | Kronan |
| Universe | God-Emperor |

## Build and verification

| Check | Result |
|---|---|
| `gradle.properties` | `mod_version=1.0.0` -> `1.0.1` |
| Build | `./gradlew clean build --console=plain` -> `BUILD SUCCESSFUL in 37s` (14 tasks executed) |
| Tests | green: `SpaceLocationTest` 2/2, `TrinaryTest` 5/5 (7 total) |
| Jar | `doomgate-sj/build/libs/doomgate-1.21.1-1.0.1.jar` |
| Jar size | 10,237,367 bytes |
| Jar SHA-256 | `b21f666959621c885e8d99a2fb45a08cf20fdd0ac763bde8f00b8f3554b83f6e` |
| Jar `neoforge.mods.toml` | `modId="doomgate"`, `version="1.0.1"`, CC-BY-NC-SA-4.0 |
| Jar `en_us` keys | 814 (unchanged key set) |
| Old gate-variant values in jar `en_us` | 0 (regex: old variant + `Doomgate`/`Doom Dialer` values) |
| New gate-variant values in jar `en_us` | 36/36 expected (Doom Prime 10, Latverian 5, Battleworld 5, Kronan 2, God-Emperor 14) |
| Pack swap | `aeroscapes-server` commit `d42a1f7` (removed `doomgate-1.21.1-1.0.0.jar`, added `doomgate-1.21.1-1.0.1.jar` LFS pointer `b21f666959` size 10237367) |
| Boot mirror | `/tmp/opencode/aero-boot` mods updated to 1.0.1; `boot-release101.log`: `Found mod file "doomgate-1.21.1-1.0.1.jar"`, `Doomgate 1.0.1 (doomgate)`, AutoModpack `generated content for /mods/doomgate-1.21.1-1.0.1.jar`, migration `doomgate (version 1.0.0 -> 1.0.1)`, `Done (6.884s)!`, FATAL count 0 |
| Boot ERROR diff | vs `boot-release100.log`: 7 raw `/ERROR]` lines each, 7 unique normalized signatures, diff empty; normalization strips timestamps and worker thread number |
| Checker | `python3 tools/check_mod_compat.py --root .` on aeroscapes `d42a1f7`: SERVER 160/414/305 with 0 incompat triggered / 0 required missing / 0 required version violation (5 soft mismatch, 31 side-skipped); CLIENT 169/438/317 with 0/0/0; "No triggered incompatibilities, missing requirements, or required version violations." |

## en_us.json changes (36 keys, full before -> after)

| Key | Before | After |
|---|---|---|
| `block.doomgate.universe_stargate` | Universe Doomgate | God-Emperor Doomgate |
| `block.doomgate.universe_ring` | Universe Doomgate | God-Emperor Doomgate |
| `block.doomgate.universe_stargate_chevron` | Universe Doomgate Rune Locksocket | God-Emperor Doomgate Rune Locksocket |
| `block.doomgate.universe_stargate_bearing` | Universe Doomgate Bearing | God-Emperor Doomgate Bearing |
| `block.doomgate.exposed_universe_stargate_bearing` | Exposed Universe Doomgate Bearing | Exposed God-Emperor Doomgate Bearing |
| `block.doomgate.weathered_universe_stargate_bearing` | Weathered Universe Doomgate Bearing | Weathered God-Emperor Doomgate Bearing |
| `block.doomgate.oxidized_universe_stargate_bearing` | Oxidized Universe Doomgate Bearing | Oxidized God-Emperor Doomgate Bearing |
| `block.doomgate.waxed_universe_stargate_bearing` | Waxed Universe Doomgate Bearing | Waxed God-Emperor Doomgate Bearing |
| `block.doomgate.waxed_exposed_universe_stargate_bearing` | Waxed Exposed Universe Doomgate Bearing | Waxed Exposed God-Emperor Doomgate Bearing |
| `block.doomgate.waxed_weathered_universe_stargate_bearing` | Waxed Weathered Universe Doomgate Bearing | Waxed Weathered God-Emperor Doomgate Bearing |
| `block.doomgate.waxed_oxidized_universe_stargate_bearing` | Waxed Oxidized Universe Doomgate Bearing | Waxed Oxidized God-Emperor Doomgate Bearing |
| `block.doomgate.universe_dhd` | Universe Doom Dialer | God-Emperor Doom Dialer |
| `block.doomgate.milky_way_stargate` | Milky Way Doomgate | Latverian Doomgate |
| `block.doomgate.milky_way_ring` | Milky Way Doomgate | Latverian Doomgate |
| `block.doomgate.milky_way_dhd` | Milky Way Doom Dialer | Latverian Doom Dialer |
| `block.doomgate.pegasus_stargate` | Pegasus Doomgate | Battleworld Doomgate |
| `block.doomgate.pegasus_ring` | Pegasus Doomgate | Battleworld Doomgate |
| `block.doomgate.pegasus_dhd` | Pegasus Doom Dialer | Battleworld Doom Dialer |
| `block.doomgate.tollan_stargate` | Tollan Doomgate | Kronan Doomgate |
| `block.doomgate.tollan_ring` | Tollan Doomgate | Kronan Doomgate |
| `block.doomgate.classic_stargate` | Classic Doomgate | Doom Prime Doomgate |
| `block.doomgate.classic_ring` | Classic Doomgate | Doom Prime Doomgate |
| `block.doomgate.classic_stargate_base_block` | Classic Doomgate Base Block | Doom Prime Doomgate Base Block |
| `block.doomgate.classic_stargate_chevron_block` | Classic Doomgate Rune Locksocket Block | Doom Prime Doomgate Rune Locksocket Block |
| `block.doomgate.classic_stargate_ring_block` | Classic Doomgate Ring Block | Doom Prime Doomgate Ring Block |
| `block.doomgate.classic_dhd` | Classic Doom Dialer | Doom Prime Doom Dialer |
| `advancements.doomgate.technology.obtain_classic_dhd.description` | Craft a Classic Doom Dialer | Craft a Doom Prime Doom Dialer |
| `advancements.doomgate.technology.obtain_classic_stargate_block.description` | Craft a piece of the Classic Doomgate | Craft a piece of the Doom Prime Doomgate |
| `tooltip.doomgate.stargate_upgrade.description` | Right-click on a Classic Doomgate to upgrade it | Right-click on a Doom Prime Doomgate to upgrade it |
| `gui.doomgate.universe_front_rotates` | Universe Doomgate front rotates | God-Emperor Doomgate front rotates |
| `gui.doomgate.milky_way_stargate_back_lights_up` | Milky Way Doomgate Back | Latverian Doomgate Back |
| `gui.doomgate.pegasus_stargate_back_lights_up` | Pegasus Doomgate Back | Battleworld Doomgate Back |
| `gui.doomgate.universe_dhd_button_layout` | Universe Doom Dialer Layout | God-Emperor Doom Dialer Layout |
| `gui.doomgate.milky_way_dhd_button_layout` | Milky Way Doom Dialer Layout | Latverian Doom Dialer Layout |
| `gui.doomgate.pegasus_dhd_button_layout` | Pegasus Doom Dialer Layout | Battleworld Doom Dialer Layout |
| `gui.doomgate.classic_dhd_button_layout` | Classic Doom Dialer Layout | Doom Prime Doom Dialer Layout |

All 36 changes preserve surrounding text and only swap the variant proper noun.

## Locale changes (same 36-key set where the variant name appears in translated values)

New Doom-lore proper nouns are kept verbatim across locales; surrounding translated text is preserved with minimal grammar/elision glue. Locale files in `src/main/resources/assets/doomgate/lang/`: `cs_cz.json`, `en_us.json`, `fr_fr.json`, `ja_jp.json`, `pt_br.json`, `ru_ru.json`.

| Locale | Changed keys | Changed key names |
|---|---:|---|
| `en_us.json` | 36 | `block.doomgate.universe_stargate`, `block.doomgate.universe_ring`, `block.doomgate.universe_stargate_chevron`, `block.doomgate.universe_stargate_bearing`, `block.doomgate.exposed_universe_stargate_bearing`, `block.doomgate.weathered_universe_stargate_bearing`, `block.doomgate.oxidized_universe_stargate_bearing`, `block.doomgate.waxed_universe_stargate_bearing`, `block.doomgate.waxed_exposed_universe_stargate_bearing`, `block.doomgate.waxed_weathered_universe_stargate_bearing`, `block.doomgate.waxed_oxidized_universe_stargate_bearing`, `block.doomgate.universe_dhd`, `block.doomgate.milky_way_stargate`, `block.doomgate.milky_way_ring`, `block.doomgate.milky_way_dhd`, `block.doomgate.pegasus_stargate`, `block.doomgate.pegasus_ring`, `block.doomgate.pegasus_dhd`, `block.doomgate.tollan_stargate`, `block.doomgate.tollan_ring`, `block.doomgate.classic_stargate`, `block.doomgate.classic_ring`, `block.doomgate.classic_stargate_base_block`, `block.doomgate.classic_stargate_chevron_block`, `block.doomgate.classic_stargate_ring_block`, `block.doomgate.classic_dhd`, `advancements.doomgate.technology.obtain_classic_dhd.description`, `advancements.doomgate.technology.obtain_classic_stargate_block.description`, `tooltip.doomgate.stargate_upgrade.description`, `gui.doomgate.universe_front_rotates`, `gui.doomgate.milky_way_stargate_back_lights_up`, `gui.doomgate.pegasus_stargate_back_lights_up`, `gui.doomgate.universe_dhd_button_layout`, `gui.doomgate.milky_way_dhd_button_layout`, `gui.doomgate.pegasus_dhd_button_layout`, `gui.doomgate.classic_dhd_button_layout` |
| `cs_cz.json` | 11 | `block.doomgate.tollan_stargate`, `block.doomgate.tollan_ring`, `block.doomgate.classic_stargate`, `block.doomgate.classic_ring`, `block.doomgate.classic_stargate_base_block`, `block.doomgate.classic_stargate_chevron_block`, `block.doomgate.classic_stargate_ring_block`, `block.doomgate.classic_dhd`, `advancements.doomgate.technology.obtain_classic_dhd.description`, `advancements.doomgate.technology.obtain_classic_stargate_block.description`, `tooltip.doomgate.stargate_upgrade.description` |
| `fr_fr.json` | 23 | `block.doomgate.universe_stargate`, `block.doomgate.universe_ring`, `block.doomgate.universe_stargate_chevron`, `block.doomgate.milky_way_stargate`, `block.doomgate.milky_way_ring`, `block.doomgate.milky_way_dhd`, `block.doomgate.pegasus_stargate`, `block.doomgate.pegasus_ring`, `block.doomgate.pegasus_dhd`, `block.doomgate.tollan_stargate`, `block.doomgate.tollan_ring`, `block.doomgate.classic_stargate`, `block.doomgate.classic_ring`, `block.doomgate.classic_stargate_base_block`, `block.doomgate.classic_stargate_chevron_block`, `block.doomgate.classic_stargate_ring_block`, `block.doomgate.classic_dhd`, `advancements.doomgate.technology.obtain_classic_dhd.description`, `advancements.doomgate.technology.obtain_classic_stargate_block.description`, `tooltip.doomgate.stargate_upgrade.description`, `gui.doomgate.universe_front_rotates`, `gui.doomgate.milky_way_stargate_back_lights_up`, `gui.doomgate.pegasus_stargate_back_lights_up` |
| `ja_jp.json` | 23 | `block.doomgate.universe_stargate`, `block.doomgate.universe_ring`, `block.doomgate.universe_stargate_chevron`, `block.doomgate.milky_way_stargate`, `block.doomgate.milky_way_ring`, `block.doomgate.milky_way_dhd`, `block.doomgate.pegasus_stargate`, `block.doomgate.pegasus_ring`, `block.doomgate.pegasus_dhd`, `block.doomgate.tollan_stargate`, `block.doomgate.tollan_ring`, `block.doomgate.classic_stargate`, `block.doomgate.classic_ring`, `block.doomgate.classic_stargate_base_block`, `block.doomgate.classic_stargate_chevron_block`, `block.doomgate.classic_stargate_ring_block`, `block.doomgate.classic_dhd`, `advancements.doomgate.technology.obtain_classic_dhd.description`, `advancements.doomgate.technology.obtain_classic_stargate_block.description`, `tooltip.doomgate.stargate_upgrade.description`, `gui.doomgate.universe_front_rotates`, `gui.doomgate.milky_way_stargate_back_lights_up`, `gui.doomgate.pegasus_stargate_back_lights_up` |
| `pt_br.json` | 23 | `block.doomgate.universe_stargate`, `block.doomgate.universe_ring`, `block.doomgate.universe_stargate_chevron`, `block.doomgate.milky_way_stargate`, `block.doomgate.milky_way_ring`, `block.doomgate.milky_way_dhd`, `block.doomgate.pegasus_stargate`, `block.doomgate.pegasus_ring`, `block.doomgate.pegasus_dhd`, `block.doomgate.tollan_stargate`, `block.doomgate.tollan_ring`, `block.doomgate.classic_stargate`, `block.doomgate.classic_ring`, `block.doomgate.classic_stargate_base_block`, `block.doomgate.classic_stargate_chevron_block`, `block.doomgate.classic_stargate_ring_block`, `block.doomgate.classic_dhd`, `advancements.doomgate.technology.obtain_classic_dhd.description`, `advancements.doomgate.technology.obtain_classic_stargate_block.description`, `tooltip.doomgate.stargate_upgrade.description`, `gui.doomgate.universe_front_rotates`, `gui.doomgate.milky_way_stargate_back_lights_up`, `gui.doomgate.pegasus_stargate_back_lights_up` |
| `ru_ru.json` | 28 | `block.doomgate.universe_stargate`, `block.doomgate.universe_ring`, `block.doomgate.universe_stargate_chevron`, `block.doomgate.universe_dhd`, `block.doomgate.milky_way_stargate`, `block.doomgate.milky_way_ring`, `block.doomgate.milky_way_dhd`, `block.doomgate.pegasus_stargate`, `block.doomgate.pegasus_ring`, `block.doomgate.pegasus_dhd`, `block.doomgate.tollan_stargate`, `block.doomgate.tollan_ring`, `block.doomgate.classic_stargate`, `block.doomgate.classic_ring`, `block.doomgate.classic_stargate_base_block`, `block.doomgate.classic_stargate_chevron_block`, `block.doomgate.classic_stargate_ring_block`, `block.doomgate.classic_dhd`, `advancements.doomgate.technology.obtain_classic_dhd.description`, `advancements.doomgate.technology.obtain_classic_stargate_block.description`, `tooltip.doomgate.stargate_upgrade.description`, `gui.doomgate.universe_front_rotates`, `gui.doomgate.universe_dhd_button_layout`, `gui.doomgate.milky_way_stargate_back_lights_up`, `gui.doomgate.milky_way_dhd_button_layout`, `gui.doomgate.pegasus_stargate_back_lights_up`, `gui.doomgate.pegasus_dhd_button_layout`, `gui.doomgate.classic_dhd_button_layout` |

Total changed keys: 144 (en_us 36 + cs_cz 11 + fr_fr 23 + ja_jp 23 + pt_br 23 + ru_ru 28).

Locale keys left unchanged because the translation is generic (no variant proper noun):

- `cs_cz.json` (18 keys): all 12 present Universe keys (`block.doomgate.universe_*`, bearings, `universe_dhd`) use `1. generace` / `lozisko brany 1. generace` / `Ovladaci panel 1. generace`; the 3 Milky Way keys use `2. generace`; the 3 Pegasus keys use `3. generace`. No proper noun appears in those values.
- Locale keys absent from a locale file were not added (translation completeness unchanged): fr_fr/ja_jp/pt_br/ru_ru lack the 8 Universe bearing keys; fr_fr lacks `universe_dhd` and the 4 button-layout keys; ja_jp/pt_br lack `universe_dhd` and the 4 button-layout keys; ru_ru lacks the 8 Universe bearing keys; cs_cz lacks the 7 GUI keys.

## Variant-name occurrences intentionally left in en_us.json (non-gate contexts)

Remaining old-variant-name greps in `en_us.json` are 0 in Doomgate/Dialer/Ring/Bearing gate contexts. Non-gate occurrences left with rationale:

- `advancements.doomgate.adventure.root.description` = `Start your journey into the Doomgate universe by finding a Golden Idol` - generic lowercase "universe" cosmology, not the Universe variant.
- `advancements.doomgate.adventure.zero_point_module.title` = `Miniature universe in a bottle` - generic lowercase "universe" cosmology, not the Universe variant.
- `advancements.doomgate.adventure.visit_pegasus.title` = `Welcome to Pegasus` - galaxy/advancement display name, not a gate/ring/dialer/bearing name.
- `advancements.doomgate.adventure.visit_pegasus.description` = `Visit the Pegasus Galaxy` - galaxy/advancement display name, not a gate/ring/dialer/bearing name.
- `galaxy.doomgate.milky_way` = `Milky Way` - galaxy display name, not a gate/ring/dialer/bearing name.
- `galaxy.doomgate.pegasus` = `Pegasus` - galaxy display name, not a gate/ring/dialer/bearing name.
- `symbol_set.doomgate.universal` = `Universal Symbol Set` - "Universal" (not the Universe variant); symbol-set category.
- `symbol_set.doomgate.galaxy_milky_way` = `Milky Way Symbol Set` - galaxy symbol-set display name, not a gate/ring/dialer/bearing name.
- `symbol_set.doomgate.galaxy_pegasus` = `Pegasus Symbol Set` - galaxy symbol-set display name, not a gate/ring/dialer/bearing name.
- `symbols.doomgate.universal` = `Universal` - "Universal" (not the Universe variant); symbol category.
- `symbols.doomgate.galaxy_milky_way` = `Milky Way` - galaxy symbols display name, not a gate/ring/dialer/bearing name.
- `symbols.doomgate.galaxy_pegasus` = `Pegasus` - galaxy symbols display name, not a gate/ring/dialer/bearing name.
- `point_of_origin.doomgate.universal` = `Universal` - "Universal" (not the Universe variant); Point of Origin category.

Also unchanged: `block.doomgate.*_shielding` values are `Doomgate Shielding` (no variant name in value); `block.doomgate.stargate.classic.*` keys carry internal `classic` key text but their values do not name the variant (e.g. `Incorrect setup`, `Can't upgrade Doomgate during a connection`); internal IDs/keys with `classic`/`milky_way`/`pegasus`/`tollan`/`universe` remain unchanged by design.

## Locale residual greps

Old variant-name terms remain only in the same non-gate keys (galaxy, symbol_set, symbols, advancement visit_pegasus, generic lowercase universe/allgemein cosmology, and unrelated words such as `transceiver`/`transport_rings` in ja_jp). No old variant name remains in any Doomgate/Dialer/Ring/Bearing value in any locale.

## README / docs updates

- `doomgate-sj/README.md`: `the classic Stargate Journey multiblock` -> `the Doom Prime Stargate Journey multiblock`; `common Milky Way address` -> `common Latverian address`; `Pegasus address` -> `Battleworld address`; `2 classic gates` -> `2 Doom Prime gates`; `The classic ring block recipe` -> `The Doom Prime ring block recipe`. Internal item/block ids (`classic_dhd`, `classic_stargate_base_block`) unchanged.
- `doomgate-sj` has no `docs/` directory; no code comments/javadoc changed (out of scope).
- `vanilla-stargate/docs/FORK-DEPLOY.md`: current-state update paragraph to 1.0.1; current-state variant-name mentions updated to Doom-lore names (historical comparison table and internal ids left as history).

