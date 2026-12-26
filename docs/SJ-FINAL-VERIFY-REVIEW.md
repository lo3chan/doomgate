# Review: `SJ-FINAL-VERIFY.md` (45b72ed) against `doomgate-sj` @ 76a08b7

Reviewer: Hy (`hy4.1-flash`), cross-check of Flash's final verification plan. Read-only against
`doomgate-sj` (`git show`/`git ls-tree` on `76a08b7` only; P2b working tree treated as in-flight
and noted where it changes expected inputs).

## Verdict

**Conditional pass with corrections needed.** Core command literals, permissions for gate
commands, address argument syntax, dimension addresses, classic 7×7 footprint, pedestal NBT
geometry, and §1/§2/§5 mechanics are accurate for the `76a08b7` baseline. Four concrete plan
defects and several acceptance-criteria gaps must be fixed before using §6 as the push gate.

## 1. Command literals / permissions / argument format (`CommandInit.java`, `AddressArgumentType.java`)

Root literal: `StargateJourney.MODID` = `doomgate`. Subcommand tree at `76a08b7` (P2b does not
modify `CommandInit.java`):

- `stargateNetwork`: `address <dimension>`, `extragalacticAddress <dimension>`,
  `getAllStargates <dimension>`, `dial <stargate_address> <address> <do_kawoosh>`,
  `disconnect <stargate_address> <bypass>`, `version`, `forceStellarUpdate`,
  `settings get`, `settings <randomizeAddresses|generateRandomSolarSystems|randomAddressFromSeed|primaryStargatePriority> set <bool>`,
  `settings primaryStargate set <dimension> <9-address>` / `unset <dimension>` / `get <dimension>`.
- `transporterNetwork`: `getAllTransporters <dimension>`, `reload`, `version`.
- `gene`: **`gene <target> add <ancient|inherited|artificial>`** and
  **`gene <target> remove`** (entity arg precedes `add`/`remove`).
- `protection`: `set|unset <pos>`; `debugInfo`.

Plan §4's gene lines (`doomgate gene add <ancient|inherited|artificial> <target>` and
`doomgate gene remove <target>`) are **reversed and unusable** (inherited from the same error in
`SJ-STRIP-MAP.md` §6 step 3); correct order above.

Permissions: `address`, `extragalacticAddress`, `getAllStargates`, `dial`, `disconnect`, `settings <...> set`,
`transporterNetwork getAllTransporters|reload`, `gene`, `protection`, `debugInfo` = level 2;
`stargateNetwork version`, `settings get`, `transporterNetwork version` = level 0 (plan's blanket
"Permission level 2 (console/OP)" is imprecise — it notes only `version` as perm 0);
`forceStellarUpdate` = `CommonPermissionConfig.stellar_update_permissions.get()` (config default
2, configurable 0..4), not hardcoded 2. `protection set|unset` additionally requires
`source.isPlayer()` and `blockEntity.hasPermissions(player, true)` (plan gets this right).

`AddressArgumentType` is **hyphen-separated integers**, e.g. `-27-23-4-34-12-28-` (no spaces, no
Brigadier integer list, no commas); `Address.Immutable.read(StringReader)` consumes only `-` and
digits. `dial`'s first arg is `AddressArgumentType(ADDRESS_9_CHEVRON)` (exactly 9 symbols ending in
PoO `0`, e.g. `-7-24-3-19-33-11-5-2-0-`), second is unconstrained `AddressArgumentType()` (accepts
7-symbol printed galactic `-27-23-4-34-12-28-` or 6 symbols + PoO, 7-symbol extragalactic, or 9ch).
`StargateNetwork` is server-global (`server.overworld().getDataStorage()`), so console-origin
`dial`/`disconnect` can address gates in any dimension via their 9-chevron ID from
`getAllStargates <dim>`; no gate-BE-context limitation on the command itself.

No other unusable command steps: §3.2 DHD sequence (6 symbols + PoO `0`, auto-close at
`!canGrow()`, reopen then center dial button `-1`) matches `ClassicDHDScreen` (39 buttons,
`CANON_SYMBOLS[0]=0`), `AbstractDHDScreen`, `Address.Mutable.canGrow()`, and
`ClassicDHDBlock.use()` (top click opens `ClassicDHDMenu`). §3.1 step 9's wording "test
break-while-open after disconnecting" is self-contradictory: connected-break refusal must be
tested while connected (config `server.can_break_connected_stargate=false`), cleanup after
disconnect.

