package io.github.lo3chan.doomgate.address;

import java.util.Objects;
import java.util.Random;

/**
 * Deterministic FNV-1a addressing codec (SPEC §6.2, "DS FNV-1a").
 *
 * <p>An address is derived purely from the destination gate's dimension and
 * exact center block: {@code encode(dimNs, dimPath, x, y, z)}. Encoding is
 * one-way — there is intentionally no decode back to a center; the only
 * "decode" here is parsing a canonical address string into a
 * {@link RuneAddress}. Same spot rebuild therefore re-derives the same
 * address, and shifting the center by one block derives a new one (§6.4).
 *
 * <p>The mixing below follows the §6.2 pseudocode faithfully, in this exact
 * order, with Java widening conversions (int {@code hashCode}s and int
 * coordinates sign-extend to long before the xor/multiply):
 * <pre>
 * h = FNV_OFFSET
 * h = mix(h, dimNamespace.hashCode())   // String.hashCode is JLS-specified/stable
 * h = mix(h, dimPath.hashCode())
 * h = mix(h, x); h = mix(h, y); h = mix(h, z)
 * </pre>
 * Disambiguations where the pseudocode is implicit (documented choices):
 * <ul>
 *   <li>{@code contains(runes, i, c)} = "c occurs in {@code runes[0..i-1]}"
 *       (the already-drawn slots); the draw is rejection sampling with
 *       {@code new java.util.Random(seed)} (the JLS-specified 48-bit LCG),
 *       {@code nextInt(36) + 1}, until six distinct runes are drawn.</li>
 *   <li>Null dimension strings fail fast via {@link Objects#requireNonNull}
 *       (the pseudocode would NPE on {@code hashCode} anyway). Empty strings
 *       are accepted here — a real {@code ResourceLocation} adapter can
 *       never pass one — matching the pseudocode, which imposes no check.</li>
 * </ul>
 *
 * <p><b>§6.2 parse bug, fixed.</b> The pseudocode range test
 * {@code v < 1 || v > 36 || (i == 6 && v != 0)} rejects {@code 0} at every
 * position, so the canonical PoO-last string could never parse. The
 * intended test — first six in {@code 1..36}, last exactly {@code 0} — is
 * what {@link #parseDialString} implements.
 *
 * <p><b>Which parse to use.</b> {@link RuneAddress#parse(String)} is the
 * strict, canonical inverse of {@code toString()} for stored/known
 * addresses and rejects duplicates. {@link #parseDialString(String, int[])}
 * is the SPEC §6.2 syntactic layer for raw dialed input: duplicates parse
 * (per the pseudocode comment) but fail {@link #isValid(int[])} and so
 * never match a registered gate (§6.4 "unknown / duplicate-rune address").
 * Network code dialing from a player should use the latter, then check
 * {@link #isValid(int[])} / registry membership, both of which yield the
 * §6.4 unknown-address outcome for duplicates.
 *
 * <p>No Minecraft types are referenced: inputs are primitives
 * ({@code String, String, int, int, int}) that Wave-4 adapters derive from
 * {@code ResourceKey} / {@code BlockPos}. This class is stateless.
 */
public final class AddressCodec {

    /** FNV-1a 64-bit offset basis (SPEC §6.2). */
    public static final long FNV_OFFSET = 0xcbf29ce484222325L;

    /** FNV-1a 64-bit prime (SPEC §6.2). */
    public static final long FNV_PRIME = 0x100000001b3L;

    /** Address space: 36P6 = 36×35×34×33×32×31 = 1,402,410,240 (SPEC §6.3). */
    public static final long ADDRESS_SPACE = 1_402_410_240L;

    private AddressCodec() {
    }

    /** One FNV-1a step: {@code (h ^ v) * FNV_PRIME} with 64-bit wraparound. */
    static long mix(long h, long v) {
        return (h ^ v) * FNV_PRIME;
    }

    /**
     * Seed for {@code (dimNamespace, dimPath, x, y, z)}, mixed in exactly the
     * §6.2 field order: namespace hash, path hash, x, y, z. Int values
     * (hash codes and coordinates) sign-extend to long as in the pseudocode.
     *
     * @throws NullPointerException if either dimension string is null
     */
    public static long seed(String dimNamespace, String dimPath, int x, int y, int z) {
        Objects.requireNonNull(dimNamespace, "dimNamespace");
        Objects.requireNonNull(dimPath, "dimPath");
        long h = FNV_OFFSET;
        h = mix(h, dimNamespace.hashCode());
        h = mix(h, dimPath.hashCode());
        h = mix(h, x);
        h = mix(h, y);
        h = mix(h, z);
        return h;
    }

