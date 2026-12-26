# Review 2: `SJ-FINAL-VERIFY.md` corrections (19ae08d)

Reviewer: Hy (`hy4.1-flash`) — cross-check of Flash's fixes against `SJ-FINAL-VERIFY-REVIEW.md`,
`git show 19ae08d`, and `doomgate-sj` @ `76a08b7` (plus in-flight working tree where noted).

## Verdict

**Plan is usable as a push gate**, with one caveat: criteria 6/24's unqualified "zero
`naquadah|naquadria|trinium` content hits in recipe JSON" rule conflicts with the intentionally
kept `doomgate:naquadah_iris` / `trinium_iris` item ids and false-fails on the current jar.

## Prescription checks

1. **Gene syntax** — PASS. `docs/SJ-FINAL-VERIFY.md:447` uses
   `doomgate gene <target> add <ancient|inherited|artificial>` / `doomgate gene <target> remove`;
   `gene add` / `gene remove <target>` have zero hits in the plan. Matches `CommandInit.java`
   (`gene` → `EntityArgument.entity()` → `add|remove`).
2. **Dial example vs `AddressArgumentType`** — PASS. `AddressArgumentType.parse` calls
   `Address.Immutable.read(StringReader)`, consuming only `-`/digits; `Address.getType()` maps
   `hasPointOfOrigin` → `Type.fromLength(length)` and no-PoO → `fromLength(length+1)`.
   First arg `-1-2-3-4-5-6-7-8-0-` = 8 distinct symbols + PoO `0` → `ADDRESS_9_CHEVRON`
   (matches `BlockEntityList.generate9ChevronAddress` = `randomAddress(8, …)` +
   `extendWithPointOfOrigin`); second arg `-27-25-4-35-10-28-0-` → `ADDRESS_7_CHEVRON`,
   and `-27-25-4-35-10-28-` (6, no PoO) → `ADDRESS_7_CHEVRON`. Both examples parse and obey
   duplicate-symbol/PoO-position validation; `dial`'s arg 1 is
   `AddressArgumentType(ADDRESS_9_CHEVRON)`, arg 2 unconstrained.
3. **Permissions** — PASS. `CommandInit.java`: `version` and `settings get` are `hasPermission(0)`;
   `forceStellarUpdate` uses `CommonPermissionConfig.stellar_update_permissions.get()`
   (`server.stellar_update_permissions`, default `2`, range `0..4`); all other listed commands
   level 2. Plan §4 table and criteria 18 match exactly.
4. **§3.1 step 9 break-while-open** — PASS, no contradiction left. `StargateBlockState.getDestroySpeed`
   returns `-1.0F` when `state.isConnected()` and `!can_break_connected_stargate` (default), so
   connected-break refusal is correctly placed while connected; `AbstractStargateRingBlock.onRemove`
   → `dropStargateItem` + `destroyStargate`, `AbstractStargateBaseBlock.onRemove` →
   `stargate.removeStargate()` → `bypassDisconnectStargate(STARGATE_DESTROYED)` +
   `StargateNetwork.removeStargate`. Config-enabled break-while-open is honestly optional.
5. **§6 criteria 19–26** — PASS structurally (all 8 present, exact commands/greps inherited from
   §§1–5 and documented conditions), with one false-fail caveat (below) and one minor looseness:
   criterion 24's "all 15 fluid-only" refers to the 15-repo fluid-only hole from
   `SJ-STRIP-REVIEW.md` §6, while the tree has 18 `crystallizing/*` + 6
   `advanced_crystallizing/*` files; zero-content-grep covers all of them. Criterion 26 has no
   explicit client-log grep command, but its pass condition is clear. Verified real inputs:
   EMI classes `DoomgateEmiPlugin`/`DoomgateEmiCategories`/`CrystallizingEmiRecipe` in main jar
   and `CRYSTALLIZING`/`ADVANCED_CRYSTALLIZING` with zero `liquidiz` refs; positive boot INFO
   strings `Space Locations registered`, `Datapack Address Regions registered`,
   `Address Regions generated` all present in `/tmp/sj-boot.log` with zero `Could not assign`;
   rewritten `cartouche_overworld.json`/`cartouche_buried_gate.json` contain vanilla dims;
   `data/c/tags/item` grep = 0; `runData`/`runClient` runs exist via ModDev `neoForge.runs`.
6. **§7 SAME_SYSTEM_DIAL / effort** — PASS. `Dialing.java:129-130` returns `SAME_SYSTEM_DIAL`
   when the dialed region equals the dialing gate's region; `StargateNetwork.java:618` returns
   `SELF_DIAL` only when `dialingStargate.equals(dialedStargate)` (own 9-chevron address).
   Single-gate `OPEN` proof is genuinely impossible without a second gate; effort labels honest.
7. **Addresses condition note** — PASS. §3.2 states non-position-derived addresses,
   `randomize_addresses=false` default in `CommonStargateNetworkConfig`, and requires recording
   `randomizeAddresses: false` from `settings get` before using hardcoded sequences; criterion 18
   repeats this.

## Botched corrections

None of the 19ae08d edits are botched. The only remaining defect is inherited from the earlier
plan and restated in criterion 24 (and criteria 6 / §1.2 loop): an unqualified recipe-content
grep for `naquadah|naquadria|trinium` flags 4 surviving iris recipes
(`naquadah_iris.json`, `naquadah_copper_iris.json`, `naquadah_iron_iris.json`, `trinium_iris.json`)
whose **result id** is a registered item in `ItemInit.java` (inputs are already vanilla/aether
substitutions). Criteria 6/24 should allow `doomgate:(naquadah|trinium)[_a-z]*_iris` result ids
or explicitly exempt those 4 files while still requiring zero removed material *input* ids.

## Worst remaining gap

Criterion 24 / §1.2's zero-content recipe grep is not executable-as-written against the final
tree/jar (4 false-positive STALE lines), so a strict executor could block push on an already
clean recipe set; secondary gap: criterion 26 lacks an explicit client-log grep command.
