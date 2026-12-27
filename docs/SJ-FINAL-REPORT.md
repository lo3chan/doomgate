# Doomgate fork — final report (SJ fork of Stargate Journey 0.6.57)

Status: **FILLED post-P2b by SJ-FINAL (2026-12-26).** P2b strip landed as `bd656b8` in
`doomgate-sj`; SJ-FINAL then ran `SJ-FINAL-VERIFY` Steps 1-3 (clean build, JUnit,
`runData`, jar checks, fresh-world headless boots + RCON command/template smoke) and
fixed one blocker (`c395e1b` structure-NBT namespace scrub). Manual in-game items
remain explicitly marked USER-MANUAL below - not run headlessly.

Repo split (do not merge): clean-room MIT `vanilla-stargate` (this repo) vs the fork
`doomgate-sj` (SJ-derived, CC BY-NC-SA 4.0). This report lives in `vanilla-stargate/docs/`
as the port-0 record; the fork code lives in `doomgate-sj`.

---

## 1. Summary

Doomgate is a fork of **Stargate Journey 0.6.57-alpha** (source `stargate-lab/StargateJourney`
@ `626edacb`, MC 1.21.1 / NeoForge 21.1.248, per `SJ-RENAME-MAP`), produced in phases:

1. **Phase 1 — names-only display reskin** (`6762aa9`): display names in `en_us.json` only;
   modid `sgjourney` unchanged (§2).
2. **Phase 2a — modid/package rename** (`76a08b7`): `sgjourney` → `doomgate` everywhere
   (modid, Java package root, resource namespaces, lang keys); registry entry *names* kept (§3).
3. **Phase 2b — strip + rebalance** (landed `bd656b8`):
   remove planet dimensions, mobs, weapons/armor, ores/naquadah tech; keep gates/DHDs/
   dialing/travel; substitute naquadah-family recipe ingredients per `SJ-BALANCE` (§4).
4. **Phase 2c — EMI plugin + license hardening** (`ec70417`, `5429aa1`, `78718fb`): native EMI
   recipe categories (pack has EMI, no JEI) and canonical CC BY-NC-SA legal code + `NOTICE` (§5).

License: **CC BY-NC-SA 4.0** (Attribution-NonCommercial-ShareAlike) — never MIT
(`SJ-FORK-NOTES`, `SJ-FORK-REVIEW`). Fork history at last landed docs:
`c22a414` baseline → `6762aa9` P1 → `76a08b7` P2a → `5429aa1` docs → `ec70417` P2c EMI →
`78718fb` docs → `1d1af44` EMI nits → `e504257` README → **`bd656b8` P2b** → `d172924` README nits → `c395e1b` [port-2b-fix] NBT scrub → `d68b363` README finalize.
**Release status (filled PENDING-01):** tested HEAD `d68b363cf669efebf8af12beb05e4e09f460a4e6` (d68b363 touches README/NOTICE only); final prune HEAD `3084a02` rebuilt clean (`./gradlew clean build` SUCCESS, tests green) on 2026-12-26. **Current jar (2026-12-27, Doom-lore variant names release):** `doomgate-1.21.1-1.0.1.jar` SHA-256 **`b21f666959621c885e8d99a2fb45a08cf20fdd0ac763bde8f00b8f3554b83f6e`** (10,237,367 bytes), built clean (`./gradlew clean build` SUCCESS, tests green: 7 tests) from release commit `f59aaec` (`mod_version` 1.0.0 -> 1.0.1 in `gradle.properties`; pushed to `doomgate-sj origin/main`, GitHub release `v1.0.1`, pack swap `d42a1f7`). Display-name scheme only: Classic -> Doom Prime, Milky Way -> Latverian, Pegasus -> Battleworld, Tollan -> Kronan, Universe -> God-Emperor; internal IDs/keys unchanged; change table in `DOOMNAMES.md`. Superseded: `doomgate-1.21.1-1.0.0.jar` SHA-256 `d334ae200282a4e81fee01429256200b6243f6f46c7694843402610070d97019` (10,237,254 bytes) was the first independent release from `e64dfd2` (GitHub `v1.0.0`, pack `84ae18c`); `doomgate-1.21.1-0.6.57-doomgate1.jar` SHA-256 `ede41ee6a26350a462246bdc06a4c06e27ef6b6b0886243dfee8b99a55321fe9` (10,237,259 bytes) was the pre-release pack jar shipped at `edc9778`; `0145cd4d…` recorded earlier was a pre-c395e1b build per review §7.

