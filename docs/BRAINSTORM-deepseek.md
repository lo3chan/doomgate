# BRAINSTORM — DeepSeek (wave 1a) — Doomgate decision document

> **THEME PIVOT (applies to this doc):** the mod is now **DOOM-THEMED** — Doctor Doom-inspired
> "masked sorcerer-king, science + sorcery, gunmetal steel + arcane GREEN". Working name is now
> **Doomgate** (modid will be renamed from `vanillagate` → `doomgate` in a later rename wave; this
> doc uses the new names but does not rename anything on disk). Terminology mapping applied below:
> Stargate ring → **Doomgate ring** (gunmetal iron); chevron → **rune locksocket** (emerald core,
> green glow); event horizon → **green arcane-fire horizon**; DHD → **Doom Dialer** pedestal;
> glyph → **rune**. Recipes remain 100% vanilla items (no custom ores/weapons — unchanged).
> Flavor voice: imperious monarch, original text only (e.g. "Doom commands the threshold"), no
> copied Marvel assets or dialogue.
>
> **Engineering decisions below (geometry, addressing, IP bridge, teleport math) are unchanged by
> the theme.** Only names/flavor/recipe-color changed (emerald preferred as the rune core gem).

This is a decision document. Builders of later waves should be able to execute from this without
re-inventing. All file paths are relative to `/workspace/smoke/vanilla-stargate/`.

---

## 0. SPEC v0 claims found wrong / needing correction (after reading references)

These are concrete corrections for the SPEC v1 rewrite. Cite them in the synthesis.

1. **IP field-writes in Instant Teleport do NOT compile against IP 6.0.7 NeoForge.** The IT
   decompile (`IPPortalBridge.java`) writes `portal.axisW`, `portal.width`, `portal.height`,
   `portal.teleportable`, `portal.scaling`, `portal.hasCrossPortalCollision` as *public fields*.
   In the 6.0.7 source (`Portal.java`) these are **`protected`**: `axisW`/`axisH` (L114-115),
   `scaling` (L136), `teleportable` (L121), `crossPortalCollisionEnabled` (L174), and `width`/
   `height` are protected. The 6.0.7 API uses setters:
   `setAxisW/setAxisH`, `setWidth/setHeight`, `setScaling`, `setTeleportable`,
   `setCrossPortalCollisionEnabled`, `setIsVisible`, `setOriginPos`, `setDestination`,
   `setDestinationDimension`, `setRotation`, `setScaleTransformation`. `portalTag` is still a
   public field (L153). Also `IPRegistry.PORTAL` does **not** exist in 6.0.7 — use the public
   `Portal.ENTITY_TYPE.create(level)` (L82). `REFERENCES.md`'s "Portal entity fields used by IT"
   list is the **1.20.1** surface and is stale for 6.0.7.
2. **"Port of Instant Teleport onto SJ 0.6.5x" is a REWRITE, not a port.** Confirmed: `Stargate`
   is now an **interface** at `net.povstalec.sgjourney.api.stargate.Stargate` (808 lines). The
   1.20.1 types IT linked (`common.sgjourney.StargateConnection`, `common.sgjourney.stargate.Stargate`)
   are gone. `get9ChevronAddress()`, `getForward/getUp/getRight`, `getInnerRadius`,
   `getDimension`, `getPosition` still exist but on the new interface. Events
   (`StargateConnectionEvent.Establish/Terminate`, `StargateEvent.WormholeTravel`,
   `StargateEvent.EntityTransport`) still fire and carry `MinecraftServer` + `StargateConnection`.
   Wave 9 must be phrased as "reimplement against `api.stargate`", not "port".
3. **NeoForge floor.** SJ 0.6.56 (Modrinth, NeoForge 1.21.1) raised min NeoForge to **21.1.248**.
   SPEC says "21.1.x" generically. Pin our `neo_version` to **>= 21.1.248** (latest 21.1.x) so SJ
   can actually load alongside (soft-dep runtime). IP 6.0.7 uses Neo 21.1.152 — compatible.
