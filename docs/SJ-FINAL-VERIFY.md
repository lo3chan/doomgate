# SJ post-strip final verification plan (Doomgate fork)

Author: SJ-PREP2 (`deepseek-flash`), port-0 prep. Scope: verification steps **after** the P2b strip
lands in `/workspace/smoke/doomgate-sj`. Source facts below are read from git `76a08b7` with
`git show` / `git ls-tree`; the P2b working tree is intentionally **not** treated as ground truth.
All paths are relative to `doomgate-sj/` unless prefixed `vanilla-stargate/`.

Baseline inputs:

- `vanilla-stargate/docs/SJ-GAMETESTS.md` — 2 JUnit classes (`SpaceLocationTest`, `TrinaryTest`),
  2 `@ParameterizedTest` methods / 8 invocations, **0 gametests**, 85 worldgen structure NBTs.
- `vanilla-stargate/docs/SJ-STRIP-MAP.md` + `SJ-STRIP-REVIEW.md` — FE flip-or-substitute is
  mandatory; Classic DHD core slots / TabInit icons must be severed in the strip pass; keep the 3
  vanilla-dimension stubs and `terra`/`nether`/`end` address regions.
- `vanilla-stargate/docs/SJ-BALANCE.md` — final recipe substitutions (water/lava crystallizing,
  `create:brass_ingot` / `aether:zanite_gemstone` / `create:polished_rose_quartz`, etc.).
- `doomgate-sj` at `76a08b7`: command literals, Classic DHD menu flow, Classic gate structure NBT
  (block counts in §3.1).
- `vanilla-stargate/docs/TESTING.md` / `GAMETEST-HARNESS.md` — run/GameTest conventions.

Exit rule: **all acceptance criteria in §6 must pass** before push. Do not push from this plan.
Record the tested `doomgate-sj` commit (`git rev-parse HEAD`) and jar SHA-256 in the release note.

---

## 1. Build, unit-test, and jar-content gates

### 1.1 Clean build and JUnit

```sh
cd /workspace/smoke/doomgate-sj
git status --short
# Work from the final committed/known P2b tree; record exact commit:
git rev-parse HEAD
./gradlew clean build --console=plain
./gradlew test --console=plain
# targeted re-run if needed:
# ./gradlew test --tests '*SpaceLocationTest' --tests '*TrinaryTest' --console=plain
```

Expected:

- `BUILD SUCCESSFUL`.
- `./gradlew test`: **2 test classes**, **2 parameterized methods / 8 invocations**, 0 failures.
  Inspect `build/test-results/test/TEST-*.xml` (`<testsuite tests="2" failures="0" errors="0">` for
  each) or the console `passed` lines.
- `SpaceLocationTest` adaptation note: it asserts generic `SpaceLocation` longest-prefix template
  lookup using synthetic template strings including literal `"doomgate:abydos"`; it never loads a
  planet dimension JSON. The strip deletes planet JSON only, so this test is expected to **KEEP**
  passing unchanged. Optional cosmetics only: rename the inert `"doomgate:abydos"` literal to a
  neutral prefix such as `"doomgate:test_planet"` — not required and do not change test logic.
- If `SpaceLocationTest` fails after strip, first check the ephemeral test server boot log for
  datapack/registry parse errors caused by stale planet/item references (same signatures as §2.4);
  only alter the test if `SpaceLocation` / `TemplateInfo` / `Galaxy` signatures or packages changed.
  `TrinaryTest` is pure enum logic and must pass unchanged.

### 1.2 Jar metadata and contents

`build/libs` contains sources/javadoc jars too; select the main jar explicitly:

```sh
JAR=$(ls build/libs/doomgate-1.21.1-*.jar | grep -vE -- '-(sources|javadoc)\.jar$' | head -1)
test -n "$JAR" || { echo "NO MAIN JAR"; exit 1; }
echo "JAR=$JAR"
sha256sum "$JAR" | tee /tmp/doomgate-sj-jar.sha256
```

Metadata (`META-INF/neoforge.mods.toml` generated from `src/main/templates/META-INF/neoforge.mods.toml`):

```sh
unzip -p "$JAR" META-INF/neoforge.mods.toml | grep -nE '^\s*(modId|displayName)\s*='
# expected: modId="doomgate"  and  displayName="Doomgate"
```

Planet dimensions / worldgen data must be gone:

```sh
# expect 0 lines each:
jar tf "$JAR" | grep -E '^data/doomgate/(dimension|dimension_type)/.*\.json$'
jar tf "$JAR" | grep -E '^data/doomgate/(worldgen/noise_settings|worldgen/density_function)/.*\.json$'
jar tf "$JAR" | grep -E '^data/doomgate/doomgate/space_location/.*\.json$'   # planet SpaceLocations removed
jar tf "$JAR" | grep -E '^data/doomgate/doomgate/address_region/.*\.json$' | grep -vE '/(terra|nether|end)\.json$'
# expect exactly 3 vanilla-dimension stubs + 3 kept regions:
jar tf "$JAR" | grep -E '^data/minecraft/doomgate/space_location/(overworld|the_nether|the_end)\.json$' | wc -l   # 3
jar tf "$JAR" | grep -E '^data/doomgate/doomgate/address_region/(terra|nether|end)\.json$' | wc -l             # 3
```

Check the kept stub files still reference surviving ids (not stale planet ids):

```sh
for f in data/minecraft/doomgate/space_location/{overworld,the_nether,the_end}.json; do
  echo "--- $f"; unzip -p "$JAR" "$f"
done
# expect doomgate:terra/wither/pontem, doomgate:overworld, doomgate:nether/end and
# preload doomgate:buried_stargate / doomgate:terra_stargate.
```

Naquadah/naquadria/trinium recipe **content** must be absent, while rebalanced recipes/liquids are present:

```sh
# Recipe JSONs without removed material strings (expect zero STALE lines):
for f in $(jar tf "$JAR" | grep -E '^data/doomgate/recipe/.*\.json$'); do
  unzip -p "$JAR" "$f" | grep -Eiq 'naquadah|naquadria|trinium' && echo "STALE $f"
done
# Required gate-critical recipes exist (expect 7 lines):
jar tf "$JAR" | grep -E '^data/doomgate/recipe/(classic_stargate_(ring|chevron|base)_block|classic_dhd|crystal_base|matter_projector|stargate_shielding_ring)\.json$'
# Record recipe count; expect the kept gate/controller + unrelated set (P2b worktree has ~113
# recipe JSONs; expect a substantial non-zero kept set, not 0):
jar tf "$JAR" | grep -cE '^data/doomgate/recipe/.*\.json$'
# Rebalanced crystallizing fluids use vanilla water/lava, not removed naquadah fluids:
unzip -p "$JAR" data/doomgate/recipe/crystallizing/transfer_crystal.json | grep -E 'minecraft:water|input_fluid|amount'
unzip -p "$JAR" data/doomgate/recipe/advanced_crystallizing/advanced_transfer_crystal.json | grep -E 'minecraft:lava|input_fluid|amount'
# No removed fluid ids anywhere in recipe/tag/fluid JSON content (expect no STALE lines):
for f in $(jar tf "$JAR" | grep -E '^data/doomgate/(recipe|tags|fluid)/.*\.json$'); do
  unzip -p "$JAR" "$f" | grep -Eiq 'liquid_naquadah|heavy_liquid_naquadah|naquadria|trinium' && echo "STALE $f"
done
```

Also check `src/main/resources/data/doomgate/recipe` names: any file still named `*_iris.json`
containing `naquadah`/`trinium` (e.g. remapped iris recipes) is acceptable only if its **content**
uses the new item ids and the strip/rename decision allows keeping the file name; content hits are
release blockers. Check recipe JSON `type` strings were rewritten (`doomgate:crystallizing`,
`doomgate:advanced_crystallizing`, `doomgate:nbt_retaining_shaped_recipe`), not `sgjourney:`.

---

## 2. Boot smoke — fresh world headless server

Use a fresh world and fresh common config so defaults are actually exercised:

```sh
cd /workspace/smoke/doomgate-sj
rm -rf run/world run/config/doomgate-common.toml run/logs
mkdir -p run
echo "eula=true" > run/eula.txt
timeout -s INT 240s ./gradlew runServer --console=plain > /tmp/sj-boot.log 2>&1 || true
```

Notes: `runServer` stays up after boot; timeout/INT is expected **only after** `Done (` is logged.
If boot hangs before `Done`, fail and inspect `/tmp/sj-boot.log` and `run/logs/latest.log`.

### 2.1 Boot success and mod loaded

```sh
grep -F "Done (" /tmp/sj-boot.log
grep -iE 'doomgate|mod_?list|Loading [0-9]+ mods' /tmp/sj-boot.log | head -40
grep -iE 'Failed to load mod|Missing or unsupported mandatory depend|ModLoadingException' /tmp/sj-boot.log
```

- `Done (` present.
- Boot log/mod list shows the `doomgate` mod file/ID loaded (and no load/duplicate-mod error).
- `run/config/doomgate-common.toml` exists (generated by the mod).

### 2.2 FE config default (verify after P2b)

At 76a08b7 `StargateJourneyConfig.java` had `server.disable_energy_requirements` default **`false`**;
per `SJ-STRIP-REVIEW.md §4.3` the strip **must** make it `true` (power-free option a) or substitute
an FE source (option b). Verify the actual P2b result, do not assume:

```sh
grep -n -B2 -A3 'disable_energy_requirements' src/main/java/io/github/lo3chan/doomgate/common/config/StargateJourneyConfig.java
grep -nE 'disable_energy_requirements\s*=' run/config/doomgate-common.toml
```

- Expected for power-free strip: source default is `true` **and** freshly generated
  `run/config/doomgate-common.toml` contains `disable_energy_requirements = true`.
- An existing `run/config/doomgate-common.toml` carrying `false` overrides the default — that is
  why the file is deleted before this boot. If source is still `false` (or option b FE source is
  not present/tested), **fail the gate**: with no power source no gate can dial.
- Also confirm `server.generate_random_solar_systems = true` (or record if changed) and note
  `two_way_wormholes = "CREATIVE_ONLY"` / `reverse_wormhole_kills = true` defaults if present in
  the generated config (affects survival return travel in §3).

### 2.3 Expected log lines / error signatures

Triage every `ERROR`/`FATAL` line; the following signatures must be **zero hits**:

```sh
grep -nE 'ERROR|FATAL|Exception' /tmp/sj-boot.log | head -100
# Zero hits for each (run against /tmp/sj-boot.log and run/logs/latest.log):
grep -nE 'doomgate:(abydos|athos|cavum_tenebrae|chulak|destiny|lantea|rima|tollan|unitas)' /tmp/sj-boot.log
grep -nE 'Unknown dimension|No .*dimension|Couldn.t parse dimension|dimension_type' /tmp/sj-boot.log
grep -nE 'Unknown item|Item .* not found|Couldn.t parse recipe|Failed to parse recipe|No item with id|Unbound values.*item' /tmp/sj-boot.log
grep -nE 'Unknown entity|EntityType|Could not create registry entry|Failed to load registry|Missing registry' /tmp/sj-boot.log
grep -nE 'Couldn.t parse element|Error while loading datapack|Failed to parse file|space_location|address_region' /tmp/sj-boot.log
# Exact Universe/SpaceLocation assignment failures (case-sensitive; these contain no
# 'space_location'/'address_region' id strings and would be missed by the line above):
grep -nF 'Could not assign Space Location' /tmp/sj-boot.log
grep -nF 'Could not assign Address Region' /tmp/sj-boot.log
```

Positive zero-planet / stub-binding confirmation (exact INFO strings at `76a08b7` in
`SpaceLocation.registerDatapackSpaceLocations` and `Universe`):

```sh
# Expect all three present:
grep -nF 'Space Locations registered' /tmp/sj-boot.log
grep -nF 'Datapack Address Regions registered' /tmp/sj-boot.log
grep -nF 'Address Regions generated' /tmp/sj-boot.log
# Expect zero hits (no planet dimension keys loaded):
grep -nE 'doomgate:(abydos|athos|cavum_tenebrae|chulak|destiny|lantea|rima|tollan|unitas)' /tmp/sj-boot.log
```

Note: at `76a08b7` there are **no per-dimension INFO lines** for the stub→region assignment
(`Universe.addAddressRegion` logs `Added Address Region {}` at DEBUG only). Positive binding of
`minecraft:overworld`/`the_nether`/`the_end` to `doomgate:terra`/`nether`/`end` is therefore
confirmed after boot by the §4 `stargateNetwork address` commands (expected addresses below) and
`debugInfo` (exactly 3 datapack regions, zero `Could not assign`), not by grepping the INFO log.

