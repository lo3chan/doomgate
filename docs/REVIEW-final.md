# Doomgate — Final Integration Review (Wave 10d, reviewer "Muse")

> **Scope:** HEAD `9e1d767` (FIX-6). `client/ghostpreview/*` **excluded / pending FIX-7** throughout — ghost lands in `6ba92c0`, its corrections were in flight during this audit (see §6). Review only; no code edited.
> **Tree state at runs:** clean at `./gradlew test` time; modified `client/ghostpreview/GhostPreviewScoring.java` only at GameTest time.
> **Verdict: GO-WITH-FIXES** (§8). No SPEC §17 never-cut core item is missing; the release blockers are one dangling-data bug, the pending version bump, one documented-but-unimplemented feature claim, stale docs, and FIX-7 landing.

---

## 1. Registry surface audit

Registration mechanism: `@EventBusSubscriber(bus=MOD)` classes with `RegisterEvent` handlers (`init/ModBlocks`, `init/ModBlockEntities`, `init/ModDialer`, `init/ModCreativeTabs`), plus `DeferredRegister` for sounds (`sound/ModSounds`).

| Registry | Ids registered (evidence) |
|---|---|
| Blocks (3) | `doomgate:gate_block` (`ModBlocks.java:64`), `doomgate:chevron_block` (`ModBlocks.java:65`), `doomgate:dhd_block` (`ModDialer.java:47`) |
| Block items (3, automatic `BlockItem`) | same three ids (`ModBlocks.java:70-71`, `ModDialer.java:51`). **Zero other items.** |
| Block-entity types (2) | `doomgate:gate_block_entity` (`ModBlockEntities.java:33`), `doomgate:dhd_block_entity` (`ModDialer.java:55`) |
| Menu types (1) | `doomgate:dhd_menu` (`ModDialer.java:59`) |
| Creative tab (1) | `doomgate:doomgate` (`ModCreativeTabs.java:40`), contents = the 3 block items |
| SoundEvents (5, **not items** ✓) | `doomgate:kawoosh`→`block.end_portal.spawn`, `gate_chime`→`block.beacon.activate`, `gate_close`→`block.beacon.deactivate`, `rune_lock`→`block.amethyst_block.chime`, `dial_error`→`block.fire.extinguish` (`ModSounds.java:54-76`; vanilla paths, no `.ogg`, no `sounds.json`) |
| Entities | **Zero.** No `EntityType` registration anywhere in `init/*` or `DoomgateMod` (grep clean). |

SPEC §2 check: 3 of the 4 budgeted blocks present (`iris_block` = stretch, §4 below); horizon correctly has **no** `doomgate:horizon` block; no `*_ore` (only grep hit is vanilla `ArmorStand` import in `FallbackTeleporter`); no sword/pickaxe/axe/shovel/hoe/armor/food/tool registrations; every recipe ingredient is `minecraft:` (`RecipeIntegrityTest`: 6 tests pass). Payload handlers register in `network/DialerPackets` — wire plumbing, not registry surface.

### Iris verdict: NOT registered — dangling data is a real (non-crashing) bug

`doomgate:iris_block` has **no block class and no registration** (grep: only a stale javadoc line in `ModBlocks.java:33`, lang key, `RecipeIntegrityTest` expectations). But its Wave-8a data survived:

- `data/doomgate/recipe/iris_block.json` (result `doomgate:iris_block`)
- `data/doomgate/loot_table/blocks/iris_block.json`
- `"doomgate:iris_block"` in `data/minecraft/tags/block/mineable/pickaxe.json` **and** `needs_iron_tool.json`
- lang key + `iris_block.png` texture (harmless orphans); no blockstate/model (would fail next).

