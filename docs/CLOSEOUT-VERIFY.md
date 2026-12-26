# CLOSEOUT-VERIFY — Pre-deploy sanity sweep of aeroscapes HEAD

Verifier: CLOSEOUT (DeepSeek Flash). Read-only against `stargate-lab/aeroscapes-server`; only this doc written/committed in `vanilla-stargate`. No push.

## Verdict

**PASS** — HEAD `df8fbf6` clean and synced; declaration checker SERVER 0 / CLIENT 0 / self-test PASS (exit 0); all config, GC, jar, EntityCulling, runbook, and clean-room checks match expectations. No material drift.

## 1. Git state

```
## main...origin/main
df8fbf62a12f326322f19a06d291d6922d856bfd
[tune] Runbook §3a: record IP-best commit 4c9fe0e
0	0
```

`git status --porcelain=v1` empty. Origin sync 0/0. HEAD is the expected `df8fbf6` (no mid-sweep runbook drift).

## 2. Declaration checker

`python3 tools/check_mod_compat.py --root .` → exit **0**:

```
| SERVER | 159 | 413 | 304 | 0 | 0 | 0 | 5 | 0 | 30 |
| CLIENT | 168 | 437 | 316 | 0 | 0 | 0 | 5 | 0 | 0 |
| CLIENT_OLD_SABLE_2_0_7 | 168 | 437 | 316 | 1 | 0 | 0 | 5 | 0 | 0 |
...
- Built-in self-test: **PASS** (22 cases).
```

SERVER 0 / CLIENT 0 incompatibilities (5 soft mismatches each, non-blocking). The `CLIENT_OLD_SABLE_2_0_7` 1 is the intentional historical control (Sable 2.0.7 vs Sodium 0.8.13). Findings sections: "No triggered incompatibilities, missing requirements, or required version violations." for both SERVER and CLIENT.

## 3. Immersive Portals config (`config/immersive_portals.json`)

```
3:  "maxPortalLayer": 2,
21:  "enableCrossPortalView": true,
43:  "serverSideNormalChunkLoading": true,
47:  "enableImmPtlChunkLoading": false
```

`dimStackPreset` absent (`grep` exit 1, no output). PASS.

## 4. GC flags (`server/user_jvm_args.txt`)

```
-XX:+UseZGC -XX:+ZGenerational -Dneoforge.versionCheck=false -Dforge.versionCheck=false -Djava.awt.headless=true -Xmx6G -Xms6G -XX:+ExplicitGCInvokesConcurrent -XX:SoftMaxHeapSize=5G -Xlog:gc*:file=/data/logs/gc.log:time,uptime:filecount=3,filesize=16M
```

`-Xmx6G` current, `-XX:SoftMaxHeapSize=5G`, `-Xlog:gc*:file=...` present. PASS.

## 5. Jars, hashes, counts

Counts: `mods/*.jar` **159**; `client/mods/*.jar` **26**. PASS.

LFS oids (`git lfs ls-files --long`) vs materialized files:

```
a919d4baea8991356cc0107cf2ac8e4824c5f47a34ffdff0989f623ae104cd69 * mods/doomgate-1.21.1-1.0.0.jar
3b06595fe17b96af4c631712f04c6d3d32371499e79aa922cae6ee46e9b27090 * mods/sable-neoforge-1.21.1-2.0.7.jar
2cb5842101f43d21ebeaa03dc0cf3cd5c88e3893306d00431f276ddfa599bb9a * client/mods/sodium-neoforge-0.8.15+mc1.21.1.jar
60d5f8bf52f25e9986440f4a4270a6bd986d9cff994510e1108ac1547063b314 * client/mods/iris-neoforge-1.8.14-beta.1+mc1.21.1.jar
```

`sha256sum`:

```
3b06595fe17b96af4c631712f04c6d3d32371499e79aa922cae6ee46e9b27090  mods/sable-neoforge-1.21.1-2.0.7.jar
a919d4baea8991356cc0107cf2ac8e4824c5f47a34ffdff0989f623ae104cd69  mods/doomgate-1.21.1-1.0.0.jar
2cb5842101f43d21ebeaa03dc0cf3cd5c88e3893306d00431f276ddfa599bb9a  client/mods/sodium-neoforge-0.8.15+mc1.21.1.jar
60d5f8bf52f25e9986440f4a4270a6bd986d9cff994510e1108ac1547063b314  client/mods/iris-neoforge-1.8.14-beta.1+mc1.21.1.jar
```

Sable sha256 `3b06595f…` matches. Doomgate sha256 `a919d4ba…` matches. Sodium sha512:

```
6908e26136de93527135ac8985e2db6908a44f4d6177caae384a435a9cc1ca5f8f9bea8caa074ccee683284c5ee3512d30129011ae990eebacdab7a5ef8715a4  client/mods/sodium-neoforge-0.8.15+mc1.21.1.jar
```

matches `6908e261…`. Iris jar present: `iris-neoforge-1.8.14-beta.1+mc1.21.1.jar`. PASS.

## 6. EntityCulling sync + whitelist

`diff -q config/entityculling.json client/config/entityculling.json` → exit 0 (identical):

```
4d901992a9658b0539a35196db4db7f11ff89a706839759a281bd9567ee885fa  config/entityculling.json
4d901992a9658b0539a35196db4db7f11ff89a706839759a281bd9567ee885fa  client/config/entityculling.json
```

`entityWhitelist` contains each of 4 Create contraption ids once (json-level 1 each; raw file 2 each = once in each identical file):

- `create:contraption`: 1 per file (raw count 2)
- `create:gantry_contraption`: 1 per file (raw count 2)
- `create:stationary_contraption`: 1 per file (raw count 2)
- `create:carriage_contraption`: 1 per file (raw count 2)

PASS.

## 7. Runbook

`grep -c "APPLIED in repo" OPS-RUNBOOK.md` → 2:

```
451:**Step 2 — IP chunk-loading flag A/B (primary diagnostic). APPLIED in repo (commit 4c9fe0e, pending live portal test):** ...
526:**Step 7 — optional portal-cost tuning. APPLIED in repo (commit 4c9fe0e, pending live portal test):** ...
```

§3 paired-version lines present:

```
202:> **Addendum (2026-12-26, NEST-FIX): paired swap — Sable 2.0.7 (hot-patched
203:> `priority=1500`, sha256 `3b06595f…`) + Sodium 0.8.15 (`6908e261…` sha512),
242:The server now serves the paired **Sable 2.0.7 (hot-patched
243:`priority=1500`) + client Sodium 0.8.15** bundle (commit `3e52904`),
261:# Sable 2.0.7 present, 2.0.6 absent; Sodium 0.8.15 present, 0.8.13 absent:
```

PASS.

## 8. Doomgate clean-room jar

`ls -l mods/doomgate*` → exactly one jar:

```
-rw-r--r--    1 root     root        316518 Dec 26 15:35 mods/doomgate-1.21.1-1.0.0.jar
```

Name `doomgate-1.21.1-1.0.0.jar`, size **316,518 B**, sha256/LFS `a919d4ba…` (clean-room expected). No Doomgate-SJ fork jar in mods/. PASS.

## Drift

None. HEAD remains `df8fbf6` throughout; git status clean; origin 0/0. Runbook wording commit already included (`[tune] Runbook §3a: record IP-best commit 4c9fe0e`). All checks PASS.