## 2. Phase 1 — display-name reskin (landed, `6762aa9`)

- Scope (commit stat): `en_us.json` reskinned (370 diff lines within a 1,228-key file)
  plus `README.md`/`gradle.properties` and a `gradlew` mode change (`100644→100755`);
  modid stayed `sgjourney`, mechanics/code/assets upstream.
- Effect preserved through P2a: `SJ-RENAME-REVIEW` §6 confirms en_us keys flipped to
  `*.doomgate.*` with the Phase-1 reskinned values kept (e.g.
  `"block.doomgate.universe_stargate": "Universe Doomgate"`); non-English locales keep
  original values under flipped keys.
- Lang baseline (upstream, `SJ-RENAME-MAP` §2a): 6 locales, 5,402 `.sgjourney.` key segments
  (en_us 1,225; cs_cz 1,177; ru_ru 1,124; pt_br 665; ja_jp 613; fr_fr 598).
- Jar/boot evidence for P1 itself is not recorded in the reviewed docs (**PENDING-02 filled: no archived P1 jar/boot line exists or is relied on**; commit stat is the P1 evidence; P2a boot evidence in §6).

## 3. Phase 2a — modid/package rename (landed, `76a08b7`)

Map (`SJ-RENAME-MAP`): 685 Java files, 2,817 own-package import lines, 695 `"…sgjourney…"`
literals, 10,469 `sgjourney:` refs in resource JSON, 5,680 `.sgjourney.` segments,
4,714 files under `src/`. MODID is a single constant (`StargateJourney.java:112`).

Review verdict (`SJ-RENAME-REVIEW`): **PASS, no must-fix runtime residuals.**
Diffstat 7,135 files changed (4,736 vs parent 4,737 tree files; −1 = deleted
`publish.config.json`); entry names kept (`doomgate:universe_stargate`, …), published
ids/`publish.config.json` removed pending new platform ids. Coords:
`mod_id=doomgate`, `mod_group_id=io.github.lo3chan.doomgate`, `mod_name=Doomgate`.

Accepted residuals (cosmetic/internal, review §2): all 549 `.sgjourney.` hits are
`common.sgjourney` package/import lines (`common/sgjourney/**` subpackage, 90 paths); identifiers
`StargateJourney` class, `sgjourneyLocation()`, `SGJourney*` classes; internal tag
`doomgate:is_sgjourney`; one log-only `"SGJourneyTransporter…"` string; 5 external
`net.povstalec.stellarview.*` imports, 18 `@author Povstalec` comments, 1 docs URL.
Easy-miss singles all flipped: `MODID`, `RegionUpdateHelper:129` bare `"doomgate"`,
`doomgate-client.toml`/`doomgate-common.toml`, 2 `.mtl` refs, `logoFile="doomgate_large.png"`.
Consequence (map §1b): MODID-derived saved-data/config filenames flip, so existing SJ
worlds/configs are orphaned — fork-acceptable, state in release notes.
Known doc-only leftover at review: fork `README.md` still carried Phase-1 text
("Mod ID remains `sgjourney`") — flagged in `SJ-RENAME-REVIEW` §8; docs commits
`5429aa1`/`78718fb` supersede the modid claim (README counts finalized d68b363.)

## 4. Phase 2b — strip + rebalance (landed `bd656b8`, verified by SJ-FINAL)

Plan sources: `SJ-STRIP-MAP` §6 (steps 1–7) as amended by `SJ-STRIP-REVIEW` §7, recipes per
`SJ-BALANCE` §2–§4. Mid-flight snapshots (`SJ-P2B-MIDFLIGHT`, `SJ-P2B-RECHECK`, HEAD
`78718fb`, worktree only, 1,229 status lines at recheck) observed steps B–F done, G in
flight, with open items below — these are **snapshots, not results**. Fill every cell from
the committed P2b tree + final-verify evidence (commit: `bd656b8b543eea2198ccd2a9eb6b109ba1f6c720` [port-2b] Strip...; filled PENDING-03):