4. **Modrinth maven coordinates (verified).** Repo `https://api.modrinth.com/maven`, group
   `maven.modrinth`. **IP:** `maven.modrinth:immersive-portals-neoforge:6.0.7` (or project-id form
   `maven.modrinth:zf4Szzx2:6.0.7`). IP publishes an **`-all` jar** that bundles `q_misc_util`,
   so one coordinate covers the whole compile classpath (no separate `q_misc_util` needed).
   **SJ:** the version *number* `0.6.56` is **ambiguous** (multiple platforms share the same
   number) — use the **version ID**: `maven.modrinth:sgjourney:QSnNrjQ6` (the NeoForge 1.21.1
   build). Both as `compileOnly` + `content { includeGroup "maven.modrinth" }`. Fallback: flat
   jars in `libs/` (not committed).
5. **Bidirectional IS possible.** `PortalAPI.createReversePortal(Portal)` exists in 6.0.7
   (confirmed in `PortalAPI.java` L90). SPEC's "fix IT's one-way flaw" is actionable via the
   reverse portal — see §5.

---

## 1. Ring geometry (the Doomgate ring)

### 1.1 The concrete ring

A **1-block-thick circle outline**, radius **4** (bounding box **9×9**), standing in a vertical
plane, centered on the **center block** `C`. 8-fold symmetric. **32 ring blocks** + **9 rune
locksocket blocks**.

- **Ring cell rule** (block-center metric, u = right axis, v = up axis):
  `ring iff round(sqrt(u² + v²)) == 4`.
- **Inner opening**: cells with `round(sqrt(u²+v²)) <= 3` (≈ radius 3.5) must be **air/replaceable**.
  Widest clear passage is **7 blocks** horizontal and vertical (u,v ∈ [-3,3] at the axes).
- **Inner radius for travel/portal math = 3.5** (so IP portal = **7×7**, and the fallback plane's
  lateral half-extent = 3.5).

**Exact ring offsets** (u = right, v = up), hardcode as `GateGeometry.RING_OFFSETS`:

```
(-4,-2) (-4,-1) (-4, 0) (-4, 1) (-4, 2)
(-3,-3) (-3,-2)                 (-3, 2) (-3, 3)
(-2,-4) (-2,-3)                 (-2, 3) (-2, 4)
(-1,-4)                                 (-1, 4)
( 0,-4)                                 ( 0, 4)
( 1,-4)                                 ( 1, 4)
( 2,-4) ( 2,-3)                 ( 2, 3) ( 2, 4)
( 3,-3) ( 3,-2)                 ( 3, 2) ( 3, 3)
( 4,-2) ( 4,-1) ( 4, 0) ( 4, 1) ( 4, 2)
```
(32 cells; this is the `round(sqrt(u²+v²))==4` set — verified 8-fold symmetric.)

### 1.2 Rune locksockets (9 chevrons)

