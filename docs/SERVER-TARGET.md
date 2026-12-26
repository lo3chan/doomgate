# Deployment target: lo3chan/aeroscapes-server (verified 2026-12-26)

Source: `stargate-lab/aeroscapes-server` clone of https://github.com/lo3chan/aeroscapes-server
(snapshot of live itzg/minecraft-server container on host `itso`).

## Server facts that constrain Doomgate
- Minecraft **1.21.1**, NeoForge **21.1.268** (`TYPE=NEOFORGE`, `-Xmx6G -Xms6G`, ZGC).
  Doomgate pins `neo_version_range=[21.1.248,)` → compatible.
- Runtime **JDK 25**; mod targets Java 21 bytecode → runs fine.
- **162 server mods.** Relevant already-present:
  - `immersive_portals-6.0.7-all.jar` — IP bridge target, live. Config `config/immersive_portals.json`
    (`maxPortalLayer=5`, cross-portal view/sound on).
  - `immersive_portal_sable_bridge-0.1.jar` + `sable-neoforge-1.21.1-2.0.7.jar` + Create Aeronautics /
    Clockwork — physics/vehicle mods. Exotic vehicle crossings stay cut (SPEC §17 #7).
  - `DistantHorizons-3.4.1-1.21.1-fabric-neoforge.jar` (server + client) — bridge chunk loaders
    must stay small radius (2) and config-disableable (`ipBridgeEnabled`); DH+IP visual issues are
    manual-test only.
  - `cloth-config-15.0.166-neoforge.jar` present (IP's missing-from-its-own-mods.toml requirement
    is satisfied on this server — INFO from REVIEW-wave2d).
  - Sodium 0.8.13 + Iris 8.14 (client) — horizon render must be a plain translucent quad, no shaderpack assumptions.
- **No Stargate Journey on the server** and no other stargate/teleport mod. SJ compat (Wave 9) is
  therefore pure stretch: keep the soft-dep declaration, spend no core schedule on it before release.
- Worlds: `aeroscapes_world` main + `aeroscapes_skyworld` template (sky dimension) — addressing is
  dimension-agnostic (dim string in codec), gates must work in non-overworld dims. Chunky pre-gen present.

## Client distribution (AutoModpack) — release checklist input
- `automodpack-server.json`: `syncedFiles` includes `/mods/*.jar`, `autoExcludeServerSideMods=True`,
  `requireAutoModpackOnClient=True`. Host pack in repo `client/mods/` (23 jars) is the *client-only*
  extras; both-side server jars (incl. IP) sync to clients automatically.
- ⇒ Doomgate release = drop `doomgate-1.21.1-<ver>.jar` (side BOTH: server logic + client GUI/render)
  into server `mods/`; AutoModpack distributes it. It must NOT declare itself server-side-only
  (no `side="SERVER"` in mods.toml; our client classes are optional-render only).
- Clients also get `config/` defaultconfigs — Doomgate SERVER config is generated per-world on first
  load (`doomgate-server.toml` in world/serverconfig), no pre-seeding needed.

## Wave implications
- Wave 7 (IP bridge): test with IP 6.0.7-**all** jar specifically (bundles q_misc_util; coordinate
  `maven.modrinth:immersive-portals-neoforge:HbBv6YVB` already resolves it in dev).
- Wave 10 (release): manual checklist must include aerosols-specific scenarios: Sable airship near/
  through gate (expectation: exotic vehicle support cut — gate must not crash/desync), DH LOD active
  while gate open, skyworld gate pair, 4-player simultaneous crossing.
- Do NOT add SJ to this server as part of Doomgate work.
