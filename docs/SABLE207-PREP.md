# SABLE207-PREP — remedy prep: Sable 2.0.7 + Sodium ≥0.8.14-beta.3

Date: 2026-12-26. Agent: `NEST-PREP` (DeepSeek Flash). **Read-only prep**
(downloads/artifacts in `/tmp/opencode/s207` only; no repo edits except this
doc). Stack facts from `docs/NESTED-UPSTREAM.md`,
`docs/SABLE-NESTED-RENDER.md`, and
`stargate-lab/aeroscapes-server/{OPS-RUNBOOK.md,CLIENTFIX-REVIEW-D.md}`.

## 0. Verdicts (copy-out)

| Question | Result |
|---|---|
| 2.0.7 `PlayerMixin.class` identical to 2.0.6? | **YES — byte-identical to pristine 2.0.6** (`sha256 2e1f2a81…` both; 2,135 B). Patched 2.0.6 is `764642dc…` (2,156 B). Priority is **absent** (default 1000) in 2.0.7 → **re-apply 1500 patch**; same ASM tool works unchanged. |
| Veil embedded | 2.0.6 = **4.3.2** (`veil-neoforge-1.21.1-4.3.2.jar`, 3,359,227 B) → 2.0.7 = **4.6.0** (`veil-neoforge-1.21.1-4.6.0.jar`, 3,408,731 B, `sha256 c0a3ee1ac776a8fa…`). Companion 1.6.0 unchanged; Rapier 2.0.6 → 2.0.7. |
| Sodium bound in 2.0.7 `mods.toml` | `modId = "sodium"`, `type = "incompatible"`, `versionRange = "(,0.8.14-beta.3+mc1.21.1)"`, reason `"Sable supports Sodium 0.8.14-beta.3+mc1.21.1 and above"`. (2.0.6 was `(,0.8.12-alpha.2+mc1.21.1)`.) |
| Recommended Sodium + Iris pair | **Sodium `0.8.15+mc1.21.1`** (version `npJ9iftz`, `sha512 6908e261…`, 1,298,426 B) + **Iris `1.8.14-beta.1+mc1.21.1` unchanged** (version `KduFYu4t`, `sha512 33fddb43…`, 2,540,723 B). `0.8.14-beta.3` is also valid; 0.8.15 has byte-identical runtime classes, only `neoforge.mods.toml` version + Veil bound fixed. |
| Bridge targets exist in 2.0.7? | **YES** — `VanillaSubLevelBlockEntityRenderer`, `SubLevelTrackingSystem`, `TrackedEntityMixin` all present and byte-identical 2.0.6→2.0.7; bridge plugin/adjuster unchanged. No bridge change needed. |
| Sable 2.0.7 patched jar (verified candidate) | `/tmp/opencode/s207/sable-neoforge-1.21.1-2.0.7-patched.jar`, 13,035,749 B, `sha256 3b06595fe17b96af4c631712f04c6d3d32371499e79aa922cae6ee46e9b27090`, `sha512 51c33a0e86880af74ee645e9299dbfb8d9d81d531a0a65a082c9387a824bdbdcddacc9df5c1cd0ee2fbabe7260d5d9aaf788ec42258c990afa61159b5ea81d50`. Exactly 1 entry differs vs pristine 2.0.7. |

## 1. Sable 2.0.7 jar — pristine facts + structural diff vs 2.0.6

Modrinth API (`project sable` = `T9PomCSv`, version id **`vmXpTRHT`**,
version_number `2.0.7+mc1.21.1`, published 2026-12-20, release):

- file `sable-neoforge-1.21.1-2.0.7.jar`, size **13,035,732 B**
- `sha512 = 3256611d44bb29e496e529adbaa00e9c7afea63b8f78241ee75bc8109d84526e32d92f040affa5491b8d4e5165d3c307474256607fe10545eb7ee130dd31f3eb`
- `sha1 = 862dac46490b223a6fa1b3034a4689161a02a44c`
- `sha256 = ab8727c58c190263d93c7b2b1f0e2fb0a541a1905ad3b3e999a5c254ee2b7716`
- downloaded copy verified against API sha512: `/tmp/opencode/s207/sable-2.0.7.jar` (= `/tmp/opencode/servercompat/sable-neoforge-1.21.1-2.0.7.jar`).

