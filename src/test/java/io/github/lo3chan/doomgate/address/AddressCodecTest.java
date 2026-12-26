package io.github.lo3chan.doomgate.address;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Pure-JUnit tests for the SPEC §6 FNV-1a codec (no Minecraft bootstrap).
 * Every sample is generated from a fixed-seed {@link Random} and
 * {@code java.util.Random} / {@code String.hashCode} are JLS-specified, so
 * all assertions are deterministic across JVMs and runs.
 */
class AddressCodecTest {

    private static final String[][] DIMS = {
        {"minecraft", "overworld"},
        {"minecraft", "the_nether"},
        {"minecraft", "the_end"},
    };

    // ------------------------------------------------------------------
    // Determinism + golden values (§6.2 mixing order is pinned)
    // ------------------------------------------------------------------

    @Test
    void determinismSameInputSameAddress() {
        // AddressCodec is stateless: two independent encode calls (as if
        // from two instances / two detection events) must agree exactly.
        for (String[] dim : DIMS) {
            RuneAddress first = AddressCodec.encode(dim[0], dim[1], 100, 64, -200);
            RuneAddress second = AddressCodec.encode(dim[0], dim[1], 100, 64, -200);
            assertEquals(first, second);
            assertEquals(first.hashCode(), second.hashCode());
            assertEquals(first.toString(), second.toString());
        }
    }

    @Test
    void goldenValuesLockSeedAndMixingOrder() {
        // Field order ns.hashCode, path.hashCode, x, y, z (§6.2), values
        // obtained from the pseudocode-faithful implementation. Any change
        // to mixing order, widening, or the draw loop breaks these.
        assertEquals(-2910932091394540090L,
                AddressCodec.seed("minecraft", "overworld", 0, 64, 0));
        assertEquals("8-29-27-10-3-1-0",
                AddressCodec.encode("minecraft", "overworld", 0, 64, 0).toString());
        assertEquals("9-18-16-35-6-19-0",
                AddressCodec.encode("minecraft", "overworld", 100, 64, -200).toString());
    }

    @Test
    void nullDimensionRejected() {
        assertThrows(NullPointerException.class,
                () -> AddressCodec.encode(null, "overworld", 0, 64, 0));
        assertThrows(NullPointerException.class,
                () -> AddressCodec.encode("minecraft", null, 0, 64, 0));
        assertThrows(NullPointerException.class,
                () -> AddressCodec.seed(null, null, 0, 64, 0));
    }

    // ------------------------------------------------------------------
    // Shape invariants over a seeded sample (≥2000 centers)
    // ------------------------------------------------------------------

    @Test
    void shapeInvariantsOverSeededSample() {
        Random rng = new Random(20261226L);
        int samples = 2048;
        for (int i = 0; i < samples; i++) {
            String[] dim = DIMS[i % DIMS.length];
            int x = rng.nextInt(200_001) - 100_000;
            int y = rng.nextInt(1025) - 512;
            int z = rng.nextInt(200_001) - 100_000;
            RuneAddress address = AddressCodec.encode(dim[0], dim[1], x, y, z);

            int[] runes = address.runes();
            assertEquals(RuneAddress.LENGTH, runes.length);
            assertEquals(RuneAddress.POINT_OF_ORIGIN, runes[6], "PoO must be 0 last: " + address);
            Set<Integer> firstSix = new HashSet<>();
            for (int r = 0; r < RuneAddress.RUNE_COUNT; r++) {
                assertTrue(runes[r] >= 1 && runes[r] <= 36,
                        "rune out of 1..36 at index " + r + ": " + address);
                assertTrue(firstSix.add(runes[r]),
                        "duplicate rune at index " + r + ": " + address);
            }
            assertTrue(AddressCodec.isValid(address), "encoded address must validate: " + address);
            assertTrue(AddressCodec.isValid(runes));
        }
    }

