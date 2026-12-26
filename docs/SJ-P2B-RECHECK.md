# SJ-P2b dangling-ref recheck snapshot (DeepSeek Flash)

Auditor: SJ-P2B-RECHECK (DeepSeek Flash). READ-ONLY on `doomgate-sj`; no edits, builds, or
commits there. Recheck of `SJ-P2B-MIDFLIGHT.md` (commit `1bd3e64`, snapshot 21:37–21:39Z).

**Snapshot window: `2026-12-26T21:40:38Z` → `21:41:59Z`** (key counts at `21:41:52Z`).
`doomgate-sj` `HEAD` = `78718fb`; `git status --porcelain` = **1229 lines** (1041 D, 187 M,
1 `?? .port2b_tmp/`), identical counts to midflight. Newest modified working-tree file is still
`structure/goauld_temple/badlands_ziggurat/badlands_ziggurat.nbt` at `21:38:32Z`. A
`python3 .port2b_tmp/stepG_nbt2.py` process was observed alive at `21:40:38Z` and gone by
`21:41:52Z`; no file writes landed after `21:38:32Z`.

## 1. ProtectedBlock + deleted-class references

- **`ProtectedBlock.java` NOT fixed.** `src/main/java/io/github/lo3chan/doomgate/common/blocks/ProtectedBlock.java:10`
  still has `import io.github.lo3chan.doomgate.common.block_entities.zpm.AbstractZPMHolderEntity;`.
  `git status --porcelain -- <file>` and `git diff -- <file>` are both empty — untouched by the
  executor. Import is unused in the file body (only line 10 mentions it).
- **Full deleted-class scan:** 130 D `.java` basenames from status, scanned against all remaining
  `src/main/java` files (identifier match) + all `io.github.lo3chan.doomgate` imports resolved
  against files on disk. **Unresolved doomgate imports: 1 total** — the ProtectedBlock import above.
- **Raw identifier hits: 15** = 1 real break (`ProtectedBlock:10`) + 13 `Goauld` nested-class
  references (kept inner classes `TransportRingsMenu.Goauld`, `TransportRingsRenderer.Goauld`,
  `TransportRingsScreen.Goauld`; call sites `StargateJourney:379,397`, `MenuInit:35-36`,
  `GoauldTransportRingsBlock:86`) + 2 comments (`ForgeEvents:189` `CommonCableConfig`;
  `ItemInit:75` `LiquidNaquadahReactorCoreItem`). **No other deleted-class refs.**

## 2. `#c` umbrella tags (§3 of midflight)

Paths `src/main/resources/data/c/tags/item/{buckets,ingots,nuggets,purified_ores,raw_materials}.json`.
`git diff -- <each>` is **empty vs HEAD** — executor did not touch them; no `required:false`,
entries not removed. **9 dangling refs still present** (all target tag files deleted):

- `buckets.json`: `#c:buckets/liquid_naquadah`, `#c:buckets/heavy_liquid_naquadah`
- `ingots.json`: `#c:ingots/naquadah`, `#c:ingots/naquadah_alloy`
- `nuggets.json`: `#c:nuggets/naquadah_alloy`
- `purified_ores.json`: `#c:purified_ores/naquadah`
- `raw_materials.json`: `#c:raw_materials/naquadah`, `#c:raw_materials/naquadria`, `#c:raw_materials/trinium`

## 3. `goauld_temple` NBTs

NBT files are gzip-compressed (raw `grep -a` alone misses them; checked via `gzip.decompress`).
**Still present in 5 goauld_temple NBTs** (both `sgjourney:liquid_naquadah` and
`sgjourney:naquadah_power_cell` occur inside item components / Items lists of kept block entities
such as `sgjourney:goauld_ring_panel`):

1. `structure/goauld_temple/desert_pyramid/desert_pyramid.nbt`
2. `structure/goauld_temple/desert_pyramid/desert_pyramid_bottom.nbt`
3. `structure/goauld_temple/desert_pyramid/abandoned/desert_pyramid_abandoned.nbt`
4. `structure/goauld_temple/desert_pyramid/abandoned/desert_pyramid_abandoned_bottom.nbt`
5. `structure/goauld_temple/jungle_pyramid/jungle_pyramid.nbt`

All 5 are **unmodified from HEAD** (mtime `13:28:23Z`, no `M` status). Only `badlands_ziggurat.nbt`
is `M` (21:38:32Z). No NBTs anywhere else under `data/` contain these strings. `stepG_nbt2.py` is
finished/gone with the scrub incomplete.

## 4. `ad_astra` glacio space_location deletions

Deliberate, scripted in `.port2b_tmp/stepG.py:166-169` with explicit comment
`# ad_astra glacio stubs (deleted region/symbols): delete -> auto-region fallback` (not in stepB).
The deleted `glacio.json` / `glacio_orbit.json` both pointed at `doomgate:centauri`
(point_of_origin/symbols) and `doomgate:proxima_centauri` (address_region), both removed by the
strip; the surviving `ad_astra` stubs reference kept `terra`/other origins. **Verdict: intentional
extra-scope compat cleanup, consistent with planet-dim removal** (not accidental); safe via
auto-region fallback. Still outside `SJ-STRIP-MAP.md`'s explicit 9-planet list — note/confirm in
the P2b commit message.

## 5. `.port2b_tmp/` inventory

8 executor scripts (21:24–21:35Z, ~68 KB), all untracked (`?? .port2b_tmp/`):

- `stepB.py` — delete planet dimensions/biomes/space locations + client sky code.
- `stepC.py` — remove SJ mobs and everything referencing them (+ coupled D item classes).
- `stepD.py` — remove weapons/armor/tools/materials; `TabInit` cleanup.
- `stepE.py` — remove ores/materials/tech blocks/fluids/worldgen spires.
- `stepF.py` — delete removed-output recipes; §3 rewrites + generic substitutions.
- `stepG.py` — prune tags/loot/advancements/patchouli refs (+ ad_astra glacio stubs).
- `stepG_nbt.py` — strip removed-mob entities/blocks from structure NBTs (v1).
- `stepG_nbt2.py` — scrub removed blocks/entities/items from structure NBTs (v2).

**Not covered by `.gitignore`** (`git check-ignore` says not ignored; no `.port2b_tmp` pattern).
It is executor scratch/temp, not product: **final P2b commit must explicitly exclude or delete
it** (e.g. `git add -A -- ':!.port2b_tmp'` or remove the dir). No other untracked files exist.

## Bottom line

ProtectedBlock import still unfixed (only code dangling ref). Umbrella tags untouched (9 refs).
5 goauld_temple NBTs still carry removed liquid/power-cell strings — scrub ended incomplete.
ad_astra glacio deletion is deliberate (stepG.py) but extra-scope; confirm. `.port2b_tmp/` is
unignored scratch — must not enter the P2b commit.