Comparison against **pristine** `sable-neoforge-1.21.1-2.0.6.jar`
(`sha512 76d293ce751a01cb…`; repo `mods/` copy is CLIENTFIX-D patched
`da83156e20ab5aa7…`):

- Entry-by-entry zip comparison (excluding the 2 directory entries): 2.0.6 has
  1,269 files, 2.0.7 has 1,272 files. 2.0.7 removes 2 jarjar files
  (`rapier 2.0.6`, `veil 4.3.2`), renames them to `rapier 2.0.7` / `veil 4.6.0`,
  and adds 3 new classes:
  `dev/ryanhcode/sable/api/math/OrientedBoundingBox3d$SweepResult.class`,
  `dev/ryanhcode/sable/neoforge/mixin/compatibility/create/sticker/StickerPeripheralMixin.class`,
  `dev/ryanhcode/sable/sublevel/entity_collision/SubLevelCollisionConstants.class`.
  Of 1,267 shared file entries, 34 changed. Rendering-relevant changed classes include
  `BucketRenderBuffer*`, `FancySubLevelRenderData` (#1707), `ClientLevelPlot`,
  `ServerLevelPlot`, `ClientChunkCacheMixin`, entity collision classes,
  Create sticker compat, Jade `RayTracingMixin`, particle classes.
- **`dev/ryanhcode/sable/mixin/player_standup/PlayerMixin.class` is NOT in the
  changed list**: `sha256 2e1f2a8146731428b10b5b5f44dd9c2ec3bf74401244aa01ba0caa966d2893ac`
  in both pristine 2.0.6 and 2.0.7 (2,135 B; `javap -v` shows `@Mixin(value=[Player])`
  with **no priority**, i.e. default 1000). Patched 2.0.6 class is
  `sha256 764642dcadd240ee379cf0ff28f0dc7d39b5f6ea624a169978807828da94d273`
  (2,156 B). Thus the CLIENTFIX-D patch is applicable to 2.0.7 **with no
  adjustment**.
- Mixin plugin `dev/ryanhcode/sable/plugin/SableMixinPlugin.class`:
  byte-identical in 2.0.6 pristine and 2.0.7 (`sha256 a370316a121061cc85e70d35c31eb3eeb211e0906c1934bac1970be6aaef41e7`).
- Mixin configs:
  - `sable.mixins.json`: **byte-identical** 2.0.6/2.0.7 (`sha256 4e610a8221f70f86…`;
    85 `client` + 143 common `mixins`; `player_standup.PlayerMixin` is still
    in its `client` list).
  - `sable-neoforge.mixins.json`: only diff is **+1 common mixin**
    `compatibility.create.sticker.StickerPeripheralMixin` in `mixins`
    (103→104 common entries); `client` list unchanged (56 entries); plugin
    unchanged. No other key differs.
- `META-INF/jarjar`: `metadata.json` paths/versions update to
  `veil-neoforge-1.21.1-4.6.0.jar` (range `[4.6.0,)`),
  `sable_rapier` 2.0.7 (range `[2.0.7,)`), Companion 1.6.0 unchanged
  (`sable-companion-common-1.21.1-1.6.0.jar`, same bytes).
- `META-INF/neoforge.mods.toml` full diff vs 2.0.6 is only version + sodium
  bound:
  ```toml
  version = "2.0.7"

  [[dependencies.sable]]
  modId = "sodium"
  type = "incompatible"
  versionRange = "(,0.8.14-beta.3+mc1.21.1)"
  reason = "Sable supports Sodium 0.8.14-beta.3+mc1.21.1 and above"
  ```
  Unchanged entries: neoforge required `[21.1.228,)`; minecraft required
  `[1.21.1]`; flywheel optional `[1.0.6,)` client; create optional
  `[6.0.10,6.1.0)` client; sablecompanion incompatible `(1.6.0,)` reason
  `"Sable is out of date"`; scalablelux incompatible (no range/reason);
  no other mod deps. No external Veil jar exists in pack; Sable ships Veil
  4.6.0 jarjar.

## 2. Sodium candidate + Iris pairing

Modrinth API (`project sodium` = `AANobbMI`, 1.21.1 neoforge, client_only):

| Version | ID | File | Size | sha512 | mods.toml relevant bounds |
|---|---|---|---|---|---|
| **0.8.15** (latest release, 2026-12-08) | `npJ9iftz` | `sodium-neoforge-0.8.15+mc1.21.1.jar` | 1,298,426 | `6908e26136de93527135ac8985e2db6908a44f4d6177caae384a435a9cc1ca5f8f9bea8caa074ccee683284c5ee3512d30129011ae990eebacdab7a5ef8715a4` (`sha256 2cb5842101f43d21ebeaa03dc0cf3cd5c88e3893306d00431f276ddfa599bb9a`) | neoforge `[21.1.262,)`; mc `1.21.1`; iris incompatible `(,1.8.13)`; veil incompatible `(,4.5.3)`; embeddium `[0.0.1,)`; iceberg `(,1.3.3)`; simplebedrockmodel `(,2.6.4)` |
| 0.8.14-beta.3 (beta, 2026-11-28) | `sDssEy9Z` | `sodium-neoforge-0.8.14-beta.3+mc1.21.1.jar` | 1,298,413 | `02c707755715d3fe76523c08c63efcc04a1724517811235d4cbfb4cf6f1f5fc75b101415b0a98febc9d5ea3c0c31387cd9fc46fb1f6d641b5ab6d958187f1f14` (`sha256 55c311153a0a5e4053c1ad5e8b108603a1aa2e7f32b20ddc04b82b9e780bda79`) | neoforge `[21.1.262,)`; mc `1.21.1`; iris incompatible `(,1.8.13)`; veil incompatible `(,4.3.3)`; same others |

- `0.8.15` inner mod jar (`net.caffeinemc.sodium-neoforge-0.8.15+mc1.21.1-mod.jar`,
  1023 entries) has **byte-identical classes/assets** to 0.8.14-beta.3; the
  **only** changed entry 0.8.14-beta.3→0.8.15 is `META-INF/neoforge.mods.toml`
  (version + Veil bound `<4.5.3`, per changelog "hotfix for fixing version
  constraints"). 0.8.13→0.8.14-beta.3 changed 43 classes + 7 added pitcher-crop
  model JSONs; 0 classes added/removed.
- Server NeoForge is **21.1.268** (`boot-final2.log` line 1), satisfying
  Sodium's `[21.1.262,)` and Sable's `[21.1.228,)`. Sable 2.0.7's sodium
  bound `(,0.8.14-beta.3+mc1.21.1)` is satisfied by **0.8.15+mc1.21.1**
  (and by 0.8.14-beta.3).
- **Recommend Sodium 0.8.15** (latest release, identical runtime to
  0.8.14-beta.3, Veil bound 4.5.3 allows Sable 2.0.7's embedded Veil 4.6.0).
  0.8.14-beta.3 is the exact-minimum fallback and is also compatible.
- Modrinth API `dependencies` for both Sodium files = **`[]`** (no API
  dependency range recorded).
- **Iris**: latest 1.21.1-neoforge file is **`1.8.14-beta.1+mc1.21.1`**
  (version id `KduFYu4t`, published 2026-06-13, release; `sha512 33fddb430e16222902eac75b8b3d57c381b0f3cc729f3b56c4628df12ca108f23a0b11e2feb167923d6d14d1fc7e8ee1a977ec421b19d1951bdca74c4092b9c5`;
  size 2,540,723 B; `sha256 60d5f8bf52f25e9986440f4a4270a6bd986d9cff994510e1108ac1547063b314`).
  No newer 1.21.1 Iris version exists in the Modrinth listing.
  - Modrinth API: Iris `1.8.14-beta.1` dependency entry is
    `{ "version_id": "uMOpc5uV", "project_id": "AANobbMI", "dependency_type": "required" }`
    — an **exact version-id pin** to Sodium `0.8.13` (not a range).
  - Iris jar `META-INF/neoforge.mods.toml` has **no Sodium dependency entry
    at all** (only embeddium incompatible `[0.0.1,)`, modproperties
    `sodium:options` / `sodium:config_api_user`, `provides`/mixins); NeoForge
    therefore does not enforce the Modrinth pin at runtime.
  - Both sides quote: Sodium 0.8.15 declares `modId="iris"`, `type="incompatible"`,
    `versionRange="(,1.8.13)"`, reason "This version of Iris is incompatible
    with this version of Sodium. Please update Iris." → **Iris 1.8.14-beta.1
    is above 1.8.13 and allowed**.
  - Static compatibility check: all **14** Sodium classes targeted by Iris
    `mixins.iris.compat.sodium.json` (BlockRenderer, DefaultFluidRenderer,
    RenderRegion/RenderRegion$DeviceResources, RenderSectionManager,
    ChunkVertexEncoder$Vertex, VideoSettingsScreen, SodiumConfigBuilder,
    SodiumWorldRenderer, DefaultChunkRenderer, ShaderChunkRenderer,
    RenderRegionManager, ChunkBuilderMeshingTask, AbstractBlockRenderContext)
    have **identical `javap -p -s` API** across Sodium 0.8.13, 0.8.14-beta.3
    and 0.8.15; all target classes exist in all three; Iris's plugin has no
    version gate. **Keep Iris 1.8.14-beta.1; no Iris bump needed.**
    Caveat: static only (no client boot in this prep); the Modrinth exact pin
    to 0.8.13 is metadata-stale. Client manual launch is the runtime proof.

## 3. Hotpatch reapply — exact CLIENTFIX-D tooling and proof

CLIENTFIX-D patch method was **not** a script in the repo; it is preserved in
`/tmp/opencode/aero-inspect/PatchPlayerMixinPriority.java` (uses ASM tree
API; adds `priority=1500` to the class-level invisible `@Mixin` annotation;
verified byte-identical results below). Reproduce exactly:

```sh
# 1) extract pristine class from the pristine 2.0.7 jar
python3 - <<'PY'
import zipfile
cls='dev/ryanhcode/sable/mixin/player_standup/PlayerMixin.class'
z=zipfile.ZipFile('/tmp/opencode/s207/sable-2.0.7.jar')
open('/tmp/opencode/s207/PlayerMixin-27.class','wb').write(z.read(cls))
PY

# 2) compile/run the CLIENTFIX-D ASM tool (ASM 9.10.1 from aero-boot libs)
ASM=/tmp/opencode/aero-boot/libraries/org/ow2/asm/asm/9.10.1/asm-9.10.1.jar:/tmp/opencode/aero-boot/libraries/org/ow2/asm/asm-tree/9.10.1/asm-tree-9.10.1.jar
javac -cp "$ASM" -d /tmp/opencode/s207/classes /tmp/opencode/aero-inspect/PatchPlayerMixinPriority.java
java -cp "$ASM:/tmp/opencode/s207/classes" PatchPlayerMixinPriority \
  /tmp/opencode/s207/PlayerMixin-27.class /tmp/opencode/s207/PlayerMixin-27-patched.class 1500
# expect output size=2156, sha256 764642dcadd240ee379cf0ff28f0dc7d39b5f6ea624a169978807828da94d273
# (identical to 2.0.6 patched class in /tmp/opencode/aero-inspect/PlayerMixin-patched.class)

# 3) repack preserving entry order/ZipInfo, replacing only that one entry
python3 - <<'PY'
import zipfile
cls='dev/ryanhcode/sable/mixin/player_standup/PlayerMixin.class'
mut=open('/tmp/opencode/s207/PlayerMixin-27-patched.class','rb').read()
with zipfile.ZipFile('/tmp/opencode/s207/sable-2.0.7.jar') as zin, \
     zipfile.ZipFile('/tmp/opencode/s207/sable-neoforge-1.21.1-2.0.7-patched.jar','w') as zout:
    for info in zin.infolist():
        data = mut if info.filename == cls else zin.read(info.filename)
        zout.writestr(info, data)
PY
```

The same recipe against pristine 2.0.6 reproduces the repo's CLIENTFIX-D jar
**byte-identically** (`sha512 da83156e20ab5aa70c9695a5aeaf57863bf41192cd32be2b3ec97e35ea286e2bdf0592143810015fe7fb053c78bc9a8f6e567ae6e438b72d496fd06f1c750d64`),
and for pristine 2.0.7 yields the verified candidate above.

Verify patch + scope after repack:

```sh
javap -v -p -cp mods/sable-neoforge-1.21.1-2.0.7.jar \
  dev.ryanhcode.sable.mixin.player_standup.PlayerMixin \
  | grep -A3 'org.spongepowered.asm.mixin.Mixin('
# expect value=[class ... Player;] then priority=1500 (default 1000 absent = crash vs IP MixinPlayer_Collision)

python3 - <<'PY'  # expect exactly ['.../player_standup/PlayerMixin.class']
import zipfile
a=zipfile.ZipFile('mods/sable-neoforge-1.21.1-2.0.7.jar')
# compare against pristine 2.0.7 download:
b=zipfile.ZipFile('/tmp/opencode/s207/sable-2.0.7.jar')
print([i.filename for i in a.infolist()] == [i.filename for i in b.infolist()])
print([n for n in b.namelist() if not n.endswith('/') and a.read(n) != b.read(n)])
PY
# expect: True / ['dev/ryanhcode/sable/mixin/player_standup/PlayerMixin.class']
# patched jar sha512: 51c33a0e86880af74ee645e9299dbfb8d9d81d531a0a65a082c9387a824bdbdcddacc9df5c1cd0ee2fbabe7260d5d9aaf788ec42258c990afa61159b5ea81d50
```

If a future jar's `PlayerMixin` differed, the tool fails loudly if a
`priority` already exists or annotations are missing; here class bytes are
identical so **no adjustment needed**.

## 4. Bridge compat (`immersive_portal_sable_bridge-0.1.jar`)

`immersive_portal_sable_bridge.mixins.json` (client 3 + common 9, plugin
`BridgeMixinConfigPlugin`, MixinSquared adjuster): Sable-relevant mixin
classes + their actual `@Mixin` targets checked against 2.0.7 jar entries:

- `sable.MixinVanillaSubLevelBlockEntityRenderer` →
  `dev/ryanhcode/sable/mixinhelpers/sublevel_render/vanilla/VanillaSubLevelBlockEntityRenderer`
  — **exists in 2.0.7**, byte-identical 2.0.6/2.0.7 (`sha256 9b44138886ded5d0…`).
- `sable.SublevelTrackingSystemMixin` →
  `dev/ryanhcode/sable/sublevel/system/SubLevelTrackingSystem` — **exists**,
  byte-identical (`sha256 4ed27dd85dcfddb4…`); methods targeted
  `shouldLoad(Player,Vector3dc)Z` and `collectPlayers(Vector3d,Collection)`
  still present with same descriptors; `@WrapOperation` targets
  `ServerLevel.players()` / `getPlayerByUUID` vanilla.
- `dev/ryanhcode/sable/mixin/entity/entity_tracking/TrackedEntityMixin`
  (string referenced by `ImmersivePortalsSableBridgeMixinAdjuster` alongside
  IP `qouteall/imm_ptl/core/mixin/common/collision/MixinEntity`) — **exists**,
  byte-identical 2.0.6/2.0.7 (`sha256 e0af82acfdef5e21…`).
- Remaining bridge mixins target vanilla/IP (`ServerPlayer`, `LevelRenderer`,
  `qouteall.*`, `Entity`, `ChunkMap$TrackedEntity`), not Sable.
- Spot-check of `sable_interaction_fix-1.0.0` too (relevant to nest
  ticking): its Sable targets `dev/ryanhcode/sable/sublevel/plot/PlotChunkHolder`
  and `dev/ryanhcode/sable/network/client/ClientSubLevelPunchHelper` both
  exist in 2.0.7 (unchanged in diff list). No bridge/fix-mod edits needed.

## 5. Execution checklist (for remedy builder)

### 5.1 Exact downloads + hashes

Modrinth URLs (verify sha512 after download):

- Sable pristine 2.0.7:
  `https://cdn.modrinth.com/data/T9PomCSv/versions/vmXpTRHT/sable-neoforge-1.21.1-2.0.7.jar`
  — 13,035,732 B — sha512 `3256611d44bb29e496e529adbaa00e9c7afea63b8f78241ee75bc8109d84526e32d92f040affa5491b8d4e5165d3c307474256607fe10545eb7ee130dd31f3eb`.
- Sodium 0.8.15:
  `https://cdn.modrinth.com/data/AANobbMI/versions/npJ9iftz/sodium-neoforge-0.8.15%2Bmc1.21.1.jar`
  — 1,298,426 B — sha512 `6908e26136de93527135ac8985e2db6908a44f4d6177caae384a435a9cc1ca5f8f9bea8caa074ccee683284c5ee3512d30129011ae990eebacdab7a5ef8715a4`.
- Sodium 0.8.14-beta.3 (fallback/min only, if needed):
  `https://cdn.modrinth.com/data/AANobbMI/versions/sDssEy9Z/sodium-neoforge-0.8.14-beta.3%2Bmc1.21.1.jar`
  — 1,298,413 B — sha512 `02c707755715d3fe76523c08c63efcc04a1724517811235d4cbfb4cf6f1f5fc75b101415b0a98febc9d5ea3c0c31387cd9fc46fb1f6d641b5ab6d958187f1f14`.
- Iris already in pack (`client/mods/iris-neoforge-1.8.14-beta.1+mc1.21.1.jar`,
  sha512 `33fddb43…`, 2,540,723 B) — do not replace.
- Prep artifacts already in `/tmp/opencode/s207/`:
  `sable-2.0.7.jar` (pristine, hash-verified), `PlayerMixin-27-patched.class`,
  `sable-neoforge-1.21.1-2.0.7-patched.jar` (candidate), `sodium-0.8.15.jar`,
  `sodium.jar` (0.8.14-beta.3). Recreate deterministically via §3 if absent.

### 5.2 Hash backups for rollback (do first)

Save current pre-remedy jars outside repo (e.g. `/tmp/opencode/remedy-backup/`):

- `mods/sable-neoforge-1.21.1-2.0.6.jar` (CLIENTFIX-D patched):
  12,986,152 B, `sha256 ba6798eee38c95e989dd94b6a869d11bf13ffa9e0dfbc34cff5edab2e8379553`,
  `sha512 da83156e20ab5aa70c9695a5aeaf57863bf41192cd32be2b3ec97e35ea286e2bdf0592143810015fe7fb053c78bc9a8f6e567ae6e438b72d496fd06f1c750d64`.
- `client/mods/sodium-neoforge-0.8.13+mc1.21.1.jar`:
  1,292,934 B, `sha256 575d187b15328d7bddd8a9b1bee64333c22c14735f5780ec49eac0cd5503c08d`,
  `sha512 4f537696af95411e9daf15795fb5fcbc49913d488a96fa912fa8f1d7db408710995e8a1461190f3cd0f8217bf9e35e9539176592428ed587ca2d7aa84450a390`.
- `client/mods/iris-neoforge-1.8.14-beta.1+mc1.21.1.jar` (unchanged; keep full
  copy too): sha512 `33fddb43…`, `sha256 60d5f8bf…`.
- Pristine 2.0.6 reference: sha512 `76d293ce…`, 12,986,135 B (for diff).

### 5.3 File placements (repo `stargate-lab/aeroscapes-server`, all `.jar` LFS)

1. Build patched 2.0.7 per §3 (verify `priority=1500` + 1-entry diff).
2. Server: remove `mods/sable-neoforge-1.21.1-2.0.6.jar`; add
   `mods/sable-neoforge-1.21.1-2.0.7.jar` (patched candidate
   `sha256 3b06595f…`, 13,035,749 B). Keep `mods/immersive_portal_sable_bridge-0.1.jar`,
   `mods/sable_interaction_fix-1.0.0.jar`, and no separate Veil. `mods/` stays
   159 jars; filename changes 2.0.6→2.0.7.
3. Client: remove `client/mods/sodium-neoforge-0.8.13+mc1.21.1.jar`; add
   `client/mods/sodium-neoforge-0.8.15+mc1.21.1.jar`
   (`sha256 2cb58421…`, 1,298,426 B). Keep
   `client/mods/iris-neoforge-1.8.14-beta.1+mc1.21.1.jar` unchanged. No
   separate Veil. `client/mods/` stays 26 jars.
4. Do **not** put Sodium/Iris in server `mods/` (client-only). Sable stays in
   server `mods/` (BOTH, synced by AutoModpack `/mods/*.jar`).
5. Live deploy note (only if builder is also deploying): update AutoModpack
   host-pack copy on `itso` (replace sable/sodium, delete stale 2.0.6/0.8.13
   from host pack, regenerate `automodpack-content.json`); clients may need
   manual deletion of stale `sable-neoforge-1.21.1-2.0.6.jar` /
   `sodium-neoforge-0.8.13+mc1.21.1.jar` in Prism instance mods if sync leaves
   them. Sable 2.0.7 + Sodium 0.8.13 is refused by FML (`incompatible
   (,0.8.14-beta.3+mc1.21.1)`), so never mix those.
6. Known repo maintenance caveat: `tools/check_mod_compat.py` self-test
   `clone_jar_records_with_old_sable()` hard-asserts a top-level Sable
   **2.0.6** jar exists (`AssertionError "could not locate top-level sable
   2.0.6 jar to simulate 2.0.7"` after swap), and `CLIENTFIX-AUDIT.*` /
   OPS-RUNBOOK §3 bound prose / README counts reference 2.0.6+0.8.13. Either
   update those in the remedy commit or leave explicit stale notes; the
   swap itself does not need the audit tool to boot.

### 5.4 Server boot verify (`/tmp/opencode/aero-boot`)

Baseline is `/tmp/opencode/aero-boot/boot-final2.log`: `Done (13.824s)`,
**7 `/ERROR]`**, 761 `/WARN]`, 0 FATAL, patched 2.0.6. The 7 baseline errors:
2× `Mods Optimizer` unreadable/parse `sable_interaction_fix-1.0.0.jar`
(manifest line 3), 3× `RuntimeDistCleaner` client classes on DEDICATED_SERVER
(`RenderSystem`, `Options`, `LevelRenderer`), 1× `TagLoader` aeroscapes
`modifiers/presets/lush` (lush tag), 1× Netty Epoll `e4mc` error.

```sh
# in /tmp/opencode/aero-boot copy: replace mods/sable 2.0.6 with patched 2.0.7,
# mirror any repo config changes (none expected for this swap)
rm -f /tmp/opencode/aero-boot/mods/sable-neoforge-1.21.1-2.0.6.jar
cp /path/to/sable-neoforge-1.21.1-2.0.7-patched.jar /tmp/opencode/aero-boot/mods/
cd /tmp/opencode/aero-boot && mkdir -p logs
(sleep 150; echo stop) | timeout 600 ./run.sh nogui > boot-sable207.log 2>&1; echo exit:$?
```

Check: `grep -F 'Done (' boot-sable207.log` present; `grep -c '/ERROR]'`
== 7 (or diff normalized error signatures vs `boot-final2.log`/`boot-final-error-sigs.txt`
→ 0 new); `grep -iE 'Failed to load|InvalidInjection|Mixin apply for mod .* failed|Mod .sable. is incompatible|FATAL'`
0 hits; `grep -i 'Found mod file "sable-neoforge-1.21.1-2.0.7.jar"'` present
and Sable version 2.0.7 in mod list; `grep -i 'sable' boot-sable207.log`
has no unresolved dep / incompatibility. (Server does not load client-only
Sodium/Iris; client-side bounds are verified by declarations + manual run.)

### 5.5 Client manual verify (acceptance)

1. Prism instance `mods/`: confirm `sable-neoforge-1.21.1-2.0.7.jar`,
   `sodium-neoforge-0.8.15+mc1.21.1.jar`,
   `iris-neoforge-1.8.14-beta.1+mc1.21.1.jar`; remove stale
   `sable-neoforge-1.21.1-2.0.6.jar` / `sodium-neoforge-0.8.13+mc1.21.1.jar`
   manually if present (do not rely on AutoModpack delete).
2. Launch normally. In `logs/latest.log` expect:
   - `Sable` version 2.0.7, `Sodium` `0.8.15+mc1.21.1`, `Iris` `1.8.14-beta.1`;
     no `sable`+`sodium` incompatibility line, no `InvalidInjectionException`,
     no `Mixin apply for mod sable failed`, no duplicate mod IDs, 0 FATAL.
   - `grep -iE 'FATAL|InvalidInjection|Mixin apply for mod .* failed|Mod .sable. is incompatible with .sodium.' latest.log` → 0 hits.
   - `grep -iE 'sable.*2\.0\.7|sodium.*0\.8\.15|sable.*sodium.*incompatible' latest.log` → confirms loaded versions.
3. Manual visual check: join test world/ship with nested contraption on a
   Sable sub-level (bearing/piston/shafts/drill/moving parts), rotate/move
   parent ship + nested contraption; confirm nested parts rotate with ship and
   animate; also test single sub-level vs two sub-levels (Sim #1452 / #1707
   class). Per NEST-B, 2.0.7's only claimed render change is #1707
   (Fancy renderer quad-buffer leaks + section lookup); **not guaranteed** to
   fix nested rotation; if symptom persists, isolate Flywheel backend
   (`/flywheel backend flywheel:off|indirect|instanced`) and Sodium
   "Animate Only Visible Textures" off per SABLE-NESTED-RENDER R4.

### 5.6 Rollback

- Copy backups from §5.2 back: restore
  `mods/sable-neoforge-1.21.1-2.0.6.jar` (patched, sha512 `da83156e…`),
  `client/mods/sodium-neoforge-0.8.13+mc1.21.1.jar` (sha512 `4f537696…`),
  Iris unchanged; remove the 2.0.7/sodium 0.8.15 files. Verify hashes with
  `sha512sum`. Equivalent: `git checkout <pre-remedy-commit> -- mods/sable-neoforge-1.21.1-2.0.6.jar client/mods/sodium-neoforge-0.8.13+mc1.21.1.jar`
  (repo uses LFS; restore pointer + pull/checkout). Revert AutoModpack
  host-pack copies/regenerate content on `itso` if deployed; restart server
  and confirm `Done` + same 7 baseline errors; client sync/launch back on
  2.0.6+0.8.13.

## Limits / untested

- Prep is static + jar/tool verification only; **no post-swap server boot**
  and **no client launch** were run in this task. Server boot is in the
  remedy checklist; client manual launch remains the final acceptance step.
- Bridge/Iris/fix-mod compatibility is class/method/API existence + identical
  bytecode where stated; runtime mixin application not executed here.
- Sable 2.0.7 changelog (#1707 + collision/storage/sticker fixes) is not
  confirmed to fix nested contraption rotation; remedy is a valid supported
  pairing test, not a guaranteed fix.