    @Test
    void canonicalRoundTrip() {
        // SPEC §6.1 example shape, plus a seeded sample.
        assertEquals("12-34-5-8-21-30-0",
                RuneAddress.parse("12-34-5-8-21-30-0").toString());
        assertEquals(new RuneAddress(new int[] {12, 34, 5, 8, 21, 30, 0}),
                RuneAddress.parse("12-34-5-8-21-30-0"));

        Random rng = new Random(777L);
        for (int i = 0; i < 500; i++) {
            String[] dim = DIMS[i % DIMS.length];
            RuneAddress original = AddressCodec.encode(dim[0], dim[1],
                    rng.nextInt(200_001) - 100_000,
                    rng.nextInt(1025) - 512,
                    rng.nextInt(200_001) - 100_000);
            RuneAddress parsed = RuneAddress.parse(original.toString());
            assertEquals(original, parsed);
            assertEquals(original.hashCode(), parsed.hashCode());
            assertEquals(original, RuneAddress.tryParse(original.toString()).orElseThrow());
        }
    }

    // ------------------------------------------------------------------
    // 1-block-over (§6.4) and dimension sensitivity
    // ------------------------------------------------------------------

    @Test
    void oneBlockShiftChangesAddressForAllSixNeighbours() {
        int[][] bases = {
            {0, 64, 0},
            {1, 64, 1},
            {-512, 70, 2048},
            {12345, -32, -6789},
            {30_000_000, 320, -30_000_000},
            {-30_000_000, -64, 30_000_000},
        };
        int[][] dirs = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        for (int[] base : bases) {
            RuneAddress atBase = AddressCodec.encode("minecraft", "overworld", base[0], base[1], base[2]);
            for (int[] d : dirs) {
                RuneAddress neighbour = AddressCodec.encode("minecraft", "overworld",
                        base[0] + d[0], base[1] + d[1], base[2] + d[2]);
                assertNotEquals(atBase, neighbour,
                        "1-block shift must change address from " + atBase + " base="
                                + List.of(base[0], base[1], base[2]) + " dir=" + List.of(d[0], d[1], d[2]));
            }
        }
    }

    @Test
    void dimensionsProduceDifferentAddressesForSameCenter() {
        RuneAddress overworld = AddressCodec.encode("minecraft", "overworld", 100, 64, -200);
        RuneAddress nether = AddressCodec.encode("minecraft", "the_nether", 100, 64, -200);
        RuneAddress end = AddressCodec.encode("minecraft", "the_end", 100, 64, -200);
        assertNotEquals(overworld, nether);
        assertNotEquals(overworld, end);
        assertNotEquals(nether, end);
    }

    // ------------------------------------------------------------------
    // Collision audit (§6.3 bound, fixed seed — non-flaky by construction)
    // ------------------------------------------------------------------

    @Test
    void collisionAuditSeeded5000() {
        // Address space N = 36P6 = 1,402,410,240 (§6.3). For n = 5000
        // distinct centers the expected number of colliding pairs is
        // n(n-1)/(2N) ≈ 0.0089 (P(≥1 collision) ≈ 0.89%; §6.3 table:
        // 0.0356% at n=1000, 3.502% at n=10000). We assert excess
        // duplicates (5000 − distinct addresses) ≤ 1: >100× the expected
        // pair count, yet any grossly broken mix (e.g. ignoring a field)
        // would produce thousands. Observed for this fixed seed: 0.
        //
        // Non-flaky: inputs come from Random(42) with JLS-specified
        // nextInt, centers are de-duplicated deterministically, and both
        // String.hashCode and java.util.Random are specification-fixed —
        // so the generated centers and their addresses are identical on
        // every JVM. SPEC §16's warning was against *unseeded* audits.
        assertEquals(1_402_410_240L, AddressCodec.ADDRESS_SPACE);

        Random rng = new Random(42);
        Set<String> centres = new HashSet<>();
        Set<RuneAddress> addresses = new HashSet<>();
        while (centres.size() < 5000) {
            int x = rng.nextInt(60_000_001) - 30_000_000;
            int y = rng.nextInt(385) - 64;
            int z = rng.nextInt(60_000_001) - 30_000_000;
            String[] dim = DIMS[rng.nextInt(3)];
            String key = dim[0] + ":" + dim[1] + "," + x + "," + y + "," + z;
            if (!centres.add(key)) {
                continue; // same gate spot again: not an address collision
            }
            addresses.add(AddressCodec.encode(dim[0], dim[1], x, y, z));
        }
        int excessDuplicates = centres.size() - addresses.size();
        assertEquals(5000, centres.size());
        assertTrue(excessDuplicates <= 1,
                "excess duplicate addresses = " + excessDuplicates
                        + " (distinct=" + addresses.size() + " of 5000), bound is ≤1");
    }