| # | Item | Expected per plan (map/balance/review) | Result |
|---|---|---|---|
| 1 | Dimensions removed | 9 planet `dimension/` + 10 `dimension_type/`, 9 planet SpaceLocations, 10 planet AddressRegions, planet biomes/worldgen/sky code deleted; keep 3 vanilla stubs + `terra/nether/end` regions + `universal` defaults (no network Java surgery) | DONE (Step B): 9 dims + 10 dimension_types, biomes/noise/density, planet space_locations/address_regions deleted; jar 0 dimension/dimension_type JSONs, 3 vanilla stubs + terra/nether/end regions; fresh boot zero planet keys + 3 registration lines |
| 2 | Mobs removed | 7 entity types (2 projectiles + 5 living), entity classes/renderers/models/`Layers`, capabilities, mob structures' spawners deleted; gate/dialing code untouched | DONE (Step C): 7 entity types (5 living + 2 projectiles) + classes/renderers/models/capabilities/factions deleted; goauld_temple/jaffa_house shells retained mob-free (spawn_overrides emptied, NBT items scrubbed); Abydos city deleted |
| 3 | Weapons/armor/tools removed | Staff/matok, arrows, swords; 19 armor; naquadah/trinium tools; keep 6 vanilla gravers; TabInit icons/body repointed in same pass | DONE (Step D): 3 weapons + arrow/staff head, **19 armor pieces** (5 materials), 12 tools deleted; 6 gravers kept; TabInit repointed |
| 4 | Ores/materials/tech removed | 9 ores + 4 raw/pure blocks, spire worldgen bootstrap **and** 4 static JSONs, naquadah/trinium items/blocks/fluids/cables/generators/liquidizers/ZPM deleted | DONE (Step E): 9 ores + 4 raw/pure, building families, fluids/liquidizers/generators/cables/battery/ZPM deleted; spire bootstrap+JSONs deleted |
| 5 | FE flip | `server.disable_energy_requirements` default `false→true` (power-free option a) **or** tested FE substitute (option b); fresh config shows `true`; gates dialable past kawoosh | DONE option (a): default false→true; fresh `doomgate-common.toml:4` disable_energy_requirements=true (+CREATIVE_ONLY two-way, generate_random_solar_systems=true); in-game past-kawoosh = USER-MANUAL |
| 6 | DHD slots | Classic DHD hardcoded naquadah core/fuel-rod slots (`ClassicDHDBlock.java:235`, `ClassicDHDEntity.java:83`, `DHDCrystalMenu` fuel-rod routing) removed/substituted; empty slots OK only under power-free | DONE: DHD core/fuel-rod → inert create:brass_ingot placeholder (iron fallback), ClassicDHDBlock:238-241 + ClassicDHDEntity:84-91; inert under power-free |
| 7 | Recipe substitutions | 455 deleted-output recipes (`SJ-BALANCE` §4); **58** kept-output recipes needing substitution (review-corrected: 45 − 2 liquidizing + 15 fluid-only crystallizing), incl. water (basic) / lava (advanced) crystallizing, brass/PRQ/zanite/ambrosium/diamond map, iris remaps; `CrystallizingRecipe.java` default-fluid flip (`WATER`/`LAVA`) (`SJ-FINAL-VERIFY-REVIEW` §4.6) | DONE (Step F): **data recipe JSONs 455 D / 57 M** (568 parent → **113 kept**: 57 modified + 56 untouched; 72 gate + 41 unrelated split); Java recipe classes counted separately (`LiquidizingRecipe.java` D, `CrystallizingRecipe.java` M; EMI/JEI liquidizing category classes D). Jar 113 recipes. Ring ABA/BQB/ABA count2 iron/brass/PRQ; chevron brass+materialization; base brass+3 crystals; classic_dhd stone_button×3+zanite×4+comm+redstone; crystal_base ambrosium+diamond; crystallizing water100/lava100. Iris INPUT ids substituted, result ids kept items (REVIEW2 exemption). Fluid flip DONE (row 16) |
| 8 | Cartouche tables | `cartouche_{overworld,buried_gate}` rewritten off deleted `sgjourney:abydos` to vanilla dims (`minecraft:the_nether`/`the_end`/overworld) — prune-alone leaves empty tables (`SJ-STRIP-REVIEW` §2) | DONE: cartouche_overworld + cartouche_buried_gate present rewritten (overworld×2/nether×1/end×1), 0 abydos/sgjourney; boot 0 cartouche errors |
| 9 | `#c` umbrella tags | 5 files (`buckets, ingots, nuggets, purified_ores, raw_materials`) pruned of 9 plain refs to deleted naquadah tags — still present at recheck snapshot | DONE: 5 #c files emptied values[]; grep naquadah|naquadria|trinium in data/c/tags/item = 0; boot no tag errors |
| 10 | Goauld NBT outcome | Structure NBT scrub complete incl. binary palettes (`sgjourney:` → `doomgate:`) | DONE after SJ-FINAL c395e1b: P2b scrubbed NBT items (0 removed-material strings/61 NBTs) but 59 palettes still sgjourney:; full-parse rewrite doomgate: (empty→minecraft:air); place-template + execute-if-block base/DHD OK (boot3) |
| 11 | Compile/build | `ProtectedBlock.java:10` unused import of deleted `AbstractZPMHolderEntity` fixed (only unresolved import at recheck); `./gradlew build` green | DONE: ProtectedBlock import deleted in bd656b8; SJ-FINAL clean build SUCCESS 36s; post-c395e1b tree validated by boot3 compile; jar rebuilt at 3084a02 (sha256 ede41ee6…21fe9 — SUPERSEDED (0.6.57-doomgate1 jar) by 1.0.0 jar d334ae20… at e64dfd2; historical record) |
| 12 | Step-7 data cleanup | Loot tables (snapshot 185 D/2 M; balance/map ~182 removed-family), advancements (snapshot 32 D/5 M vs map's 38; deleted/kept set reconciled), Patchouli data (snapshot 10 D), 9 non-naq removed mob/armor recipes, non-`#c` tags (16 doomgate item tags rewritten to optional refs; dead `incorrect_for_*`/`trinium_arrow_can_break` tags; no dangling refs) | DONE (Step G): loot 185D/2M (184 block-loot deleted; `loot_table/block/` (singular) absent; 30 `loot_table/blocks/*` remain at `d68b363` and at HEAD `3084a02` — 39 loot files total incl. 9 chests), advancements 32D/5M (28 remain), Patchouli 10D, non-naq removed recipes deleted in families, tags pruned; id-resolution MISSING 0 |
| 13 | Datagen/`runData` bootstrap | Spire bootstrap removed from `FeatureInit`/`PlacedFeatureInit` + 4 static spire JSONs deleted; `./gradlew runData` regenerates zero naquadah configured/placed features (`SJ-FINAL-VERIFY-REVIEW` §4.4) | DONE: runData BUILD SUCCESSFUL, Registries only, HashCache written 0, no naquadah/trinium/spire generated files; Feature/PlacedFeature spire refs 0 (1 comment) |
| 14 | Client/asset smoke | Missing models/textures on substituted items; EMI/JEI GUI functional (`SJ-FINAL-VERIFY-REVIEW` §4.8) | USER-MANUAL: runClient not run headlessly. Manual grep: grep -E "Missing model|Unable to load model|Sprite.*missing|missing.*texture" run/logs/latest.log (criterion 26). Static: NBT scrub clean post-c395e1b; orphan naquadah/trinium-named assets remain (reproducible counts at §4 end) |
| 15 | Commands smoke | `/doomgate stargateNetwork` (`address`/`extragalacticAddress`/`debugInfo`), corrected `gene <target> add <type>` syntax (`SJ-FINAL-VERIFY-REVIEW` §1) | DONE via RCON boot3: version 23; settings get randomize=false/gen-solar=true; address nether -27-23-4-34-12-28-, overworld -27-25-4-35-10-28-, end -13-24-2-19-3-30-; extragalactic nether -1-35-6-31-15-28-32-; getAllStargates responded (none registered from template); debugInfo exactly terra/nether/end Generated:false + those addresses. gene syntax code-verified, not exercised |
| 16 | Crystallizing default fluid | `CrystallizingRecipe.java` default-fluid flip `WATER` (basic)/`LAVA` (advanced) verified (`SJ-FINAL-VERIFY-REVIEW` §4.6) | DONE: CrystallizingRecipe bd656b8 LIQUID_NAQUADAH→Fluids.WATER (basic), HEAVY→Fluids.LAVA (advanced) 100mB; shipped transfer_crystal water100 + advanced_transfer lava100 |

Confirmed (**PENDING-20 filled**): ad_astra glacio stubs deleted (auto-region fallback; boot3 debugInfo maps other-mod dims); goauld_temple/jaffa_house shells retained; `.port2b_tmp/` NOT tracked/committed (ls-files none, clean tree); orphans remain (counts at `d68b363`, method: filenames containing `naquadah`/`trinium`/`naquadria` stems): **892 tree-wide** (`naquadah`/`trinium` filenames across tracked tree; headline), **884** in `assets/` excluding `naquadria`, **938** `assets/` including `naquadria`; + **235** `naquadah` mentions in en_us.json (exact, inert, deferred cleanup).

## 5. Phase 2c — EMI plugin + license hardening (landed, with P2b sequencing)

EMI (`ec70417`, reviewer verdict **SHIP** in `SJ-EMI-REVIEW`): native plugin
(`@EmiEntrypoint`, `compileOnly` EMI, 0 `dev/emi` classes bundled) because the pack ships
EMI 1.1.24 and no JEI — SJ's JEI-only plugin never registers there (`SJ-EMI-NOTE`:
26 custom recipe JSONs + 2 `nbt_retaining` unreachable as-is). At `ec70417` it registered
4 categories (crystallizing, advanced_crystallizing, naquadah_liquidizing,
naquadah_heavy_liquidizing), javap-verified against the exact pack jar; known accepted gap:
`nbt_retaining_shaped_recipe` (2 recipes, JEI parity). Post-P2b the liquidizing categories
must be stripped with their blocks/types — worktree cleanup verified complete
(`SJ-EMI-CLEANUP-REVIEW`: 0 liquidiz refs in `compat/emi`, dead-guard nit retained harmless),
**Final shipped set (PENDING-15 filled): crystallizing + advanced_crystallizing only** — DoomgateEmiPlugin registers exactly those two, LiquidizingEmiRecipe deleted, 0 liquidiz refs in compat/emi; jar has DoomgateEmiPlugin/Categories/CrystallizingEmiRecipe, 0 dev/emi (compileOnly). JEI same: SGJourneyJEIPlugin only Crystallizer+AdvancedCrystallizer, LiquidizingRecipeCategory deleted. Boot3 no EMI classload errors. Client visuals USER-MANUAL (criterion 19).

