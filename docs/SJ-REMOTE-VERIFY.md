# SJ Remote Verification (Post-Push)

Verifier: `SJ-FINAL-VERIFY-REMOTE` (DeepSeek Flash), 2026-12-26 ~22:18 UTC.
Mode: read-only GitHub API checks (`gh api`); this document committed locally in
`vanilla-stargate` only (not pushed).

## Remote heads (verified post-FINAL push)

| Repo | Remote `main` | Subject |
|---|---|---|
| `lo3chan/doomgate-sj` | `d68b363cf669efebf8af12beb05e4e09f460a4e6` | `[port-2d] README finalize post-P2b: resolve 7 PENDING-VERIFY markers` |
| `lo3chan/doomgate` | `2623766f076cc133d89916a35df4603c6799db31` | `[port-final] Fill SJ-FINAL-REPORT post-P2b verification (SJ-FINAL gates)` |

FINAL batch push landed between 22:17 and 22:18 UTC; `bd656b8` (`[port-2b]` strip)
is confirmed in `doomgate-sj` remote history (4th from HEAD: `d68b363`, `c395e1b`,
`d172924`, `bd656b8`).

## 1. `lo3chan/doomgate-sj` remote tree checks (ref `main`)

- `LICENSE.txt`: first line `Attribution-NonCommercial-ShareAlike 4.0 International`
  (CC BY-NC-SA 4.0 title; licensee guard intact).
- `NOTICE`: present, blob `029c1d147b54b7cbec56a392fd33d2e5161fed4c`, size 1365.
- `README.md`: SPDX line present (`SPDX-License-Identifier: CC-BY-NC-SA-4.0`, lines 5 and 109).
- `src/main/templates/META-INF/neoforge.mods.toml`: present; template placeholders
  `modId="${mod_id}"`, `displayName="${mod_name}"`; resolved by `gradle.properties`
  (`mod_id=doomgate`, `mod_name=Doomgate`) at build time.
- `src/main/resources/data/doomgate/dimension`: HTTP 404 (absent); recursive tree
  count for `data/doomgate/dimension` = 0 (no planet dimension JSONs).
- Jars: only `gradle/wrapper/gradle-wrapper.jar` in tree (no built mod jar);
  `.gitignore` ignores `build`.
- `.port2b_tmp`: HTTP 404 on remote (not pushed).

## 2. GitHub license detection

- Repo metadata (`GET /repos/lo3chan/doomgate-sj`): license
  key=`other`, name=`Other`, spdx_id=`NOASSERTION`.
- `GET /repos/lo3chan/doomgate-sj/license`: resolves `LICENSE.txt`
  (sha `7cdbe0b482f604a06a0988dad8877ae8d9257f7d`, 20850 bytes);
  no top-level detector `spdx_id` (null in endpoint response).
- Matches expected license-review outcome (Other / NOASSERTION); not treated as failure.

## 3. `lo3chan/doomgate` (vanilla-stargate) remote report

- `docs/SJ-FINAL-REPORT.md`: PRESENT on remote `main`
  (blob `920188a8b646cc4bb45f0a0c92eb2757c49e28c4`, 24301 bytes, 223 lines);
  status header says filled post-P2b by SJ-FINAL.

## 4. Local vs remote divergence (after `git fetch`)

- `doomgate-sj`: `HEAD == origin/main == d68b363` (0 ahead / 0 behind);
  working tree has 1 modified tracked file
  `src/main/resources/data/doomgate/recipe/matter_projector.json`
  (`create:brass_ingot` -> `create:andesite_alloy`, uncommitted, not in remote HEAD).
  `.port2b_tmp` absent locally as well (already cleaned); remote contents path 404.
- `vanilla-stargate`: `HEAD = cce4f3a` (`[port-0][deepseek-flash] Map iris entry
  renames (naquadah_iris -> doomgate_iris)`, `docs/SJ-IRIS-RENAME.md`), ahead 1 /
  behind 0 vs `origin/main` (`2623766`); working tree also has modified
  `docs/SJ-BALANCE.md` plus untracked `docs/doomgate-ring.png` and
  `tools/render_ring_diagram.py`. Residual, left untouched.
