# NESTED-SABLE207-REVIEW — independent cross-check of Sable 2.0.7 + Sodium 0.8.15 swap `3e52904`

Date: 2026-12-26. Reviewer: **Flash** (DeepSeek, subagent), review only — no
files changed outside this doc. Target: `aeroscapes-server` commit
`3e5290402c3ed2638d6a1bf81d03af3975d5b7eb` (`[tune] Sable 2.0.6->2.0.7
(hot-patched priority1500) + Sodium 0.8.15 client ...`).

**Verdict: PASS** (ship-ready; only cosmetic stale prose nits below).

## 1. Jar identities (recomputed locally)

| Artifact | Proof | Match |
|---|---|---|
| `mods/sable-neoforge-1.21.1-2.0.7.jar` | sha256 `3b06595fe17b96af4c631712f04c6d3d32371499e79aa922cae6ee46e9b27090`; sha512 `51c33a0e86880af74ee645e9299dbfb8d9d81d531a0a65a082c9387a824bdbdcddacc9df5c1cd0ee2fbabe7260d5d9aaf788ec42258c990afa61159b5ea81d50`; 13,035,749 B; LFS oid `sha256:3b06595f…` (working tree + blob at `3e52904`) | **YES** — matches `SABLE207-PREP.md` candidate |
| `client/mods/sodium-neoforge-0.8.15+mc1.21.1.jar` | sha512 `6908e26136de93527135ac8985e2db6908a44f4d6177caae384a435a9cc1ca5f8f9bea8caa074ccee683284c5ee3512d30129011ae990eebacdab7a5ef8715a4`; sha256 `2cb5842101f43d21ebeaa03dc0cf3cd5c88e3893306d00431f276ddfa599bb9a`; 1,298,426 B; LFS oid `sha256:2cb58421…` | **YES** — Modrinth API `AANobbMI` version `npJ9iftz` filename/size/sha512 identically matched live |
| Pristine Sable 2.0.7 reference | Modrinth API `T9PomCSv` version `vmXpTRHT` filename/size/sha512 `3256611d44bb…31f3eb` matched; local `/tmp/opencode/s207/sable-2.0.7.jar` registry same | **YES** |
| Entry diff patched vs pristine | zip entry lists identical (`True`); only differing non-dir entry = `dev/ryanhcode/sable/mixin/player_standup/PlayerMixin.class` | **1-entry claim CONFIRMED** |
| `PlayerMixin` patch | `javap -v -p -cp mods/sable-neoforge-1.21.1-2.0.7.jar dev.ryanhcode.sable.mixin.player_standup.PlayerMixin` → `@Mixin(value=[class ...player/Player;])` with `priority=1500` | **CONFIRMED** |
| Embedded Veil | `META-INF/jarjar/veil-neoforge-1.21.1-4.6.0.jar` present; `metadata.json` range `[4.6.0,)`; rapier 2.0.7, companion 1.6.0 | **CONFIRMED** |
| Sable mods.toml | version `"2.0.7"`; `sodium` incompatible `(,0.8.14-beta.3+mc1.21.1)` reason `"Sable supports Sodium 0.8.14-beta.3+mc1.21.1 and above"` | **CONFIRMED** |

## 2. Swap scope + checker

`git show --name-status 3e52904`: `M OPS-RUNBOOK.md`, `D` old/new
`mods/sable-…2.0.6.jar` → `2.0.7.jar` (one pair), `D`/`A`
`client/mods/sodium-…0.8.13.jar` → `0.8.15.jar`, `M tools/check_mod_compat.py`
(dynamic simulation, +34/−? lines). `mods/` = 159 jars, `client/mods/` = 26;
Iris `1.8.14-beta.1` untouched (old-jars hash `60d5f8bf…` matches prep).
Iris/nested jars not misplaced into server `mods/`.

Checker diff read: `clone_jar_records_with_old_sable()` now iterates
`_flatten_records(out)` and rewrites every `sodium` record to
`0.8.13+mc1.21.1`, every `sable` record to `OLD_SABLE_VERSION=2.0.7`, and
rewrites the sable→sodium incompatible dep range/reason/reason/evidence to the
historical 2.0.7 bound; raises AssertionError if no sable record found. No
hardcoded 2.0.6 gate remains; `render_markdown` reports the derived current
version. Logic is sound for the historical simulation (note: it downgrades the
top-level filename only in display path; inner jarjar copy also flattened).
Historical bound is correct (`(,0.8.14-beta.3+mc1.21.1)` vs `0.8.13+mc1.21.1`
must trigger). Self-test still included.