License (PASS in `SJ-LICENSE-REVIEW` / `SJ-LICENSE-REVIEW2`): `5429aa1` shipped canonical
CC BY-NC-SA 4.0 legal code (438 lines / 20,850 bytes) plus a 3-line erratum + blank
separator — `LICENSE.txt` at that commit was 442 lines / 21,186 bytes — + README;
`78718fb` hardened it — pure canonical `LICENSE.txt` at 438 lines / 20,850 bytes
(byte-identical to `legalcode.txt`, erratum moved to `NOTICE`), 23-line `NOTICE` (© Povstalec, upstream source,
defective-deed erratum: upstream deed omits NonCommercial, legal code governs), README
`SPDX-License-Identifier: CC-BY-NC-SA-4.0`. Open flag: NOTICE "changes made" listed the
strip before any P2b commit existed (`SJ-LICENSE-REVIEW2` §3) — becomes accurate only when
P2b lands — **now accurate**; SJ-FINAL d68b363 finalized README (7 markers resolved: iris/transporter kept, EMI/JEI 2-cat, FE true boot-verified, costs match shipped recipes, NeoForge floor unchanged 21.1.248, deps as-is; 19 armor pieces; water marginal 1,200mB/pair 2,500mB) + NOTICE amended to list strip+rebalance+EMI (**PENDING-16 filled**). License numbers: 442/21,186 at 5429aa1; pure canonical 438/20,850 at 78718fb. Platform note (not CC law):
Modrinth/CurseForge fork eligibility ("substantially divergent" / permission) is separate
from CC rights (`SJ-FORK-REVIEW` §2).

