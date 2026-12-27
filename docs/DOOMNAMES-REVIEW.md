# DOOMNAMES-REVIEW — independent cross-family verification (Hy / hy4.1-flash)

Verdict: **PASS** (no must-fix issues). Scope, scheme, locales, artifacts, boot, checker, and vanilla docs all independently reproduce the builder's claims. Date 2026-12-27. Builder: DeepSeek Flash; reviewed artifacts: `doomgate-sj f59aaec` / `v1.0.1`, `aeroscapes-server d42a1f7`, `vanilla-stargate 13a0b5e`.

## 1. Scope (`git -C doomgate-sj show --stat f59aaec`)

Parent: `e64dfd2df3cf33e337e8229f79dda4eeab29751f` (exact). 8 files, 149+/149-:

- `gradle.properties` (1 line: `mod_version=1.0.0` -> `1.0.1`)
- `README.md` (8 lines: display text only; internal ids `classic_dhd`, `classic_stargate_base_block` preserved)
- 6 lang JSONs: `en_us`, `cs_cz`, `fr_fr`, `ja_jp`, `pt_br`, `ru_ru`

No Java code, no resource/registry ID changes, no lang key changes. Key-set equality and counts (`HEAD~1` vs `HEAD`) computed with Python `json.loads`:

| Locale | Keys before | Keys after | Key sets identical | Values changed |
|---|---:|---:|:---:|---:|
| en_us | 814 | 814 | yes | 36 |
| cs_cz | 775 | 775 | yes | 11 |
| fr_fr | 429 | 429 | yes | 23 |
| ja_jp | 435 | 435 | yes | 23 |
| pt_br | 479 | 479 | yes | 23 |
| ru_ru | 722 | 722 | yes | 28 |

## 2. en_us correctness (source tree + JAR)

Old gate-context values (`Milky Way|Pegasus|Tollan|Universe|Classic` + `Doomgate`/`Doom Dialer`/`Bearing`/`Ring`): **0** in source `en_us.json` and in `assets/doomgate/lang/en_us.json` inside the materialized pack JAR. JAR `en_us` key count 814; `META-INF/neoforge.mods.toml` `version="1.0.1"`.

New-name counts in both source and JAR `en_us`: Doom Prime 10, Latverian 5, Battleworld 5, Kronan 2, God-Emperor 14 (= 36). All 36 parent->HEAD changes were verified mechanically against the exact substitution scheme (`Universe `->`God-Emperor `, `Milky Way `->`Latverian `, `Pegasus `->`Battleworld `, `Tollan `->`Kronan `, `Classic `->`Doom Prime `): 0 deviations. In particular `Classic Doomgate` -> `Doom Prime Doomgate` (not "Prime Doomgate"), `Classic Doom Dialer` -> `Doom Prime Doom Dialer`, `Craft a piece of the Classic Doomgate` -> `Craft a piece of the Doom Prime Doomgate`.

Spot-checked keys (before `HEAD~1` -> after `HEAD`, 14 shown of all 36 verified):

- `block.doomgate.universe_stargate`: `Universe Doomgate` -> `God-Emperor Doomgate`
- `block.doomgate.universe_stargate_chevron`: `Universe Doomgate Rune Locksocket` -> `God-Emperor Doomgate Rune Locksocket`
- `block.doomgate.waxed_oxidized_universe_stargate_bearing`: `Waxed Oxidized Universe Doomgate Bearing` -> `Waxed Oxidized God-Emperor Doomgate Bearing`
- `block.doomgate.universe_dhd`: `Universe Doom Dialer` -> `God-Emperor Doom Dialer`
- `block.doomgate.milky_way_stargate`: `Milky Way Doomgate` -> `Latverian Doomgate`
- `block.doomgate.milky_way_dhd`: `Milky Way Doom Dialer` -> `Latverian Doom Dialer`
- `block.doomgate.pegasus_stargate`: `Pegasus Doomgate` -> `Battleworld Doomgate`
- `block.doomgate.pegasus_dhd`: `Pegasus Doom Dialer` -> `Battleworld Doom Dialer`
- `block.doomgate.tollan_ring`: `Tollan Doomgate` -> `Kronan Doomgate`
- `block.doomgate.classic_stargate`: `Classic Doomgate` -> `Doom Prime Doomgate`
- `block.doomgate.classic_stargate_ring_block`: `Classic Doomgate Ring Block` -> `Doom Prime Doomgate Ring Block`
- `advancements.doomgate.technology.obtain_classic_dhd.description`: `Craft a Classic Doom Dialer` -> `Craft a Doom Prime Doom Dialer`
- `tooltip.doomgate.stargate_upgrade.description`: `Right-click on a Classic Doomgate to upgrade it` -> `Right-click on a Doom Prime Doomgate to upgrade it`
- `gui.doomgate.classic_dhd_button_layout`: `Classic Doom Dialer Layout` -> `Doom Prime Doom Dialer Layout`

