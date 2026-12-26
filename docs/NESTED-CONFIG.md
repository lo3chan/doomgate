# Nested contraption rendering — config/toggle inventory (NEST-C2)

Read-only follow-up to `NESTED-LOCAL.md` (NEST-C) and `SABLE-NESTED-RENDER.md`
(NEST-A R1/R2/R3) / `NESTED-UPSTREAM.md` (NEST-B). All paths below are under
`/workspace/smoke/stargate-lab/aeroscapes-server`. Evidence: pack config files
as checked in, plus `javap -c` disassembly of the exact pack jars
(`create-1.21.1-6.0.10.jar` -> nested `flywheel-neoforge-1.21.1-1.0.6.jar`,
`sable-neoforge-1.21.1-2.0.6.jar` -> nested `veil-neoforge-1.21.1-4.3.2.jar`,
`client/mods/entityculling-neoforge-1.11.3-mc1.21.1.jar`). No client runtime
was available; runtime-selected values are called out as such.

## 1. Flywheel (Create's client renderer backend)

Files: `config/create-client.toml` has **no** Flywheel/backend/enable keys
(only Create client UI/sound/render-error flags; `explainRenderErrors=false`).
The real config is **`config/flywheel-client.toml`** (Flywheel 1.0.6 is nested
in `mods/create-1.21.1-6.0.10.jar` via `META-INF/jarjar/metadata.json`,
`dev.engine-room.flywheel:flywheel-neoforge-1.21.1` 1.0.6):

| Key (exact) | Current value | Notes / valid values (decompiled) |
|---|---|---|
| `backend` | `"DEFAULT"` | line 2. `NeoForgeFlwConfig.parseBackend`: `"DEFAULT"` -> `BackendManager.defaultBackend()`; otherwise a **ResourceLocation** resolved in `Backend.REGISTRY`. Registered IDs: `flywheel:off`, `flywheel:instancing`, `flywheel:indirect` (`Backends`/`BackendManagerImpl`). Examples in `BackendArgument`: `flywheel:off`, `flywheel:instancing`. There is **no `enableFlywheel` boolean** in Flywheel 1.0.6. |
| `limitUpdates` | `true` | distance-based visual update limiter (`BandedPrimeLimiter` when true, `NonLimiter` when false); not a renderer on/off switch. |
| `workerThreads` | `-1` | range -1..32; -1 = auto, 0 = no parallelism (restart needed). |
| `flw_backends.lightSmoothness` | `"SMOOTH"` | enum FLAT/TRI_LINEAR/SMOOTH/SMOOTH_INNER_FACE_CORRECTED; shader lighting quality only. |

Config-file comment check: `flywheel-client.toml` line 1 only says
"Select the backend to use. Set to \"DEFAULT\" to let Flywheel decide." It does
**not** document disabling/fallback behaviour. The fallback was verified from
bytecode:

- `BackendManagerImpl.chooseBackend()`: if selected backend `isSupported()` use
  it; otherwise walk `backendsByPriority()` after it and pick the next
  supported, defaulting to `flywheel:off`. Priorities: `indirect` = 1000
  (1 on Intel driver), `instancing` = 500, `off` = 0. `off.isSupported()` is
  always true. Both `indirect` and `instancing` require
  `GlCompat.SUPPORTS_*`, programs loaded, **and
  `!ShadersModHelper.isShaderPackInUse()`**.
  **Runtime caveat:** if Iris is loaded and a shader pack is active
  (`IrisApi.isShaderPackInUse()` true), both real backends are unsupported, so
  `backend = "DEFAULT"` **effectively resolves to `flywheel:off`**. Host-pack
  `client/config/iris.properties` has `enableShaders=true` +
  `shaderPack=ARTShade V0.4B.zip` (zip present in `client/shaderpacks/`), so
  any client actually running that pack is already effectively off. (Server
  `config/iris.properties` instead names `ComplementaryReimagined_r5.7.1.zip`,
  which is not in the repo; another client/server config skew to note.)