## 6. Verification evidence (per phase; final verification by SJ-FINAL)

| Phase | Build | Boot | Tests / other evidence | Source |
|---|---|---|---|---|
| P1 reskin `6762aa9` | not archived (PENDING-02 filled) | not archived | reskin diff: en_us values + `README.md`/`gradle.properties`/`gradlew` mode (`100644→100755`); see §2 | commit stat `6762aa9`; `SJ-RENAME-REVIEW` §6 |
| P2a rename `76a08b7` | — (review greps) | `run/logs/2026-12-26-1.log.gz`: `Done (9.973s)!` (L69) + `Enabled Gametest Namespaces: [doomgate]` (L71) — cited log since rotated (filename now holds post-fix boot; unverifiable today, `SJ-FINAL-REPORT-REVIEW` §2) | PASS: 0 `sgjourney:` / 0 `.sgjourney.` in resources, inner dirs/counts match | doomgate-sj P2a boot log (`run/logs/2026-12-26-1.log.gz`); `SJ-RENAME-REVIEW` |
| P2b strip `bd656b8` (+`c395e1b`) | `./gradlew clean build` SUCCESS 36s (pre-NBT-fix); post-c395e1b boot3 compile OK; `./gradlew test` SUCCESS | Fresh boot1 `Done (13.524s)!` ERROR=0 FATAL=0; boot3 RCON Done 2.672s ERROR/FATAL 0 | 8/8 JUnit pass; runData SUCCESS 0 files; jar 113 recipes 0 planet dims; id-resolution MISSING 0; template place + execute-if-block OK | SJ-FINAL Steps 1-3 |
| P2c EMI `ec70417` | built jar `doomgate-1.21.1-0.6.57-doomgate1.jar` (5 `compat/emi` classes, 0 `dev/emi`) | n/a (client EMI, compileOnly) | API/semantics javap-verified vs pack jar; worktree liquidiz cleanup 0 hits | `SJ-EMI-REVIEW`; `SJ-EMI-CLEANUP-REVIEW` |
| License `5429aa1`/`78718fb` | n/a | n/a | Byte-identical canonical legal code; erratum + SPDX checked | `SJ-LICENSE-REVIEW(2)` |
| Final (26 criteria, SJ-FINAL-VERIFY 19ae08d) | clean build PASS | fresh boot PASS | **PASS headless/static: 1-10, 20-24; 18 PASS (partial: boot3 transcript proves version/settings/address×3/extragalactic/getAllStargates/debugInfo only; dial/disconnect/forceStellarUpdate not exercised — those sub-items USER-MANUAL)** (6/24: 0 INPUT-id naquadah hits; only hits = 4 kept iris RESULT ids doomgate:naquadah_iris/naquadah_copper_iris/naquadah_iron_iris/trinium_iris (renamed in `9a4736d`; current HEAD `3084a02` ids: `doomgate:zanite_iris`/`doomgate:brass_iris`/`doomgate:andesite_alloy_iris`/`doomgate:thallasium_iris`, entity textures `ZANITE_IRIS`/`BRASS_ALLOY_IRIS`/`ANDESITE_ALLOY_IRIS`/`THALLASIUM_IRIS`), registered items REVIEW2-exempt, inputs zanite/brass/andesite/thallasium; 24 post-fill nit `matter_projector` brass→andesite fixed in `80187df`). **Static PASS/client USER-MANUAL: 19.** **USER-MANUAL: 11-17, 25, 26-client** (NBT-scrub part PASS). Boot1: Done 13.524s, ERROR/FATAL 0, 3 registration lines, Could-not-assign 0/0, zero planet keys, disable_energy_requirements=true. 0 gametests; 2 JUnit/8 invocations PASS | SJ-FINAL; SJ-FINAL-VERIFY(-REVIEW2); SJ-FINAL-REPORT-REVIEW |

