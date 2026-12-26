# PENDING-AUDIT — Completeness of `FINAL-SUMMARY.md` §8 pending user actions

Date: 2026-12-26. Scope: read-only completeness audit of §8 ("Pending user actions
(exact list)") against all source docs. Only this file was written.

## Audit basis / HEAD note

- `FINAL-SUMMARY.md` §8 read via `git show HEAD:docs/FINAL-SUMMARY.md` at
  `vanilla-stargate` HEAD **`eef8470`** (`[docs][deepseek-flash] Fork-vs-clean-room
  deployment decision inventory`); worktree clean and §8 byte-identical to HEAD
  at audit time. §8 has **5 items (a–e)**, all user-manual/operator.
- `docs/SJ-FINAL-REPORT.md` §7 read via `git show HEAD:docs/SJ-FINAL-REPORT.md`
  (worktree clean; parallel report-corrections agent had not landed changes at
  audit time).
- `docs/DEPLOY-CHECKLIST.md` §7 (worktree), `docs/USER-SMOKE.md` headings/checklist,
  `stargate-lab/aeroscapes-server/OPS-RUNBOOK.md` §3a step titles,
  `stargate-lab/aeroscapes-server/TELEMETRY-2026-12-26-PRE-FIXES.md` §10 open
  items, and `docs/FORK-DEPLOY.md` (appeared mid-audit, committed at `eef8470`).
- Parallel agents may advance HEAD after this audit; re-check before final use.

## Verdict

**§8 complete: NO.** Coverage of the five named operational blocks (deploy,
Prism/nested test, USER-SMOKE, telemetry window, fork release/version) is strong —
all explicit examples from the audit brief (Prism stale-jar deletion, host-pack
copy, both-worlds backup, fork release/tag, version bump) are present. Gaps are:
(i) the newly landed `FORK-DEPLOY.md` decision/census and clean-room preservation
warning; (ii) DEPLOY-CHECKLIST §7 deploy rollback rule; (iii) Portainer live-only
edits limit with `VIEW_DISTANCE` / `SPAWN_PROTECTION` decision; (iv) optional
Spark during exploration (telemetry §10 item 4); (v) helper-as-root ownership
warning. Stale/wording issues: completed IP-push precondition is stated inside
the pending list and `aeroscapes HEAD df8fbf6` has moved to `ff96f40`.

## Source-item → §8 coverage table

### 1. `docs/DEPLOY-CHECKLIST.md` §7 sign-off checklist

| Source item | In §8? |
|---|---|
| Repo main pulled + `git lfs pull`; head sha recorded | Y — §8a (head-sha recording implicit) |
| 0 players, `save-all flush`, pre-tune backup of mods/config/defaultconfigs/global_packs/resourcepacks/scripts/world datapacks/host-pack/properties + **both worlds** (Btrfs = main only; `cp -a` all worlds) | Y — §8a |
| `/data/mods` = 159 jars (Doomgate 1.0.0, patched Sable 2.0.7 `priority=1500`, FFAPI; no Waystones/Towers/DnT/Sable 2.0.6) | Y — §8a |
| `/data/config` = 301 incl. tuned DH/IP; `/data/defaultconfigs` doomgate template; `/data/global_packs` = 191 | Y — §8a |
| 4 `zzz_fix_*.zip` in `/data/aeroscapes_world/datapacks/` | Y — §8a |
| `server.properties` key-by-key merge; real `rcon.password` preserved | Y — §8a |
| `user_jvm_args.txt` + automodpack JSONs copied; `/data/logs` exists | Y (partial) — §8a; `/data/logs` only implied via §8d GC check |
| Host pack got `client/config/entityculling.json` + Sodium 0.8.15, stale 0.8.13/2.0.6 removed | Y — §8a (**host-pack copy before restart**) |
| Clean restart; §4.2 greps pass; §4.3 manifest has entityculling/sodium/doomgate/sable | Y — §8a |
| Player join: Sable 2.0.7 + Veil 4.6.0 + Sodium 0.8.15, no incompat/mixin crash, nested contraption rotation test, Doomgate dial smoke | Y — §8b + §8a (§4.4 dial smoke) |
| No `doomgate:iris_block` warnings; ≤ baseline ERROR signatures (0 new) | Y (partial) — §8a names "≤7 baseline ERROR signatures"; `doomgate:iris_block` warning grep not explicit |
| **Rollback rule understood:** full rollback = mods+config+world together; keeping current world ⇒ keep Doomgate jar (never remove mod with placed blocks) | **N** — only in §6 narrative; §8d rollback is IP-flags only |
| (§6, adjacent) Prism heap 6144 MiB max / 2048 MiB min | N — minor, §8b omits |

### 2. `docs/USER-SMOKE.md` (headings / checklist summary)

| Source item | In §8? |
|---|---|
| §1 Setup: install only one gate mod (remove `sgjourney`) | Y — §8c ("one gate mod only") |
| §1 Setup: fresh world + creative + cheats/operator | Y (partial) — §8c "fresh world"; creative/cheats/OP implicit |
| §1 Setup: confirm `config/doomgate-common.toml` defaults; `/give` parts | N — minor sub-steps |
| §2 Build gate A (Classic, Overworld) | Y — §8c ("build gates A/B") |
| §3 Build gate B (Nether) | Y — §8c |
| §4 Dial A→B, travel both ways, reverse dial | Y — §8c |
| §5 Error feedback (bad addresses) | Y — §8c |
| §6 Controls/cleanup (disconnect dialing-side, iris, transporter, break cleanup) | Y — §8c |
| §7 Commands smoke (OP/console) | Y — §8c |
| §8 EMI check (EMI Crystallizer / liquidizing stale-jar tell) | Y — §8c |
| §9 Report back (§9 table + `logs/latest.log`) | Y — §8c |

### 3. `OPS-RUNBOOK.md` §3a step titles

| Source item | In §8? |
|---|---|
| Step 0 — preconditions, backup, baseline (+ deploy GC args `4fb8318`, verify `gc.log*`) | Y — §8d |
| Step 1 — container limit 8.6 → 12 GB (Portainer stack 125, heap stays 6 GB, ≥~4 GB free) | Y — §8d |
| Step 2 — IP chunk-loading flag A/B (incl. both rollback values `enableImmPtlChunkLoading=true` + `maxPortalLayer=5`) | Y — §8d (explicit) |
| Step 2 — optional 900 s Spark during exploration | **N** — "Spark" absent from §8 |
| Step 3 — C2ME jar park A/B (only if step 2 unchanged) | Y — §8d |
| Step 4 — `asyncSerialization=false` | Y (by reference) — §8d "steps 4–9 as written in §3a" |
| Step 5 — heap 6 → 8 GB | Y (by reference) — §8d |
| Step 6 — `VIEW_DISTANCE` env 12 → 10 (stack 125 compose env) | Y (by reference only) — §8d "steps 4–9"; **not named explicitly**; live-only edit limit absent from §8 (§6 only) |
| Step 7 — optional portal-cost tuning (`maxPortalLayer` 5→2 repo-applied) | Y — §8d + reference |
| Step 8 — optional/late `sync-chunk-writes=false` | Y (by reference) — §8d |
| Step 9 — 24 h soak | Y (by reference) — §8d |
| Step 0 preamble — helper-as-root ownership guard (`1000:1000`, 250,012 root-owned files) | N — §6 mentions incident, §8 omits guard |

### 4. `TELEMETRY-2026-12-26-PRE-FIXES.md` §10 open items

| Source item | In §8? |
|---|---|
| 1. Schedule maintenance window for §7 steps 0–2 | Y — §8d |
| 2. Verify host free RAM on `itso` before 12 GB limit (32 GB shared host) | Y — §8d ("only if ≥~4 GB host RAM free") |
| 3. Fix GC logging (currently stale) | Y — §8d step 0 |
| 4. Optional Spark during next heavy exploration to capture stall window | **N** |
| 5. Decide `VIEW_DISTANCE` 12→10 **and** `SPAWN_PROTECTION` 0→16 via stack 125 (gameplay tradeoff; env re-forced every boot; repo has no compose/stack files) | **N** — neither env name in §8; §6 names both, §8d step 6 only by reference |

### 5. `docs/SJ-FINAL-REPORT.md` §7 manual items (HEAD)

| Source item | In §8? |
|---|---|
| Install — pick ONE gate mod (replace `sgjourney`, fresh world) | Y — §8c |
| Build classic gate (24-block 7×7 pattern, right-click base, `classic_dhd`) | Y — §8c (via `USER-SMOKE.md`) |
| Costs after rebalance ≈465 direct items / 27 diamonds — verify in-game | N — minor |
| Dial/travel smoke (6 symbols + PoI, known addresses, creative return, server commands, correct gene syntax) | Y — §8c |
| EMI check (Crystallizer water / Advanced Crystallizer lava; no liquidizing tab) | Y — §8c |

### 6. `docs/FORK-DEPLOY.md` (appeared mid-audit; committed `eef8470`)

| Source item | In §8? |
|---|---|
| Live-world census of `doomgate:gate_block`/`chevron_block`/`dhd_block`, stored clean stacks, `data/doomgate.dat` records (§5a) | **N** |
| Decide (a) swap only if census = 0 vs (b) keep clean-room live + fork in fresh world; license policy MIT vs CC BY-NC-SA-4.0 (§5a/b, §0) | **N** (§8a/§8c effectively assume (b) without stating the decision) |
| If swapping with clean gates present: 7-step migration (backup, catalogue, dismantle, swap both server+client jars & park clean config templates, test-boot copy, announce address reset, rollback) (§5a′) | **N** |
| Clean-room preservation: never remove Doomgate jar with placed gates; zero registry overlap means swap destroys clean gates | **N** (same gap as DEPLOY-CHECKLIST §7 rollback rule) |

## Exact proposed lines to add to `FINAL-SUMMARY.md` §8

Top-priority additions (quoted text ready for orchestrator's final message):

1. Append to §8a:
   > "**Deploy rollback rule understood:** full rollback = mods + config + worlds together; keeping the current world ⇒ keep the Doomgate 1.0.0 jar (never remove the mod while clean gates are placed); Btrfs snapshot covers `aeroscapes_world` only, so `aeroscapes_skyworld` and any other loaded world must be restored from the §1 file backup. Also confirm 0 `doomgate:iris_block` warnings and record the deployed head sha."
2. Append to §8d:
   > "**Portainer live-only edits (stack 125 on `itso`; repo has no compose/stack files):** only the container memory limit (step 1: 8.6→12 GB) and env-forced `VIEW_DISTANCE` (step 6: 12→10) / `SPAWN_PROTECTION` (0→16) are editable live; editing repo `server.properties.example` does nothing live, and `VIEW_DISTANCE=12`/`SPAWN_PROTECTION=0` are re-written from container env every boot. Decide the `VIEW_DISTANCE` 12→10 and `SPAWN_PROTECTION` 0→16 gameplay tradeoff (telemetry §10 item 5)."
3. Append to §8d:
   > "**Optional 900 s Spark profile** during a heavy/stalling exploration window (OPS-RUNBOOK §3a step 2; telemetry §10 item 4 — the last profile window was lag-free) to capture `Can't keep up` stall attribution. **Helper-as-root guard:** future helper writes to `/data` must run as uid 1000 or `find /data -user root -exec chown 1000:1000 {} +` afterwards."
4. New §8f:
   > "**Fork-vs-clean-room deployment decision (`docs/FORK-DEPLOY.md`):** before any swap, census the live world for placed `doomgate:gate_block`/`chevron_block`/`dhd_block`, stored clean item stacks, and `data/doomgate.dat` gate records; choose (a) swap `doomgate-1.21.1-1.0.0.jar` → `doomgate-1.21.1-0.6.57-doomgate1.jar` only if census = 0, or (b) keep clean-room live and trial the fork in a fresh world (also an MIT vs CC BY-NC-SA-4.0 license decision). If swapping with clean gates present, follow the 7-step migration (backup, catalogue, dismantle/accept loss, swap both server and client jars and park clean config templates, test-boot a world copy, announce address reset, rollback); never remove the Doomgate jar with placed gates."
5. Minor — append to §8c:
   > "Setup details: fresh world in creative with cheats/operator, confirm freshly generated `config/doomgate-common.toml` defaults, `/give` the gate parts; verify first-gate-pair cost ≈465 direct items / 27 diamonds."

## DUPLICATED / stale items in §8

- **§8a precondition ("aeroscapes IP-best commit pushed — `4c9fe0e` ... verified pushed at write time (aeroscapes HEAD `df8fbf6`, 0 ahead / 0 behind)")**: already **done in repo**, not a pending user action; and `df8fbf6` is now stale as a current head (aeroscapes HEAD = `ff96f40`, runbook §3a wording fix). Move to §7/§6 precondition note or mark "DONE ✓" and refresh to `ff96f40`.
- **§8d step 2 parenthetical ("repo-applied best-attempt ... `4c9fe0e`, pushed; sandbox-boot-verified, effective on next deploy+restart")**: duplicates §6 ✓ wording inside the pending list; the genuinely pending part is only the live deploy/restart + portal round-trip. Consider trimming the parenthetical while keeping the live test and restore-both rollback.
- **Superseded review claims in `FINAL-SUMMARY-REVIEW.md` §5**: (i) "commit + push Aeroscapes IP config before §8a pull" and (ii) "update OPS-RUNBOOK §3a step 2 to repo-applied state" are resolved by `4c9fe0e`/`df8fbf6`/`ff96f40`; `maxPortalLayer 5→3` is superseded by the landed `5→2`. Do not re-add.
- **§7 heads/timestamps** ("23:45 UTC", vanilla `ebf726a` 37 ahead, "+1 = 38 pending"): stale as current state (vanilla HEAD now `eef8470`; aeroscapes `ff96f40`), though explicitly caveated as "at write time" with a re-snapshot instruction.
- **§8e (ii)** wording nit: "`0.6.57-doomgate1` (jar name at `3084a02`)" — `3084a02` is a commit; the jar is `doomgate-1.21.1-0.6.57-doomgate1.jar` at HEAD `3084a02`. Item itself is valid and pending (undecided).

## Verification limits

- All checks are document/commit inspection; no live host (`itso`), Portainer,
  Prism client, or in-game smoke was touched. No files other than this audit were
  modified; no push performed.