- `VisualizationManagerImpl.supportsVisualization(level)` returns false when
  `BackendManager.isBackendOn()` is false (`backend == OFF_BACKEND`), and
  `VisualizationManagerImpl.get` then returns null.
- **Create 6.0.10 fallback** (`ContraptionEntityRenderer.render` bytecode):
  `ContraptionMatrices.setup` runs first; then
  `VisualizationManager.supportsVisualization(level)` is tested. If false, it
  iterates `RenderType.chunkBufferLayers()`, builds/reuses the legacy
  `SuperByteBuffer` (`ContraptionEntityRenderer.getBuffer`, a shaded
  `ShadedBlockSbbBuilder` cached in `SuperByteBufferCache`) and renders it via
  `ContraptionMatrices`; if true, Flywheel owns the structure and the renderer
  only handles block entities/actors.
- Consequence of `backend = "flywheel:off"`: no `ContraptionVisual`/
  `ContraptionVisualMixin`, no `VisualEmbedding`, no
  `FlywheelCompatNeoForge.RENDER_POSES`, no `VisualManagerImpl`/`VisualizationContext`.
  Nested contraptions render through the legacy non-instanced path, with ship
  pose coming from Sable's generic entity render path
  (`mixin.entity.entity_rendering.LevelRendererMixin`, which wraps the
  dispatcher call in `MatrixStack.rotateAround(renderPose.orientation, ...)`;
  `EntityRenderDispatcherMixin` skips only the extra eye rotation for
  `sable:retain_in_sub_level` types). So ship rotation is applied and the
  contraption's own local rotation comes from `applyLocalTransforms`; it
  **bypasses R2 (Flywheel `RENDER_POSES`/embedding state)** and R4 (Flywheel BE
  embeddings) structurally, at the cost of legacy non-instanced rendering
  (all Flywheel visuals for Create kinetic BEs/shafts/cogs/contraptions become
  legacy BER geometry, normally slower). It does **not** change R1 (client
  controller-BE sync/tick) or R3 (Sable's own ±2-block entity culling). Upstream
  reports: `/flywheel backend flywheel:off` fixed invisible shafts/animated
  parts in Simulated #256/#367/#702 (one #256 commenter says it only delayed
  the symptom); #751 root-caused Intel failure to Veil compute shader.
- File-location/sync: `flywheel-client.toml` is a **client** config. The copy
  inspected is in repo `config/` (which is the server tree). Host-pack
  `client/config/` has no `flywheel-client.toml`. AutoModpack server
  `syncedFiles` is only `/mods/*.jar`, `/config/iris.properties`, `/kubejs/**`,
  `/shaderpacks/**`, `/resourcepacks/**`, `/emotes/*`; `/config/**` is in
  `allowEditsInFiles` (client edits allowed/preserved), not synced. A toggle
  must be placed in client `config/flywheel-client.toml` (or the host pack
  `client/config/flywheel-client.toml` for AutoModpack-served clients), not
  just the server `config/` copy.

## 2. Sable configs and R1 (plot-BE / MechanicalBearing sync)

Files: `config/sable-client.toml`, `config/sable-common.toml`,
`config/sable-server.toml` (no `config/sable*.json`). Keys match
`SableClientConfig`, `SableConfig`, `SableServerConfig`; defaults in source
equal the checked-in values except where noted.

### `config/sable-client.toml` (client)
| Key | Value | Notes |
|---|---|---|
| `sub_level_dynamic_shading` | `true` | shading only. |
| `sub_level_water_occlusion` | `true` | water surface occlusion only. |
| `sub_level_skylight_shadows` | `false` | shadow toggle. |
| `sub_level_snapshot_interpolation_delay_ticks` | `1.5` | 0..100; pose interpolation delay. |
| `sub_level_renderer` | `"SODIUM_REACHAROUND"` | generated comment "Allowed Values: SODIUM_REACHAROUND"; spec is built from `SelectedRenderer.values()` filtered by `isSupported()` (enum class also contains `VANILLA`). **No "fancy renderer" or Veil toggle**: `FancySubLevelRenderData` is an internal class (used by `FancySubLevelRenderDispatcher`), not selectable here. |
| `sub_level_zoom_sensitivity` | `0.2` | camera zoom only. |