Manual in-game smoke (gate build/dial/travel/iris/transporter/break — §7): **PENDING-18 filled as USER-MANUAL, not run** (headless only; template placement proved, assembly/dial/travel not). Iris/transporter (**PENDING-19 filled**): **both KEPT** — 11 iris items+recipes remapped; matter_projector/goauld+ancient rings/panel/remote present; in-game use USER-MANUAL.

## 7. User manual steps

**Install — pick ONE gate mod.** Replace the `sgjourney` jar with the Doomgate jar
(`mods/`); do not install both. The modids differ (`doomgate:*` vs `sgjourney:*`, so
NeoForge will not flag a duplicate modid) and the two can technically coexist, but the
fork is a different design — after P2b it lacks SJ dimensions/mobs/weapons/ores, so both
installed is content-divergent; pick one per world. Existing SJ worlds/configs do not carry over (saved-data filenames are
MODID-derived; configs are now `doomgate-common.toml`/`doomgate-client.toml`), so start
a fresh world or expect orphaned SJ data. EMI users: crystallizing recipes appear under
the Doomgate EMI categories (server-safe when EMI absent).

**Build a classic gate (24 blocks, one plane, 7×7):** 14 `classic_stargate_ring_block` +
9 `classic_stargate_chevron_block` + 1 `classic_stargate_base_block` in this pattern
(`R`=ring, `C`=chevron, `B`=base, `.`=air), base at bottom-centre facing you; empty
aperture/corners or assembly refuses with "Incorrect setup". Right-click the base
(empty hand) to assemble, place `classic_dhd` in front on the same level, facing the gate
(≤16 blocks), right-click its top to open the dialer.