    // ------------------------------------------------------------------
    // Strict parse / constructor rejection (§6.1 invariants)
    // ------------------------------------------------------------------

    @Test
    void strictParseRejectsMalformedStrings() {
        assertThrows(IllegalArgumentException.class, () -> RuneAddress.parse(null));
        assertTrue(RuneAddress.tryParse(null).isEmpty());

        List<String> malformed = List.of(
                "",                          // empty
                "1-2-3-4-5-6",               // 6 tokens
                "1-2-3-4-5-6-0-7",           // 8 tokens
                "0-2-3-4-5-6-0",             // PoO in first six
                "1-2-3-4-5-0-0",             // 0 at index 5
                "1-2-3-4-5-6-7",             // last not PoO
                "1-2-3-4-5-6-36",            // last in range but not PoO
                "1-2-3-4-5-37-0",            // rune > 36
                "1-2-3-4-5-99-0",            // rune >> 36
                "5-5-3-4-6-7-0",             // duplicate rune
                "1-1-1-1-1-1-0",             // all duplicates
                "a-2-3-4-5-6-0",             // non-numeric
                "1--3-4-5-6-0",              // empty token
                "1-2-3-4-5-6-",              // trailing empty token
                "01-2-3-4-5-6-0",            // leading zero (non-canonical)
                "1-2-3-4-5-6-00",            // non-canonical PoO token
                "+1-2-3-4-5-6-0",            // sign (non-canonical)
                " 1-2-3-4-5-6-0",            // whitespace (non-canonical)
                "1-2-3-4-5-6-0 ");            // trailing whitespace
        for (String bad : malformed) {
            assertThrows(IllegalArgumentException.class, () -> RuneAddress.parse(bad),
                    "must reject: \"" + bad + "\"");
            assertTrue(RuneAddress.tryParse(bad).isEmpty(),
                    "tryParse must be empty for: \"" + bad + "\"");
        }
    }

    @Test
    void constructorAndIsValidRejectInvalidRuneArrays() {
        assertThrows(IllegalArgumentException.class, () -> new RuneAddress(null));
        assertThrows(IllegalArgumentException.class,
                () -> new RuneAddress(new int[] {1, 2, 3, 4, 5, 6}));
        assertThrows(IllegalArgumentException.class,
                () -> new RuneAddress(new int[] {1, 2, 3, 4, 5, 6, 0, 7}));
        assertThrows(IllegalArgumentException.class,
                () -> new RuneAddress(new int[] {1, 2, 3, 4, 5, 6, 7}));   // PoO not last
        assertThrows(IllegalArgumentException.class,
                () -> new RuneAddress(new int[] {0, 2, 3, 4, 5, 6, 0}));   // 0 in first six
        assertThrows(IllegalArgumentException.class,
                () -> new RuneAddress(new int[] {1, 2, 3, 4, 5, 37, 0}));  // > 36
        assertThrows(IllegalArgumentException.class,
                () -> new RuneAddress(new int[] {5, 5, 3, 4, 6, 7, 0}));   // duplicate

        assertFalse(AddressCodec.isValid((RuneAddress) null));
        assertFalse(AddressCodec.isValid((int[]) null));
        assertFalse(AddressCodec.isValid(new int[] {5, 5, 3, 4, 6, 7, 0}));
        assertFalse(AddressCodec.isValid(new int[] {0, 2, 3, 4, 5, 6, 0}));
        assertFalse(AddressCodec.isValid(new int[] {1, 2, 3, 4, 5, 6, 7}));
        assertTrue(AddressCodec.isValid(new int[] {12, 34, 5, 8, 21, 30, 0}));
    }

