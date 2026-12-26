# USER-SMOKE.md review (f059750) — cross-check vs doomgate-sj @ d68b363

Reviewer: Muse (muse-ember), port-0 cross-check of Flash's `USER-SMOKE.md` (`f059750`).
Ground truth: `doomgate-sj` at `d68b363` via `git show` (BlockInit/ItemInit/CommandInit,
ClassicStargateBaseBlock/StargatePart, ClassicDHDScreen/DHD API, IrisInfo/interface code,
TransporterNetwork/RingRemoteItem, en_us.lang), plan `SJ-FINAL-VERIFY.md` §§3–4, outcome
`SJ-FINAL-REPORT.md` §4/§6 (PENDING-15/19).

## Verdict: CONDITIONAL PASS — fix 3 false-FAIL traps before handing to the user

IDs, give commands, diagram, DHD click flow, command literals/arg order/permissions, EMI
category names, and most quoted strings verify exactly. Three steps as written will make a
correct build look broken (or send the tester hunting for UI that does not exist):

1. **§4 optional 8-chevron dial expects success under defaults — it cannot succeed.**
   Terra and nether are different regions in the *same* `doomgate:milky_way` galaxy
   (`address_region/terra.json`, `nether.json` galactic_addresses), so
   Overworld→Nether is `INTERSTELLAR` (`StargateConnection.getType`:267-287).
   `StargateNetwork.createConnection`:609-612 rejects `ADDRESS_8_CHEVRON` +
   `INTERSTELLAR` when `server.allow_interstellar_8_chevron_addresses=false` (default,
   `CommonStargateConfig`:108-110) with `INVALID_8_CHEVRON_ADDRESS`
   ("8-rune locksocket address can't dial within the same Galaxy",
   `message.doomgate.stargate.error.invalid_8_chevron_address`), gate resets, no kawoosh.
   All three post-strip regions share milky_way, so *no* cross-region 8-chevron dial can
   succeed under defaults. (Inherited from SJ-FINAL-VERIFY §3.2 step 5, which notes the
   same-galaxy rejection and then picks a same-galaxy pair.) Fix: expect the INVALID_8
   rejection under defaults, or set `allow_interstellar_8_chevron_addresses=true`
   (server config, restart) before the step; add the exact INVALID_8 string to §4 Failure.
2. **§6 disconnect (DHD centre and `/disconnect … false`) only works from the dialing
   side.** Defaults: `server.end_connection_from_both_ends=false`
   (`CommonStargateConfig`:76-78). `AbstractStargateEntity.disconnectStargate`:999-1003
   returns `WRONG_DISCONNECT_SIDE` ("Doomgate cannot be disconnected from this side") on the
   target (non-`isDialingOut`) gate, and `CONNECTION_FORMING` ("Cannot disconnect Doomgate
   while a Connection is forming") while `getOpenTime()<=0`. This applies equally to the
   DHD centre button (`DHD.engageStargate` → `dhdDisconnectStargate` →
   `disconnectStargate`) and to `disconnect <addr> false` (CommandInit calls the same
   non-bypass path). A tester who traveled A→B and then tries B's DHD (or
   `disconnect <B-9addr> false` before the §6 break test) gets an error / nothing happens.
   Fix: "centre-disconnect at the gate that dialed; for the target gate use
   `disconnect <addr> true` (bypass) or disconnect the dialing gate." Smoke §7's
   "use `true` to bypass a forming connection" is true but understates bypass (it also
   bypasses the side check, `CommandInit.disconnectStargate` → `bypassDisconnectStargate`).
3. **§6 connected-break refusal is survival-only, but §1 tells the tester to stay in
   creative.** The refusal is only `StargateBlockState.getDestroySpeed` returning `-1.0F`
   when connected && `can_break_connected_stargate=false` (default false,
   `CommonStargateConfig`:88-90) plus `getDestroyProgress==0` — vanilla-style hardness.
   There is no server-side connected guard in `playerWillDestroy`/`onDestroyedByPlayer`
   (`AbstractStargateBlock`:181-184,352-364 just drops the item / handles covers), and
   creative insta-break bypasses hardness (as with bedrock). In creative the tester will
   break the connected part, `onRemove` destroys the whole gate
   (`AbstractStargateRingBlock.onRemove`:58-68), and records a false "connected gate breaks
   (bug)" FAIL — also destroying the gate needed for step (2) of the same sub-test.
   Fix: run sub-test (1) in survival (temporary `/gamemode survival`); the
   creative-return travel tests stay creative.

