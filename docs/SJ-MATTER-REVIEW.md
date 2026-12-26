# SJ-P2b matter_projector fix 80187df — independent cross-check (Hy)

Reviewer: Hy (hy4.1-flash). READ-ONLY on `doomgate-sj` (`git show`, `git ls-remote`, `gh api`;
no checkout, no build, no writes there). Evidence: `git show 80187df`, `SJ-BALANCE.md` §3.4,
`SJ-STRIP-REVIEW2.md`, `/tmp/opencode/sj-fix-boot.log`, `create-1.21.1-6.0.10.jar`,
remote `lo3chan/doomgate-sj` main.

**Verdict: APPROVE.** Single-line, spec-exact fix; item exists; boot clean; fix is on remote main.

## 1. Diff scope and content

`git show 80187df --stat`:
```
commit 80187df1e0bf62d843dcae72193f897fc8513686
    [port-2b-fix] matter_projector: brass_ingot -> andesite_alloy per SJ-BALANCE §3.4

 src/main/resources/data/doomgate/recipe/matter_projector.json | 2 +-
 1 file changed, 1 insertion(+), 1 deletion(-)
```
Only that one file, 1 insertion / 1 deletion. Core before (`80187df^`) and after (`80187df`):
```
  "pattern": [ "AIA", "RMR", "NIN" ],
  "key": {
    "M": { "item": "doomgate:materialization_crystal" },
    "I": { "item": "aether:zanite_gemstone" },
    "N": { "item": "create:brass_sheet" },
    "A": { "item": "create:brass_ingot"    },   // before
    "A": { "item": "create:andesite_alloy" },   // after
    "R": { "item": "minecraft:redstone" }
  },
  "result": { "id": "doomgate:matter_projector", "count": 8 },
  "neoforge:conditions": [ aether mod_loaded, create mod_loaded ]
```
Pattern, all other keys, result id/count 8, and both mod-loaded guards are byte-identical;
only key `A` changed from `create:brass_ingot` to `create:andesite_alloy`. Valid JSON before and after.

## 2. Balance alignment (`SJ-BALANCE.md` §3.4)

§3.4 ("Optional gate parts", line 211):
> `- matter_projector (yield 8): AIA/RMR/NIN = A=create:andesite_alloy ×2, I=aether:zanite_gemstone ×2,`
> `  N=create:brass_sheet ×2, R=minecraft:redstone ×2, M=materialization_crystal ×1.`

`SJ-STRIP-REVIEW2.md` §5 / "Worst remaining issue (non-blocking)" named exactly this single deviation:
> "`matter_projector` uses `create:brass_ingot` for pattern key `A` instead of `create:andesite_alloy`
> specified in `SJ-BALANCE.md` §3.4 (yield 8 unchanged) — a minor balance-table deviation."

Other §3.4 rows: no other deviation to fix. Spot-check against `git show 80187df` recipes:
`goauld_transport_ring` (`NMN/M M/NMN`, N=`aether:zanite_gemstone`, M=`matter_projector`),
`ancient_transport_ring` (N=`create:andesite_alloy`), `goauld_transport_rings` /
`ancient_transport_rings` (`TTT/TNT/EOC`, N=`zanite_gemstone`/`andesite_alloy`), `crystallizer`
(`INI/BRB/IAI`, A=`create:andesite_alloy`, B=water_bucket ×2), `reaction_chamber`
(`INI/RHR/INI`) — all match §3.4. The strip review's runner-up nits (stellarview config names,
orphan naquadah/trinium assets, kept shells, dead config values) are cosmetic and out of scope
for this one-line fix.

## 3. Item existence (`create:andesite_alloy`)

Independent `unzip -p` on `/workspace/smoke/stargate-lab/aeroscapes-server/mods/create-1.21.1-6.0.10.jar`:
- `assets/create/lang/en_us.json`: `"item.create.andesite_alloy": "Andesite Alloy"` (plus
  `"advancement.create.andesite_alloy": "Sturdier Rocks"`).
- `assets/create/models/item/andesite_alloy.json`, `assets/create/textures/item/andesite_alloy.png`,
  `data/create/recipe/crafting/materials/andesite_alloy.json`,
  `data/create/advancement/recipes/misc/crafting/materials/andesite_alloy.json`,
  `data/create/recipe/andesite_ladder_from_andesite_alloy_stonecutting.json` — the item is
  registered, modelled, craftable and referenced by other recipes/advancements in the shipped Create jar.
- Also documented as a verified pack id in `SJ-BALANCE.md` §2 (line 121).

## 4. Boot evidence (`/tmp/opencode/sj-fix-boot.log`)

```
[22:18:53] [main/INFO] [minecraft/RecipeManager]: Loaded 3321 recipes
[22:18:59] [Server thread/INFO] [minecraft/DedicatedServer]: Done (3.220s)! For help, type "help"
```
`matter_projector` error/warning hits: **0**; recipe-load error/failure/warning hits: **0**.
Server reached `Done`, ran RCON briefly, and shut down cleanly (Gradle reports exit 143 from the
intentional SIGTERM of `:runServer`, not a crash).
Caveat, recorded for accuracy: the log timestamps (22:18:33–22:19:02) precede commit `80187df`
(22:19:13 +0000) by ~11 s, so this boot exercised the same recipe file with the pre-fix
`brass_ingot` key. Both variants are structurally identical valid JSON and all other ingredients
(including `create:andesite_alloy`, already used by `crystallizer` and `ancient_transport_ring`)
were loaded in that boot, so there is no new load risk; a post-commit boot is not separately required
for this one-token ingredient swap, but note the boot is not strictly a post-fix boot.

## 5. Push / remote state

- `git ls-remote origin HEAD refs/heads/main`: both = `80187df1e0bf62d843dcae72193f897fc8513686`.
- `gh api repos/lo3chan/doomgate-sj/commits/main`: sha `80187df...`, subject
  `[port-2b-fix] matter_projector: brass_ingot -> andesite_alloy per SJ-BALANCE §3.4`.
- `gh api repos/lo3chan/doomgate-sj/commits/80187df`: 1 file modified, +1/-1.
Hence `80187df` is the tip of (and trivially an ancestor of) remote `main`. No fetch or ref update
was performed locally to avoid interfering with the iris executor's parallel worktree.