    // ------------------------------------------------------------------
    // SPEC §6.2 syntactic dial parse (corrected PoO bug; duplicates parse
    // but are not valid — §6.2 comment + §6.4)
    // ------------------------------------------------------------------

    @Test
    void parseDialStringCorrectedSpecLayer() {
        int[] out = new int[7];
        // Canonical example parses: regression for the §6.2 verbatim bug
        // where "v < 1" rejected PoO 0 at index 6.
        assertTrue(AddressCodec.parseDialString("12-34-5-8-21-30-0", out));
        assertArrayEquals(new int[] {12, 34, 5, 8, 21, 30, 0}, out);
        assertTrue(AddressCodec.isValid(out));

        // Duplicates: syntactically OK per §6.2 comment, never a real gate.
        assertTrue(AddressCodec.parseDialString("5-5-3-4-6-7-0", out));
        assertArrayEquals(new int[] {5, 5, 3, 4, 6, 7, 0}, out);
        assertFalse(AddressCodec.isValid(out));
        int[] dup = out.clone();
        assertThrows(IllegalArgumentException.class, () -> new RuneAddress(dup));

        // Syntactic rejections.
        assertFalse(AddressCodec.parseDialString("0-2-3-4-5-6-0", out));   // 0 in first six
        assertFalse(AddressCodec.parseDialString("1-2-3-4-5-6-7", out));   // last not PoO
        assertFalse(AddressCodec.parseDialString("1-2-3-4-5-37-0", out));  // > 36
        assertFalse(AddressCodec.parseDialString("1-2-3-4-5-6", out));     // 6 tokens
        assertFalse(AddressCodec.parseDialString("a-2-3-4-5-6-0", out));   // non-numeric
        assertFalse(AddressCodec.parseDialString(null, out));
        assertFalse(AddressCodec.parseDialString("1-2-3-4-5-6-0", null));
        assertFalse(AddressCodec.parseDialString("1-2-3-4-5-6-0", new int[6]));

        // Failure leaves `out` untouched (documented deviation: pseudocode
        // filled incrementally); success on an oversized buffer writes
        // only out[0..6].
        int[] sentinel = {9, 9, 9, 9, 9, 9, 9, 9};
        assertFalse(AddressCodec.parseDialString("0-2-3-4-5-6-0", sentinel));
        assertArrayEquals(new int[] {9, 9, 9, 9, 9, 9, 9, 9}, sentinel);
        assertTrue(AddressCodec.parseDialString("12-34-5-8-21-30-0", sentinel));
        assertArrayEquals(new int[] {12, 34, 5, 8, 21, 30, 0, 9}, sentinel);
    }

    // ------------------------------------------------------------------
    // Immutability / value semantics
    // ------------------------------------------------------------------

    @Test
    void runeAddressIsImmutableValue() {
        int[] source = {12, 34, 5, 8, 21, 30, 0};
        RuneAddress address = new RuneAddress(source);
        source[0] = 99; // mutating the caller's array must not leak in
        assertEquals(12, address.rune(0));

        int[] copy = address.runes();
        copy[0] = 99; // mutating the returned copy must not leak in either
        assertEquals(12, address.rune(0));
        assertEquals(0, address.rune(6));

        assertEquals(new RuneAddress(new int[] {12, 34, 5, 8, 21, 30, 0}), address);
        assertNotEquals(new RuneAddress(new int[] {12, 34, 5, 8, 21, 31, 0}), address);
        assertThrows(IndexOutOfBoundsException.class, () -> address.rune(7));
        assertThrows(IndexOutOfBoundsException.class, () -> address.rune(-1));
    }
}