## 2. Classic footprint / pedestal NBT

Verified from `making_stargates.json` and `ClassicStargateBaseBlock.checkParts` +
`StargatePart.DEFAULT_PARTS` (24 parts = BASE + 23): plan's 7×7 diagram and counts **14
`classic_stargate_ring_block` + 9 `classic_stargate_chevron_block` + 1
`classic_stargate_base_block` = 24** match exactly. Chevron parts (9): LEFT, LEFT3_ABOVE,
LEFT3_ABOVE4, LEFT2_ABOVE6, ABOVE6, RIGHT2_ABOVE6, RIGHT3_ABOVE4, RIGHT3_ABOVE, RIGHT. Assembly
right-click converts base → `classic_stargate` and 23 parts → `classic_ring`; `facing` =
opposite horizontal look direction (`getStateForPlacement`).

`classic_stargate_pedestal_1.nbt` (gzip NBT, decoded): `size=[11,10,15]`; 1
`classic_stargate` base at `[5,1,11]`, 23 `classic_ring` at `x=2..8, y=1..7, z=11`,
1 `classic_dhd` at `[5,1,2]` (9 blocks in front on same y), plus 91 smooth_stone + 33 slabs.
`classic_stargate_sandstone_pedestal_1.nbt` exists with the same ring/DHD counts.
`AbstractDHDEntity.DEFAULT_CONNECTION_DISTANCE = 16` ✓. Baseline NBT palette is
`sgjourney:classic_ring/classic_stargate/classic_dhd` (plan §5.1/§7 flag this correctly); P2b
step-G palette rewrite to `doomgate:` changes the expected NBT strings, so §5.1's `sgjourney:`
greps must pass on the final tree, not `76a08b7`.

## 3. Known addresses — accurate, with one caveat

`data/minecraft/doomgate/space_location/{overworld,the_nether,the_end}.json` bind dimensions to
`doomgate:terra`, `doomgate:nether`, `doomgate:end`; those 3 `address_region` JSONs hold
`milky_way` `[27,25,4,35,10,28]`, `[27,23,4,34,12,28]`, `[13,24,2,19,3,30]`, end `pegasus`
`[14,30,6,13,17,23]`, nether extragalactic `[1,35,6,31,15,28,32]` — **all plan values exact**.
SJ addresses are **not coordinate/position-derived**: 7/8-chevron addresses are per-AddressRegion
(per dimension via stub) and 9-chevron gate IDs are random (`BlockEntityList.generate9ChevronAddress`),
not derived from gate coords. So the plan's dimension-target table is valid for gates at any
base coords, contrary to the "position-derived symbols" worry. Caveat: all region symbols have
`"randomizable": true`; `Universe.addAddressRegionFromDataPack` only uses the JSON values while
`server.randomize_addresses=false` (default in `CommonStargateNetworkConfig`; false also means
`random_addresses_from_seed` does not alter datapack values). §6 criterion 9/18 should record
`randomize_addresses: false` from `settings get` before relying on the hardcoded dial sequences.

P2b keeps the 3 stubs + 3 regions + `galaxy/{milky_way,pegasus}` + `symbols`/`point_of_origin`
and rewrites the 2 overworld cartouche tables, so these addresses survive the strip.

## 4. Acceptance criteria (§6, 18 items) — missing checks

The 18 items cover build/JUnit, jar contents, FE default, boot errors, manual gate/DHD/travel,
iris/transporter, break cleanup, commands, and id resolution. Missing relative to strip-map risks:

1. **EMI/JEI plugin verification** — P2c removes the 2 liquidizing EMI categories/workstations and
   `LiquidizingEmiRecipe`, keeping `CRYSTALLIZING`/`ADVANCED_CRYSTALLIZING`. EMI is
   `compileOnly`, so server boot never loads `DoomgateEmiPlugin`; no criterion verifies zero
   liquidizing category/workstation refs or that EMI compiles/loads with EMI present.
2. **Positive boot-time confirmation of zero planet dims / stub binding** — §2.3 only greps ERROR
   signatures, and its case-sensitive `space_location|address_region` regex **misses** the exact
   load-bearing `Universe.assignSpaceLocationsToAddressRegions` error
   `"Could not assign Space Location … to Address Region …"`. Add an explicit positive check for
   `Space Locations registered`, `Address Regions generated`, no planet dimension names
   (`abydos|athos|...`) in boot log, and zero `Could not assign` lines.