Interpretation:
- **Planet dimensions:** no missing dimension/dimension_type/planet space-location/address-region
  errors; the three positive registration lines above are present and `Could not assign Space
  Location` / `Could not assign Address Region` are zero. `Address Regions generated` may log at
  INFO; that is fine.
- **Recipes/items:** no recipe parse errors from deleted naquadah/trinium ids and no missing-item
  errors. Datapack loading of the kept recipe set must be silent.
- **Entities/registries:** zero missing entity-type / item / block / fluid registry errors.
- Warnings about absent optional mods (CC:Tweaked, JEI/EMI, Stellar View) are not failures, but
  every `ERROR` must be classified and recorded; any unclassified ERROR fails boot smoke.
- No crash report/environment error in `run/crash-reports/`.

---

## 3. In-game smoke (manual creative client, operator or dev client)

Prerequisites: a client with the final jar (or `./gradlew runClient`), a **new creative world**,
cheats/operator. Use the same fresh `doomgate-common.toml` defaults verified in §2.2
(`disable_energy_requirements=true`). Default SJ gate config has
`two_way_wormholes="CREATIVE_ONLY"` and `reverse_wormhole_kills=true`; therefore stay in creative
for return-through-wormhole tests, or (survival check only) set `two_way_wormholes="ENABLED"` and
`reverse_wormhole_kills=false` before testing.

### 3.1 Classic gate build — exact footprint and placement

SJ Classic multiblock from `making_stargates.json` + `ClassicStargateBaseBlock`:
**24 blocks in a vertical 7×7 plane** — **14 ring blocks + 9 chevron/locksocket blocks + 1 base
block**; all other cells in the 7×7 plane (the aperture/corners) stay empty.

Coordinates relative to the base block `(0,0,0)`, gate plane = one block thick, `+x` right,
`+y` up (symmetric left/right):

```text
y=6:  .  C  R  C  R  C  .
y=5:  R  R  .  .  .  R  R
y=4:  C  .  .  .  .  .  C
y=3:  R  .  .  .  .  .  R
y=2:  R  .  .  .  .  .  R
y=1:  C  R  .  .  .  R  C
y=0:  .  R  C  B  C  R  .
      -3 -2 -1  0 +1 +2 +3   (x)

R = classic_stargate_ring_block (14 total)
C = classic_stargate_chevron_block (9 total)
B = classic_stargate_base_block (1 total)
```

Steps:

1. Find flat ground/clear 7-high space; place `classic_stargate_base_block` at the bottom center
   `(0,0,0)` facing toward you/front (base uses `facing` = opposite of player horizontal look
   direction when placed). All 23 other blocks go in the same plane at the positions above; keep
   the inner opening and all listed `.` cells air (obstructive blocks in the gate area cause
   `SELF_OBSTRUCTED` / `Incorrect setup`).
2. Right-click the base block with an empty hand (or any ordinary item) to assemble. On success
   the base becomes a `classic_stargate` block and the 23 ring/chevron crafting blocks convert to
   23 `classic_ring` blocks with the gate block entity; wrong block/layout/obstruction leaves the
   base unassembled and shows `Incorrect setup` (`block.doomgate.stargate.classic.incorrect_setup`).
3. Place `classic_dhd` in front of the gate on the same level, facing the gate. Existing SJ
   Classic structure templates (`stargate/classic/pedestal/classic_stargate_pedestal_1.nbt` and
   `..._sandstone_pedestal_1.nbt`) are **11×10×15**; the gate plane is 7×7 at local
   x=2..8, y=1..7, z=11 (1 `classic_stargate` + 23 `classic_ring`), and the DHD is at `(5,1,2)` =
   **9 blocks in front of the base**, same y. Default DHD connection range is 16 blocks
   (`AbstractDHDEntity.DEFAULT_CONNECTION_DISTANCE = 16`), so 9 blocks is safe.
4. Verify DHD connection: right-click the **top** of `classic_dhd` (tooltip: “Right-Click on the
   top to open dialing menu”); the 192×192 Classic Doom Dialer screen opens with 39 symbol
   buttons and the center dial button. If `message.doomgate.dhd.error.not_connected_to_stargate`
   (“Doom Dialer is not connected to a Doomgate”) appears on a press, move DHD within 16 blocks
   of the base and ensure it faces/is linked.

### 3.2 Classic DHD dialing flow (exact clicks)

Screen code facts (`ClassicDHDScreen` / `AbstractDHDScreen` / `Address.Mutable`):
- 39 symbol buttons (symbols `0..38` for the Classic 39-symbol set); default client config
  `dhd_symbols_numbers=true`, `classic_dhd_canon_button_layout=false` → buttons use symbol index
  `i` in order and accept clicks by symbol number/tooltip. If `classic_dhd_canon_button_layout`
  is switched to `true`, buttons use canon layout and clicking returns the canon symbol; use the
  hover symbol name/tooltip to pick the correct symbol.
- Clicking a symbol sends that symbol to the gate; **symbol 0 is the Point of Origin (PoO)**.
  Encoding PoO moves `hasPointOfOrigin()` true, so `Address.Mutable.canGrow()` becomes false and
  the Classic DHD screen **auto-closes after the 7th (PoO) click** — this only locks/encodes the
  address; it does **not** yet dial because `DHD.encodeSymbol` passes `canEngageStargate=false`.
- Reopen the DHD (right-click top) and press the **center dial button**
  (`ClassicDHDBigButton.Dialing`, sends `-1` → `engageStargate()`). If already connected, the
  center button disconnects instead. The gate then locks chevrons and forms the kawoosh.

Known 7-chevron galactic addresses from kept `doomgate/address_region/*.json` (press the 6
symbols in order, then `0`):

| Target dimension | Region JSON symbols | DHD button clicks |
|---|---|---|
| Overworld | `[27,25,4,35,10,28]` | `27, 25, 4, 35, 10, 28, 0` |
| Nether | `[27,23,4,34,12,28]` | `27, 23, 4, 34, 12, 28, 0` |
| End (common Milky Way address from Overworld/Nether) | `[13,24,2,19,3,30]` | `13, 24, 2, 19, 3, 30, 0` |

