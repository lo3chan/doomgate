# Review2: client config delivery 390e399 (aeroscapes-server, remote head 3e52904)

Cross-check of Flash's `NEST-FIX2b` fix for the delivery gap identified in
`docs/NESTED-WHITELIST-REVIEW.md`. Read-only against `aeroscapes-server`
(`/workspace/smoke/stargate-lab/aeroscapes-server`, `git show`, `gh api contents`).

## Verdict

**Right file in the right repo tree, right host-pack route — but the deploy claim is wrong.**
`390e399` correctly fixes the prior "Right list, wrong delivery" verdict at the source-tree
level (`client/config/entityculling.json`, byte-identical to `config/entityculling.json`),
and host-pack `client/` is genuinely what AutoModpack serves. However, the commit message's
"no manual step beyond restart" is **false**: the repo `client/` tree is a *snapshot of the
live `/data` volume*, not AutoModpack's input. `generateModpackOnStart=true` regenerates
`automodpack-content.json` from the live host-pack directory; it never reads the git checkout.
Until `client/config/entityculling.json` is copied into the live host pack, a restart alone
does **not** deliver the whitelist to joining clients.

## 1. File identity proof

- `git show --stat --name-status 390e399` → `A client/config/entityculling.json`, 73 lines added,
  **1 file changed**, no deletions, no other paths.
- `diff <(git show 390e399:client/config/entityculling.json) <(git show 390e399:config/entityculling.json)`
  → empty (`DIFF_EMPTY`).
- Both blobs: `842c03f4d514b8f89a0850d0dd25b34f3f57415e` (2028 bytes), i.e. verbatim copy of
  post-`beff7b8` server config including the four `entityWhitelist` IDs
  (`create:contraption`, `create:gantry_contraption`, `create:stationary_contraption`,
  `create:carriage_contraption`).
- Blob recompute:
  `git show 390e399:client/config/entityculling.json | sha256sum` =
  `4d901992a9658b0539a35196db4db7f11ff89a706839759a281bd9567ee885fa` — exact match to the
  cited hash; `git show 390e399:config/entityculling.json | sha256sum` is identical.
- `gh api contents/client/config/entityculling.json?ref=3e52904` and
  `gh api contents/config/entityculling.json?ref=3e52904` both report blob
  `842c03f4d514b8f89a0850d0dd25b34f3f57415e`, size `2028` → no drift at remote head.

## 2. Delivery mechanism: true in-source, false as "restart only"

Repo evidence supporting the host-pack route:

- `automodpack/automodpack-server.json` (current, unchanged at `3e52904`):
  `"generateModpackOnStart": true`, `"modpackHost": true`,
  `"syncedFiles": [ "!/kubejs/server_scripts/**", "/mods/*.jar", "/config/iris.properties", "/kubejs/**", "/shaderpacks/**", "/resourcepacks/**", "/emotes/*" ]`,
  `"allowEditsInFiles": [ "/config/**", "/options.txt" ]`.
- `README.md:26` layout table:
  "`client/` | AutoModpack client pack (`/data/automodpack/host-modpack/main`): `client/mods/` (26 jars), `client/config/`, `client/shaderpacks/` (ARTShade V0.4B), `client/resourcepacks/` (empty upstream)."
- `README.md:46-47` restore sketch:
  "Client: AutoModpack serves `client/` to joining clients; a manual client install is `client/mods/` + `client/config/` + `client/shaderpacks/`."
- `TUNE-REVIEW-config.md:23-24,138-140`: AutoModpack v4 prioritises `host-modpack/main` over
  same-path server-root files; paths under `/automodpack/host-modpack/` are implicitly synced,
  and "In case when two files share the same relative path, files from host-modpack are prioritized."
