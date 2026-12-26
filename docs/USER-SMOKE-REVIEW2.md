# USER-SMOKE.md corrections review (79da1ff) — cross-check vs doomgate-sj @ d68b363

Reviewer: Hy (hy4.1-flash), port-0 verification of Flash's `79da1ff`
("[port-0][deepseek-flash] Fix USER-SMOKE false-fail traps (8-chevron, disconnect side, creative break)").
Ground truth: `git show 79da1ff` (stable) + committed blobs only at `doomgate-sj` `d68b363`
(worktree has prune WIP, so no working-tree reads were trusted for cites).
Prescriptions: `docs/USER-SMOKE-REVIEW.md`; current doc: `docs/USER-SMOKE.md` §§4/6.

## Verdict: 7/7 PASS with one botched detail (config TOML section nesting)

All three blocking false-FAIL traps, both minor must-fixes, the transporter nit, and the
scope check are addressed. One new inaccuracy was introduced in fix 1 (`[server]` section
in `config/doomgate-common.toml`); see below.

## Per-fix verification

### 1. 8-chevron — PASS (config key/path exact at spec level; TOML section nesting wrong)

- `CommonStargateConfig.java` at `d68b363`:26 declares
  `public static ModConfigSpec.BooleanValue allow_interstellar_8_chevron_addresses;` and
  :108-110 `allow_interstellar_8_chevron_addresses = server.comment("Decides if 8-chevron
  addresses can be used for dialing within the same galaxy")
  .define("server.allow_interstellar_8_chevron_addresses", false);` — default `false` exact,
  spec key `server.allow_interstellar_8_chevron_addresses` exact.
- `StargateNetwork.java`:609-612 rejects
  `!allow_interstellar_8_chevron_addresses.get() && addressType == ADDRESS_8_CHEVRON &&
  connectionType == INTERSTELLAR` with `INVALID_8_CHEVRON_ADDRESS`;
  `StargateConnection.getType`:267-287 returns `INTERSTELLAR` for different regions sharing a
  galaxy (`terra.json` galactic `milky_way` `[27,25,4,35,10,28]`;
  `nether.json` galactic `milky_way` `[27,23,4,34,12,28]`, extragalactic `[1,35,6,31,15,28,32]`).
- `en_us.json`:1245 `message.doomgate.stargate.error.invalid_8_chevron_address` =
  `"8-rune locksocket address can't dial within the same Galaxy"` — verbatim match in §4.
- §4 is now config-gated optional, states default rejection explicitly (exact string, gate
  resets, no kawoosh), tells the tester to set the key + restart for the success path, and
  says record "not run" if skipped. **No false-pass/false-fail trap remains on the default
  expectation.**
- **Botched detail:** the TOML nesting is not `[server]`. `StargateJourneyConfig.java`:20
  pushes `"Stargate Journey Common Config"`, :43 pushes `"Stargate Config"`, then
  `CommonStargateConfig.init(COMMON_BUILDER)` defines `server.<key>` — so in
  `config/doomgate-common.toml` (registered under that exact filename in
  `StargateJourney.java`:159) the real section is
  `["Stargate Journey Common Config"."Stargate Config".server]` with
  `allow_interstellar_8_chevron_addresses = false`, NOT a top-level `[server]`. A tester
  adding `[server]\nallow_interstellar_8_chevron_addresses = true` creates an ignored key and
  the 8-chevron success step still fails with INVALID_8. Recommend replacing "under `[server]`"
  with "under `["Stargate Journey Common Config"."Stargate Config".server]` (search for
  `allow_interstellar_8_chevron_addresses` in `config/doomgate-common.toml`)".

### 2. Disconnect — PASS

- `CommandInit.java`:92-95: literal `doomgate` (`StargateJourney.MODID = "doomgate"`,
  `StargateJourney.java`:93) → `stargateNetwork` (:47) → `disconnect` (perm 2) →
  `argument("stargate_address", new AddressArgumentType(Address.Type.ADDRESS_9_CHEVRON))` →
  `argument("bypass", BoolArgumentType.bool())` → `CommandInit::disconnectStargate`.
  Order/name/type exact; §6/§7 command syntax correct.
- `CommandInit.java`:335-347: `bypass ? stargate.bypassDisconnectStargate(...) :
  stargate.disconnectStargate(...)`, feedback from
  `message.doomgate.stargate.info.connection_ended.disconnect`.
- `AbstractStargateEntity.java`:990-1013: `dhdDisconnectStargate` → `disconnectStargate`:
  `!CommonStargateConfig.end_connection_from_both_ends.get() && !this.isDialingOut()` →
  `WRONG_DISCONNECT_SIDE`; `this.getOpenTime() <= 0` → `CONNECTION_FORMING`;
  `bypassDisconnectStargate` skips both via `terminateConnection`.
  `CommonStargateConfig.java`:76-78 `end_connection_from_both_ends` default `false`.
- `en_us.json`:1260-1261 / 1253 exact:
  `"Doomgate cannot be disconnected from this side"`,
  `"Cannot disconnect Doomgate while a Connection is forming"`, `"Doomgate disconnected"`.
- §6 primary path (dialing gate A DHD centre), target-bypass form
  (`disconnect <gate-B-9-address> true`), and forming-check wording all accurate.

### 3. Break test split — PASS