Absent-from-file keys in `SableClientConfig` (defaults apply):
`debug_draw_loaded_chunks` (boolean debug) and `attempt_udp_networking`
(boolean, **default true** in `SableClientConfig`; note the same key is also
defined in `SableConfig`/`sable-common.toml`; client-side code
`ClientboundSableUDPActivationPacket` reads the client spec while
`SableUDPServer` reads the common spec, so disabling UDP requires both sides /
both keys). `config/sable-client.toml` currently omits `attempt_udp_networking`.

### `config/sable-common.toml` (common; server logic)
- **`sub_level_splitting = true`** (line 2; comment "Whether sub-levels can
  split when parts are separated"). Read in `ServerSubLevel` only
  (`SableConfig.SUB_LEVEL_SPLITTING`); server-side, changes whether separated
  parts allocate/split into new sub-level UUIDs. Not read by
  `SableClientConfig` or by rendering classes.
- `sub_level_splitting_heatmap_steps = 200` (heat-map work budget; read by
  `SubLevelHeatMapManager`).
- `sub_level_tracking_range = 320.0`, `sub_level_remove_min = -10000.0`,
  `sub_level_remove_max = 100000.0`, `sub_level_velocity_retained_on_load = 0.9`,
  punch multipliers/cooldown (no render effect).
- `disable_udp_pipeline = false` (read by `ServerConnectionListenerMixin`).
- `attempt_udp_networking = true` (read by `SableUDPServer`; client-side copy
  default true in `SableClientConfig`, see above).
- `sub_levels_with_players_cannot_unload = true`,
  `sub_level_saving_log_message = true`, `verbose_serialization_logging = false`.

### `config/sable-server.toml` (dedicated server)
- `sub_level_substeps_per_tick = 2` (physics only), `sub_level_storage_pruning = false`.

### Chunk/sublevel ticking keys relevant to plot-BE sync (R1)
There is **no config toggle for plot-BE client syncing or ticking** in the
three Sable configs. Decompiled R1 path:
`MechanicalBearingBlockEntity.sendData()` is `SyncedBlockEntity.sendData()`:
on `ServerLevel` it calls `ServerLevel.getChunkSource().blockChanged(worldPosition)`.
Its client update path is `read(..., clientPacket=true)`: old `angle` is saved,
`clientAngleDiff = shortestAngleDiff(oldAngle, newAngle)`, and `angle` is kept
at the old value; `MechanicalBearingBlockEntity.tick()` (client) halves
`clientAngleDiff` each tick, `getAngularSpeed()` adds `clientAngleDiff / 3`, and
`applyRotation()` applies the angle to `movedContraption`. None of these
methods check Flywheel, Sable config values, or any config field; Sable's
mixin JSON has no `MechanicalBearingBlockEntity` mixin, and `sub_level_splitting`
only appears in `ServerSubLevel` (not `sendData`, not `SableClientConfig`).
**Verdict: the MechanicalBearing sendData/clientAngleDiff path is unaffected
by the Flywheel/Sable config levers** (Flywheel off, `sub_level_splitting`,
UDP). What can break R1 is client plot-chunk BE tick/update delivery (Sable
client plot chunk handling / C2ME), which these configs do not gate.
`sub_level_splitting=false` helps only the R2 UUID-churn trigger that prunes
`FlywheelCompatNeoForge.RENDER_POSES` (and reduces split-induced re-creation
churn); it cannot fix missing controller-BE sync/tick.

File-location/sync: `sable-common.toml`/`sable-server.toml` are server-side
(common config on server; `sub_level_splitting` is only referenced by server
classes), so changing the server `config/sable-common.toml` is sufficient for
server behavior. `sable-client.toml` is client-side and, like
`flywheel-client.toml`, is absent from host-pack `client/config/` and not in
AutoModpack `syncedFiles` (only `/config/iris.properties` is synced under
`config/`).

## 3. Veil

- **No standalone Veil jar** in `mods/` or `client/mods/` (`ls ... | grep -i
  veil` = 0 hits; `client/mods` has 26 jars, none named veil).
- **Embedded via Sable jar-in-jar**:
  `mods/sable-neoforge-1.21.1-2.0.6.jar` contains
  `META-INF/jarjar/veil-neoforge-1.21.1-4.3.2.jar` (3,359,227 B) and
  `META-INF/jarjar/metadata.json` declares
  `group: foundry.veil`, `artifact: veil-neoforge-1.21.1`, `artifactVersion:
  4.3.2`, `range [4.3.2,)`. NEST-B's "2.0.6 embeds Veil 4.3.2" verified.
  (Sable 2.0.7 embeds Veil 4.6.0 per NEST-B; Veil #1709/#1707 notes in
  NESTED-UPSTREAM.)
- **Veil config files/toggles**: none in `config/` or `client/config/`
  (`find ... -iname '*veil*'` = 0 config files). Inside the embedded Veil jar,
  search of all classes for `ModConfigSpec`/`ConfigSpec`/`registerConfig`/
  `veil-client`/`veil-common`/`config/veil` = 0 hits; `neoforge.mods.toml`
  declares only mixin configs and dependencies (no config section). So Veil
  has **no pack config key** to toggle; it is a library embedded in Sable, and
  the only lever related to Veil is choosing Sable 2.0.7 (which bundles Veil
  4.6.0 and fixes #1707 fancy-renderer buffer/section issues) or disabling
  Flywheel so its Veil-backed shader path is not used.

## 4. EntityCulling render-whitelist gap (proposed edit, NOT applied)

`config/entityculling.json` (client-only mod in `client/mods/`; config copy
lives only in repo `config/`, absent from `client/config/`):

- `entityWhitelist` (lines 13–17) = `botania:mana_burst`,
  `drg_flares:drg_flares`, `quark:soul_bead` — **no Create contraption entity**.
- `tickCullingWhitelist` (lines 24–63) already contains the four Create
  contraption entity IDs: `create:contraption` (line 35),
  `create:gantry_contraption` (line 48), `create:stationary_contraption` (line
  54), `create:carriage_contraption` (line 58) — tick culling is protected,
  but that list is only used for `tickCullWhitelists`; render/occlusion culling
  uses `entityWhitelist`.
- `skipEntityCulling=false`, `skipBlockEntityCulling=false`,
  `tickCulling=true`, `debugMode=false`, `blockEntityFrustumCulling=true`
  (declared but unreferenced dead knob in 1.11.3), `tracingDistance=128`,
  `hitboxLimit=50`, `captureRate=5`.
- Config parsing in `EntityCullingModBase`: both `entityWhitelist` and
  `tickCullingWhitelist` strings are resolved via
  `BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation)`; unknown IDs
  are silently ignored. `extractEntityData` returns/skips a whitelisted entity
  type (in `prefetchEntityData`, `entityWhitelist.contains(type)` -> skip
  culling), so exact registered `namespace:path` IDs are required.

Exact entity IDs verified in `mods/create-1.21.1-6.0.10.jar`:
`AllEntityTypes` registers `contraption`, `stationary_contraption`,
`gantry_contraption`, `carriage_contraption` (plus non-contraption entities);
`assets/create/lang/en_us.json` has `entity.create.contraption`,
`entity.create.gantry_contraption`, `entity.create.stationary_contraption`,
`entity.create.carriage_contraption`. **Do not add
`create:oriented_contraption`**: Sable's
`data/sable/tags/entity_type/create_contraption.json` lists it, but it is
`required:false` and is **not registered** in Create 6.0.10's
`AllEntityTypes`/lang (legacy/no-op in this pack).

**PROPOSED additive edit (not applied; low priority — remedies popping, not
rotation freeze):** in `config/entityculling.json`, extend `entityWhitelist`
(at lines 13–17) with:

```json
  "entityWhitelist": [
    "botania:mana_burst",
    "drg_flares:drg_flares",
    "quark:soul_bead",
    "create:contraption",
    "create:gantry_contraption",
    "create:stationary_contraption",
    "create:carriage_contraption"
  ],
```

Semantics/limits: this removes EntityCulling's `WorldRendererMixin.renderEntity`
cancel for those entity types (popping at view angles/distances), but it does
**not** touch rotation/R1/R2 and does not remove Sable's own
`EntityRendererMixin.sable$shouldRender` ±2-block "contained" AABB culling
(upstream Sable #1595). It is a client-side file: apply to each client's
`config/entityculling.json` or add to host-pack `client/config/entityculling.json`
and/or add the path to AutoModpack sync if it should be delivered (it is not in
`syncedFiles` today). Remedy wave must apply with user consent; do not apply in
this read-only pass.

## 5. Remedy option matrix (lever -> mechanism, cost/risk, sync location)

| Lever | Mechanism / issue addressed | Not addressed | Cost / risk | File location and AutoModpack sync |
|---|---|---|---|---|
| **Sable 2.0.7 + Sodium bundle** (Sable 2.0.7 embeds Veil 4.6.0; requires Sodium ≥0.8.14-beta.3 on client, per NEST-B/toml bounds) | Only rendering change 2.0.6→2.0.7 is Sable #1707 (PR: `FancySubLevelRenderData#close` quad-buffer leak, stale slices after `BucketRenderBuffer#clear`, `getRenderSection`/`setDirty` flattened-index wrap-around → wrong section dirtied/returned); Veil 4.3.2→4.6.0 shader/light changes. Plausibly addresses wrong-sub-level / animated parts (cf. Simulated #1452) but **not proven** for nested contraption rotation. | Does not fix R1 controller-BE sync/tick; does not fix Sable #1595 ±2 culling unless separately patched; not a confirmed nested-rotation fix. | High bundle risk: must bump client Sodium to ≥0.8.14-beta.3 + recheck Iris 1.8.14-beta.1/Sodium compat and Sable jar; Sable is both-side (`mods/` + AutoModpack `/mods/*.jar`), Sodium/Iris client-only (`client/mods/`); must refresh host-pack jar + `automodpack-content.json`; current pack's Iris/Sable/Sodium matrix is specifically pinned to 2.0.6/0.8.13. | Server `mods/sable...2.0.7.jar` (AutoModpack-synced `/mods/*.jar`); client `client/mods/sodium-neoforge-...0.8.14-beta.3+.jar` + `iris-neoforge-...` (host-pack `client/mods/` / instance); not a config edit. |
| **Flywheel off** (`backend = "flywheel:off"` in `config/flywheel-client.toml`; no `enableFlywheel` key) | Bypasses R2 Flywheel `ContraptionVisual`/`RENDER_POSES`/per-plot `SubLevelFlwRenderState` embedding and R4 level-1 Flywheel BE embeddings. `ContraptionEntityRenderer.render` falls back to legacy `SuperByteBuffer` structure path when `supportsVisualization` false; Sable generic entity render applies `renderPose` rotation, so rotation should render correctly. | R1 plot-BE sendData/tick angle sync unaffected; R3 culling unaffected; Veil #1707 untouched. If Iris shaderpack is active, `DEFAULT` may already resolve to off (verify effective backend first; otherwise lever is a no-op). | Performance cost: all Create Flywheel visuals (kinetic BEs, shafts, cogs, contraptions) switch to non-instanced legacy rendering; visual differences/possible lag; low version risk. | Client-only `config/flywheel-client.toml` (host-pack `client/config/flywheel-client.toml` missing today; server `config/` copy is inspected but not synced). No server change; AutoModpack `syncedFiles` does not include it. |
| **`sub_level_splitting = false`** (`config/sable-common.toml` line 2) | Removes server-side automatic sub-level splitting/new UUID allocation (`ServerSubLevel` reads `SableConfig.SUB_LEVEL_SPLITTING`). Reduces R2 trigger where changed `subLevel.getUniqueId()` causes `FlywheelCompatNeoForge.preVisualizationFrame` to prune `RENDER_POSES` entries with no re-creation; stabilizes plot identity for nested visual state. | Does not change R1 MechanicalBearing `sendData`/clientAngleDiff/tick; does not fix R3; no direct effect on Flywheel backend selection; does not address #1707. | Gameplay/physics behavior change: separated parts of a ship no longer auto-split into new sub-levels (potential towing/flex/performance consequences; changes intended Sable splitting mechanics); experimental workaround. | Server-side `config/sable-common.toml` (common config; server classes only). Server config tree at deploy; not in host-pack `client/config/`, not AutoModpack `syncedFiles` (`/config/**` editable locally only). Restore on server; client copy not required. |
| **EntityCulling additive whitelist** (`entityWhitelist` += four `create:*` contraption IDs in `config/entityculling.json`) | Removes EntityCulling's render/occlusion cull (`WorldRendererMixin.renderEntity` cancel) for contraption entities -> addresses R3 visibility popping (#1595-adjacent class, but only EntityCulling's contribution). | Rotation freeze (R1/R2/R4) unaffected; Sable's own `EntityRendererMixin` ±2 AABB culling (#1595) remains; Flywheel visuals ignore `Cullable` anyway. | Very low cost/risk (small perf cost from not culling these entity types); client config only; low priority per NEST-C ("popping ≠ freeze"). | Client-side `config/entityculling.json`; repo `config/` copy is not host-pack `client/config/` and not AutoModpack-synced; propose only with user consent. |

### Bottom-line config readout

- Flywheel toggle: **`backend`** in `config/flywheel-client.toml` = **`"DEFAULT"`** (valid `flywheel:off` / `flywheel:instancing` / `flywheel:indirect`; no `enableFlywheel` key; `"DEFAULT"` can effectively be `off` when Iris shaderpack is in use). `create-client.toml` has no Flywheel key.
- Sable splitting: `config/sable-common.toml` **`sub_level_splitting = true`** (server/common, line 2); client `sable-client.toml` `sub_level_renderer = "SODIUM_REACHAROUND"` (only renderer choice; no fancy/Veil toggle); `sable-common.toml` and `sable-server.toml` have no R1 plot-BE sync/tick toggle, and `MechanicalBearingBlockEntity.sendData`/`clientAngleDiff` path is unaffected by these configs.
- Veil: **not a separate jar/config** — embedded in `sable-neoforge-1.21.1-2.0.6.jar` as `META-INF/jarjar/veil-neoforge-1.21.1-4.3.2.jar` (declared in jarjar metadata; no Veil config files and no Veil `ModConfigSpec`).
- EntityCulling: `tickCullingWhitelist` has the four Create contraption IDs, `entityWhitelist` does not; additive 4-ID `entityWhitelist` proposal is above (not applied).
- AutoModpack: host pack `client/` is served to clients; server `syncedFiles` only syncs `/mods/*.jar` + `/config/iris.properties` (+ shader/resource/kubejs/emotes), not the client `config/` toggles inspected here (`flywheel-client.toml`, `sable-client.toml`, `sable-common.toml`, `entityculling.json` live in repo `config/` and are absent from `client/config/`).
