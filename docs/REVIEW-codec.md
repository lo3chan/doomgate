# Review — Wave 4a address codec (`c89a4d7`) vs SPEC §6

**Reviewer:** Hy4.1-flash ("Hy", cross-checking Muse's codec)
**Scope:** `SPEC.md` §6 (6.1, 6.2 pseudocode, 6.3 collision bound, 6.4), commit `c89a4d7` (`git show c89a4d7`), current `src/main/java/io/github/lo3chan/doomgate/address/{RuneAddress,AddressCodec}.java`, `src/test/java/io/github/lo3chan/doomgate/address/AddressCodecTest.java`.
**Overall verdict:** **APPROVE implementation; 7 SPEC §6.2 errata required** (2 MAJOR, 3 MINOR, 2 NIT). No implementation blocker, no code changes requested. The codec is a literal, byte-for-byte-faithful realization of §6.2's mixing/draw algorithm plus the uniquely correct PoO parse fix. The remaining risk is *spec text* (§6.2 `parse` is unimplementable verbatim) and *caller discipline* on the two-layer parse API.

---

## 1. Verdict table

| # | Check | Verdict | File:line | Severity | Finding |
|---|---|---|---|---|---|
| 1 | FNV_OFFSET / FNV_PRIME / `mix` | OK | `AddressCodec.java:60-63,72-74` | — | Exact `0xcbf29ce484222325L` / `0x100000001b3L`, `(h ^ v) * FNV_PRIME` with 64-bit wraparound. |
| 2 | Seed field order (ns, path, x, y, z) | OK | `AddressCodec.java:83-93` | — | Exact §6.2 order; 20,000 randomized inputs matched an independent literal-pseudocode reference with 0 seed mismatches. |
| 3 | Hash width / sign extension | OK | `AddressCodec.java:87-91`, javadoc `16-24` | — | Java binary numeric promotion widens `int` (`String.hashCode`, coords) to `long` with sign extension; identical to pseudocode. Negative coords/hashes handled. |
| 4 | `Random(seed)` + distinct-rune draw | OK | `AddressCodec.java:102-114,117-124` | — | `new java.util.Random(seed)` (48-bit LCG), `nextInt(36)+1` rejection sampling, `containsPrevious` checks slots `0..i-1` only, `runes[6]=0`. 20,000 random encodings matched reference with 0 mismatches. |
| 5 | Golden values | OK | `AddressCodecTest.java:48-58` | — | Independently recomputed from literal §6.2 pseudocode: `seed("minecraft","overworld",0,64,0) = -2910932091394540090`, `encode(...) = 8-29-27-10-3-1-0`, `encode(...,100,64,-200) = 9-18-16-35-6-19-0`. Locks ORDER, not merely current output (see §4.1 caveat). |
| 6 | PoO parse bug correction | OK | `AddressCodec.java:37-41,176-185`; `RuneAddress.java:19-21` | — | §6.2 line 190 `v < 1 \|\| v > 36 \|\| (i == 6 && v != 0)` rejects `0` at index 6, so canonical PoO-last strings can never parse. Corrected to "first six `1..36`, last exactly `0`" — **uniquely correct** given §6.1 + §6.4 (see §2.1). |
| 7 | Duplicate rune layering | OK (with caller contract) | `AddressCodec.java:43-51,142-149,160-190`; `RuneAddress.java:15-35,126-154` | MINOR | Strict `RuneAddress.parse`/ctor/`isValid` vs lenient `AddressCodec.parseDialString` satisfies both §6.1 invariants and §6.4 dial-failure semantics, *provided* Wave-4b checks `isValid`/registry after `parseDialString`. See §2.2. |
| 8 | `RuneAddress` immutability / no mutable leak | OK | `RuneAddress.java:41,55,64-70,103-114` | — | `final` class, `private final int[]`, clone on ctor input and on `runes()` output, `rune(i)` bounds-checked. No static mutable state. |
| 9 | Constructor validation completeness | OK | `RuneAddress.java:64-70,77-100` | — | Shared `validationError` covers null, length != 7, last != 0, first six `1..36`, pairwise distinct (`boolean[37]`); shared by `AddressCodec.isValid(int[])` so the two cannot drift. Null throws `IllegalArgumentException` (safe deviation from pseudocode NPE). |
| 10 | `equals`/`hashCode`/`toString`/round-trip | OK | `RuneAddress.java:182-209`, `126-163` | — | `Arrays.equals`/`hashCode`, canonical decimal `x-y-...-0`, strict `parse` is exact inverse (token canonicality + range + distinct + PoO), `tryParse` non-throwing. 500 round-trips pass. |
| 11 | Canonical-token strictness coverage | OK (nit gaps) | `AddressCodecTest.java:206-236` | NIT | Leading zeros (`"01-..."`, `"00"`), signs (`"+1-..."`), leading/trailing whitespace, empty tokens, wrong arity, out-of-range, duplicates, misplaced PoO all tested. Untested but handled: negative first token (`"-1-..."`), tab/newline, non-ASCII digits, overflow-length token (`"999999999999-..."`). |
| 12 | `isValid(RuneAddress)` heap cost | OK | `AddressCodec.java:132-134` | NIT | Calls `address.runes()` (defensive clone) just to validate; a package-private raw accessor would avoid a 7-int allocation per check. Not a correctness issue. |
| 13 | Golden-seed lock quality | ISSUE (weak-by-construction, mitigated) | `AddressCodecTest.java:48-58` | NIT | Golden was "obtained from the pseudocode-faithful implementation" (test comment), i.e. snapshots current output; it would lock an *implementer's* bug. Independently verified against literal §6.2 here, so values are genuinely spec-faithful. Recommend SPEC §6.2 publish these goldens as contract (erratum E7). |
| 14 | 1-block-over neighbours | OK | `AddressCodecTest.java:127-147` | — | 6 bases × 6 axis neighbours = 36 pairs, all distinct; includes ±30,000,000 coords. Independent check: 5,000 random centers × 6 dirs = 30,000 pairs, 0 collisions (expected ≈ 2.1e-5). Nit: test uses `minecraft:overworld` only and cannot prove *every* center is collision-free (inherent to hashing). |
| 15 | Collision audit soundness | OK | `AddressCodecTest.java:164-199` | — | `Random(42)`, 5,000 distinct centers, `excessDuplicates <= 1`. Recomputed: `N = 1,402,410,240`, expected colliding pairs `λ = 5000·4999/(2N) ≈ 0.0089114`, `P(≥1) ≈ 0.8874%`; observed 0 both in the test and in independent reproduction. Threshold ≤1 is ~112× `λ` (gross-breakage smoke test, not a tight statistical bound); fully deterministic (Javadoc-specified `Random`/`String.hashCode`), so non-flaky. Note: `Set<RuneAddress>` relies on `equals`/`hashCode` being correct, which separate tests cover. |
| 16 | Dimension sensitivity | OK (thin) | `AddressCodecTest.java:150-157` | NIT | 3 dims × 1 center. Independent check confirmed namespace-only difference changes address (`minecraft:overworld` vs `other:overworld` at `(0,64,0)`: `8-29-27-10-3-1-0` vs `26-24-31-35-16-19-0`). Suggest multi-center + ns-only/path-only assertions. |
| 17 | Zero Minecraft imports | OK | all 3 files; `javap -c -p` on both main classes | — | Only `java.util.*` and `org.junit.jupiter.*`; no `net.minecraft`/`net.neoforged` in source or bytecode constants. `"minecraft"` appears only as a test string literal. |
| 18 | Wave-4b `ConnectionManager` usability | OK | `AddressCodec.java:53-55,83,102` | — | Stateless primitive signature `encode(String dimNamespace, String dimPath, int x, int y, int z)` → `RuneAddress` is directly usable by Wave-4b via `dim.location().getNamespace()`, `.getPath()`, `pos.getX()/getY()/getZ()`. Crucially, `RuneAddress` gives Wave-4b a typed value for `DoomgateSavedData` keys. SPEC §6.2 still states the MC-typed pseudocode signature (erratum E3). |
| 19 | SPEC §6.2 errata | ISSUE | `SPEC.md:162,164,173,177,184,190,193` | MAJOR×2, MINOR×3, NIT×2 | 7 corrections needed; see §5. |

---

## 2. Adversarial judgments

### 2.1 Is "first six `1..36`, last `== 0`" the uniquely correct PoO parse fix?

**Yes.** §6.1 defines exactly two symbol classes: 36 runes with ids `1..36`, and rune `0` = PoO, always 7th/last. §6.2's header comment `// 7 tokens, 0..36, last == 0` and its own `(i == 6 && v != 0)` clause both require index 6 to be `0`; the stray `v < 1` is the only clause rejecting it. Any alternative fix fails a spec invariant:

- Relaxing `v < 1` to `v < 0` globally admits `0` in slots 0..5 (a second PoO, violates §6.1 "6 distinct runes (1..36)").
- Special-casing only index 6 to allow `0` but also `1..36` violates "last == 0".
- Rejecting `0` everywhere (verbatim pseudocode) makes every canonical address string unparseable and violates §6.4's learning/dialing requirements.

Therefore `i < 6 ? (v < 1 || v > 36) : (v != 0)` is the unique fix consistent with §6.1, §6.2's stated shape, and §6.4. Muse identified and fixed it correctly in `parseDialString` (`AddressCodec.java:179-185`).

### 2.2 Duplicate layering vs §6.1 invariants and §6.4 dial-failure semantics

§6.1 says an *address* is 6 distinct runes + PoO; §6.2's `parse` comment says duplicate non-PoO runes "parse OK, never match a real gate"; §6.4 says dialing an "unknown / duplicate-rune address" fails with crimson socket flash, hiss, `No gate answers that address.`, buffer cleared, no connection/teleport.

Muse's two layers are consistent with all three:
- **Value layer** (`RuneAddress` ctor, `parse`, `tryParse`, `AddressCodec.isValid`): enforces all §6.1 invariants; no `RuneAddress` instance can ever contain duplicates or a non-PoO last slot, so saved/known directory entries and canonical strings cannot represent a malformed address.
- **Syntactic dial layer** (`parseDialString`): parses exactly the §6.2 token grammar (`Integer.parseInt`, so leading zeros/`+` are tolerated lexically as in the pseudocode), **does not sort, deduplicate, or canonicalize**, and returns the raw `int[]`. Duplicates parse `true` but `isValid(out) == false` and `new RuneAddress(out)` throws `IllegalArgumentException`; no registered gate can match such a buffer. Dialing therefore fails as an invalid/unknown address with the §6.4 outcome.

**Residual risk (MINOR):** two public parse methods with different duplicate semantics create a caller trap. If Wave-4b treats `parseDialString(...) == true` as "valid address" and skips `isValid` + registry lookup, duplicates reach `DIALING` before failing (still no connection/teleport, but potentially the wrong error path). Contract for Wave-4b: `parseDialString` → `isValid(out)` → registry lookup (or use `RuneAddress.tryParse` directly for strict canonical input). SPEC §6.2/§6.4 should name this explicitly (errata E2, E6).

### 2.3 Full deviation ledger (implementation vs §6.2 pseudocode)

| §6.2 line | Deviation in `c89a4d7` | Classification |
|---|---|---|
| `FNV_OFFSET`, `FNV_PRIME`, `mix` | none | — |
| `seed(ResourceLocation, BlockPos)` | primitive signature `seed(String, String, int, int, int)`; null strings → NPE via `requireNonNull` | intentional MC-free API (documented javadoc:53-55); equivalent behavior |
| `h = mix(h, ...)` widening | none (int→long sign-extension, 5 fields in order) | — |
| `new Random(seed)` / `nextInt(36)+1` / `contains(runes,i,c)` | none; `containsPrevious` = prior slots `0..i-1` | disambiguation of implicit helper (documented javadoc:27-30) |
| `runes[6] = 0` | none; returns `RuneAddress` (defensive clone) instead of raw `int[7]` | typed, immutable return; matches shape |
| `parse` range test `v < 1 \|\| v > 36 \|\| (i == 6 && v != 0)` | `i < 6 ? (v < 1 \|\| v > 36) : (v != 0)` | **intentional bug fix**, uniquely correct (§2.1) |
| `parse` duplicate comment | duplicates rejected in `RuneAddress.parse`/ctor/`isValid`, accepted only in `AddressCodec.parseDialString` | layering satisfying §6.1 + §6.4 (§2.2) |
| `parse(String s, int[] out)` | null/`out.length < 7` → `false`; `out` written only on success via `tmp` + `arraycopy` | defensive hardening; accepted inputs unchanged (documented javadoc:151-156) |
| `Integer.parseInt` token leniency | retained in `parseDialString`; tightened to canonical decimal tokens in `RuneAddress.parse` | strict canonical inverse of `toString()`; no §6.2 conflict |

---

## 3. Test verdict (own run)

- **Path used:** `./gradlew test --offline --console=plain` in `/workspace/smoke/vanilla-stargate`. The reported Wave-3 "Registry is already frozen" breakage was **not present** in the current tree; no JUnit-console workaround was needed.
- **Result:** `BUILD SUCCESSFUL in 15s`; `build/test-results/test/*.xml`: **25 tests, 0 failures, 0 errors, 0 skipped** — `AddressCodecTest` **12/12**, `GateGeometryTest` 8/8, `RingLayoutTest` 5/5.
- **Independent verification (outside repo):** compiled a literal §6.2 reference implementation against the built classes; 20,000 random `(dimNs, dimPath, x, y, z)` inputs produced **0 seed mismatches and 0 encode mismatches**, confirming golden values and mixing order. Reproduced `Random(42)` 5,000-center audit (0 collisions; `λ ≈ 0.0089114`, `P(≥1) ≈ 0.8874%`) and checked 30,000 1-block-over neighbour pairs (0 collisions).

---

## 4. Test-quality notes

1. **Golden lock (NIT):** `goldenValuesLockSeedAndMixingOrder` (lines 48-58) embeds one seed and two address strings derived from the implementation under test. A golden that only snapshots current behavior is weak — it cannot catch a systematic error made before the snapshot. Here it is sound because I independently recomputed those exact values from literal §6.2 pseudocode; publishing the vectors in SPEC §6.2 turns them into a true contract (erratum E7).
2. **1-block-over (OK):** 36 directed neighbour pairs covering negative/extreme coordinates; complement verified over 30,000 pairs independently.
3. **Collision audit (OK):** seeded, non-flaky, deduplicated center generation, correct §6.3 math in comments, threshold ~112× expected pair count — appropriate as a gross-regression guard, not a proof of collision-freedom (which hashing cannot provide).
4. **Dim sensitivity (NIT):** only 3 dims on 1 center; add multi-center and ns-only/path-only cases.

---

## 5. SPEC §6.2 errata (for orchestrator to patch `SPEC.md` later)

**E1 — MAJOR (`SPEC.md:184,190`): unparseable PoO; exact pseudocode fix.**
Line 184 header: `// 7 tokens, 0..36, last == 0` → `// 7 tokens: first six 1..36 (duplicates permitted at this syntactic layer), last == 0`.
Line 190:
```diff
-        if (v < 1 || v > 36 || (i == 6 && v != 0)) return false;
+        if (i < 6 ? (v < 1 || v > 36) : (v != 0)) return false;
```
Reason: `v < 1` rejects PoO `0` at index 6, so `"12-34-5-8-21-30-0"` (§6.1 canonical example) can never parse. This is the unique fix consistent with §6.1/§6.4.

**E2 — MAJOR (`SPEC.md:193`): name the duplicate-validation layer explicitly.**
Line 193 comment:
```diff
-    return true;                                // duplicate non-PoO runes: parse OK, never match a real gate
+    return true;   // syntactic layer only: duplicates parse OK; caller MUST gate with
+                   // isValid(out) / registry lookup so duplicates fail per §6.4,
+                   // as crimson socket flash + "No gate answers that address."
+                   // Never sort/dedup/canonicalize dialed input.
```
Add to §6.2 after the `parse` block:
```java
static boolean isValid(int[] runes) {          // §6.1 invariant for real-gate-shaped values
    if (runes == null || runes.length != 7 || runes[6] != 0) return false;
    boolean[] seen = new boolean[37];
    for (int i = 0; i < 6; i++) {
        int v = runes[i];
        if (v < 1 || v > 36 || seen[v]) return false;
        seen[v] = true;
    }
    return true;
}
```
State that `RuneAddress`/stored-known-address `parse` is the strict canonical inverse of `toString()` (rejects duplicates and non-canonical tokens), while raw dialed input uses `parse` + `isValid`/registry lookup.

**E3 — MINOR (`SPEC.md:162,172`): primitive adapter signature.**
Note that the pure-Java codec (zero MC imports, Wave-4 unit-testable) implements:
```java
static long seed(String dimNamespace, String dimPath, int x, int y, int z);
static RuneAddress encode(String dimNamespace, String dimPath, int x, int y, int z);
```
Wave-4b adapters derive primitives from `ResourceLocation`/`BlockPos` (`dim.location().getNamespace()`, `dim.location().getPath()`, `centerBlock.getX()/getY()/getZ()`); the `ResourceLocation`/`BlockPos` pseudocode signature remains the semantic contract.

**E4 — MINOR (`SPEC.md:164,173`): correct determinism attribution.**
`String.hashCode` and `java.util.Random`'s 48-bit LCG are **Javadoc-specified** (`java.lang.String#hashCode()`, `java.util.Random`), not JLS-specified. Change both comments from "JLS-specified" to "Javadoc-specified/stable across JVMs". (`Random.nextInt`'s contract is Javadoc-specified too.) Also note the 64-bit seed is truncated to 48 bits by `Random(long)` — negligible vs §6.3's `1.4e9` address space for survival-world gate counts.

