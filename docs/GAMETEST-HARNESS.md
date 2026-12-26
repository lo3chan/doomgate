# GameTest Harness (headless)

One trivial GameTest passes headlessly via `runGameTestServer` on this display-less
Alpine sandbox. This doc is the recipe for later waves (gate logic proofs).

## Run it (the proof)

```sh
./gradlew build
timeout 600 ./gradlew runGameTestServer --console=plain
```

Verified log lines (2026-12-26, NeoForge 21.1.248 / MC 1.21.1):

```
[GameTestHooks] Enabled Gametest Namespaces: [doomgate]
[GameTestServer]: Started game test server
[GameTestServer]: 1 tests are now running at position ...
[GameTestRunner]: Running test batch 'defaultBatch:0' (1 tests)...
[GameTestServer]: ========= 1 GAME TESTS COMPLETE IN 432.8 ms ======================
[GameTestServer]: All 1 required tests passed :)
BUILD SUCCESSFUL
```

Negative control (asserting `DIAMOND_BLOCK` where stone was placed) fails as expected:
exit 1, `placedblockispresent failed ... Expected Block of Diamond, got Stone ...
(relative: 1,1,1)`, `1 required tests failed :(`, `Task :runGameTestServer FAILED`.

**Always grep the log for `All .* required tests passed`** — do not trust the exit code
alone: with zero registered tests the server dies with
`IllegalArgumentException: No test functions were given!` yet Gradle can still exit 0
(observed). A failing *required* test does fail the task.

## What exists

| File | Why |
|---|---|
| `src/main/java/io/github/lo3chan/doomgate/gametest/DoomgateGameTests.java` | The test. `@GameTestHolder("doomgate")` + `@GameTest(template="empty")`, places stone at relative (1,1,1), asserts it back, `succeed()`. |
| `src/main/resources/data/doomgate/structure/empty.nbt` | 3x3x3 all-air structure the test runs in. |

No `build.gradle`, `DoomgateMod`, or config changes were needed (see "Why not
testframework" below). The scaffold's run wiring already sets
`-Dneoforge.enabledGameTestNamespaces=doomgate` on `client`/`server`/`gameTestServer`
runs, identical to Stargate Journey's template wiring.

## Registration chain (NeoForge 1.21.1, verified in jars/sources)

1. `runGameTestServer` launches GameTestServer with `-Dneoforge.gameTestServer=true`
   and `neoforge.enabledGameTestNamespaces=doomgate`.
2. `GameTestHooks.registerGametests()` fires `RegisterGameTestsEvent`, then scans all
   mod files for `@GameTestHolder` classes and collects their methods.
3. `GameTestRegistry.register(method, enabledNamespaces)` keeps a `@GameTest` method
   only if its template namespace (`@GameTest.templateNamespace`, else the holder
   value, else `minecraft`) is in the enabled set — hence `@GameTestHolder("doomgate")`.
4. Test name = `<class simple name lower>.<method lower>` (e.g.
   `doomgategametests.placedblockispresent`). Structure id = `<ns>:<template>`,
   prefixed with `<class lower>.` unless `@PrefixGameTestTemplate(false)` — we use
   `false`, so `template="empty"` → `doomgate:empty`.
5. Structure lookup (`StructureTemplateManager`): generated dir → IDE test-structures
   dir → datapack resource `data/<ns>/structure/<path>.nbt`. Ours is the last one.

No event-handler class and no `@Mod`-class edit are required for this path.

## Why `src/main`, not `src/test`

`runGameTestServer` only depends on the main sourceSet (`compileJava`); the mod
coordinates in the run log are `build/classes/java/main` + `build/resources/main`
only. A class under `src/test/java` compiles fine (SJ's JUnit tests live there) but
is **not** on the GameTestServer run. Headless gametests therefore live in
`src/main/java/io/github/lo3chan/doomgate/gametest/`. They are inert in normal play:
gametests register only when the gametest system is enabled (GameTestServer run, IDE,
or `-Dneoforge.enableGameTest=true`), and never in production.

## Why not the testframework (`@TestHolder` / `@EmptyTemplate`)

The `net.neoforged:testframework` dependency is already declared
(`testImplementation`, same line as SJ) and its `@EmptyTemplate` dynamic structures
would avoid a binary `.nbt`. But using it from our mod jar requires creating and
init-ing a framework (`FrameworkConfiguration...create()` + `init(bus, container)`)
from the `@Mod` constructor or an `@OnInit` hook — i.e. editing `DoomgateMod`, which
is owned by another wave. The vanilla `@GameTestHolder` path needs no mod-class
wiring and no build change, so it is the wave-2e harness. Revisit testframework when
`DoomgateMod` wiring is in scope; the build dep line already exists.

SJ finding: SJ's build wiring is the template we mirror (testframework dep,
`enabledGameTestNamespaces` on all runs, `gameTestServer` run, `unitTest` block), but
SJ ships **zero** GameTests — its `src/test` contains pure JUnit tests only. There is
no SJ gametest code or structure to copy.

## Adding a test

1. Add a `public static void myTest(GameTestHelper helper)` method to a
   `@GameTestHolder("doomgate")` class in the `gametest` package, annotated
   `@GameTest(template = "empty", timeoutTicks = 200)` (increase ticks for multi-step
   tests; default 100).
2. Coordinates are **relative to the structure origin** (0,0,0 = structure corner).
   `helper.setBlock(x,y,z,block)`, `helper.getBlockState(pos)`,
   `helper.assertBlockPresent(block,x,y,z)`, `helper.assertTrue(cond,msg)`,
   `helper.succeed()` / `helper.succeedWhen(runnable)` /
   `helper.startSequence().thenWaitUntil(ticks, runnable).thenSucceed()`.
   Throwing `GameTestAssertException` (assertions do) fails the test immediately.
3. Reuse `empty` (3x3x3 air) for tests that build their own blocks; add a new
   structure only when the *pre-placed* world matters — see below.
4. Run, and grep the log for the pass line. A required test failing exits Gradle 1.

## Structure files

`empty.nbt` is gzip-compressed NBT, root compound:

- `DataVersion` int `3955` (MC 1.21.1 world version — bump with the MC version)
- `size` int-list `[3,3,3]`
- `palettes` list-of-list with one palette `[{Name:"minecraft:air"}]`
- `blocks` `[]`, `entities` `[]`

(it was generated by a short Python NBT writer; any valid structure exported in-game
with a structure block into `data/doomgate/structure/<name>.nbt` works the same way —
binary `.nbt` is what the loader reads from datapacks in 1.21.1. The
`gameteststructures/*.snbt` dir is an IDE-only `minecraft`-namespace fallback; don't
rely on it headlessly.)

## What headless GameTests can / cannot prove here

Can prove (server-side, no display needed):

- Server boot + mod registration, world ticking, block set/read-back (this test)
- Gate/block placement, block-entity state, redstone, entity teleport/loading logic
  on the server, config values as seen by server code, commands, recipes/loot if exercised

Cannot prove:

- Any rendering: gate iris/wormhole visuals, Immersive Portals client-side portal
  rendering, models/textures, HUD, screens — needs a client run or manual/Quest checks
- Client input, keybinds, mouse/gamepad aim, packet handling *as rendered*
- Visual placement/aspect on a real client (server positions can be right while the
  picture is wrong)

Rule of thumb for later waves: GameTest = server truth; a human/client capture =
visual truth. Both, not either.