## 3. en_us leftover adjudication (every remaining hit)

Grep `Milky Way|Pegasus|Tollan|Universe|Classic` (case-insensitive) over all 814 `en_us` values yields exactly **10** hits; **0** are player-visible gate/variant names, so **no must-fix leftover**. Full list with classification:

| Key | Value | Classification / rationale |
|---|---|---|
| `advancements.doomgate.adventure.root.description` | `Start your journey into the Doomgate universe by finding a Golden Idol` | Acceptable: generic lowercase cosmology ("the ... universe"), not the Universe gate variant |
| `advancements.doomgate.adventure.zero_point_module.title` | `Miniature universe in a bottle` | Acceptable: generic lowercase cosmology/flavor |
| `advancements.doomgate.adventure.visit_pegasus.title` | `Welcome to Pegasus` | Acceptable: galaxy / advancement flavor display name, not a gate/ring/dialer/bearing name |
| `advancements.doomgate.adventure.visit_pegasus.description` | `Visit the Pegasus Galaxy` | Acceptable: galaxy / advancement flavor display name |
| `galaxy.doomgate.milky_way` | `Milky Way` | Acceptable: galaxy display name (separate namespace from gate variants) |
| `galaxy.doomgate.pegasus` | `Pegasus` | Acceptable: galaxy display name |
| `symbol_set.doomgate.galaxy_milky_way` | `Milky Way Symbol Set` | Acceptable: symbol-set name |
| `symbol_set.doomgate.galaxy_pegasus` | `Pegasus Symbol Set` | Acceptable: symbol-set name |
| `symbols.doomgate.galaxy_milky_way` | `Milky Way` | Acceptable: symbol category name |
| `symbols.doomgate.galaxy_pegasus` | `Pegasus` | Acceptable: symbol category name |

Related non-hits documented in `DOOMNAMES.md`: `symbol_set.doomgate.universal` / `symbols.doomgate.universal` / `point_of_origin.doomgate.universal` use `Universal` (not the `Universe` variant); `*_shielding` values are generic `Doomgate Shielding`. Internal keys retain `classic`/`milky_way`/`pegasus`/`tollan`/`universe` by design. Note: the review criterion distinguishes gate/variant context (must-fix if left) from generic cosmology/galaxy/symbol/flavor (acceptable); the galaxy/advancement Pegasus and Milky Way names fall in the latter class and are explicitly documented as intentional in `DOOMNAMES.md`.

## 4. Locale verdict

**PASS.** All 5 non-English locales have identical before/after key counts and key sets, and every changed value contains the expected new proper noun verbatim (`God-Emperor`, `Latverian`, `Battleworld`, `Kronan`, `Doom Prime`) with surrounding translated grammar preserved; no key deletions or additions. Cross-locale grep for old proper nouns in gate-context values: **0** in cs_cz/fr_fr/ja_jp/pt_br/ru_ru.

`cs_cz` 18 residual generic keys were verified by printing all 18: 12 Universe/bearing/DHD keys use `1. generace`, 3 Milky Way keys use `2. generace`, 3 Pegasus keys use `3. generace` — no old variant proper noun appears. Three sampled:
- `block.doomgate.universe_stargate` = `Hvězdná brána 1. generace`
- `block.doomgate.milky_way_dhd` = `Ovládací panel 2. generace`
- `block.doomgate.pegasus_ring` = `Hvězdná brána 3. generace`

## 5. Artifact proofs