Reran `python3 tools/check_mod_compat.py --root .` (exit 0, output saved
`/tmp/opencode/checker-flash-review.txt`):

| Set | Incompat triggered | Req missing | Req range viol |
|---|---|---|---|
| SERVER | **0** | 0 | 0 |
| CLIENT | **0** | 0 | 0 |
| CLIENT_OLD_SABLE_2_0_7 | **1** (`INCOMPATIBLE-TRIGGERED`: sable→sodium `0.8.13+mc1.21.1` vs `(,0.8.14-beta.3+mc1.21.1)`) | 0 | 0 |

Built-in self-test: **PASS** (22 cases). Watched versions: `sable 2.0.7`,
`sodium 0.8.15+mc1.21.1`, `iris 1.8.14-beta.1+mc1.21.1` client-only.

## 3. OPS-RUNBOOK §3 addendum

Lines 199–205: paired-swap warning present and accurate — Sable 2.0.7
hot-patched `priority=1500` sha256 `3b06595f…`, Sodium 0.8.15 sha512
`6908e261…`, Iris 1.8.14-beta.1 unchanged, "Never update Sable or Sodium
alone", Sable 2.0.7 refuses Sodium `<0.8.14-beta.3` (exclusive upper bound
`(,0.8.14-beta.3+mc1.21.1)` indeed allows ≥ beta.3), embeds Veil 4.6.0
(Sodium Veil bound coupling), rollback paths + hashes `ba6798ee…` /
`575d187b…`. **Accurate.**

## 4. Boot diff (independent rerun)

- `boot-final2.log`: 7 `/ERROR]`, 761 `/WARN]`, 0 FATAL, `Done (13.824s)`.
- `boot-sable207.log`: 7 `/ERROR]`, 758 `/WARN]`, 0 FATAL, `Done (8.940s)`.
- Normalized ERROR signatures: 7 vs 7 **byte-for-byte identical list**
  (2× Mods Optimizer listing/parse of pre-existing unreadable
  `sable_interaction_fix-1.0.0.jar` manifest, 3× RuntimeDistCleaner client
  classes on DEDICATED_SERVER, 1× TagLoader `aeroscapes:modifiers/presets/lush`,
  1× e4mc) — 0 new errors.
- Loaded lines quoted: `Found mod file "sable-neoforge-1.21.1-2.0.7.jar"`;
  `Sable 2.0.7 (sable)`; `Veil 4.6.0 (veil)` (plus `veil (version 4.3.2 -> 4.6.0)`);
  `FATAL` count 0.

## 5. Backups

`/tmp/opencode/aero-boot/old-jars/` recomputed:
`sable-neoforge-1.21.1-2.0.6.jar` sha256 `ba6798eee38c95e989dd94b6a869d11bf13ffa9e0dfbc34cff5edab2e8379553` (12,986,152 B);
`sodium-neoforge-0.8.13+mc1.21.1.jar` sha256 `575d187b15328d7bddd8a9b1bee64333c22c14735f5780ec49eac0cd5503c08d` (1,292,934 B);
`iris-neoforge-1.8.14-beta.1+mc1.21.1.jar` sha256 `60d5f8bf52f25e9986440f4a4270a6bd986d9cff994510e1108ac1547063b314`.
All match prep + `SHA256SUMS.txt`. **Verified.**

## 6. Push state / ancestry

`git ls-remote origin refs/heads/main` and `gh api
repos/lo3chan/aeroscapes-server/commits/main` both return
`3e5290402c3ed2638d6a1bf81d03af3975d5b7eb`. Local `origin/main` == `HEAD` ==
remote `3e52904`. Parent chain: `3e52904 ← 390e399` (EntityCulling ship) ←
`beff7b8`; the push race resolved to the same SHA, no divergence. **Pushed and
in sync.**

## 7. Issues (non-blocking)

1. **Stale prose, cosmetic:** `tools/check_mod_compat.py` rendered DH-skew note
   still says "Iris 1.8.14-beta.1 and Sodium 0.8.13 are client-only as
   expected" even though Sodium is 0.8.15 (hardcoded text, no logic impact).
2. **Pre-existing stale prose:** `OPS-RUNBOOK.md` line 211 still says "The
   server now serves Sable 2.0.6" below the new addendum (contradicts the
   addendum; worth a one-line follow-up, not a blocker).
3. Client visual/runtime acceptance of nested contraption rotation remains
   manual (boot + static checks only, as documented in prep).

No hash mismatch, scope drift, checker regression, new boot error, or push
mismatch found. **Verdict: PASS.**
