package io.github.lo3chan.doomgate.address;

import java.util.Arrays;
import java.util.Optional;

/**
 * Immutable 7-rune gate address (SPEC §6.1): six distinct runes in {@code 1..36}
 * followed by the Point of Origin {@code 0} in last position (index 6).
 *
 * <p>Canonical string form (SPEC §6.1): the seven symbols as plain decimal,
 * joined by single hyphens with no padding, e.g. {@code "12-34-5-8-21-30-0"}.
 * {@link #toString()} always emits exactly that form and {@link #parse(String)}
 * is its strict inverse.
 *
 * <p><b>Parse strictness / SPEC §6.2 ambiguity resolution.</b> The §6.2
 * pseudocode {@code parse} has two properties that conflict with §6.1
 * invariants if copied verbatim into a value type:
 * <ol>
 *   <li>its range test {@code v < 1 || v > 36 || (i == 6 && v != 0)} rejects
 *       {@code 0} everywhere, so the canonical PoO-last string can never
 *       parse (see {@link AddressCodec#parseDialString} for the fix); and</li>
 *   <li>its comment accepts duplicate non-PoO runes ("parse OK, never match
 *       a real gate").</li>
 * </ol>
 * Resolution chosen here: a {@code RuneAddress} is a <em>real-gate-shaped</em>
 * value, so the constructor and {@link #parse(String)} enforce all §6.1
 * invariants — length 7, first six in {@code 1..36} and pairwise distinct,
 * last exactly {@code 0}. Lexically, {@code parse} accepts only canonical
 * tokens (ASCII digits, no sign, no leading zeros except the token
 * {@code "0"} itself, no whitespace), i.e. exactly what
 * {@link #toString()} can emit. The pseudocode's lenient syntactic layer
 * (duplicates permitted) lives separately in
 * {@link AddressCodec#parseDialString(String, int[])} for raw dialed input;
 * there, duplicates parse but fail {@link AddressCodec#isValid(int[])} and
 * therefore never match a registered gate, as §6.4 requires.
 *
 * <p>No Minecraft types are referenced; instances are built from plain ints
 * so Wave-4 block-entity code can adapt {@code BlockPos}/{@code ResourceKey}
 * to primitives before calling {@link AddressCodec}.
 */
public final class RuneAddress {

    /** Total symbols in an address: 6 runes + PoO. */
    public static final int LENGTH = 7;

    /** Number of drawn runes before the PoO. */
    public static final int RUNE_COUNT = 6;

    /** Rune ids are {@code 1..MAX_RUNE}. */
    public static final int MAX_RUNE = 36;

    /** Point of Origin rune id; always at index {@code LENGTH - 1}. */
    public static final int POINT_OF_ORIGIN = 0;

    private final int[] runes; // length 7, defensively copied, never exposed directly

    /**
     * Creates an address from {@code runes} (defensively copied).
     *
     * @throws IllegalArgumentException unless {@code runes} has length 7, the
     *                                  first six values are distinct and in
     *                                  {@code 1..36}, and the last value is 0
     */
    public RuneAddress(int[] runes) {
        String error = validationError(runes);
        if (error != null) {
            throw new IllegalArgumentException(error);
        }
        this.runes = runes.clone();
    }

    /**
     * Returns a human-readable reason {@code candidate} is not a §6.1-valid
     * rune array, or {@code null} if it is valid. Shared by the constructor
     * and {@link AddressCodec#isValid(int[])} so the two never drift apart.
     */
    static String validationError(int[] candidate) {
        if (candidate == null) {
            return "runes must not be null";
        }
        if (candidate.length != LENGTH) {
            return "address must have exactly " + LENGTH + " runes, got " + candidate.length;
        }
        if (candidate[LENGTH - 1] != POINT_OF_ORIGIN) {
            return "last rune (index 6) must be Point of Origin 0, got " + candidate[LENGTH - 1];
        }
        boolean[] seen = new boolean[MAX_RUNE + 1];
        for (int i = 0; i < RUNE_COUNT; i++) {
            int v = candidate[i];
            if (v < 1 || v > MAX_RUNE) {
                return "rune at index " + i + " must be in 1.." + MAX_RUNE + ", got " + v;
            }
            if (seen[v]) {
                return "duplicate rune " + v + " at index " + i
                        + "; first six runes must be distinct";
            }
            seen[v] = true;
        }
        return null;
    }

    /** Rune at {@code index} (0..5 are drawn runes, 6 is the PoO {@code 0}). */
    public int rune(int index) {
        if (index < 0 || index >= LENGTH) {
            throw new IndexOutOfBoundsException(
                    "rune index must be 0.." + (LENGTH - 1) + ", got " + index);
        }
        return runes[index];
    }

    /** Defensive copy of all seven runes; mutating it cannot affect this value. */
    public int[] runes() {
        return runes.clone();
    }

    /**
     * Strict inverse of {@link #toString()}: parses the canonical
     * hyphen-joined form, rejecting wrong token counts, empty/non-digit or
     * non-canonical tokens (signs, leading zeros, whitespace), runes outside
     * {@code 1..36} in the first six, {@code 0} in the first six, duplicates,
     * and a last token other than exactly {@code "0"}.
     *
     * @throws IllegalArgumentException if {@code s} is null or malformed in
     *                                  any of the above ways
     */
    public static RuneAddress parse(String s) {
        if (s == null) {
            throw new IllegalArgumentException("address string must not be null");
        }
        String[] tokens = s.split("-", -1);
        if (tokens.length != LENGTH) {
            throw new IllegalArgumentException(
                    "address must have exactly " + LENGTH + " hyphen-separated runes, got "
                            + tokens.length + " in \"" + s + "\"");
        }
        int[] parsed = new int[LENGTH];
        for (int i = 0; i < LENGTH; i++) {
            String token = tokens[i];
            if (!isCanonicalToken(token)) {
                throw new IllegalArgumentException(
                        "non-canonical rune token \"" + token + "\" at index " + i
                                + " in \"" + s + "\"");
            }
            try {
                parsed[i] = Integer.parseInt(token);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(
                        "rune token out of range \"" + token + "\" at index " + i
                                + " in \"" + s + "\"", e);
            }
        }
        // Enforces range, distinctness and PoO-last (§6.1) for the value.
        return new RuneAddress(parsed);
    }

    /** Non-throwing {@link #parse(String)}; empty for null or malformed input. */
    public static Optional<RuneAddress> tryParse(String s) {
        try {
            return Optional.of(parse(s));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** Canonical tokens: non-empty ASCII digits, no leading zero unless exactly {@code "0"}. */
    private static boolean isCanonicalToken(String token) {
        if (token.isEmpty()) {
            return false;
        }
        if (token.length() > 1 && token.charAt(0) == '0') {
            return false;
        }
        for (int i = 0; i < token.length(); i++) {
            char c = token.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof RuneAddress other)) {
            return false;
        }
        return Arrays.equals(runes, other.runes);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(runes);
    }

    /** Canonical string, e.g. {@code "12-34-5-8-21-30-0"} (SPEC §6.1). */
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder(24);
        for (int i = 0; i < LENGTH; i++) {
            if (i > 0) {
                sb.append('-');
            }
            sb.append(runes[i]);
        }
        return sb.toString();
    }
}