(Also verify the server prints these via commands in §4; End also has Pegasus `[14,30,6,13,17,23]`.)

**Address semantics / condition:** SJ addresses are **not** coordinate/position-derived. 7/8-chevron
addresses are per-`AddressRegion` (bound per dimension via the kept stub: `overworld`→`terra`,
`the_nether`→`nether`, `the_end`→`end`), and 9-chevron gate IDs are random per gate
(`BlockEntityList.generate9ChevronAddress`). Therefore the dimension-target table above is
**universal for any gate in that dimension regardless of base coordinates**. Exact JSON values
above hold while `server.randomize_addresses = false` (default in `CommonStargateNetworkConfig`;
when false, `random_addresses_from_seed` does not alter datapack values). If
`randomize_addresses` is switched to `true`, the symbols are randomized and these hardcoded
sequences do not apply — record `randomizeAddresses: false` from
`doomgate stargateNetwork settings get` before relying on them.

Dial + travel script:

1. **Overworld → Nether:** build gate A + DHD in Overworld. Build gate B + DHD in Nether via
   creative teleport (`/execute in minecraft:the_nether run tp @s 0 80 0`, make a safe platform,
   repeat the exact 7×7 pattern + DHD 9 blocks in front; do not place gate blocks in the portal
   arrival area). At gate A DHD: click `27,23,4,34,12,28,0`; screen closes; reopen; click center
   dial button. Verify: 7 chevrons lock, kawoosh forms on both gates, wormhole opens; no red
   error/feedback; no `NOT_ENOUGH_POWER` (proves `disable_energy_requirements=true`).
2. Walk from the DHD side of gate A into the open event horizon. Verify arrival at gate B in the
   Nether, yaw/facing sane, no fall/damage, no stuck. Verify gate B is connected/open.
3. Walk back through gate B's wormhole in creative (default `CREATIVE_ONLY` allows it) to return
   to gate A. Verify return; or disconnect from A with `/doomgate stargateNetwork disconnect
   <A-9-chevron> false` and confirm both gates close.
4. **Nether → Overworld reverse dial:** at gate B DHD click `27,25,4,35,10,28,0`, reopen, center
   dial; walk through to gate A and return in creative. Confirms cross-dim dialing both ways.
5. **Cross-dim 8-chevron (optional but recommended):** from Overworld, target Nether extragalactic
   address `[1,35,6,31,15,28,32]` from the JSON / command: click `1,35,6,31,15,28,32,0`
   (7 symbols + PoO = 8-chevron), reopen, center dial. Verify 8-chevron connection (requires
   `allow_interstellar_8_chevron_addresses=false` still allows cross-galaxy; same-galaxy 8ch is
   rejected by default with `INVALID_8_CHEVRON_ADDRESS`). Note: same-region two gates cannot dial
   each other by 7/8-chevron (`SAME_SYSTEM_DIAL`); use 9-chevron direct address if testing two
   gates in one dimension.
6. **Unknown/incomplete address feedback:** at a DHD enter a syntactically valid 7-chevron address
   with no region: click `1,2,3,4,5,6,0` (screen closes), reopen, center dial. Expect red error
   `No Region with this Address found` / `INVALID_ADDRESS`, no kawoosh, gate returns IDLE, no
   crash/ERROR log. Then clear/reset by encoding duplicate symbol or reopen: enter only `1,2`,
   press center → `INCOMPLETE_ADDRESS` (`Too short` / dialing aborted) and gate resets. Clicking a
   duplicate symbol reports `Symbol is already encoded`.
7. **Iris close/open (if iris items/recipes survive strip; per `SJ-BALANCE.md §3.4` optional):**
   craft/creative-get a kept iris (e.g. `copper_iris` / `iron_iris` / `diamond_iris` /
   `netherite_iris`; remapped variants only if present in final jar). Right-click the assembled
   gate with the iris to install it; `addIris` sets it **closed** immediately (blocks travel;
   walking in gives `Travel blocked by Iris`). Open/close via an adjacent `basic_interface`
   (or `crystal_interface`) placed within connection range, switch its mode to Iris, and drive
   redstone: signal strength `8–15` opens, `1–7` closes (per `en_us.json` interface tooltip); or
   CC:Tweaked `setIris` if CC compatibility survives. Verify closed blocks traversal and open
   allows it. If the final strip removed all iris items/blocks, record **N/A (stripped)** with the
   jar evidence.
8. **Transporter rings (if kept — per `SJ-BALANCE.md §3.4` transport rings/controllers are kept,
   but verify final jar):** confirm `doomgate:goauld_transport_rings` (and/or
   `ancient_transport_rings`), `goauld_transport_ring`, `goauld_ring_panel`, `goauld_ring_remote`
   recipes/items exist. Place two `doomgate:goauld_transport_rings` blocks ~10 blocks apart in
   Overworld at same y; right-click each to open the ring menu and insert required crystals
   (center: `materialization_crystal`; side slots: `energy_crystal` / `control_crystal` /
   frequency communication crystal per tooltip lines); use `goauld_ring_remote` (right-click to
   transport) or a `goauld_ring_panel` nearby; verify player teleports between the two ring
   sets and `doomgate transporterNetwork getAllTransporters minecraft:overworld` lists both
   blocks. If the final strip removed transporter blocks/recipes, record **N/A (stripped)**.
9. **Gate break behavior / cleanup:**
   - **Connected-break refusal (test while connected):** with the gate connected/open and default
     `server.can_break_connected_stargate=false`, attempt to break one ring/chevron/base part with
     a pickaxe. `StargateBlockState.getDestroySpeed` returns `-1.0F` for connected gates, so the
     block must **refuse to break** (no structure loss, connection stays open).
   - **Disconnect, then break cleanup:** disconnect the gate (DHD center button or §4
     `disconnect`), then break one ring/chevron part. `AbstractStargateRingBlock.onRemove` drops
     the gate item and calls `destroyStargate`, clearing the remaining ring/shielding/base blocks;
     base removal runs `AbstractStargateBaseBlock.onRemove` → `stargate.removeStargate()` (bypass
     disconnect + `StargateNetwork.removeStargate`). Verify no orphan `classic_ring`/
     `classic_stargate` blocks remain, the gate is gone from `getAllStargates <dim>` (count
     decreases), and the DHD shows “No Doomgate connected” on press.
   - **Break-while-open (optional, config-dependent — VERIFY-IN-SMOKE):** only with
     `server.can_break_connected_stargate=true`, breaking a part while the wormhole is open should
     destroy the structure and terminate the connection (`removeStargate` →
     `bypassDisconnectStargate(STARGATE_DESTROYED)`); observe that the connection drops on both
     ends and the gate unregisters. Do not require this under default config (default refuses the
     break).