- `StargateBlockState.java`:54-64: `getDestroySpeed` returns `-1.0F` when
  `stargate != null && !CommonStargateConfig.can_break_connected_stargate.get()` and
  `stargate.getConnectionState().isConnected()` (config :88-90 default `false`);
  :82-99 `getDestroyProgress` returns `0.0F` for `-1.0F`. Survival-only refusal claim exact.
- `AbstractStargateBlock.java`:181-185 / 187-213 `playerWillDestroy` → `dropStargateItem`
  (creative → `markItemAsDropped()` with no spawned `ItemEntity`; survival → item drops);
  :352-364 `onDestroyedByPlayer` has no connected guard.
- Creative insta-break path: `AbstractStargateRingBlock.java`:58-68 `onRemove` →
  `dropStargateItem(..., null)` + `destroyStargate(level, baseBlockPos, getParts(false), ...)`;
  `StargatePart.java`:59/75-79 `DEFAULT_PARTS`/`getParts(false)` includes `BASE`, so the base
  is set to AIR → `AbstractStargateBaseBlock.java`:201-213 `onRemove` →
  `stargate.removeStargate()` (`AbstractStargateEntity.java`:475-480 →
  `bypassDisconnectStargate(STARGATE_DESTROYED.withInfo())` ends connection +
  `StargateNetwork.get(level).removeStargate(id9ChevronAddress)` unregisters) and
  `destroyStargate` clears remaining parts. §6 creative destructive expectation exact.
- `en_us.json`:1206 `message.doomgate.dhd.error.not_connected_to_stargate` =
  `"Doom Dialer is not connected to a Doomgate"` — post-break DHD string exact.

### 4. Address readout — PASS

- Removed the false "(or the gate's symbols/tooltips)" local-address claim from §4; no
  local-address readout remains (only the DHD top/tooltip and symbol-button hover references,
  which do exist).
- `CommandInit.java`:65-68 `stargateNetwork address` (perm 2) →
  `argument("dimension", DimensionArgument.dimension())` → `getAddress` (:243-270),
  reading `Universe.get(level).getGalaxiesFromDimension(currentDimension)` and
  `getAddressInGalaxyFromDimension(..., dimension)` — dimension resource-key string syntax
  (`minecraft:overworld` in §7) is correct; §4 `<dimension>` placeholder consistent.

### 5. Exact error strings — PASS

`en_us.json` at `d68b363` verbatim:
- :1229-1230 `"Invalid Address (%s)"` + `"No Region with this Address found"` →
  `"Invalid Address (No Region with this Address found)"` (§4 Failure, §5).
- :1225-1226 `"Incomplete Address (%s)"` + `"Too short"` →
  `"Incomplete Address (Too short)"` (§5; `AbstractStargateEntity.java`:753-758
  `incompleteAddress()` uses `incomplete_address.too_short` when `!hasMinValidLength()`).
- :1217 `"Symbol %s is already encoded"` — §5 "Symbol `<n>` is already encoded" with
  template `Symbol %s is already encoded` correct.
- Also spot-checked §4/§6/§7 quotes: :1205, :1234, :1241-1242, :1238, :1245, :1253,
  :1259-1261, :1206, :1191, :1010, :1198, :1019 — all exact.

### 6. Transporter — PASS

- Centre crystal interdimensional-only: `AbstractTransportRingsEntity.java`:249-250
  `allowInterdimensionalTransport = crystalItemHandler.getStackInSlot(0).getItem()
  instanceof MaterializationCrystalItem;` and `TransporterNetwork.java`:424-429
  `SYSTEM_WIDE` requires `allowInterdimensionalTransport()` on both ends;
  `en_us.json`:1052 `tooltip.doomgate.transport_rings.interdimensional_transport.usage` =
  "Place a Materialization Crystal in the center crystal slot of the Transport Rings to allow
  interdimensional transport". Same-dimension needs no crystals ✓.
- 16-block remote: `RingRemoteItem.java`:231-240
  `LocatorHelper.getNearestTransporter(level, player.blockPosition(), 16)`, else
  `"No Transport Rings Nearby"` (`en_us.json`:1191) ✓.
- Panel step: `RingPanelScreen.java`:46-51 adds 6 `RingPanelButton`s calling `menu.pressButton`;
  `TransporterControllerButton.java`:290-299 ENTER buttons use
  `tooltip.doomgate.ring_panel.button.start_transport` = `"Start Transport"`
  (`en_us.json`:1019) — pressing the Start Transport button in the panel screen is required ✓.
- Side-slot non-large-crystal wording consistent with `GoauldRingPanelEntity.java`:252-255
  (`!crystal.isLarge()`) and `AbstractTransportRingsEntity.java`.

### 7. Scope — PASS

`git show --stat 79da1ff`: exactly `docs/USER-SMOKE.md | 144 +++---` (96 insertions,
48 deletions). No code or other docs touched.

## Worst remaining trap

The `[server]` config-section instruction added by fix 1 to §4: `doomgate-common.toml` has
no top-level `[server]`; the key lives under
`["Stargate Journey Common Config"."Stargate Config".server]`. Following the doc literally
and adding a new `[server]` section leaves `allow_interstellar_8_chevron_addresses = false`
in force, so the config-gated 8-chevron success test fails with
"8-rune locksocket address can't dial within the same Galaxy" — a fresh false FAIL created
by the fix. (Secondary nit carried over from `f059750`: `settings get` prints localized
labels such as "Randomize Addresses: false", not literal `randomizeAddresses: false`.)