3. **Functional stub→region / address-table check** — criterion 5 counts 3 stub + 3 region files
   but does not assert stub contents bind `doomgate:terra|nether|end` with no stale planet ids, nor
   that rewritten `address_table/cartouche_{overworld,buried_gate}.json` point to vanilla dims
   (cartouche gap from `SJ-STRIP-REVIEW.md` §2); `debugInfo` in criterion 18 should assert exactly
   3 datapack regions and zero `Could not assign`.
4. **`runData` / datagen bootstrap check** — strip map §6 step 5 requires removing both
   `FeatureInit`/`PlacedFeatureInit` bootstrap spire registrations and the 4 static spire JSONs; no
   criterion verifies `./gradlew runData` regenerates zero naquadah configured/placed features.
5. **`#c:` umbrella-tag dangling refs** — §5.2 Python scans only `data/doomgate/tags/*/*.json`;
   mid-flight audit found 5 `data/c/tags/item/{buckets,ingots,nuggets,purified_ores,raw_materials}`
   files with 9 plain (non-`required:false`) references to removed naquadah/trinium tags. No
   criterion catches these.
6. **Recipe substitution completeness** — §5.2 spot-checks 5 recipes, but §6 criterion 6 omits
   `crystal_base`/`crystallizer`, the 15 fluid-only crystallizing/advanced_crystallizing recipes,
   iris remaps, and `CrystallizingRecipe.java` default-fluid flip (`WATER`/`LAVA`); §1.2's
   "around 100+" recipe count is loose (455 deleted).
7. **FE-disabled stays effective past kawoosh** — strip-map step 7 requires connection stability
   past kawoosh (`REQUIRE_ENERGY=false` read statically at class init); criterion 12 checks only
   "no `NOT_ENOUGH_POWER`".
8. **Client / asset smoke** — no `runClient` or resource-check criterion for missing models/textures
   on substituted items or EMI/JEI GUI; no NBT palette scrub criterion surfaced in §6 (only via
   criterion 18's "regression greps clean").

## 5. Optional gametest sketch (§7) — feasible template, flawed dial test

- `data/doomgate/structure/stargate/classic/pedestal/classic_stargate_pedestal_1.nbt` exists at
  `76a08b7`; 11×10×15 (1650 cells, 1566 stored blocks) is well within GameTest template limits,
  and `@PrefixGameTestTemplate(false)` + `template="stargate/classic/pedestal/classic_stargate_pedestal_1"`
  resolves to `data/doomgate/structure/...` per `GAMETEST-HARNESS.md`. Test 1 (`classicTemplateLoads`
  at base `(5,1,11)`, DHD `(5,1,2)`) is sound **only after** P2b rewrites the NBT palette from
  `sgjourney:` to `doomgate:` and strips removed block ids from block-entity NBT (the plan notes
  this). Worldgen NBTs are ordinary structure templates and usable as GameTest fixtures.
- Test 2's dial proof is **infeasible as sketched**: a single gate in Overworld dialing
  `27,23,4,34,12,28,0` in a headless GameTest server can never reach `OPEN` on the provided
  template alone (no Nether gate exists → `NO_STARGATES`/`NO_DIMENSIONS`). Also its fallback
  "self-dial returns `SELF_DIAL`" conflates two feedback codes: 7/8ch dialing one's own
  AddressRegion returns `SAME_SYSTEM_DIAL` (`Dialing.java:129-130`); `SELF_DIAL` is for dialing the
  gate's own 9-chevron address. Use `INVALID_ADDRESS` (unknown 7ch), `SAME_SYSTEM_DIAL` (own
  region address), and 9ch self-address for `SELF_DIAL`, or add a second gate/DHD structure pair.

## Worst error

§4's reversed `gene` command syntax (`gene add <type> <target>` instead of
`gene <target> add <type>`) makes the documented command fail outright, but the **highest-impact
plan gap** is §6 lacking a positive zero-planet-dimension/stub-binding boot check (plus EMI):
a silent stub→region stranding (`Could not assign Space Location …`) or broken EMI plugin could
pass all 18 acceptance criteria while leaving dialing dead or the mod jar broken for EMI users.