---

## 4. Commands smoke (server console / OP player)

All command literals at 76a08b7 are already post-rename: root literal is
`StargateJourney.MODID` = **`doomgate`**; subcommands are camelCase and contain no `sgjourney`.
Confirm with `grep -n 'literal(' src/main/java/io/github/lo3chan/doomgate/common/init/CommandInit.java`.
Run in server console (no leading `/` needed in console; add `/` in chat).

Permissions (from `CommandInit.java` + `CommonPermissionConfig.java`):

- **Level 0:** `stargateNetwork version`, `stargateNetwork settings get`,
  `transporterNetwork version`.
- **Level 2:** `stargateNetwork address|extragalacticAddress|getAllStargates|dial|disconnect`,
  `stargateNetwork settings <randomizeAddresses|generateRandomSolarSystems|randomAddressFromSeed|
  primaryStargatePriority> set`, `settings primaryStargate set|unset|get`,
  `transporterNetwork getAllTransporters|reload`, `gene`, `protection`, `debugInfo`.
- **Config-gated:** `stargateNetwork forceStellarUpdate` uses
  `CommonPermissionConfig.stellar_update_permissions.get()` (config
  `server.stellar_update_permissions`, default **2**, range 0..4) — not a hardcoded level 2.
- `protection set|unset` additionally requires `source.isPlayer()` and the target block entity's
  `hasPermissions(player, true)`.

Address argument format (`AddressArgumentType` / `Address.Immutable.read`): **hyphen-separated
integers**, only `-` and digits (no spaces, commas, or Brigadier integer list). Canonical form
has leading and trailing hyphens: `-s1-s2-...-` (e.g. `-27-25-4-35-10-28-`). `dial`/`disconnect`
first arg is `AddressArgumentType(ADDRESS_9_CHEVRON)` = **exactly 9 symbols ending in PoO `0`**
(e.g. `-1-2-3-4-5-6-7-8-0-`). `dial` second arg is unconstrained `AddressArgumentType()` and
accepts the printed 6-symbol 7-chevron form `-27-25-4-35-10-28-`, the 6+PoO form
`-27-25-4-35-10-28-0-` (7-chevron), the 7-symbol extragalactic 8-chevron form
`-1-35-6-31-15-28-32-`, or a 9-chevron address. `StargateNetwork` is server-global (stored on
overworld `DataStorage`), so console-origin `dial`/`disconnect` works for gates in any dimension
via their 9-chevron ID from `getAllStargates <dim>` — the console does not need to be in the
gate's dimension.

Exact console dial example (target = §3.2 Overworld address `[27,25,4,35,10,28]` + PoO; first arg
is the dialing gate's 9-chevron ID from `getAllStargates`, shown as an example-format ID — replace
with the real value printed by `getAllStargates`):

```sh
# format: doomgate stargateNetwork dial -s1-s2-s3-s4-s5-s6-s7-s8-0- -27-25-4-35-10-28-0- true
doomgate stargateNetwork dial -1-2-3-4-5-6-7-8-0- -27-25-4-35-10-28-0- true
# second arg also accepts the 6-symbol printed form (7-chevron):
doomgate stargateNetwork dial -1-2-3-4-5-6-7-8-0- -27-25-4-35-10-28- true
```

Surviving commands usable for gate verification:

| Command (exact literals) | Use / expected |
|---|---|
| `doomgate stargateNetwork address minecraft:the_nether` (also `minecraft:overworld`, `minecraft:the_end`) | Prints 7-chevron galactic address (`Address of Dimension ... is ...`); expect nether `-27-23-4-34-12-28-`, overworld `-27-25-4-35-10-28-` (valid while `randomizeAddresses=false`; see §3.2 condition). Permission 2. |
| `doomgate stargateNetwork extragalacticAddress minecraft:the_nether` | Prints 7-symbol extragalactic address (used for 8-chevron dial): nether `-1-35-6-31-15-28-32-`. Permission 2. |
| `doomgate stargateNetwork getAllStargates <dimension>` | Lists gates in dimension with 9-chevron gate address + coordinates; use to obtain `<stargate_address>` and to check break/unregister. Permission 2. |
| `doomgate stargateNetwork dial <stargate_address> <address> <do_kawoosh>` | Insta-dial: first arg is dialing gate's 9-chevron address from `getAllStargates` (9 symbols incl. PoO `0`), second is target 7/8/9-chevron address (hyphen-int; see exact example above), third `true|false` kawoosh. Works console-globally for gates in any dimension. Expect `recent feedback: ... connection established...` and gate connects; `false` kawoosh skips kawoosh. Permission 2. |
| `doomgate stargateNetwork disconnect <stargate_address> <bypass>` | Closes connection; `bypass=false` normal disconnect, `true` bypasses forming check. Expect `recent feedback: ... connection ended...`. Permission 2. |
| `doomgate stargateNetwork version` | Prints network version integer (**perm 0**); confirms command tree loaded. |
| `doomgate stargateNetwork settings get` | Prints `randomizeAddresses`, `generateRandomSolarSystems`, `randomAddressFromSeed`, `primaryStargatePriority` (**perm 0**); expect `generateRandomSolarSystems: true` and `randomizeAddresses: false` defaults. |
| `doomgate stargateNetwork forceStellarUpdate` | Runs stellar update after planet strip; expect success message and **no errors** in log; confirm network still lists gates. Permission = `server.stellar_update_permissions` config (default 2, range 0..4). |
| `doomgate stargateNetwork settings <randomizeAddresses|generateRandomSolarSystems|randomAddressFromSeed> set <true|false>`; `... primaryStargatePriority set <bool>`; `... primaryStargate set|unset|get <dimension> [<9-address>]` | Optional settings smoke; verify responses, restore defaults (`randomizeAddresses=false`). Permission 2. |
| `doomgate transporterNetwork getAllTransporters <dimension>`, `doomgate transporterNetwork reload`, `doomgate transporterNetwork version` | If transporters kept: list/verify ring blocks and reload/version respond (`version` perm 0, others perm 2). |
| `doomgate debugInfo` | Console dump of Universe SpaceLocations/AddressRegions/Galaxies + Stargate/Transporter networks; verify no exception and exactly 3 datapack regions (`terra`/`nether`/`end`; no generated/planet regions), zero `Could not assign`. Permission 2. |
| `doomgate protection set|unset <pos>` | Player-only (needs `source.isPlayer()` + block-entity permissions), optional; confirms command still parses. Permission 2. |
| `doomgate gene <target> add <ancient|inherited|artificial>` / `doomgate gene <target> remove` | **Correct arg order: entity target precedes `add`/`remove`.** Registered (mob/gene capabilities may be stripped); check tab completion only; not a gate test. Permission 2. |