**Evidence (1.21.1 behaviour, from this tree's own `run/logs/latest.log`):** MC 1.21.1 does **not** tolerate these. Every boot logs recipe parse `ERROR … Unknown registry key … doomgate:iris_block` (`RecipeManager.apply`), a loot-table parse `ERROR`, and tag-load `ERROR`s for `mineable/pickaxe` + `needs_iron_tool` (cascading into `incorrect_for_stone/wooden/gold_tool` warnings). It is **non-fatal** — the stack unwinds per-element, `Loaded 1862 recipes` follows, the server boots and GameTests pass — so this is not a crash/NO-GO. But on the production 162-mod server it means guaranteed ERROR spam on every boot and `/reload`, and two vanilla block tags that fail to load as defined. `docs/TESTING.md` Group 7 understates this ("benign … during GameTest startup"); it happens on every normal boot.

**Classification: release-blocking fix (cheap).** SPEC §17 cuts iris first, so prescribe removal, not a stub block: delete `recipe/iris_block.json` + `loot_table/blocks/iris_block.json`, drop the iris line from both tag JSONs, and update the three iris expectations in `RecipeIntegrityTest` (recipes set, yields, lang map — or keep lang/texture, harmlessly). Alternative (register a stub `IrisBlock`) is rejected: SPEC names iris the first cut and a logic-less shutter block in the creative tab is worse than none.

## 2. `neoforge.mods.toml` audit

| Item | State |
|---|---|
| modid / displayName | `doomgate` / `Doomgate` (`neoforge.mods.toml:6-8`) ✓ |
| version literal | **`0.1.0` literal at `neoforge.mods.toml:7`; no `processResources` expansion exists**, so the release bump is exactly the 2 sites in `docs/RELEASE.md` §2: `gradle.properties:35` `mod_version=0.1.0` **and** the toml literal. Both still `0.1.0` — bump pending, correctly identified by the runbook. |
| neoforge dep | required `[21.1.248,)` side `BOTH` — satisfies server `21.1.268` ✓ |
| minecraft dep | required `[1.21.1,1.22)` side `BOTH` ✓ |
| `immersive_portals_core` | optional `[6.0.7,)` AFTER `BOTH` ✓ |
| `sgjourney` | optional `[0.6.56,)` AFTER `BOTH` ✓ |
| license | toml `license="MIT"` (`:3`) = `gradle.properties:33` `mod_license=MIT` = README:116 MIT claim ✓ consistent |
| authors/description | `lo3chan`; Doom-flavoured description, no Marvel nouns ✓ |

No `side="SERVER"` anywhere (AutoModpack-safe, README:93 ✓).

## 3. Config audit

`DoomgateConfig.java` vs SPEC §13 vs README table — **exact match, no drift**: `connectionDurationSeconds` int default `300` range `1..86400`; `allowInterdimensional=true`; `ipBridgeEnabled=true`; `fallbackTeleportEnabled=true`; `debugLogging=false`. Type `SERVER` (`DoomgateMod.java:18` `ModConfig.Type.SERVER`) ✓. Cut fields (`requireDHD`, `maxOpenGatesPerPlayer`, `kawooshTicks`) correctly absent from code, README and SPEC alike.

## 4. Hard-dependency / isolation audit

- **IP (`qouteall`)** appears only in `compat/ip/{PortalBridge,PortalReconciler,IPFrameRotation}.java` and `compat/sj/SJPortalBridge.java` (which also imports IP, by design) ✓. `rg 'qouteall|povstalec' src --glob '!**/compat/**'` → nothing.
- **SJ (`povstalec`)** appears only in `compat/sj/SJPortalBridge.java` (5 imports; `SJFrameMath` has comment-only mentions) ✓.
- Core reaches both bridges reflectively from `compat.IPTickShim` / `compat.SJShim` only after `ModList.isLoaded(...)` guards (`Class.forName` + cached `MethodHandle`s, fail-closed, one-shot WARN) ✓. FIX-6 confirmed in tree: `IPTickShim` guards on IP-presence only (cleanup independent of `ipBridgeEnabled`), plus `ServerStopping` teardown.
- **Client types** (`net.minecraft.client.*`, `neoforge.client.*`) appear only under `client/` ✓ (ghostpreview excluded). `DoomDialerScreen` is referenced only from `client/ClientDialerEvents` (`@EventBusSubscriber(value=Dist.CLIENT)`); `HorizonRenderer` only from `client/ClientModEvents` (`Dist.CLIENT`). The one outside reference is a javadoc `{@link}` in `DoomDialerMenu` — comment-only, no bytecode link.
- **Server-crash suspects:** none found. `sound/GateSoundTicker` (GAME-bus subscriber) uses only common/server types + `ModSounds` (common `SoundEvent`s) ✓; `ModSounds` registration is MOD-bus `NewRegistryEvent`, server-safe ✓. All other subscribers are common or `Dist.CLIENT` as listed in §1/§5.

One LOW suspect (post-1.0): `compat/SJShim.bridgeGuard()` still requires `ipBridgeEnabled=true`, unlike FIX-6's core shim — flipping the config off mid-flight would skip SJ tick/teardown and leave `doomgate-sj:` portals unswept until re-enabled. The target server has no SJ installed, so impact is negligible there.

## 5. TODO / deferred scan + TESTING spot-checks

`grep TODO|FIXME|XXX src` → 3 hits, all non-blocking:

| Hit | Category |
|---|---|
| `SJPortalBridge.java:99,528` — unify duplicated create/teardown with IP bridge | Post-1.0 refactor (duplication is tested and working) |
| `GateBlockEntity.java:84` — "Wave-5/7 TODO … startup reset hook" | **Stale comment**: hook exists as `stargate/StartupReconciler` (FIX-1 GameTest passes). Comment-only cleanup. |
| `ModSounds.java:45` — sound config toggle is a follow-up | Post-1.0 |

Deferred-list cross-check: reconciler `isStale` fail-closed ✓ done (`PortalReconciler.java:134,148`, FIX-4/6); gate chime sounds ✓ done (Wave 10b above); Known Thresholds + Extend ✓ done (FIX-3; `DialerGameTests.extend_adds_time`, `GateBlockEntity` extend capped 600 s); **redstone dialer close ✗ not implemented** (below); **fail-safe eligibility GameTest still missing** — `IpPairRegistry` covered by 2 pure JUnit tests + `FallbackTeleporter` grace logic (`:416-449`), but no dedicated GameTest drives eligibility end-to-end. Post-1.0 test gap.

**Undelivered-but-documented (worst non-iris finding): redstone falling-edge close.** SPEC §12 + README:70 + TESTING Group 2 all promise it; `DoomDialerBlock` has no `neighborChanged` and `DoomDialerBlockEntity.tickServer` never polls signal. Close button / timeout / break all work, so this is a missing convenience, not a blocker to travel — but shipping README text that describes a non-existent control is a release-notes defect. Fix by implementing (~15 lines + GameTest) **or** deleting the claim from README/TESTING before release.

**TESTING.md known-limitations spot-check (5+):** wide-entity centre-crossing ✓ true (`FallbackTeleporter:158-162`, `fallbackWideEntityCentreCrossing`); `MAX_STEP=64` ✓ true (`:274`); passenger camera yaw / cross-dim unride ✓ true (`:146-155`, documented deferral); Sable fail-closed guard ✓ true (4 JUnit tests pass); **"No sounds yet" ✗ stale** (Wave 10b shipped 5 sounds + ticker); **"Ghost preview not implemented" ✗ stale** (landed `6ba92c0`; FIX-7 pending, §6); **iris line understates** (§1). §1 test counts also stale: TESTING says 7 suites/65 JUnit + 31 GameTests; actual 10 files/84 JUnit + 37 GameTests (`docs/RELEASE.md` §1.1 already flags this).

**Wave inventory (git log -30):** promised-and-delivered: geometry/codec/SavedData (W3–4), dialer (W5), fallback (W6), IP bridge (W7), data/textures (W8a/b), SJ compat (W9), sounds (W10b), release runbook (W10c), FIX-1…6. Deliberately cut per SPEC §17: iris (first cut), `/doomgate` commands. **Promised-but-undelivered:** (a) redstone close (above); (b) 4 of 5 SPEC §3 advancements — only `first_segment.json` exists, the other four (`ring_crowned`, `first_dial`, `first_travel`, `two_gates`) have lang keys + test expectations but no JSON/criteria (wave-8a commit message says "advancements" plural); (c) ghost preview docs reconciliation (feature landed, README:56/TESTING still say absent, FIX-7 in flight).

## 6. Test inventory (run by this reviewer)

- **JUnit:** `./gradlew cleanTest test` → `BUILD SUCCESSFUL`, **10 files / 84 tests, 0 failures** (XML-verified: 12+5+12+6+8+5+2+15+4+15; the 5 are ghostpreview scoring, excluded from scope, so **79 non-ghost tests**).
- **GameTests:** one run attempted at tree state `M client/ghostpreview/GhostPreviewScoring.java` (FIX-7 in flight, +70/−7). It failed at `:compileJava` with exactly 2 errors, both in that file (`sameRanking`/`sameInterpretation` cannot find symbol, lines 127–128) — **attributed solely to the in-flight ghost edit; no other failure was reachable**. Per instructions: run once, not polled. The last pre-FIX-7 log in tree (`run/logs/latest.log`, 15:18, HEAD `9e1d767`) records `37 GAME TESTS COMPLETE … All 37 required tests passed :)`, matching the 37 `@GameTest` methods counted in source. **FIX-7 must land and `runGameTestServer` must be re-run green before cutting a release jar.**

## 7. SPEC §17 never-cut checklist

| Never-cut item | Verdict | Evidence |
|---|---|---|
| 60-cell ring (51+9) + DHD multiblock | ✓ | `GateGeometry` BAND=60/RING=51/APERTURE=37, master `(0,-5)`; `GateDetector` + `RingGameTests` |
| Ghost preview | ◐ **Pending FIX-7** | Landed `6ba92c0`, excluded from this audit; does not compile at audit time (§6) |
| Vanilla-only recipes | ✓ (iris caveat §1) | All ingredients `minecraft:`; 207/gate, 414/pair; `RecipeIntegrityTest` 6/6 |
| FNV-1a 7-rune codec + SavedData | ✓ | `AddressCodec` constants/golden vectors; `DoomgateSavedData` id `"doomgate"`, persistence GameTests |
| Dialer readout + auto-learn | ✓ | Local Gate readout; peer learn on OPEN (`GateBlockEntity`→`manager.learn(…)`); proximity ≤8 (`DoomDialerBlockEntity:85,511-528`) |
| Kawoosh non-traversability | ✓ | `KAWOOSH_TICKS=12`; fallback/IP only act at OPEN; `dial_known_opens` GameTests |
| Fallback teleport in core | ✓ | `FallbackTeleporter` swept crossing, 9 GameTests + 15 JUnit |
| Bidirectional IP bridge + tagged reconciliation | ✓ | `createReversePortal`, round 6.5, `ChunkLoader` radius 2, tag `doomgate:<uuid>`, reconcile every 100t (`RECONCILE_PERIOD_TICKS=100`), FIX-6 stopping teardown |
| Optional-dep isolation | ✓ | §4: reflective shims, zero IP/SJ types in core signatures, compileOnly deps |
| Green-dominant horizon | ✓ | `HorizonRenderer` palette `0x0E3B32/0x19A882/0x5FFFC0/0xC4FFE8`, all `G>B>R`; no horizon block |

## 8. Release readiness: **GO-WITH-FIXES**

Release-blocking, ranked (each ≤3 lines):

1. **Iris dangling data** — delete `recipe/iris_block.json` + `loot_table/blocks/iris_block.json`, remove iris lines from both `data/minecraft/tags/block/*.json`, update `RecipeIntegrityTest` iris expectations. (Stops per-boot ERRORs; see §1.)
2. **Version bump** — `gradle.properties:35` `mod_version=0.1.0→1.0.0` **and** `META-INF/neoforge.mods.toml:7` literal `version="0.1.0"→"1.0.0"` (no expansion — both sites, `docs/RELEASE.md` §2).
3. **Redstone-close claim** — implement falling-edge close in `DoomDialerBlock` (+GameTest) **or** remove the claim from `README.md:70` and `docs/TESTING.md` Group 2.
4. **FIX-7 + green gates** — land ghost corrections, then re-run `./gradlew build test` + `runGameTestServer` and quote `All 37 required tests passed` (current run blocked only by ghost compile errors, §6).
5. **Stale docs** — fix `docs/TESTING.md` counts (84/37), "No sounds yet", and ghost lines; fix `README.md:56` ghost line (per `docs/RELEASE.md` §1.1/§7.5).

Post-1.0 (non-blocking): 4 missing advancement JSONs; fail-safe eligibility GameTest; SJ-shim config-flip orphan (LOW); SJ/IP create-teardown dedup TODO; sound-toggle config; stale `GateBlockEntity:84` comment.

**Worst finding:** the dangling `iris_block` recipe/loot/tags against an unregistered block — guaranteed ERROR spam on every production boot and `/reload` (§1), fixable by deletion.
