# NESTED-PROSE-REVIEW — cross-check of NEST-FIX-PROSE `3045a71`

Date: 2026-12-26. Reviewer: **Hy** (hy4.1-flash), review only — no files changed
outside this doc. Target: `aeroscapes-server` commit
`3045a71c2c2a95b8d582e89e808384178ea785eb`
(`[tune] Docs: paired Sable 2.0.7/Sodium 0.8.15 prose refresh (checker note + runbook §3)`),
checked against `docs/NESTED-SABLE207-REVIEW.md`,
`docs/NESTED-WHITELIST-REVIEW2.md`, `docs/SABLE207-PREP.md`, and live
`git show`/checker rerun.

**Verdict: PASS (ship-ready; one non-blocking path imprecision).** The commit
closes both stale-prose issues raised by `NESTED-SABLE207-REVIEW.md` §7 and the
deploy overclaim flagged by `NESTED-WHITELIST-REVIEW2.md`, with no logic drift.

## 1. OPS-RUNBOOK §3 rewrite accuracy

Independently re-verified from the working tree at `3045a71`:

| Requirement | Runbook evidence | Technical check |
|---|---|---|
| Paired Sable 2.0.7 + Sodium 0.8.15 | lines 140, 188–189, 201–204, 241–243 | `mods/sable-neoforge-1.21.1-2.0.7.jar`, `client/mods/sodium-neoforge-0.8.15+mc1.21.1.jar`, `client/mods/iris-neoforge-1.8.14-beta.1+mc1.21.1.jar` ✓ |
| Hot-patch `priority=1500` on current 2.0.7 jar | lines 138–148, 201–202, 241–247 | `javap -v -p` on `dev.ryanhcode.sable.mixin.player_standup.PlayerMixin` → `priority=1500`; sha256 `3b06595f…` matches `SABLE207-PREP.md` ✓ |
| Never update independently + Veil 4.6 coupling | lines 191–196, 203–204, 243–247 | Sable 2.0.7 embeds `veil-neoforge-1.21.1-4.6.0.jar`; Sodium 0.8.15 declares `veil` incompatible `(,4.5.3)` (allows ≥4.5.3, so 4.6.0 OK); Iris unchanged and allowed by Sodium's `iris` `(,1.8.13)` ✓ |
| Hotpatch re-apply on every Sable jar replacement | lines 138–148, 195–196, 246–247 | `javap` verification command updated to `2.0.7.jar` ✓ |
| Current bound `(,0.8.14-beta.3)` | lines 160–172, 192, 204, 245 | `META-INF/neoforge.mods.toml` in 2.0.7: `sodium` `incompatible (,0.8.14-beta.3+mc1.21.1)`, reason "Sable supports Sodium 0.8.14-beta.3+mc1.21.1 and above"; 0.8.15 is above the exclusive upper bound ✓ |
| Client-only Sodium/Iris | lines 172–176 | `ls mods/ | grep -iE 'sodium|iris'` → 0 hits ✓ |

Troubleshooting `latest.log` checks (lines 282–306) are sane: first grep targets
the resolved `Mixin apply for mod sable failed` / `canPlayerFitWithinBlocksAndEntitiesWhen`
signature; second `grep -iE 'Sable 2\.0\.7|Sodium .*0\.8\.15'` matches NeoForge's
`Sable 2.0.7 (sable)` / `Sodium 0.8.15+mc1.21.1 (sodium)` mod-list lines; declared-gate
grep expects no sable/sodium hit with the settled pair and retains the historical
0.8.13 refusal line as counterfactual. Minor caveat: because the version grep is
an alternation, passing on the `Sable 2.0.7` line alone does not prove Sodium is
0.8.15 — stale-jar deletion (lines 255–277) and the "Expected" prose cover it.

## 2. Deploy note fidelity (lines 209–235)

Matches `NESTED-WHITELIST-REVIEW2.md` §2 deploy requirement exactly:
`cp -v client/config/entityculling.json /data/automodpack/host-modpack/main/config/entityculling.json`
**before** restart, general `rsync -a client/ /data/automodpack/host-modpack/main/`
rule, then restart to regenerate `automodpack-content.json` and verify with
`grep -o 'config/entityculling.json' /data/automodpack/host-modpack/main/automodpack-content.json`.
General rule is explicit: `generateModpackOnStart=true` regenerates the manifest
from the **live** host-pack directory only and never reads the git checkout; repo
`client/` is a snapshot, so commit + restart alone does not deliver. No
"restart alone delivers" overclaim remains anywhere in §3 (`grep -niE 'restart|no manual|deliver' OPS-RUNBOOK.md` checked).

## 3. Checker note edit + rerun

`git show 3045a71 -- tools/check_mod_compat.py`: **1 hunk, 1 line**, limited to
`render_markdown()` line 1467 string (`"Iris 1.8.14-beta.1 and Sodium 0.8.13 are
client-only as expected."` → `"... and the current Sodium are client-only as
expected."`). No logic change.

Rerun `python3 tools/check_mod_compat.py --root .` (exit 0; output
`/tmp/opencode/checker-hy-review.txt`): **SERVER 0 / CLIENT 0 /
CLIENT_OLD_SABLE_2_0_7 1** triggered incompatibility, 0 required missing, 0
required version violations; built-in self-test **PASS (22 cases)**. Watched:
`sable 2.0.7`, `sodium 0.8.15+mc1.21.1`, `iris 1.8.14-beta.1+mc1.21.1`.

## 4. Remaining 0.8.13 mentions

All 11 occurrences in `OPS-RUNBOOK.md` are historical context or stale-jar
deletion commands, not current-state claims: line 107 (post-downgrade crash log),
line 136 (latent pre-downgrade risk), line 181 (historical refusal motivating
downgrade), line 206 (rollback jar in `/tmp/opencode/aero-boot/old-jars/`),
lines 260–272 (stale-jar check/delete commands), line 290 (expected absence),
lines 302–305 (historical counterfactual refusal line). Checker `0.8.13` hits
are the intentional `CLIENT_OLD_SABLE_2_0_7` historical simulation. ✓

## 5. Scope and ancestry

`git show --numstat --name-status 3045a71`: **2 files only** — `OPS-RUNBOOK.md`
(+84/−40) and `tools/check_mod_compat.py` (+1/−1). No jar, config,
or `automodpack/` drift. `git ls-remote origin refs/heads/main` and
`gh api repos/lo3chan/aeroscapes-server/commits/main` both return `3045a71…`,
and `git merge-base --is-ancestor 3045a71 origin/main` → true (it is currently
remote head, already pushed upstream); this review performed no push.

## Worst issue

Non-blocking prose imprecision at `OPS-RUNBOOK.md:197`: "Any Sable/Sodium/client
swap: replace the jar in `client/mods/` via Git LFS" — the Sable jar lives in
`mods/` (synced to clients via `syncedFiles`), not `client/mods/`; Sodium/Iris
are the `client/mods/` jars. Everything else is accurate and ship-ready.