If P2b changed `CommandInit`, verify literals were not renamed away from the table above; any
removal must be recorded as an intentional delta, not a silent break.

---

## 5. Regression greps / id resolution on the final tree

Run from `doomgate-sj/` on the final P2b tree (and repeat resource checks against the jar in §1.2).
Historical comments/docstrings may mention removed names; escalate hits in code/JSON/NBT as
release blockers. Intentional kept transport names (`goauld_transport_ring(s)`,
`goauld_ring_panel/remote`) are not mobs and must be allowlisted explicitly.

### 5.1 Removed registry names = 0 in src

```sh
# Java references to deleted registrations (expect 0; inspect any comment-only hits):
git grep -nE '\b(ItemInit|BlockInit|EntityInit|FluidInit|BlockEntityInit)\.(NAQUADAH|NAQUADRIA|TRINIUM|RAW_|PURE_|REFINED_|LIQUID_NAQUADAH|HEAVY_LIQUID_NAQUADAH|JAFFA_PLASMA|TRINIUM_ARROW|MASTADGE|ABYDOS_LIZARD|GOAULD|HUMAN|JAFFA|JAFFA_STAFF_HEAD|MATOK|KARA_KESH|VIAL|SYRINGE)' -- src/main/java
# Deleted ids in resource JSON/JSON contents (expect 0; report every hit):
git grep -nE 'doomgate:(naquadah|naquadria|trinium|raw_naquadah|pure_naquadah|refined_naquadah|liquid_naquadah|heavy_liquid_naquadah|jaffa_plasma|trinium_arrow|mastadge|abydos_lizard|goauld_spawn_egg|goauld_carcass|cooked_goauld|goauld_fossil|goauld_burger|jaffa_cake|jaffa_staff_head|matok|kara_kesh|vial|syringe)' -- src/main/resources
# Planet ids in dimension/worldgen/registry data (expect 0):
git grep -nE 'doomgate:(abydos|athos|cavum_tenebrae|chulak|destiny|lantea|rima|tollan|unitas)' -- 'src/main/resources/data/doomgate/dimension' 'src/main/resources/data/doomgate/dimension_type' 'src/main/resources/data/doomgate/worldgen' 'src/main/resources/data/doomgate/doomgate' 'src/main/resources/data/minecraft/doomgate'
# Stale data-pack namespace ids (expect 0 in JSON; internal class/tag names like doomgate:is_sgjourney may remain):
git grep -nE 'sgjourney:' -- 'src/main/resources/data/**/*.json' 'src/main/resources/assets/**/*.json'
# Entity-type tags/json must not reference removed 7 entity types (expect 0):
git grep -nE 'doomgate:(jaffa_plasma|trinium_arrow|mastadge|abydos_lizard|goauld|human|jaffa)([^_a-z]|$)' -- src/main
```

NBT is binary/compressed: verify structure-template palettes after the P2 rename (at 76a08b7 the
classic pedestal NBT palettes still spelled `sgjourney:classic_ring` — catch this class of bug):

```sh
for f in $(git ls-files 'src/main/resources/**/*.nbt'); do
  git show HEAD:"$f" | gzip -dc 2>/dev/null | strings | grep -q 'sgjourney:' && echo "STALE NBT $f"
done
# also check removed block/item ids inside NBT strings:
for f in $(git ls-files 'src/main/resources/**/*.nbt'); do
  git show HEAD:"$f" | gzip -dc 2>/dev/null | strings | grep -Eiq 'naquadah|naquadria|trinium|jaffa_plasma|mastadge|abydos_lizard' && echo "REMOVED-ID NBT $f"
done
```

(If a file is uncompressed NBT, `gzip -dc` fails; the `strings` pipeline may need `cat` fallback;
verify at least the 2 classic pedestal templates and any remaining stargate templates.)

### 5.2 `doomgate:` id resolution (recipes/tags vs registrations)

Simple grep/Python check (adapt helper-method names if P2b refactored init):

```sh
python3 - <<'PY'
import re, glob, json, os
ids = set()
for p in ['src/main/java/io/github/lo3chan/doomgate/common/init/ItemInit.java',
          'src/main/java/io/github/lo3chan/doomgate/common/init/BlockInit.java',
          'src/main/java/io/github/lo3chan/doomgate/common/init/FluidInit.java']:
    try: s = open(p).read()
    except FileNotFoundError: continue
    ids |= set(re.findall(r'(?:ITEMS|BLOCKS|FLUIDS)\.register\("([^"]+)"', s))
    ids |= set(re.findall(r'register[A-Za-z]*Block(?:Item)?\("([^"]+)"', s))
    ids |= set(re.findall(r'register[A-Za-z]*Item\("([^"]+)"', s))
tags = set()
for p in glob.glob('src/main/resources/data/doomgate/tags/*/*.json'):
    tags.add(os.path.splitext(os.path.basename(p))[0])
missing = []
for p in glob.glob('src/main/resources/data/doomgate/recipe/**/*.json', recursive=True):
    try: obj = json.load(open(p))
    except Exception as e: missing.append((p, 'PARSE', str(e))); continue
    def walk(x):
        if isinstance(x, dict):
            for k, v in x.items():
                if isinstance(v, str):
                    if k in ('item', 'id') and v.startswith('doomgate:'):
                        name = v.split(':', 1)[1]
                        if name not in ids and name not in tags:
                            missing.append((p, v, k))
                    if k == 'tag' and v.startswith('doomgate:'):
                        name = v.split(':', 1)[1]
                        if name not in tags:
                            missing.append((p, v, k))
                else: walk(v)
        elif isinstance(x, list):
            for v in x: walk(v)
    walk(obj)
print('MISSING', len(missing))
for m in missing[:80]: print(*m)
PY
```

