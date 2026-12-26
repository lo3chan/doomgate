# SJ-P3 iris renames 9a4736d — independent cross-check (Hy)

Reviewer: Hy (hy4.1-flash). Read-only on `doomgate-sj`: `git show` / `git grep` / `git ls-tree` on stable
commit `9a4736d` (`[port-3] Rename iris items to material names (zanite/brass/andesite_alloy/thallasium)`,
parent `80187df`). Map: `docs/SJ-IRIS-RENAME.md`. No build executed; no writes to `doomgate-sj`.

**Verdict: APPROVE (PASS on all six checks).** No functional defect found. 27 files, exact scope;
zero old-id references tree-wide; 11/11 tag ↔ `ItemInit` registration match; all model/texture/constant
paths resolve. Only residual is known translation debt (non-en lang *values*) explicitly flagged in the map.

## 1. Scope / counts

`git show --stat 9a4736d` and `--name-status --find-renames 80187df 9a4736d`: **27 files, 59 insertions,
62 deletions**, all under `src/main`:

| Category | Count | Status |
|---|---|---|
| Java (`CommonIrisConfig`, `ItemInit`, `TabInit`, `StargateIrisItem`) | 4 | M |
| Lang (`en_us`, `cs_cz`, `ru_ru`, `fr_fr`, `ja_jp`, `pt_br`) | 6 | M |
| Item models (`assets/doomgate/models/item/`) | 4 | R052–R056 (1-line `layer0` edit) |
| Textures (4 `textures/item/` + 4 `textures/entity/stargate/iris/`) | 8 | **R100** (byte-identical, pure `git mv`) |
| Recipes (`data/doomgate/recipe/`) | 4 | R089–R091 (1-line `result.id` edit) |
| Tag (`data/doomgate/tags/item/iris.json`) | 1 | M |

Matches the 4 java + 6 lang + 1 tag + 4 recipes + 4 models + 8 textures claim exactly.
**Zero out-of-scope files** (no README/NOTICE/NBT/JEI/EMI/IrisInfo/advancement changes). Texture R100
status confirms binaries were renamed, not repainted.

Note on rename pairing: git's similarity heuristic pairs model files crosswise
(`naquadah_copper_iris.json -> andesite_alloy_iris.json`, `trinium_iris.json -> brass_iris.json`,
`naquadah_iron_iris.json -> thallasium_iris.json`, `naquadah_iris.json -> zanite_iris.json`) because
each 6-line file differs only on `layer0`. This is cosmetic diff presentation only: final content of
all 4 model files is correct for its own filename (verified below). Recipes pair the semantically
expected old→new files (`naquadah_iron_iris -> andesite_alloy_iris`, etc.).

## 2. Name mapping correctness

Old→new table at `9a4736d` (ids, fields, texture consts, config keys, en_us values):

| Old id | New id | en_us value | Config field / key | Entity texture const / file |
|---|---|---|---|---|
| `doomgate:naquadah_iris` | `doomgate:zanite_iris` | Zanite Iris | `zanite_iris_durability` (4096) | `ZANITE_IRIS` → `.../zanite_iris.png` |
| `doomgate:naquadah_copper_iris` | `doomgate:brass_iris` | Brass Iris | `brass_alloy_iris_durability` (8192) | `BRASS_ALLOY_IRIS` → `.../brass_alloy_iris.png` |
| `doomgate:naquadah_iron_iris` | `doomgate:andesite_alloy_iris` | Andesite Alloy Iris | `andesite_alloy_iris_durability` (8192) | `ANDESITE_ALLOY_IRIS` → `.../andesite_alloy_iris.png` |
| `doomgate:trinium_iris` | `doomgate:thallasium_iris` | Thallasium Iris | `thallasium_iris_durability` (16384) | `THALLASIUM_IRIS` → `.../thallasium_iris.png` |

- Matches `SJ-IRIS-RENAME.md` §2 recommended table, including the executor's
  `brass_alloy_iris` config/entity-texture naming (the map allowed brass_alloy vs brass).
- Executor claim **verified**: the alloy forms existed at parent `80187df` as real registrations —
  `ItemInit.java:185,187` referenced `StargateIrisItem.NAQUADAH_COPPER_ALLOY_IRIS` /
  `NAQUADAH_IRON_ALLOY_IRIS` and `CommonIrisConfig.naquadah_{copper,iron}_alloy_iris_durability`,
  which in turn backed `StargateIrisItem.java:26,27` entity-texture paths; both became
  `brass_alloy_iris` / `andesite_alloy_iris` consistently across all three Java files plus texture files.