    /**
     * Encodes a gate center to its deterministic {@link RuneAddress}:
     * six distinct runes drawn by rejection sampling from
     * {@code new Random(seed(...))}, then PoO {@code 0} last (§6.2).
     *
     * @throws NullPointerException if either dimension string is null
     */
    public static RuneAddress encode(String dimNamespace, String dimPath, int x, int y, int z) {
        Random r = new Random(seed(dimNamespace, dimPath, x, y, z));
        int[] runes = new int[RuneAddress.LENGTH];
        for (int i = 0; i < RuneAddress.RUNE_COUNT; i++) {
            int c;
            do {
                c = r.nextInt(RuneAddress.MAX_RUNE) + 1;
            } while (containsPrevious(runes, i, c));
            runes[i] = c;
        }
        runes[RuneAddress.LENGTH - 1] = RuneAddress.POINT_OF_ORIGIN;
        return new RuneAddress(runes);
    }

    /** {@code true} iff {@code c} already occurs in {@code runes[0..before)}. */
    private static boolean containsPrevious(int[] runes, int before, int c) {
        for (int j = 0; j < before; j++) {
            if (runes[j] == c) {
                return true;
            }
        }
        return false;
    }

    /**
     * {@code true} iff {@code address} is a §6.1-shaped address: length 7,
     * first six distinct and in {@code 1..36}, last (PoO) exactly {@code 0}.
     * {@code null} is invalid. (A constructed {@link RuneAddress} always
     * satisfies this; the check matters for raw {@code int[]} buffers.)
     */
    public static boolean isValid(RuneAddress address) {
        return address != null && isValid(address.runes());
    }

    /** Array form of {@link #isValid(RuneAddress)}; {@code null} is invalid. */
    public static boolean isValid(int[] runes) {
        return RuneAddress.validationError(runes) == null;
    }

    /**
     * Corrected SPEC §6.2 syntactic parse of a dialed address string into
     * {@code out[0..6]}: 7 hyphen-separated tokens, first six in
     * {@code 1..36}, last exactly {@code 0}. Duplicate runes are accepted at
     * this layer (pseudocode comment: "parse OK, never match a real gate") —
     * gate them with {@link #isValid(int[])} / registry lookup, not here.
     * Tokens are parsed with {@link Integer#parseInt(String)} semantics
     * exactly as in the pseudocode (so e.g. leading zeros are tolerated at
     * this layer, unlike strict {@link RuneAddress#parse(String)}).
     *
     * <p>Deviations from the pseudocode forced by Java safety, none of which
     * change accepted inputs: a null string, null {@code out}, or
     * {@code out.length < 7} returns {@code false} instead of throwing; and
     * {@code out} is written only on success (the pseudocode filled it
     * incrementally, leaving a partial result on failure). On {@code true},
     * exactly {@code out[0..6]} are overwritten.
     *
     * @return {@code true} iff {@code s} is a syntactically dialable string
     */
    public static boolean parseDialString(String s, int[] out) {
        if (s == null || out == null || out.length < RuneAddress.LENGTH) {
            return false;
        }
        String[] tokens = s.split("-", -1);
        if (tokens.length != RuneAddress.LENGTH) {
            return false;
        }
        int[] tmp = new int[RuneAddress.LENGTH];
        for (int i = 0; i < RuneAddress.LENGTH; i++) {
            int v;
            try {
                v = Integer.parseInt(tokens[i]);
            } catch (NumberFormatException e) {
                return false;
            }
            // Bug fix vs §6.2 verbatim: the pseudocode's
            // "v < 1 || v > 36 || (i == 6 && v != 0)" also rejects PoO 0 at
            // i == 6. Intended §6.1 shape: first six 1..36, last exactly 0.
            if (i < RuneAddress.RUNE_COUNT) {
                if (v < 1 || v > RuneAddress.MAX_RUNE) {
                    return false;
                }
            } else if (v != RuneAddress.POINT_OF_ORIGIN) {
                return false;
            }
            tmp[i] = v;
        }
        System.arraycopy(tmp, 0, out, 0, RuneAddress.LENGTH);
        return true;
    }
}