Minor must-fixes (confusing, non-blocking):

4. **§4 address reading: "(or the gate's symbols/tooltips)" does not exist.** There is no
   DHD/stargate local-address readout at d68b363: `ClassicDHDScreen`/`AbstractDHDScreen`
   render only the 192×192 background, 39 symbol buttons, centre button, and the
   "Hold Shift…" footer — no address text. `ClassicStargateBlock.appendHoverText` (block
   *item* tooltip) shows Point-of-Origin/Symbols-set names, not the region address; ring
   glyphs are the dimension's symbol set, not a dialable sequence. The command method in
   the same bullet is correct and authoritative (`stargateNetwork address <dim>`, perm 2,
   CommandInit `getAddress`; boot-verified FINAL-REPORT row 15) — delete the parenthetical.
5. **§5/§6 exact strings.** Smoke quotes inner fragments, not the wrapped on-screen text:
   unknown address → `Invalid Address (No Region with this Address found)`
   (`message.doomgate.stargate.error.invalid_address` = "Invalid Address (%s)" +
   `…invalid_address.no_address_region`, Dialing.java:110); incomplete `1,2` →
   `Incomplete Address (Too short)` (`…incomplete_address` wrapper +
   `…incomplete_address.too_short`, Dialing.java:59-63 — length < `MIN_DIALED_ADDRESS_LENGTH`=7;
   the smoke's "/ dialing aborted" alternative is *not* this path: `dialing_aborted` is used
   only by StopMotion/Universe encode-after-PoO paths, StopMotionStargateEntity:243/252,
   UniverseStargateEntity:270/279, not a Classic centre-press with 2 symbols);
   duplicate → `Symbol %s is already encoded` (includes the number,
   `message.doomgate.stargate.error.symbol_in_address`). §6 break step (2): after
   break/unregister the DHD says `Doom Dialer is not connected to a Doomgate`
   (`message.doomgate.dhd.error.not_connected_to_stargate`, DHD.java:178/203) — smoke's
   quoted "No Doomgate connected" (`info.doomgate.no_stargate_connected`) has **zero Java
   usages at d68b363**, and the hedge "No Doomgate …" still doesn't match the actual text.