- Recipe ingredients corroborate each new name: `zanite_iris` ← `aether:zanite_gemstone`,
  `brass_iris` ← `create:brass_ingot`, `andesite_alloy_iris` ← `create:andesite_alloy`,
  `thallasium_iris` ← `betterend:thallasium_ingot`. en_us display values are material-true.
- Fire-resistance and durability values preserved per tier (fireResistant on zanite/brass/andesite_alloy;
  non-fireResistant on thallasium, 16384). `TabInit` fields renamed in lockstep with `ItemInit`.

## 3. Zero-ref proof (independent)

Pattern set (precise): `naquadah(_copper|_iron)?_iris`, `naquadah_alloy_iris`,
`naquadah_(copper|iron)_alloy_iris`, `trinium_iris`, plus uppercase constants
`NAQUADAH(_COPPER|_IRON)?(_ALLOY)?_IRIS`, `TRINIUM_IRIS`.

- `git grep -n -E '...' 9a4736d -- src` → **0 hits**.
- Same grep on the entire tree (`git grep ... 9a4736d`, including README/NOTICE/gradle) → **0 hits**.
- All 6 lang files checked individually: **no orphan `item.doomgate.naquadah_alloy_iris` keys remain**
  (fr_fr, ja_jp, pt_br each had one at `bd656b8`; all 3 deleted).
- Key coverage: `en_us.json` has exactly the 11 `item.doomgate.*_iris` keys matching the 11 registrations
  (0 missing, 0 extra). fr_fr/ja_jp/pt_br carry only the 7 legacy-tier + `thallasium_iris` keys by
  pre-existing design (fallback to en_us for the other 3), unchanged from the map's inventory.
- Translation debt (known, flagged in map §4/risks): cs_cz and ru_ru values still say
  "Naquadahová / Triniová" etc., and fr_fr/ja_jp/pt_br `thallasium_iris` values still say
  Trinium/Trínio/トリニウム. Keys are correct so lookup works; only display text in non-en locales is stale.

## 4. Tag set match

`src/main/resources/data/doomgate/tags/item/iris.json` at `9a4736d` (`"replace": false`) lists 11 ids:
`copper_iris`, `iron_iris`, `golden_iris`, `diamond_iris`, `netherite_iris`, `bronze_iris`, `steel_iris`,
`zanite_iris`, `brass_iris`, `andesite_alloy_iris`, `thallasium_iris`.

`ItemInit.java` `ITEMS.register("*_iris")` at the same commit: the identical 11 ids.
**Exact set match, 11/11, 0 missing, 0 extra.** Advancement `technology/obtain_iris.json` uses the tag
and `iron_iris` icon, so it is unaffected.

## 5. Copper / iron tiers untouched

`git show --format="" 9a4736d | grep -E '^[+-].*\b(copper_iris|iron_iris)\b'` → **0 hits**.
`copper_iris` and `iron_iris` recipes (`minecraft:copper_ingot` / `minecraft:iron_ingot`), models,
textures, lang keys, config fields and tag entries are byte-identical to parent; the only
`copper`/`iron` words touched are inside `naquadah_copper_iris` / `naquadah_iron_iris` and the
`*_alloy_iris` forms. No registry collision with the new brass/andesite_alloy tiers.

## 6. Tree / asset-resolution ("jar") check

No built mod jar is committed (`git ls-tree ... | grep '\.jar$'` finds only `gradle/wrapper/gradle-wrapper.jar`),
so the executor's build/boot claim is not directly reproducible here; tree-level integrity was verified instead:

- All 4 new item models, 4 new recipes, 4 new item textures and 4 new entity iris textures exist at
  9a4736d; all 8 old texture paths are gone.
- Each of the 11 `models/item/*_iris.json` has `layer0: doomgate:item/<same-name>`, and
  `textures/item/<same-name>.png` exists in the tree — 11/11 resolve, including all 4 renamed ones.
- All 11 `StargateIrisItem` entity-texture `ResourceLocation` constants point to files present under
  `textures/entity/stargate/iris/` — 11/11 resolve, including `brass_alloy_iris.png` and
  `andesite_alloy_iris.png`.
- All 11 recipe files' `result.id` match their own filename and an `ItemInit` registration.
- No datagen or JEI/EMI plugin touches these ids (per map §1c/1f, unchanged by this commit).

## Bottom line

Scope/count accurate (27/27), tag-set exact (11/11), zero old-id references, path resolution 11/11,
copper/iron tiers intact. **Worst issue: non-en lang values still name naquadah/trinium**
(cs_cz, ru_ru, fr_fr, ja_jp, pt_br — cosmetic translation debt pre-flagged in `SJ-IRIS-RENAME.md`,
not a blocker). Optional cleanup note: config-key renames reset serverconfig durability overrides,
acceptable pre-release per the map.