```text
y=6:  .  C  R  C  R  C  .
y=5:  R  R  .  .  .  R  R
y=4:  C  .  .  .  .  .  C
y=3:  R  .  .  .  .  .  R
y=2:  R  .  .  .  .  .  R
y=1:  C  R  .  .  .  R  C
y=0:  .  R  C  B  C  R  .
```

Costs after rebalance (design, `SJ-BALANCE` §3; verify in-game): first pair = 2 classic
gates + 1 `classic_dhd` ≈ 465 direct items / 27 diamonds (ring yield 2; water-based
crystallizing, then lava for advanced).

**Dial/travel smoke:** click the 6 symbols + Point of Origin `0` on the DHD (screen
auto-closes after the 7th click), reopen, press the centre dial button. Known galactic
addresses (`SJ-FINAL-VERIFY` §3.2, requires `randomize_addresses=false` default):
Overworld `27,25,4,35,10,28,0`; Nether `27,23,4,34,12,28,0`; End `13,24,2,19,3,30,0`.
Walk through the open wormhole (creative return works under default
`CREATIVE_ONLY` two-way wormholes). Server-side equivalents: `/doomgate stargateNetwork
address|extragalacticAddress|getAllStargates|dial|disconnect|version|settings get` —
note correct gene syntax is `/doomgate gene <target> add <type>` (review correction).

**EMI check:** open EMI, search a crystal (e.g. transfer crystal) — recipe shows under
Crystallizer with `minecraft:water` input; advanced crystals under Advanced Crystallizer
with lava. Liquidizing tabs stripped post-P2b (PENDING-15 filled); a liquidizing tab means a stale jar.

## 8. Maintenance warnings

- **No automatic upstream merges.** SJ updates will not cherry-pick cleanly onto the fork:
  modid/package rename + strip + rebalance diverge every touched file, and binary NBT
  palettes do not text-merge. Rebase = re-run rename/strip scripts + full §6 verification.
- **EMI plugin tracks SJ recipe types.** Any upstream change to crystallizing recipe
  fields/types, workstations, or textures breaks `compat/emi` silently (compileOnly —
  server boot never exercises it); retest with EMI present after any recipe change.
- **Naquadah-free drift.** Gate recipes now depend on pack ids (Create brass/PRQ,
  Aether ambrosium/zanite, Galosphere palladium, BetterEnd thallasium for optional irises)
  and empty `#c:` tags were remapped by hand — pack updates that rename/remove those ids
  or refill `#c:ingots/bronze|steel` silently break or duplicate recipes. Re-run the
  id-resolution grep (§6 Final row) on every pack update.