Expected `MISSING 0`. Also plain grep sanity (record counts, review non-zero):
```sh
# every doomgate: id literal appearing in recipes should exist in init registrations or tags
git grep -rhoE 'doomgate:[a-z0-9_]+' -- src/main/resources/data/doomgate/recipe | sort -u | head -100
# count unique; compare against registrations + tags if not using the script
```

Spot-check the rebalanced core recipes explicitly: `classic_stargate_ring_block` pattern
`ABA/BQB/ABA` result count 2 (4 iron + 4 brass + 1 PRQ), `classic_stargate_chevron_block` uses
materialization crystal, `classic_stargate_base_block` uses transfer+communication+control
crystals, `classic_dhd` uses 3 stone_button + 4 zanite + communication crystal + redstone, and
crystallizing `transfer_crystal.json` uses `minecraft:water` 100. Confirm tags no longer require
removed `#doomgate:naquadah*`/trinium items. The same dangling-ref sweep applies to `#c:` umbrella
tags under `data/c/tags/item/{buckets,ingots,nuggets,purified_ores,raw_materials}.json` (criterion
23) — the Python script above only scans `data/doomgate/tags`, so grep `data/c/tags` separately:
`git grep -nE 'naquadah|naquadria|trinium' -- src/main/resources/data/c/tags/item` must be 0.

---

## 6. Acceptance criteria checklist (all must pass before push)

- [ ] 1. Tested `doomgate-sj` commit/HEAD recorded; no unintended uncommitted files in the release tree.
- [ ] 2. `./gradlew clean build --console=plain` succeeds from clean.
- [ ] 3. `./gradlew test --console=plain` passes: 2 classes (`SpaceLocationTest`, `TrinaryTest`), 2 parameterized methods / 8 invocations, 0 failed (SpaceLocationTest kept/adapted only as notes in §1.1).
- [ ] 4. Main jar metadata has `modId="doomgate"` and `displayName="Doomgate"`.
- [ ] 5. Jar has 0 `data/doomgate/dimension/*.json` and 0 `dimension_type/*.json`; planet SpaceLocations/regions absent; 3 `data/minecraft/doomgate/space_location` stubs + `terra/nether/end` regions present.
- [ ] 6. Jar recipe content has 0 `naquadah|naquadria|trinium` hits; core gate recipes + water/lava crystallizing recipes present; no removed fluid ids in recipe/tag/fluid JSON.
- [ ] 7. Main jar SHA-256 recorded (`/tmp/doomgate-sj-jar.sha256`) and attached to the verification report.
- [ ] 8. Fresh-world `runServer` reaches `Done (` before timeout and logs show `doomgate` loaded with no fatal mod-load error.
- [ ] 9. Freshly generated `run/config/doomgate-common.toml` has `disable_energy_requirements = true` and source default is `true` (or verified FE substitute option b exists and is tested).
- [ ] 10. Boot log has zero planet-dimension, missing-item/recipe, missing entity/item/fluid registry, and datapack-parse ERROR signatures; zero `Could not assign Space Location` and zero `Could not assign Address Region`; no crash report; every remaining ERROR triaged.
- [ ] 11. In-game: classic 7×7 gate (14 ring + 9 chevron + 1 base; 23 ring parts after assembly) assembles, DHD opens and connects; wrong/obstructed setup refuses assembly.
- [ ] 12. DHD dial Overworld→Nether works: symbol + PoO click flow locks 7th chevron, center button dials, kawoosh forms, wormhole opens, player travels to Nether and returns in creative (or configured survival).
- [ ] 13. Reverse Nether→Overworld dial works; cross-dim travel both ways verified; optional 8-chevron/9-chevron dial tested or documented as not run.
- [ ] 14. Unknown and incomplete addresses return error feedback with no kawoosh/crash and gate returns IDLE; duplicate symbol rejected.
- [ ] 15. Iris install/close/open/blocked-travel verified if iris content survives; otherwise recorded N/A (stripped) with evidence.
- [ ] 16. Transporter rings place/connect/transport verified if transporter content survives; otherwise recorded N/A (stripped) with evidence.
- [ ] 17. Gate break cleanup verified: connected-break refused while connected (default `can_break_connected_stargate=false`), then disconnect + break one part removes remaining structure/entity and unregisters gate; optional config-enabled break-while-open recorded VERIFY-IN-SMOKE if tested.
- [ ] 18. Commands smoke passes (`stargateNetwork address|extragalacticAddress|getAllStargates|dial|disconnect|version|settings get|forceStellarUpdate`, `debugInfo`; transporter commands if kept); `settings get` recorded with `randomizeAddresses: false` before relying on hardcoded dial sequences; `debugInfo` shows exactly 3 datapack regions and zero `Could not assign`; regression greps clean and Python `doomgate:` id resolution reports `MISSING 0`.
- [ ] 19. **EMI plugin check:** main jar contains `DoomgateEmiPlugin`, `DoomgateEmiCategories`, `CrystallizingEmiRecipe` classes (EMI is `compileOnly`, so server boot does not load them); zero `liquidiz` refs in `src/main/java/io/github/lo3chan/doomgate/compat/emi/` and no `LiquidizingEmiRecipe`; `CRYSTALLIZING`/`ADVANCED_CRYSTALLIZING` categories/workstations kept; no JEI plugin required. Manual client with EMI present: Doomgate crystallizing + advanced crystallizing categories appear with recipes and no empty liquidizing categories; no client crash. If EMI is not in the test client, record static-only + manual not run.
- [ ] 20. **Positive zero-planet / stub-binding boot check:** boot log contains `Space Locations registered`, `Datapack Address Regions registered`, `Address Regions generated`; zero planet dimension names (`doomgate:(abydos|athos|cavum_tenebrae|chulak|destiny|lantea|rima|tollan|unitas)`); zero `Could not assign Space Location` and zero `Could not assign Address Region`. (At `76a08b7` there are no per-dimension INFO assignment lines — `Added Address Region` is DEBUG — so positive binding of overworld/nether/end stubs to `terra/nether/end` regions is confirmed via §4 `address` command outputs and `debugInfo`, recorded in the report.)
- [ ] 21. **Cartouche address tables:** `data/doomgate/doomgate/address_table/cartouche_overworld.json` and `cartouche_buried_gate.json` are either (a) present and non-empty with vanilla dimension entries (`minecraft:overworld`/`the_nether`/`the_end`, expected P2b rewrite), zero `abydos`/`sgjourney:` refs, and load without errors, or (b) cleanly deleted with no dangling references and no parse errors. Empty/dead-abydos tables fail.
- [ ] 22. **`runData` bootstrap:** `./gradlew runData --console=plain` succeeds post-strip; no `naquadah`/`trinium` configured or placed features regenerated (no `stone_naquadah_spire`/`blackstone_naquadah_spire` under `src/generated/resources/`); `FeatureInit`/`PlacedFeatureInit` spire bootstrap refs and the 4 static spire JSONs removed; datagen bootstrap references no deleted ore blocks.
- [ ] 23. **`#c:` umbrella tags:** `data/c/tags/item/{buckets,ingots,nuggets,purified_ores,raw_materials}.json` contain zero plain (non-`required:false`) dangling refs to removed naquadah/trinium tags (trimmed/removed or marked optional); `git grep -nE 'naquadah|naquadria|trinium' -- src/main/resources/data/c/tags/item` = 0; tags load with no boot/datapack errors.
- [ ] 24. **Full recipe substitutions:** SJ-BALANCE table recipes exist post-strip (`classic_stargate_*`, `classic_dhd`, `crystal_base`, `crystallizer`, all 15 fluid-only `crystallizing/*` + `advanced_crystallizing/*` water/lava recipes, iris remaps); zero `naquadah|naquadria|trinium` content hits in `data/doomgate/recipe/**/*.json` (legacy `*_iris`/`naquadah_*` filenames acceptable only if content uses surviving ids); `CrystallizingRecipe.java` default-fluid flip (`WATER`/`LAVA`) verified; recipe `type` strings are `doomgate:*`.
- [ ] 25. **FE-disabled stability past kawoosh:** with default `disable_energy_requirements=true` verified at server start, dial → kawoosh → travel completes and the wormhole stays open past kawoosh and through travel with no `NOT_ENOUGH_POWER` and no mid-connection power-related drop (`REQUIRE_ENERGY=false` is read statically at class init in `AbstractStargateEntity`).
- [ ] 26. **Client/asset smoke:** `./gradlew runClient` boots to world without crash; classic gate/ring/chevron/base/DHD and substituted item models/textures load; client log has zero missing-model/missing-texture/`Unable to load model` errors for `doomgate`; NBT palette scrub (§5.1) clean.