- `docs/NESTED-WHITELIST-REVIEW.md:4` (prior review): `ModpackContent.create()` packages host-pack
  `client/` plus `syncedFiles` matches; `/config/**` is only `allowEditsInFiles` (locally editable),
  never pushed by `syncedFiles`. So adding `client/config/entityculling.json` (option A) is the
  correct mechanism; `syncedFiles` would have been option B.

**Alternative interpretation — the decisive caveat.** `README.md:5-6` states the repo is
"Snapshot taken 2026-12-26 from the live `/data` volume"; `README.md:26` maps repo `client/`
*to* the live `/data/automodpack/host-modpack/main` directory. Repo → live sync is the user's
deploy process (same as `mods/`), not an AutoModpack feature:

- `TUNE-FINAL-REPORT.md:115`: "Also sync `client/` → `/data/automodpack/host-modpack/main/` …"
- `OPS-RUNBOOK.md:195-197`: "replace the jar in `client/mods/` via **Git LFS**, update the
  AutoModpack host-pack copy on `itso` and regenerate `automodpack-content.json`."
- `TUNE-REVIEW-updates.md:186-187`: "after copying, regenerate `automodpack-content.json` on
  host (`generateModpackOnStart: true` handles restart) and confirm the … entries appear …"

Hence `390e399`'s commit message — "`generateModpackOnStart=true` regenerates on next server
start; no manual step beyond restart" — conflates manifest regeneration with pulling the git
repo. `generateModpackOnStart` regenerates from live disk only. If the live host pack lacks
`config/entityculling.json`, restart + `3e52904` alone changes nothing for clients.

**Deploy requirement (precise):** copy `client/config/entityculling.json` to
`/data/automodpack/host-modpack/main/config/entityculling.json` on the live server (or sync the
whole `client/` tree to `/data/automodpack/host-modpack/main/`), then restart / regenerate
`automodpack-content.json` (the restart from the NEST-FIX Sable swap suffices for regeneration
*after* the copy). Verify the `client/config/entityculling.json` entry appears in
`/data/automodpack/host-modpack/main/automodpack-content.json`. Joining/updating AutoModpack
clients then receive the file. If the live directory is already in sync with `3e52904`, restart
alone suffices — but there is no repo evidence that the live copy has been done.

## 3. Scope and ancestry

- `390e399` = 1 file added (`client/config/entityculling.json`).
- Remote `main` = `3e52904`, subject
  "`[tune] Sable 2.0.6->2.0.7 (hot-patched priority1500) + Sodium 0.8.15 client (nested contraption render fix, Simulated#1452/Sable#1707)`"
  (`gh api repos/lo3chan/aeroscapes-server/commits/3e52904`).
- `git merge-base --is-ancestor 390e399 origin/main` → true; `gh api compare/390e399...3e52904`
  → `status=ahead`, `ahead_by=1`, `behind_by=0`, changed files `OPS-RUNBOOK.md`,
  `client/mods/sodium-...0.8.13` → `0.8.15`, `mods/sable-...2.0.6` → `2.0.7`,
  `tools/check_mod_compat.py`. No config or automodpack edits after `390e399`.

## 4. syncedFiles untouched

`git show --name-status 390e399` has no `automodpack/` path;
`git diff 3e52904 -- automodpack/automodpack-server.json` is empty;
`gh api contents/automodpack/automodpack-server.json?ref=3e52904` still shows the same
`syncedFiles` (7 entries) and `generateModpackOnStart: true`. ✓

## Worst issue

The commit message's deploy instruction is misleading: **restart alone does not push repo
`client/config/entityculling.json` to the live AutoModpack host pack**; a repo →
`/data/automodpack/host-modpack/main/` copy (standard deploy step) is still required before
restart, otherwise clients keep the default `entityWhitelist` despite `390e399` being on remote
`main`. Secondary scope note: this lever only removes EntityCulling's occlusion cancel, not
Sable's own ±2-block AABB culling (#1595) or rotation freeze — as already documented in
`docs/NESTED-CONFIG.md:233-240`.