**E5 — MINOR (`SPEC.md:177`): define the implicit `contains` helper.**
`contains(runes, i, c)` = `∃ j ∈ [0, i) : runes[j] == c` (previously drawn slots only); rejection sampling with no order-dependent nonce (§6.4).

**E6 — NIT (`SPEC.md:184-194`): `out`-buffer contract and token leniency.**
Specify `s == null || out == null || out.length < 7` → `false`; on `false` leave `out` untouched; on `true` write exactly `out[0..6]`. Note `Integer.parseInt` tolerates `+`/leading zeros at the syntactic layer; only `RuneAddress.parse` (strict canonical inverse of `toString()`) rejects them.

**E7 — NIT (`SPEC.md:155-195`): publish verified golden vectors to lock §6.2 order.**
```
seed("minecraft", "overworld", 0, 64, 0)             = -2910932091394540090L
encode("minecraft", "overworld", 0, 64, 0)           = "8-29-27-10-3-1-0"
encode("minecraft", "overworld", 100, 64, -200)      = "9-18-16-35-6-19-0"
```
Independently derived from literal §6.2 pseudocode; turns `AddressCodecTest.goldenValuesLockSeedAndMixingOrder` into a real spec contract rather than a self-snapshot.

---

## 6. Worst issue

**SPEC.md:190 (MAJOR, spec not implementation):** §6.2's verbatim `parse` rejects PoO `0` at index 6, making every canonical §6.1 address unparseable. `c89a4d7` already applies the uniquely correct fix in `AddressCodec.parseDialString` and `RuneAddress.parse`, but any builder implementing §6.2 verbatim (e.g. Dialer/SavedData code in later waves) will hit this bug until E1 is patched. Secondary concern: Wave-4b must call `isValid`/registry lookup after `parseDialString` so duplicate dial input fails per §6.4 (E2).