---

## 7. Optional post-strip gametest addition (only if time; NOT a push blocker)

SJ ships **0 gametests** (only 2 JUnit classes). Adding one is **OPTIONAL**, but recommended if a
Classic gate template is safe: it proves headless gate forming/dialing against the stripped tree.
Mark the result clearly as optional in the report. Effort: low/moderate for Test 1 (template load);
moderate for single-gate feedback-code Test 2; **high** for a real two-gate `OPEN` proof.

Feasible sketch using the existing Classic template:

- File: `src/main/java/io/github/lo3chan/doomgate/gametest/SjClassicGateGameTests.java` (under
  `src/main`, because `runGameTestServer` only loads the main source set — see
  `GAMETEST-HARNESS.md`).
- Annotations:
  `@GameTestHolder("doomgate")`, `@PrefixGameTestTemplate(false)`,
  `@GameTest(template = "stargate/classic/pedestal/classic_stargate_pedestal_1", timeoutTicks = 400)`.
  Existing template is `data/doomgate/structure/stargate/classic/pedestal/classic_stargate_pedestal_1.nbt`
  (11×10×15; 1 `classic_stargate` base + 23 `classic_ring` parts + 1 `classic_dhd`; palette only
  smooth stone/slabs + classic blocks). **Before using**, fix/verify its NBT palette namespace is
  `doomgate:` (baseline 76a08b7 still had `sgjourney:` in the binary palette) and that no
  stripped block ids remain in it.
- Test 1 (`classicTemplateLoads`): fetch block entity at relative base `(5,1,11)` — assert
  `ClassicStargateEntity`/`AbstractStargateEntity`; fetch DHD at `(5,1,2)` — assert
  `ClassicDHDEntity`; assert DHD has a stargate receiver / no error feedback; assert gate is
  present in `StargateNetwork` / `getAllStargates` list.
- Test 2 (headless dial proof, optional/if structure pair available): **a single-gate template
  cannot prove `OPEN`** by dialing a cross-dimension target: with only the Overworld template and
  no Nether gate, dialing `27,23,4,34,12,28,0` ends in `NO_STARGATES`/`NO_DIMENSIONS`, not a
  connection. Full `OPEN` proof therefore requires **two gates** (add a second assembled gate +
  DHD via a dedicated test NBT or `helper.setBlock` using the 24-cell pattern and assembly
  trigger, then dial the second gate's dimension/region address and `helper.succeedWhen` state
  `OPEN`/wormhole open past kawoosh) — higher effort; mark optional/not-run if time-constrained.
  With one gate only, test the dialing-path feedback codes honestly:
  - unknown 7-chevron address `-1-2-3-4-5-6-0-` → `INVALID_ADDRESS`;
  - dialing the gate's **own AddressRegion** 7-chevron address (Overworld `[27,25,4,35,10,28]` +
    PoO `0`) → `SAME_SYSTEM_DIAL` (not `SELF_DIAL`; `Dialing.java:129-130`);
  - dialing the gate's **own 9-chevron address** → `SELF_DIAL` (`StargateNetwork.createConnection`,
    line ~618). `SELF_DIAL` is specifically dialing the same gate, not own-region dialing.
  This still exercises the stripped dialing path headlessly without needing a second structure.
- Run: `timeout 600 ./gradlew runGameTestServer --console=plain`, then **grep the pass line**
  `All .* required tests passed` (Gradle can exit 0 with zero registered tests:
  `IllegalArgumentException: No test functions were given!`). No `build.gradle` change needed;
  `neoforge.enabledGameTestNamespaces=doomgate` and `gameTestServer` are already wired.