- Sable-style hotpatching of placed gates is **N/A here** (SJ-style multiblock gates, not
  Sable assemblies); removing the fork jar with gates placed destroys their block/entity
  data — remove placed gates first, keep the jar, or restore from backup.

## Appendix — doc-vs-doc contradictions / superseded claims (resolved or flagged)

1. Kept-recipe substitution count: `SJ-STRIP-MAP` 45 vs `SJ-STRIP-REVIEW` **58** (45 − 2 liquidizing + 15 fluid-only) — use 58 for recipe planning; verified at `bd656b8` (`SJ-STRIP-REVIEW2` §1): **data recipe JSONs 455 D / 57 M** (568 parent → **113 kept**: 57 modified + 56 untouched; **72 gate + 41 unrelated** split); Java recipe classes counted separately (`LiquidizingRecipe.java` D, `CrystallizingRecipe.java` M; EMI/JEI liquidizing category classes D) — apparent "58 modified" is 57 JSON + `CrystallizingRecipe.java`. Jar 113 recipes. Ring ABA/BQB/ABA count2 iron/brass/PRQ; chevron brass+materialization; base brass+3 crystals; classic_dhd stone_button×3+zanite×4+comm+redstone; crystal_base ambrosium+diamond; crystallizing water100/lava100. Iris INPUT ids substituted, result ids kept items (REVIEW2 exemption). Fluid flip DONE: CrystallizingRecipe bd656b8 LIQUID_NAQUADAH→Fluids.WATER (basic), HEAVY→Fluids.LAVA (advanced) 100mB; shipped transfer_crystal water100 + advanced_transfer lava100.
2. Power ownership: `SJ-BALANCE` deletes all power tech and calls the DHD "the gate power
   source" without the FE flip; `SJ-STRIP-REVIEW` §4.3 FAILs this cross-doc gap — the
   P2b FE flip (DONE option (a): default false→true; fresh `doomgate-common.toml:4` disable_energy_requirements=true (+CREATIVE_ONLY two-way, generate_random_solar_systems=true); in-game past-kawoosh = USER-MANUAL) is the resolution, not either doc alone.
3. `SJ-STRIP-MAP` mechanism "`generate_random_solar_systems=true` auto-creates regions"
   REFUTED in `SJ-STRIP-REVIEW` §1.2 (default path is unconditional); keep-`true` harmless.
4. `SJ-FORK-NOTES` "copy upstream `LICENSE.txt` verbatim" superseded by
   `SJ-FORK-REVIEW` §1 → canonical legal code shipped (`5429aa1`/`78718fb`).
5. `SJ-RENAME-REVIEW` §8 stale fork README (Phase-1 modid text) vs `76a08b7`; NOTICE strip
   tense at `78718fb` vs same-commit README (`SJ-LICENSE-REVIEW2` §3) — resolved post-P2b (d68b363).
6. Command syntax: map/plan `gene add <type> <target>` reversed; correct order in
   `SJ-FINAL-VERIFY-REVIEW` §1 (also `/sgjourney …` in map predates the rename).
7. `SJ-BALANCE` pair arithmetic 2,104 items vs review-corrected 2,092 (0.57% overcount,
   `SJ-BALANCE-REVIEW` §1) — proposed 465/27 diamonds unaffected (exact PASS).
8. EMI worktree compile state: `SJ-EMI-REVIEW` §5 snapshot "does not compile" superseded
   by `SJ-EMI-CLEANUP-REVIEW` "fully applied" (later snapshot, same worktree) — final
   state is DONE: ProtectedBlock import deleted in bd656b8; SJ-FINAL clean build SUCCESS 36s from the committed tree (not either snapshot); post-c395e1b tree validated by boot3 compile + RCON command smoke (version/settings/address×3/extragalacticAddress/getAllStargates/debugInfo subset; dial/disconnect/forceStellarUpdate not exercised), jar rebuilt clean at HEAD `3084a02` (SHA-256 `ede41ee6a26350a462246bdc06a4c06e27ef6b6b0886243dfee8b99a55321fe9` — SUPERSEDED (0.6.57-doomgate1 jar) by 1.0.0 jar d334ae20… at e64dfd2; historical record).