- SHA-256 recomputed with `sha256sum` on all three materialized copies — pack `aeroscapes-server/mods/doomgate-1.21.1-1.0.1.jar`, builder `doomgate-sj/build/libs/doomgate-1.21.1-1.0.1.jar`, boot mirror `/tmp/opencode/aero-boot/mods/doomgate-1.21.1-1.0.1.jar` — all equal `b21f666959621c885e8d99a2fb45a08cf20fdd0ac763bde8f00b8f3554b83f6e`; size `10237367` bytes.
- `aeroscapes-server d42a1f7` diff: removes `mods/doomgate-1.21.1-1.0.0.jar`, adds `mods/doomgate-1.21.1-1.0.1.jar` LFS pointer `oid sha256:b21f666959621c885e8d99a2fb45a08cf20fdd0ac763bde8f00b8f3554b83f6e`, `size 10237367` — oid match.
- GitHub `v1.0.1` asset `doomgate-1.21.1-1.0.1.jar` (`gh release view` digest `sha256:b21f666959621c885e8d99a2fb45a08cf20fdd0ac763bde8f00b8f3554b83f6e`, size 10237367); downloaded via `curl -sSL` to `/tmp/opencode/doomnames-asset.jar` and recomputed sha256 identical; tag `v1.0.1` -> `f59aaec0214ae5c13fe548f9367ca7848f6cca43` (local and `origin`).
- `vanilla-stargate 13a0b5e` scope: `docs/DOOMNAMES.md` (new), `docs/FORK-DEPLOY.md`, `docs/SJ-FINAL-REPORT.md` only — docs, no code/jar changes.

## 6. Boot / checker

- `/tmp/opencode/aero-boot/boot-release101.log` exists. Evidence: `Found mod file "doomgate-1.21.1-1.0.1.jar"` (line 341), `Doomgate 1.0.1 (doomgate)` (line 663), `generated content for /mods/doomgate-1.21.1-1.0.1.jar` (line 1412), `doomgate (version 1.0.0 -> 1.0.1)` (line 1540), `[03:21:57] [Server thread/INFO] [minecraft/DedicatedServer]: Done (6.884s)! For help, type "help"` (line 2735). 7 `/ERROR]` lines, 0 `FATAL`.
- Normalized ERROR diff vs `boot-release100.log` (strip ANSI, timestamp, thread/worker number): **empty** (7 unique signatures each, identical).
- Checker rerun on `aeroscapes-server d42a1f7` (`python3 tools/check_mod_compat.py --root .`): `| SERVER | 160 | 414 | 305 | 0 | 0 | 0 | 5 | 0 | 31 |`, CLIENT `169 | 438 | 317 | 0 | 0 | 0 | 5 | 0 | 0`, quote: `No triggered incompatibilities, missing requirements, or required version violations.` (head has not moved since builder's check).

## 7. Vanilla 13a0b5e documentation

- `DOOMNAMES.md` before->after table: 36 rows match `git show HEAD~1:.../en_us.json` vs `HEAD` with **0 mismatches**; locale changed-key counts (36/11/23/23/23/28, total 144) match recomputation; leftover list matches the 10 en_us hits (plus `Universal` non-hits).
- `SJ-FINAL-REPORT.md` §1 now names `doomgate-1.21.1-1.0.1.jar` SHA-256 `b21f666959621c885e8d99a2fb45a08cf20fdd0ac763bde8f00b8f3554b83f6e` (10,237,367 bytes, `f59aaec`, `v1.0.1`, pack `d42a1f7`); `d334ae200282a4e81fee01429256200b6243f6f46c7694843402610070d97019` (1.0.0) and `ede41ee6…` (0.6.57-doomgate1) are explicitly framed as superseded. `FORK-DEPLOY.md` adds a 1.0.1 current-state paragraph marking 1.0.0 superseded and updates current-state variant names (historical table retained as history).

## 8. Worst issue

None blocking. Nit: `cs_cz` retains generic `1./2./3. generace` descriptions on 18 gate keys (documented; no old proper noun), and galaxy/advancement Pegasus/Milky Way display names remain intentionally outside the gate-variant rename scope; if a future stricter interpretation wants galaxy names renamed too, that is a scope decision rather than a defect in this 1.0.1 rename.