6. **§6 transporter centre-crystal overstatement (harmless, doesn't block a pass).**
   Centre slot accepts only non-large Materialization (`AbstractTransportRingsEntity`:184-185)
   but it only enables *interdimensional* transport
   (`…transport_rings.interdimensional_transport.usage`: "Place a Materialization Crystal in
   the center crystal slot … to allow interdimensional transport"; `TransporterNetwork`:429-434
   SYSTEM_WIDE check). Same-dimension ~10-block transport needs no crystals; with
   `disable_energy_requirements=true` the FE check is skipped entirely
   (`TransporterNetwork.REQUIRE_ENERGY=!disable_energy_use`:35,435-447) and range is estimated
   from capacity (goauld 1,000,000, `CommonTransporterConfig`:52-54) ≫10 blocks.
   Remote: needs a transporter within 16 blocks of the *player*
   (`RingRemoteItem.handleTransport`: nearest within 16, else "No Transport Rings Nearby");
   panel: must open the panel screen and press Start Transport within its comm range — merely
   placing it nearby does nothing. Side slots accept any supported non-large crystal
   (incl. transfer/memory), not only the three listed. Reword to "optional for same-dim".

## 1. IDs, counts, diagram — PASS (exact)

Registrations at `d68b363` (`BlockInit.java` / `ItemInit.java`):

- `CLASSIC_STARGATE_RING_BLOCK = registerBlock("classic_stargate_ring_block",…)` :89,
  `CLASSIC_STARGATE_CHEVRON_BLOCK = registerBlock("classic_stargate_chevron_block",…)` :87,
  `CLASSIC_STARGATE_BASE_BLOCK = registerBlock("classic_stargate_base_block",…)` :85,
  `CLASSIC_DHD = registerDHDBlock("classic_dhd",…)` :121 → `/give` ids in §1 are exact.
- Optional ids also exact: `copper_iris` ItemInit:171 (11 regional iris items :171-194 incl.
  golden/naquadah*/trinium/bronze/steel), `basic_interface` BlockInit:268,
  `goauld_transport_rings` BlockInit:162, `goauld_ring_panel` :166, `goauld_ring_remote`
  ItemInit:63, `materialization_crystal` :95, `control_crystal` :89, `energy_crystal` :97,
  `communication_crystal` :101.

Footprint: `StargatePart.DEFAULT_PARTS` (non-smaller, unshielded) = BASE + 23 parts;
`ClassicStargateBaseBlock.getClassicStargateBlock` maps chevrons =
{LEFT, LEFT3_ABOVE, LEFT3_ABOVE4, LEFT2_ABOVE6, ABOVE6, RIGHT2_ABOVE6, RIGHT3_ABOVE4,
RIGHT3_ABOVE, RIGHT} = **9**, all other crafting parts = **14 ring** + 1 base. Cell-by-cell
the offsets match the smoke/SJ-FINAL-VERIFY diagram exactly, e.g. y=6: (2,6)C,(1,6)R,(0,6)C,
(−1,6)R,(−2,6)C; y=0: (2,0)R,(1,0)C,B,(−1,0)C,(−2,0)R; y=1: (3,1)C,(2,1)R,(−2,1)R,(−3,1)C.
Diagram is left–right symmetric, so placement facing/mirror cannot flip it — the §2
"same facing" advice is harmless but not enforced (`checkParts` tests block identity per
part position only, any Orientation; base FACING = opposite player look,
`getStateForPlacement`). Chevrons are ring-perimeter parts (incl. the two at y=0 flanking
the base), not interior sockets — diagram places them correctly.
Assembly via `useItemOn` (empty hand or ordinary item; control-crystal branch only when
`enable_address_choice` — smoke's "do not use a control crystal" warning correct),
failure string `block.doomgate.stargate.classic.incorrect_setup` = "Incorrect setup".

## 2. Dial GUI / address semantics — PASS (with §4 parenthetical fix above)

- ClassicDHDScreen: 39 buttons `i=0..38`, 192×192 (`AbstractDHDScreen` imageWidth/Height),
  centre `ClassicDHDBigButton.Dialing` at (69,69) sends `-1` → `engageStargate()`.
  `getSymbol()` = canon only if `classic_dhd_canon_button_layout=true` (default false,
  ClientDHDConfig) else symbol index — smoke's number/tooltip method works either way.
  Numbers: `dhd_symbols_numbers` default **true**; renderNumber iff
  `dhd_symbols_numbers.get() == isShiftDown()` (DHDSymbolButton:149) ⇒ default shows symbols,
  Shift shows numbers — smoke §4 correct. Footer/tooltip keys confirm.
- Encode path: `DHD.encodeSymbol` → `dhdEngageSymbol(…, canEngageStargate=false)` (encodes
  only); screen auto-closes when `!menu.getDHD().getAddress().canGrow()` (ClassicDHDScreen
  onClose; `Address.Mutable.canGrow`:700 false once PoO encoded or length 9) — smoke's
  "click 6 symbols + PoO 0, screen auto-closes, reopen, centre dials" exact. Centre while
  connected disconnects instead (DHD.engageStargate `isConnected` branch) — subject to fix 2.
- DHD open: top face (no Shift) → dialing menu; side/Shift-top → crystal menu *if*
  `hasPermissions(player,true)` (ClassicDHDBlock.use) — smoke omits the permission condition
  (own DHD in creative: fine). Tooltip `tooltip.doomgate.dhd.dialing_menu` =
  "Right-Click on the top to open dialing menu" exact. Range 16 (`AbstractDHDEntity`:80
  DEFAULT_CONNECTION_DISTANCE=16); template 9 blocks (SJ-FINAL-VERIFY §3.1) consistent.
- Addresses per-dimension region values, not coordinates — correct; condition
  `randomizeAddresses=false` (CommonStargateNetworkConfig:17-19 default false) correctly
  gated in smoke §4 with `settings get` first. Known sequences match region JSONs
  terra `[27,25,4,35,10,28]`, nether `[27,23,4,34,12,28]`, end-milky_way `[13,24,2,19,3,30]`,
  nether extragalactic `[1,35,6,31,15,28,32]` (for the reframe in fix 1).

## 3. Kawoosh / travel / error strings — PASS except fixes 1+5

Kawoosh lethal: `AbstractStargateEntity`:920 `entity.hurt(KAWOOSH damageSource, Float.MAX_VALUE)`
unless `KAWOOSH_IMMUNE` entity tag (:934) / item-disintegrate config — "do not stand in the
gate while forming" correct. Travel both ways in creative under defaults
`two_way_wormholes=CREATIVE_ONLY`, `reverse_wormhole_kills=true` (CommonStargateConfig:80-86)
correct; §1 config claims (`disable_energy_requirements=true` StargateJourneyConfig:116-118
port-2b default, `generate_random_solar_systems=true`) exact.

Exact en_us values at d68b363 (keys the checker should quote):

| Case | Key(s) | Exact on-screen text |
|---|---|---|
| Unknown region | `…stargate.error.invalid_address` + `…invalid_address.no_address_region` | `Invalid Address (No Region with this Address found)` |
| Incomplete (1,2) | `…stargate.error.incomplete_address` + `…incomplete_address.too_short` | `Incomplete Address (Too short)` |
| Duplicate symbol | `…stargate.error.symbol_in_address` | `Symbol %s is already encoded` |
| No gates / no dimensions | `…stargate.error.no_stargates` / `…no_dimensions` | `Dialed Solar System has no Doomgates` / `…has no Dimensions` |
| Same region | `…stargate.error.same_system_dial` | `Cannot dial the same Solar System` (Dialing.java:129-130, all address types resolving to own region — smoke §4 parenthetical correct for *same-region*) |
| 8ch interstellar (default) | `…stargate.error.invalid_8_chevron_address` | `8-rune locksocket address can't dial within the same Galaxy` |
| Not enough power | `…stargate.error.not_enough_power` / `message.doomgate.dhd.error.not_enough_energy` | `Not enough power (%s required)` / `Doom Dialer does not have enough energy` (DHD variant only when energy required; inert under `disable_energy_requirements=true`) |
| DHD unlinked | `message.doomgate.dhd.error.not_connected_to_stargate` | `Doom Dialer is not connected to a Doomgate` |
| Disconnect side/forming | `…stargate.error.wrong_disconnect_side` / `…connection_forming` | `Doomgate cannot be disconnected from this side` / `Cannot disconnect Doomgate while a Connection is forming` |

## 4. Controls — iris PASS; disconnect/break/transporter fix 2/3/6

- **Disconnect command syntax PASS**: `disconnect <stargate_address: ADDRESS_9_CHEVRON> <bypass: bool>`
  (CommandInit disconnectStargate) — but see fix 2 for side/forming semantics of `false`.
- **Iris PASS**: right-click assembled gate with iris item → `AbstractStargateBlock.setIris`:315-343
  → `IrisInfo.addIris`:189-198 sets progress MAX + state CLOSED immediately; second iris →
  `message.doomgate.stargate.error.already_has_iris` = "Doomgate already has an Iris";
  travel blocked → `message.doomgate.stargate.error.iris` = "Travel blocked by Iris"
  (Wormhole.java:371). All 11 iris ids registered (above). Interface: mode cycle via
  Shift+right-click empty hand (`AbstractInterfaceBlock.useWithoutItem`:84-93; tooltip
  `block.doomgate.basic_interface.description.mode` same) to Iris
  (`block.doomgate.interface.mode.iris`="Iris"); redstone 1–7 closes / 8–15 opens
  (`AbstractInterfaceEntity.handleRedstone` + en_us `tooltip…iris.usage.input_1/2`). Nit: with
  an item in hand Shift+right-click hits `useItemOn` (no cycle) — say "empty hand".
- **Transporter KEPT — smoke matches FINAL-REPORT, not just the verify-plan hedge:**
  FINAL-REPORT §6 PENDING-19 "both KEPT — matter_projector/goauld+ancient rings/panel/remote
  present"; registrations BlockInit:159-166 + recipes present at d68b363
  (`goauld_transport_rings`, `goauld_transport_ring`, `goauld_ring_panel`, `goauld_ring_remote`).
  `transporterNetwork getAllTransporters <dim>` lists `getID()+coords` (CommandInit
  getTransporters). Crystal/remote/panel wording: fix 6.
- **Break cleanup**: disconnect-then-break — `playerWillDestroy` + ring/base `onRemove`
  (`AbstractStargateRingBlock`:58-68, `AbstractStargateBaseBlock`:201-212) drop the gate item
  (onRemove passes `player=null`, so drop happens in creative too) and `destroyStargate`
  clears remaining parts + unregisters (gone from `getAllStargates`). Connected-refusal and
  post-break DHD message: fixes 3+5.

## 5. Commands smoke — PASS

CommandInit at d68b363 (all literals `doomgate` root, `stargateNetwork`/`transporterNetwork`/`gene`):

- `version` perm **0**, `settings get` perm **0** — smoke correct. (Literal printed labels are
  "Randomize Addresses: false" etc., en_us:1332ff — smoke's `randomizeAddresses:` paraphrase
  is a nit, values/defaults exact. `version` "e.g. 23" matches FINAL-REPORT row 15 boot3.)
- `address <dim>` perm 2 → `Address of Dimension %s in Galaxy %s is %s`; smoke §7 expected
  strings match FINAL-REPORT row 15 verbatim.
- `dial` perm 2: arg1 `AddressArgumentType(ADDRESS_9_CHEVRON)`, arg2 unconstrained, arg3 bool
  kawoosh. **Smoke example parses**: `-1-2-3-4-5-6-7-8-0-` → `Address.Immutable.read(StringReader)`
  consumes `[-0-9]` (Address:568), length 9 with PoO → `getType()=ADDRESS_9_CHEVRON`
  (`fromLength(9)`), satisfying the typed arg; `-27-25-4-35-10-28-0-` accepted by the
  unconstrained arg (also the 6-symbol printed form). Note for the writer: the code's own
  `EXAMPLE_9_CHEVRON="-1-2-3-4-5-6-7-8-"` (no PoO) also parses via the length+1 rule
  (Address.getType:178-183) — smoke's with-PoO canonical form is the clearer choice. Keep.
- `gene <target> add <ancient|inherited|artificial>` / `gene <target> remove` — **correct
  order** (EntityArgument `target` registered *before* the `add`/`remove` literals; three
  separate `add` registrations, perm 2 on the `gene` literal). Smoke's
  `@e[type=minecraft:pig,limit=1]` example is a valid single-entity selector form.
- `transporterNetwork version` perm 0, `getAllTransporters`/`reload` perm 2 — smoke correct.

## 6. EMI — PASS (exact)

`DoomgateEmiCategories` (compat/emi, d68b363): `CRYSTALLIZING` titleKey
`block.doomgate.crystallizer`, `ADVANCED_CRYSTALLIZING` titleKey
`block.doomgate.advanced_crystallizer` → en_us:309-310 "Crystallizer" / "Advanced
Crystallizer". `DoomgateEmiPlugin.register` adds exactly those two categories + workstations;
no liquidizing category at d68b363 (FINAL-REPORT §5 PENDING-15). Smoke §8 names/fluids
(water basic / lava advanced) exact. (Minor: EMI search is most reliable by crystal item, as
smoke's parenthetical offers — searching the word "crystallizing" alone is not guaranteed to
surface a category literally named "Crystallizer".)

## Summary of required edits to USER-SMOKE.md

1. §4 optional 8-chevron: default expectation is INVALID_8 rejection (or config-flip first);
   add exact INVALID_8 string to Failure list. **(blocking)**
2. §6/§7 disconnect: dialing-side-only for centre/`false`; target side needs `true` bypass;
   mention forming-state. **(blocking)**
3. §6 break (1): refusal test in **survival**, not the creative the setup mandates. **(blocking)**
4. §4: delete "(or the gate's symbols/tooltips)" — command is the only readout. (minor)
5. §5/§6: quote wrapped exact strings; drop "dialing aborted" for the 1,2 centre-press case;
   post-break DHD text = "Doom Dialer is not connected to a Doomgate". (minor)
6. §6 transporter: centre materialization = interdimensional-only; remote ≤16 blocks from a
   ring; panel needs Start Transport press. (nit — step still passes as written)

Everything else — give ids (14/9/1/1 + optionals), 7×7 diagram vs StargatePart offsets,
DHD 39-button/auto-close/centre flow, Shift-for-numbers, kawoosh warning, travel both ways,
iris install/close/redstone thresholds, commands (gene order, perm-0 version/settings,
dial 9ch+PoO hyphen parse), EMI Crystallizer/Advanced Crystallizer — verified accurate at
`d68b363`. No code changes requested; doc-only fixes.