9 sockets at **40° intervals starting from top (12 o'clock)**, clockwise as seen from the front.
Code computes the socket position from the angle and snaps to the nearest ring cell. Hardcode the
9 snap positions as `GateGeometry.RUNE_SOCKET_OFFSETS`:

```
index  angle   (u, v)
  0      0°    ( 0, 4)   <- top ("chevron 7" equivalent; the locking socket)
  1     40°    ( 2, 3)
  2     80°    ( 4, 1)
  3    120°    ( 3,-2)
  4    160°    ( 1,-4)
  5    200°    (-1,-4)
  6    240°    (-3,-2)
  7    280°    (-4, 1)
  8    320°    (-2, 3)
```
There is deliberately **no socket at exact bottom** (mirrors the show's 40° spacing). Dial order =
index 0..8. The top socket (index 0) is the one that "locks" and holds the Point of Origin rune.

### 1.3 Facing convention & master block

- **Facing** = one of 4 horizontal `Direction`s. It is the direction the horizon **faces outward**
  (points toward the approach/front side). A player stands on the front side (where the sockets
  are visible) and walks *into* the gate.
- `RingBlock` and `RuneLocksocketBlock` each carry a `FACING` (horizontal) blockstate. On
  detection, all ring cells must have the **same** FACING, else invalid.
- **Master block** = the **bottom-center ring cell** `(0,-4)` (relative to center `C`; i.e. the
  block one below-and-in-line with the center, at the ring's base). The `GateBlockEntity` lives
  there. `C` (center) = master block position + `(0, +4, 0)`.
- **Frame** (right-handed, stored on the master BE):
  - `normal  n = facing` vector (`Vec3.atLowerCornerOf(facing.getNormal())`)
  - `right   r = Vec3(facing.getClockWise().getStepX(), 0, facing.getClockWise().getStepZ())`
  - `up      u = (0,1,0)`
  - `center  C = Vec3(center block + (0.5, 0.5, 0.5))`
- All geometry is expressed in this (u,v) = (right,up) plane; conversion to world space:
  `worldPos = C + r*offU + up*offV`.

### 1.4 Minimum headroom / base rules (survival, no counting pain)

- **Footprint**: 9 blocks wide × 9 blocks tall × 1 block deep (the ring plane), plus a clear inner
  opening. Build it against/above flat ground; the bottom ring cell `(0,-4)` sits on a solid block.
- **Clearance required**: the inner opening cells (round(sqrt(u²+v²)) <= 3) must be air or
  replaceable (detector rejects otherwise). A 1-block "approach" column in front/behind is NOT
  required beyond the exit anti-suffocation check (§6.4).
- **No counting pain**: the detector renders a **ghost preview** — holding a `RingBlock` or
  `RuneLocksocketBlock` near an incomplete gate shows translucent outlines of missing ring/socket
  cells. An advancement shows a one-page ASCII template. The player never counts 32/9 manually.

---

## 2. Recipes (100% vanilla ingredients)

All recipes use `minecraft:` items only. Numbers are **totals for one complete gate**
(32 ring + 9 sockets + 1 Dialer), so cost is auditable.

| Item | Recipe (exact) | Per gate | Total cost |
|---|---|---|---|
| `doomgate:ring_block` | shapeless: `1 diamond + 4 iron_ingot → 4 ring_block` | 8 crafts → 32 | **8 diamond + 32 iron** |
| `doomgate:rune_locksocket` | shapeless: `1 emerald + 2 iron_ingot + 1 gold_ingot → 1` | 9 | **9 emerald + 18 iron + 9 gold** |
| `doomgate:doom_dialer` | shaped 3×3: `[stone_brick, redstone, stone_brick] / [redstone, comparator, redstone] / [stone_brick, ender_pearl, stone_brick]` with `2 gold_ingot` at corners → `1` | 1 | **4 stone_brick + 4 redstone + 1 comparator + 1 ender_pearl + 2 gold** |
| `doomgate:iris_block` *(stretch)* | shapeless: `6 iron_ingot + 4 redstone + 1 gold_ingot → 1` | 1 | 6 iron + 4 redstone + 1 gold |

**Whole-gate grand total** (without iris): **50 iron + 8 diamond + 9 emerald + 11 gold +
4 redstone + 4 stone_brick + 1 comparator + 1 ender_pearl.**

### 2.1 Progression tier & justification

- **Ring = "diamond + iron" tier (mid-late, pre-nether feasible).** Diamonds are the arcane
  "focusing crystal"; gunmetal iron (iron + the dark steel look from the block texture, tinted with
  a dark trim) is the bulk structure. 8 diamonds for the whole ring is *meaningful but not
  absurd* — cheaper than SPEC's "4 iron_block + 1 diamond_block **per block**" candidate, which
  would have cost **1152 iron + 288 diamond** for 32 blocks and is out of reach in normal survival.
- **Rune sockets = "emerald + gold" tier.** Emeralds (villager trade / ore) are the green core;
  gold is the sorcery conductor. 9 emeralds gate the ring behind either a trading hall or some
  mining — the "sorcery" half of the fantasy.
- **Doom Dialer = "ender pearl + comparator" tier (late).** Ender pearl (Nether/End/cleric) makes
  the *dialing* the end-game unlock while a ring itself is buildable earlier (you just can't dial
  without a Dialer unless `requireDHD=false`). Comparator = redstone tech gate.
- **Iris** (stretch) is redstone-tier; optional, drop first if time is short.

This lands the gate firmly in **diamond/emerald/ender-pearl progression** with **zero custom
resources**, and matches "science (iron/gold/redstone) + sorcery (emerald/ender pearl/diamond)".

---

## 3. Address system (runes)

### 3.1 Alphabet & shape

- **36 runes**, ids `1..36`, drawn as constellation-like glyphs (texture atlas, no item per rune).
- **Rune `0` = Point of Origin**, one universal PoO rune (distinct glyph). (Per-dimension PoO is a
  stretch — **cut**.)
- **Address = 6 distinct runes (ids 1..36) + PoO (0)** = a **7-symbol dial string**. Matches
  SJ's `ADDRESS_GENERATION_SYMBOLS = 36` and 7-chevron minimum.

### 3.2 Encoding algorithm (dimension + BlockPos → 6 runes)

Deterministic, stable (depends only on the gate's fixed center position, never on chunk-gen order
or registry hash of other content). Exact algorithm:

```java
// FNV-1a mixing over (dimension namespace, path, center x/y/z)
static long seed(String ns, String path, BlockPos p) {
    long h = 0xcbf29ce484222325L;
    h = mix(h, ns.hashCode());
    h = mix(h, path.hashCode());
    h = mix(h, p.getX());
    h = mix(h, p.getY());
    h = mix(h, p.getZ());
    return h;
}
static long mix(long h, long v) { return (h ^ v) * 0x100000001b3L; }

// 6 distinct runes in 1..36
static int[] encode(ResourceLocation dim, BlockPos center) {
    Random r = new Random(seed(dim.getNamespace(), dim.getPath(), center));
    int[] runes = new int[6];
    for (int i = 0; i < 6; i++) {
        int c;
        do { c = r.nextInt(36) + 1; } while (contains(runes, i, c));
        runes[i] = c;
    }
    return runes; // order matters (dial order)
}
```

- The **center** used is the master-block-derived `C` (§1.3), so a gate rebuilt in the *same*
  location gets the *same* address; moving it one block changes the address (expected).
- Canonical string form: `"12-34-5-8-21-30-0"` (runes dash-separated, PoO last).

### 3.3 Collision & false-address behaviour

- Address space = `36P6 = 36×35×34×33×32×31 ≈ 1.402 billion` distinct addresses.
- **Birthday bound** ≈ `sqrt(1.4e9) ≈ 37,400` gates before 50% collision. For a survival world
  (<1000 gates) collision is a non-issue. Documented, not engineered around.
- **False address** (dialed runes resolve to no registered gate): dial-out, **fail with feedback** —
  red rune flashes + "hiss" sound, no connection, no teleport. Out-of-range rune (not 1..36) is
  rejected at input. Duplicate runes are *dialable* (only rejected by our *generator*, not the
  parser) and simply won't match a real gate.

### 3.4 How a player learns another gate's address — PRIMARY mechanic

**Pick: the Doom Dialer reads the local gate's address + a per-world directory.** One mechanic,
no anvil, no memorabilia item:

1. Opening a Doom Dialer linked to a gate shows **"This threshold:"** with the local gate's
   7-symbol rune address, large and copyable. This is the canonical way to *learn* any gate's
   address — read it off that gate's Dialer.
2. Every successful connection **auto-records the peer gate's address** into the per-world
   `SavedData` directory ("known thresholds"), on **both** ends. The Dialer GUI can browse this
   directory and one-click dial.
3. `/doomgate list` (op) dumps the directory; `/doomgate dial <address>` is a fallback.

**Explicitly rejected:** anvil-rename address override (address is positional/deterministic;
renaming would fight the codec) and a "written rune book" item (unnecessary clutter). The
"visit to learn" proximity auto-learn is also cut as redundant with (1)+(2).

---

## 4. Standalone vs SJ-addon decision

**CONFIRM SPEC v0's "standalone + soft deps" architecture.** It is correct and I keep it, with
refinements:

1. **Core (`com.doomgate`)** — zero compile-time references to SJ or IP. Builds and runs in plain
   NeoForge 21.1.x. Contains: geometry, detector, rune codec, `SavedData` network, Doom Dialer,
   green horizon render, **fallback instant teleport**.
2. **IP bridge (`com.doomgate.compat.ip`)** — soft dep `immersive_portals_core`. Isolated classes;
   no IP type appears in any core signature. Guarded by `ModList.get().isLoaded("immersive_portals_core")`.
3. **SJ compat (`com.doomgate.compat.sgjourney`)** — soft dep `sgjourney`, **stretch/wave-9**.
   Isolated; guarded by `ModList.get().isLoaded("sgjourney")`; SJ types only inside these classes.

**Honest build-complexity note:** the IP bridge is the riskiest work (Portal entity,
GlobalPortalStorage, reverse portal, chunk loaders — see §5) and the SJ bridge is a *rewrite*
against a moving API (see §0.2). The fallback teleport (§6) is fully self-contained and is the
correct thing to build and GameTest **first**. The core is testable headlessly; IP/SJ compat are
not (need a real client + the other mods, which the Alpine/musl sandbox cannot run — see §7.3).

---

## 5. IP bridge design (bidirectional, seamless)

### 5.1 Create a forward portal + a reverse portal

Use **`PortalAPI.createReversePortal`** for bidirectional travel (chosen over "two manual
`setPortalTransformation` calls" because the reverse portal auto-applies the conjugated rotation
and mirrored axes, eliminating manual mirror bugs). Concrete sequence, all IP types only inside
`PortalBridge`:

```java
// source side
Portal fwd = Portal.ENTITY_TYPE.create(srcLevel);          // not IPRegistry (doesn't exist in 6.0.7)
fwd.setOriginPos(srcCenter);                               // Vec3 center (§1.3)
fwd.setAxisW(rightVec); fwd.setAxisH(upVec);               // SETTERS, not fields
fwd.setWidth(7.0); fwd.setHeight(7.0);                     // inner diameter
fwd.setIsVisible(false);
fwd.setTeleportable(false);                                // kawoosh phase: not traversable yet
fwd.setCrossPortalCollisionEnabled(true);
fwd.setScaling(1.0);
fwd.portalTag = "doomgate";                                // still a public field (L153)
PortalAPI.setPortalTransformation(fwd, dstDim, dstCenter, rotationQuat, 1.0);
PortalAPI.addGlobalPortal(srcLevel, fwd);

// destination side (auto-generated reverse)
Portal rev = PortalAPI.createReversePortal(fwd);
rev.setIsVisible(false);
rev.setTeleportable(false);
rev.portalTag = "doomgate";
PortalAPI.addGlobalPortal(dstLevel, rev);
```

- `rotationQuat` maps source facing → destination facing. Both gates vertical (up = +Y), so this
  is a **pure yaw** rotation: `DQuaternion.rotationByDegrees(new Vec3(0,1,0), yawDelta)` with
  `yawDelta = facingB.toYRot() - facingA.toYRot()` (use `Direction.toYRot()`, south=0/…). **Flag
  as verify-early:** if the exit appears mirrored in the first visual test, flip to
  `yawDelta = facingA.toYRot() - facingB.toYRot()`. This is the one hand-tuned sign.
- Kawoosh: on establish, keep `teleportable=false`; after the kawoosh window (config
  `kawooshTicks`, default ~15 ticks) set `setTeleportable(true)` on **both** portals (IT had to
  remove/re-add global portals to apply it — we do the same `removeGlobalPortal`/`addGlobalPortal`
  re-add after flipping the flag, as the 6.0.7 `addGlobalPortal` validates a fresh add).

### 5.2 Chunk loading for the destination

Keep the **destination** (and source) loaded while a connection is open:

```java
ChunkLoader loader = new ChunkLoader(new DimensionalChunkPos(dstDim, dstChunkPos), /*radius*/ 2);
PortalAPI.addGlobalChunkLoader(server, loader);
// ... on terminate:
PortalAPI.removeGlobalChunkLoader(server, loader);   // remove by reference
```

`DimensionalChunkPos` is `qouteall.q_misc_util.dimension.DimensionalChunkPos`. Remove by reference
on terminate/break/unload. In **fallback mode (no IP)** there is no such loader — dialing an
unloaded destination fails with "threshold unreachable" feedback (matches SPEC timeout behaviour).

### 5.3 Cleanup / orphan sweep

- Tag everything `doomgate` (§5.1).
- **Server start sweep** (IT lesson, improved): iterate `server.getAllLevels()`, call
  `GlobalPortalStorage.get(level).removePortals(p -> "doomgate".equals(p.portalTag))`. This public
  method (L182) kills the portal entities (`portal.remove(RemovalReason.KILLED)`) — cleaner than
  IT's direct `.data.removeIf`.
- **Active-portal map**: keep `Map<UUID, {fwd, rev, chunkLoader}>` keyed by connection UUID in our
  own `SavedData` (not a static `ConcurrentHashMap` keyed by address string — IT's collision flaw).
- **Terminate paths** (all funnel to one `teardown(connection)`): manual close from Dialer,
  connection timeout (`connectionDurationSeconds`, default 300s), gate break (§5.4), server
  stopping, dimension unload.

### 5.4 Gate break mid-crossing

- Ring/socket block broken → `GateDetector` invalidates → gate BE transitions to `INVALID` →
  `teardown()` → removes both portals + chunk loader.
- An entity physically inside the removed portal volume at that instant is resolved by IP itself
  (it lands on the side it last occupied). We do **not** also run fallback teleport for that gate
  (see §5.5). Residual risk: an entity *mid-frame* on a portal boundary may end up on either side —
  acceptable, no dupe/loss (IP portals are atomic transforms, not copy/remove).

### 5.5 Interaction with fallback teleport (who wins — no hacks)

- **Rule: IP wins whenever present and the bridge is active.** The fallback tick is gated by a
  single boolean on our own gate state (`gate.ipBridgeActive`). When true, fallback does nothing
  for that gate. This is our own state flag, **not** an IP push-hack or event-interception.
- When IP is absent (or `ipBridgeEnabled=false`), fallback is authoritative.
- **No grace-period push-back** (IT's `Entity.push` hack is deleted — it existed only because IT
  was one-way). Bidirectional reverse portal means entities walk through naturally; IP's own
  `hasCrossPortalCollision` + `teleportable` handle the kawoosh phase.
- A **post-cross cooldown** is applied *only* in fallback mode (§6.5); IP mode needs none.

---

## 6. Fallback teleport correctness (no IP present)

Operates per open connection on endpoints A (dialing) and B (dialed); both sides tick. Frame
symbols from §1.3.

### 6.1 Plane-crossing detection

For each entity within the gate's influence AABB (center ± inner radius + a margin, plus the
approach column), using the entity's **previous** and **current** position:

```
dPrev = (prevPos - C) · n
dCurr = (pos    - C) · n
entered = dPrev > 0 && dCurr <= 0          // crossed front -> through
```

Only act if:
- `|lateral offset| <= 3.5` (inside the inner radius — the entity actually passed through the ring,
  not beside it), where `lateral = (pos - C) - n * dCurr`;
- cooldown expired (§6.5);
- destination gate is valid + loaded (else reject: entity stays, "threshold unreachable" feedback).

Bidirectional in fallback: crossing A sends to B; crossing B sends to A. (Each side only ever
handles its own plane.)

### 6.2 Velocity mirror (per facing pair)

```
v_n      = v · n_A                              // signed through-component (negative when entering)
v_plane  = v - n_A * v_n                        // in-plane (right_A, up)
v' = right_B * (v_plane · right_A) + up * (v_plane · up) + n_B * (-v_n)
```
Since both gates are vertical, `(v_plane · up) = v.y` is preserved (falling entities keep falling;
see §6.6), the horizontal lateral component is remapped onto B's right axis, and the through-speed
is re-aimed along **+n_B** (exiting B's front) with magnitude preserved.

### 6.3 Exit position

```
lateral = pos - C_A - n_A * dCurr
p' = C_B + right_B * (lateral · right_A) + up * (lateral · up) + n_B * STEP_OUT
```
`STEP_OUT = 0.7` (half block + epsilon) so the entity materializes just in front of B, then keeps
moving `+n_B`.

### 6.4 Anti-suffocation

Before teleporting, scan the 1×2 (player) / entity AABB at `p'`; if solid, step further along
`+n_B` (up to ~3 blocks) or up `+Y`. If still blocked, **reject the crossing** (no teleport, no
damage). Prevents materializing inside a wall built flush against the far gate.

### 6.5 Anti-ping-pong

Per-entity cooldown `Map<UUID, {lastCrossTick, exitGate}>`, `COOLDOWN_TICKS = 20`. Set on
teleport; suppress re-trigger until expired **or** until the entity is at `dCurr > 1.0` on the
exit side (it has fully departed). Arrival is placed on the front side (`d > 0`) moving `+n_B`, so
a well-behaved exit never immediately re-triggers; the cooldown only guards bounces.

### 6.6 Vehicles / passengers / items / falling entities

- **Vehicles & ridden entities:** teleport the **root** entity; vanilla moves passengers with it.
  Use `entity.teleportTo(ServerLevel, x, y, z, Set<RelativeMovement>, yRot, xRot)` (1.21.1) for
  generic entities; for players use `ServerPlayer.teleportTo(ServerLevel, x, y, z, yRot, xRot)`
  (handles dimension change, dismounts/remounts correctly). Preserve `yRot`/`xRot` modulo the
  facing delta (rotate yaw by `facingB.toYRot() - facingA.toYRot()`).
- **Items** (`ItemEntity`): same plane test + `teleportTo`, velocity mirrored via §6.2.
- **Falling entities:** vertical component preserved (up shared); horizontal through-component
  re-aimed. A vertical gate (horizontal normal) cannot be crossed by pure vertical motion, so
  "falling straight through" is not a failure mode; entities *pushed* through keep their downward
  speed.

---

## 7. Risks / top-5 failure modes + mitigation

1. **Modrinth compileOnly coordinates fail** (wrong version string / ambiguous SJ number).
   *Mitigation:* `maven.modrinth:immersive-portals-neoforge:6.0.7` and
   `maven.modrinth:sgjourney:QSnNrjQ6` (version ID, not the ambiguous `0.6.56` number), repo
   `https://api.modrinth.com/maven` + `content { includeGroup "maven.modrinth" }`. Flat-jar
   fallback in `libs/` (uncommitted). Verify in wave 2.
2. **IP 6.0.7 API mismatch** (IT 1.20.1 field-writes don't compile). *Mitigation:* setters only
   (§0.1, §5.1), `Portal.ENTITY_TYPE.create`, `createReversePortal`, `removePortals(Predicate)`.
   Already verified against the 6.0.7 source; no `IPRegistry`, no raw `axisW=`/`teleportable=`.
3. **Headless verification limits in this Alpine/musl sandbox.** No display; glibc Temurin won't
   run (musl only) — system `openjdk21-jdk` via apk works. Cannot run a client or launch IP/SJ.
   *Mitigation:* **GameTest server (`runGameTestServer`)** is the test vehicle; keep all logic in
   pure classes (codec, detector, plane/velocity math) unit-tested without rendering. IP/SJ compat
   is written to spec + verified on a real client *outside* this sandbox later.
4. **Rune address instability/collision.** *Mitigation:* seed = FNV-1a over (dim, fixed center);
   center derived from master block (stable). 1.4B address space, birthday bound ~37k gates.
   False address → graceful fail. Duplicate runes rejected at generation only.
5. **IP orphan portals / chunk-loader leaks.** *Mitigation:* single `teardown()` funnel; startup
   `removePortals(p -> "doomgate".equals(p.portalTag))` sweep; chunk loader removed by reference;
   portal map in `SavedData` (not static), keyed by UUID (not address string).

(*Secondary:* SJ compat is a rewrite against a moving API → keep isolated & optional. NeoForge
floor must be ≥21.1.248 for SJ to load. IP 6.0.7 needs Cloth Config at runtime — soft, only when
IP present.)

---

## 8. Module / package breakdown (sequential waves) + cut order

Package root `com.doomgate` (modid `doomgate` after rename; repo currently `vanillagate`).

| Wave | Package / classes | Notes |
|---|---|---|
| **2 scaffold** | `Doomgate.java` (main), `DoomgateConfig`, `init/ModBlocks`, `init/ModItems`, `init/ModBlockEntities`, `init/ModMenuTypes`, `init/ModCreativeTabs`; `build.gradle`, `gradle.properties`, `neoforge.mods.toml` | Pin Neo ≥21.1.248; wire compileOnly IP/SJ maven (soft) |
| **3 ring/socket/horizon + detector** | `block/RingBlock`, `block/RuneLocksocketBlock`, `block/HorizonBlock`(optional), `blockentity/GateBlockEntity`, `multiblock/GateDetector`, `geometry/GateGeometry` (offsets/sockets/frame) | Pure-logic unit tests for `GateGeometry` + detector |
| **4 state machine + codec + registry** | `stargate/GateState`, `address/RuneAddress`, `address/AddressCodec`, `network/GateNetwork` (SavedData), `event/` (NeoForge wiring) | Unit tests for codec round-trip + collision |
| **5 Doom Dialer** | `block/DoomDialerBlock`, `blockentity/DoomDialerBlockEntity`, `menu/DoomDialerMenu`, `client/screen/DoomDialerScreen`, `dialing/DialingSequence` | GUI = primary dial path |
| **6 horizon render + fallback** | `client/render/HorizonRenderer` (green arcane fire), `travel/FallbackTeleporter` | GameTest the plane math / mirror / cooldown |
| **7 IP bridge** | `compat/ip/IPCompat` (isLoaded guard), `compat/ip/PortalBridge` | Bidirectional, chunk loader, sweep |
| **8 recipes/loot/tags/lang/adv + iris** | `data/recipes/*`, `data/loot/*`, tags, `data/lang`, `data/advancements/*`, `block/IrisBlock` | Recipes from §2 |
| **9 SJ compat** | `compat/sgjourney/SJCompat`, `compat/sgjourney/SJConnectionListener` | Rewrite against `api.stargate.Stargate`; optional |

**Cut order if time runs short (first to drop → last):**

1. **Iris** (`iris_block`, §2) — stretch already.
2. **SJ compat** (wave 9) — rewrite against a moving API; lowest value/effort.
3. **`/doomgate` commands** (`dial`/`close`/`list`) — Dialer GUI is primary.
4. **Known-threshold directory browsing** (§3.4) — reduce to "show local address + last-dialed
   peer" if pressed.
5. **Advancement/guide polish** — keep one minimal "how to build" advancement.
6. **Vehicle/passenger full fidelity in fallback** — reduce to players + items if needed.

**Never cut:** geometry/detector, rune codec, `GateNetwork` SavedData, Doom Dialer dialing,
fallback teleport (the "works in plain NeoForge" core), and the bidirectional IP bridge (the
headline seamless-travel feature).

---

## Appendix A — quick reference (builders, don't re-derive)

- Ring: radius 4, 32 `ring_block` + 9 `rune_locksocket`, `round(sqrt(u²+v²))==4`; inner radius 3.5.
- Master = ring cell `(0,-4)`; center `C` = master + (0,+4,0).
- Sockets at 40° from top (§1.2), index 0 = top = PoO lock.
- Runes: 36 (1..36) + PoO (0); address = 6 distinct runes + PoO; seed = FNV-1a(dim, center).
- Learn address: read it off the gate's own Doom Dialer; directory auto-learns peers on connect.
- IP: `Portal.ENTITY_TYPE.create`, setters only, `setPortalTransformation` + `createReversePortal`,
  both `teleportable=false` until kawoosh done, tag `doomgate`, chunk loader radius 2, sweep on
  start, yaw rotation `facingB.toYRot()-facingA.toYRot()` (flip if mirrored).
- Fallback: `dPrev>0 && dCurr<=0` + lateral ≤3.5; `v' = right_B*(v·right_A) + up*(v·up) +
  n_B*(-(v·n_A))`; `STEP_OUT=0.7`; `COOLDOWN_TICKS=20`; IP wins when active (single gate flag).
