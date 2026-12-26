# Doomgate (SJ fork) — manual in-game smoke checklist

Remaining **manual** verification from `SJ-FINAL-VERIFY` §§3–4 (headless-only so far; see
`SJ-FINAL-REPORT` §§4, 6–7). Plain-language tick boxes with expected result and what failure
looks like. IDs, commands, addresses, and GUI flow are traced to `SJ-FINAL-VERIFY` §§3–4 and
`doomgate-sj` at `d68b363`. Client GUI behaviour is **per verify plan §3.2** (client was not run
headlessly); where a step was not run, mark it "not run".

## 1. Setup

- [ ] **Install only one gate mod.** Remove the old `sgjourney` jar from `mods/` and add the
      Doomgate jar. The mod ID is `doomgate`, so both jars can technically coexist without a
      duplicate-ID error — do not run both; their content/design differs.
- [ ] **Fresh world + creative + cheats/operator.** Old SJ worlds/configs do not carry over
      (configs are now `config/doomgate-common.toml` and `doomgate-client.toml`; dev run dir:
      `run/config/`). Stay in **creative** for the return-through-wormhole tests: default
      `two_way_wormholes = "CREATIVE_ONLY"`, `reverse_wormhole_kills = true` (both under
      `["Stargate Journey Common Config"."Stargate Config".server]`).
- [ ] **Confirm defaults** by checking the freshly generated `config/doomgate-common.toml`:
      `disable_energy_requirements = true` under `["Stargate Journey Common Config".server]`
      (no power needed), and `generate_random_solar_systems = true` under
      `["Stargate Journey Common Config"."Stargate Network Config".server]`.
      Expected: gates dial with no power/energy items.
- [ ] **Give yourself the parts** (OP/cheats; in chat):

      /give @s doomgate:classic_stargate_ring_block 14
      /give @s doomgate:classic_stargate_chevron_block 9
      /give @s doomgate:classic_stargate_base_block 1
      /give @s doomgate:classic_dhd 1

      Optional later sections: `doomgate:copper_iris`, `doomgate:basic_interface`,
      `doomgate:goauld_transport_rings 2`, `doomgate:goauld_ring_panel`,
      `doomgate:goauld_ring_remote`, `doomgate:materialization_crystal`,
      `doomgate:control_crystal`, `doomgate:energy_crystal`,
      `doomgate:communication_crystal`.

- **Failure:** jar not listed in the mod list; `/give` says unknown item (old jar or wrong id);
  world load crash; content from both mods present (both jars installed).

## 2. Build gate A (Classic, Overworld)

SJ has **no ghost block preview** — build from this diagram (7×7 vertical plane, one block thick).
`R` = `classic_stargate_ring_block` (14), `C` = `classic_stargate_chevron_block` (9),
`B` = `classic_stargate_base_block` (1), `.` = air (keep empty).

```text
y=6:  .  C  R  C  R  C  .
y=5:  R  R  .  .  .  R  R
y=4:  C  .  .  .  .  .  C
y=3:  R  .  .  .  .  .  R
y=2:  R  .  .  .  .  .  R
y=1:  C  R  .  .  .  R  C
y=0:  .  R  C  B  C  R  .
      -3 -2 -1  0 +1 +2 +3   (x; y rows from bottom)
```

- [ ] Pick a flat, clear spot with 7 blocks of headroom. Place `classic_stargate_base_block`
      at bottom-centre `(0,0,0)`, facing toward you (the block faces opposite your horizontal
      look direction on placement). Place all 23 other blocks in the **same plane**; keep the
      inner opening and every `.` cell air. All parts share the same facing.
- [ ] **Assemble:** right-click the base block with an empty hand (or an ordinary item; do not
      use a control crystal for the plain build). Expected: base becomes the Classic Doomgate
      (`classic_stargate` block) and all 23 ring/chevron crafting blocks convert to 23
      `classic_ring` blocks with an assembled gate block entity. There is no separate ghost
      preview or rotation animation at this step.
- [ ] **Place and open the DHD:** place `classic_dhd` on the ground in front of the gate, same
      level, facing the gate, **within 16 blocks** of the base (the shipped template puts it
      9 blocks in front). Right-click the **top** face (not the side, not Shift) to open the
      dialer. Expected: 192×192 Classic Doom Dialer screen with 39 symbol buttons and the
      centre dial button. Tooltip on the DHD top says "Right-Click on the top to open dialing
      menu". (Side / Shift + right-click opens the crystal menu instead.)

- **Failure:** chat/actionbar says "Incorrect setup" and the blocks stay as crafting blocks
  (check footprint, same plane/facing, or obstruction in the aperture/`.` cells); DHD opens the
  wrong menu; pressing a DHD symbol says "Doom Dialer is not connected to a Doomgate" (DHD more
  than 16 blocks away / not facing or linked); no gate entity.

## 3. Build gate B (Nether)

A single gate cannot complete a dial to another dimension — you need a target gate.

- [ ] Creative-teleport to the Nether away from the arrival portal area, e.g.
      `/execute in minecraft:the_nether run tp @s 0 80 0`, make a safe platform, and repeat the
      exact 7×7 pattern **plus a `classic_dhd` 9 blocks in front**. Keep gate blocks out of any
      portal arrival area. Assemble by right-clicking the base as above.
- **Failure:** "Incorrect setup" in the Nether (pattern/obstruction), or no DHD connection when
  opening the top.

## 4. Dial A → B, travel both ways, then reverse

Read this first: addresses in this fork are **per-dimension address-region values**, not derived
from coordinates (corrected plan §3.2), so while the `Randomize Addresses` setting is `false` the
same 6 symbols work for any gate in that dimension. Still confirm the live value first:

- [ ] Run `/doomgate stargateNetwork settings get` (OP). Output prints localized labels, expected:
      `Randomize Addresses: false` and `Generate Random Solar Systems: true` (not literal
      `randomizeAddresses: false`). If `Randomize Addresses` is `true`, do **not** use the table
      below: get the actual symbols with
      `/doomgate stargateNetwork address <dimension>` and use those. The Classic DHD screen has
      no on-screen "local address" text readout — use the
      `/doomgate stargateNetwork address <dimension>` command output to confirm the real
      address; do not copy example addresses blindly if configs differ.

Known 7-chevron addresses (click the 6 symbols in order, then Point of Origin `0`):

| Target | DHD symbol clicks |
|---|---|
| Overworld | `27, 25, 4, 35, 10, 28, 0` |
| Nether | `27, 23, 4, 34, 12, 28, 0` |
| End (common Milky Way address) | `13, 24, 2, 19, 3, 30, 0` |

Default client layout shows symbols; hold Shift to show the symbol numbers, or match the hover
symbol/tooltip. Clicking the 7th (PoO `0`) **auto-closes** the screen — it only encodes, it does
not dial yet.

- [ ] **Dial Overworld → Nether:** at gate A's DHD click `27, 23, 4, 34, 12, 28, 0`; screen
      closes. Reopen the DHD (right-click top) and click the **centre dial button**. Expected:
      7 chevrons lock, the kawoosh forms, wormhole opens, no red error and no power message.
- [ ] **Warning — lethal kawoosh:** do not stand in the gate while it is forming. Move clear
      until the event horizon settles.
- [ ] Walk through from the DHD side of gate A into the open event horizon. Expected: arrive at
      gate B in the Nether, sane facing/position, no fall/stuck/damage; gate B is open.
- [ ] **Return:** walk back through gate B's open wormhole in creative (default `CREATIVE_ONLY`
      allows it) to gate A. Expected: return to the Overworld gate A.
- [ ] **Reverse dial Nether → Overworld:** at gate B's DHD click `27, 25, 4, 35, 10, 28, 0`,
      reopen, click the centre dial button; walk through to gate A and return in creative.
- [ ] *(Optional, config-gated — cannot succeed under shipped defaults)* **8-chevron dial within
      a galaxy:** Overworld and Nether are different regions in the same `milky_way` galaxy, so
      an 8-chevron address there is `INTERSTELLAR`, and the default
      `server.allow_interstellar_8_chevron_addresses = false` rejects it with
      "8-rune locksocket address can't dial within the same Galaxy"
      (`INVALID_8_CHEVRON_ADDRESS`), gate resets, no kawoosh. To test success, **first** open
      `config/doomgate-common.toml` (the world's `serverconfig/` copy on a dedicated server),
      find the existing section
      `["Stargate Journey Common Config"."Stargate Config".server]` (search for
      `allow_interstellar_8_chevron_addresses`), set
      `allow_interstellar_8_chevron_addresses = true` (spec key
      `server.allow_interstellar_8_chevron_addresses`, default `false`), and restart the
      world/server. **Warning:** a new root `[server]` section is ignored — the key must be in
      the nested section above. Then from Overworld click Nether
      extragalactic address `1, 35, 6, 31, 15, 28, 32, 0` (7 symbols + PoO = 8-chevron),
      reopen, centre dial. Expected: connection establishes. If you skip the config change,
      record "not run" (or test the default rejection: expect "8-rune locksocket address can't
      dial within the same Galaxy", gate resets, no kawoosh). (7-chevron between two gates in
      the same region is rejected with "Cannot dial the same Solar System"; use a 9-chevron
      gate ID if testing same-dimension gates.)

- **Failure:** no kawoosh / no lock after centre click; "Doom Dialer does not have enough
  energy" or "Not enough power (%s required)" (`NOT_ENOUGH_POWER`, energy config not disabled as
  expected); "Dialed Solar System has no Doomgates" / "Dialed Solar System has no Dimensions"
  (gate B missing, wrong dimension/address, or server state); "Invalid Address (No Region with
  this Address found)" (wrong symbols, or `Randomize Addresses: true`); "8-rune locksocket
  address can't dial within the same Galaxy" (`INVALID_8_CHEVRON_ADDRESS`, 8-chevron while
  `allow_interstellar_8_chevron_addresses=false`); travel sends you to void/wrong place or
  connection drops mid-travel; gate stuck open. Save the log (section 9) if any of these occur.

## 5. Error feedback (bad addresses)

- [ ] At a DHD enter unknown 7-chevron `1, 2, 3, 4, 5, 6, 0` (screen auto-closes), reopen,
      centre click. Expected red feedback "Invalid Address (No Region with this Address found)"
      (`INVALID_ADDRESS`), no kawoosh, gate returns idle.
- [ ] Clear/reset, then enter only `1, 2` and press centre. Expected red feedback
      "Incomplete Address (Too short)" (address shorter than 7 symbols), no kawoosh, gate resets.
- [ ] Click a symbol you already entered. Expected "Symbol <n> is already encoded" (exact
      template `Symbol %s is already encoded`; the offending symbol number is included).
- **Failure:** crash, gate stays in a dialing/open state with no error, kawoosh still forms on an
  invalid address, or no chat/actionbar feedback.

## 6. Controls and cleanup

- [ ] **Disconnect via DHD (primary path):** while a connection is open after dialing A→B,
      go to the **dialing gate's** DHD (gate A) and click the centre dial button. Expected:
      connection ends, both gates close, wormhole disappears. By default
      `server.end_connection_from_both_ends = false` in
      `["Stargate Journey Common Config"."Stargate Config".server]`, so clicking the **target** gate B's DHD
      centre button does not disconnect: it reports "Doomgate cannot be disconnected from this
      side" (`WRONG_DISCONNECT_SIDE`). Failure: nothing happens or gate remains open.
- [ ] **Disconnect via command:**
      `/doomgate stargateNetwork disconnect <stargate_address> <bypass>` — first arg is the
      9-chevron gate ID, second is `true|false`. Use the **dialing** gate's ID with `false`
      (e.g. `/doomgate stargateNetwork disconnect <gate-A-9-address> false`); for the **target**
      gate use `true` to bypass the side check (e.g.
      `/doomgate stargateNetwork disconnect <gate-B-9-address> true`). Expected: feedback
      "Doomgate disconnected", both gates close. While the wormhole is still forming
      (`getOpenTime() <= 0`), a non-bypass `false` call reports "Cannot disconnect Doomgate
      while a Connection is forming" (`CONNECTION_FORMING`); `true` bypasses both the side and
      forming checks.
- [ ] **Iris (kept in this fork):** right-click an assembled gate with `doomgate:copper_iris`
      (or iron/golden/diamond/netherite/naquadah/trinium/bronze/steel iris). Expected: installed
      and **closed immediately**; walking into the closed gate gives "Travel blocked by Iris"
      and does not teleport. Put a `doomgate:basic_interface` near/adjacent, Shift + right-click
      it **with an empty hand** to cycle its mode to **Iris**, then apply redstone to the
      interface: signal 1–7 closes, 8–15 opens. Verify closed blocks travel and open allows it.
      Failure: missing iris item/recipe, second iris says "Doomgate already has an Iris",
      travel passes while closed, interface has no Iris mode or redstone has no effect.
- [ ] **Transporter rings (kept in this fork):** place two `doomgate:goauld_transport_rings`
      blocks ~10 blocks apart in the Overworld at the same y. **Same-dimension transport needs
      no crystals**; crystals are optional (the centre slot's `materialization_crystal` only
      enables **interdimensional** transport; side slots accept any supported non-large crystal
      such as `energy_crystal` / `control_crystal` / `communication_crystal` or transfer/memory
      crystals). To transport: stand within **16 blocks** of a ring and right-click while
      holding `doomgate:goauld_ring_remote` (beyond 16 blocks it says "No Transport Rings
      Nearby"); or place a `doomgate:goauld_ring_panel` within range, open its screen, and
      press the **Start Transport** button (merely placing the panel nearby does nothing).
      Expected: player teleports between the two ring sets;
      `/doomgate transporterNetwork getAllTransporters minecraft:overworld` lists both blocks.
      Failure: no teleport, missing item/block, "No Transport Rings Nearby" / "No Transporter in
      range" / "Ring Panel is not connected to Transport Rings", error in log.
- [ ] **Break cleanup — survival connected refusal (survival only):** while a gate is
      **connected**, switch temporarily to survival (`/gamemode survival`) and use a pickaxe on a
      ring/chevron/base block. Under the default `server.can_break_connected_stargate = false`
      in `["Stargate Journey Common Config"."Stargate Config".server]`,
      expected: block **refuses to break** (zero break progress via `getDestroySpeed = -1.0F`),
      structure intact, connection stays open. Switch back to creative afterward.
- [ ] **Break cleanup — disconnected gate:** disconnect first (dialing gate's DHD centre button
      or command above), then break one ring/chevron part (or the base) in either mode.
      Expected: gate is removed and unregistered (no longer appears in
      `/doomgate stargateNetwork getAllStargates <dim>`), its DHD says "Doom Dialer is not
      connected to a Doomgate", and in **survival** it drops its gate item (in creative the
      creative insta-break marks the item as dropped, so no item drops). **Failure:** in
      survival the block breaks while connected under the default config (bug); after any break
      the connection stays open, orphan `classic_ring`/`classic_stargate` blocks remain, or the
      gate still appears in network listings; post-break DHD does not say "Doom Dialer is not
      connected to a Doomgate".
- [ ] **Break cleanup — creative connected break (destructive, do last):** on a fresh
      **connected** gate in **creative**, hardness is bypassed, so mining any ring/chevron/base
      block **does break the gate** — this is expected, not a bug. Expected: the connection ends
      (wormhole disappears, both gates close), all remaining gate blocks are removed, and the
      gate is unregistered (gone from `/doomgate stargateNetwork getAllStargates <dim>`); its
      DHD then says "Doom Dialer is not connected to a Doomgate"
      (`message.doomgate.dhd.error.not_connected_to_stargate`). Do not count this creative break
      as a "connected gate breaks" failure. *(Optional/config-dependent: only with
      `can_break_connected_stargate = true`, breaking while open in survival should
      close/terminate the connection and unregister the gate; record as not run unless testing
      that config.)*

## 7. Commands smoke (OP / server console)

In chat prefix with `/`; in server console omit the `/`. Permission 2 unless noted.

- [ ] `/doomgate stargateNetwork version` (perm 0) → prints network version integer (e.g. `23`
      in the SJ verification), no error.
- [ ] `/doomgate stargateNetwork settings get` (perm 0) → prints localized labels:
      `Randomize Addresses`, `Generate Random Solar Systems`, `Random Addresses From Seed`,
      `Prioritize Primary Doomgates`; default expected `Randomize Addresses: false`,
      `Generate Random Solar Systems: true`. Record the `Randomize Addresses` value in your
      report.
- [ ] `/doomgate stargateNetwork address minecraft:overworld` → `-27-25-4-35-10-28-`;
      `minecraft:the_nether` → `-27-23-4-34-12-28-`; `minecraft:the_end` →
      `-13-24-2-19-3-30-` (valid while `Randomize Addresses: false`; expect "Address of Dimension
      ... is ...").
- [ ] `/doomgate stargateNetwork getAllStargates minecraft:overworld` (and
      `minecraft:the_nether`) → lists each registered gate with its **9-chevron address**
      (format `-s1-s2-...-s9-`, ending in `0`) and coordinates. Use this to confirm gates are
      registered and to copy the real `<stargate_address>` for `dial`/`disconnect`.
- [ ] `/doomgate stargateNetwork dial <stargate_address> <target_address> <do_kawoosh>`:
      first argument = dialing gate's 9-chevron address; second = target 7-chevron printed form
      (or 6-symbol form or extragalactic 8-chevron form); third `true|false`. Format example
      (replace the first address with your real gate ID printed by `getAllStargates`):

      /doomgate stargateNetwork dial -1-2-3-4-5-6-7-8-0- -27-25-4-35-10-28-0- true

      Expected: feedback "connection established" and the gate connects; `false` skips kawoosh.
- [ ] `/doomgate stargateNetwork disconnect <stargate_address> false` (from the **dialing**
      side only; for the **target** side use `true` to bypass the side check) → feedback
      "Doomgate disconnected", gate closes. `true` bypasses both the side check and the
      forming-connection check; `false` on the target gives "Doomgate cannot be disconnected
      from this side", and `false` while forming gives "Cannot disconnect Doomgate while a
      Connection is forming".
- [ ] `/doomgate gene <target> add <ancient|inherited|artificial>` and
      `/doomgate gene <target> remove`: **syntax reminder — `<target>` (entity selector) comes
      before `add`/`remove`**; e.g. `gene @e[type=minecraft:pig,limit=1] add ancient`. Syntax/tab
      completion smoke only (gene gameplay content may be stripped; not a gate test).
- [ ] *(Optional, transporter kept)* `/doomgate transporterNetwork getAllTransporters
      minecraft:overworld`, `/doomgate transporterNetwork version` (perm 0),
      `/doomgate transporterNetwork reload`.
- **Failure:** unknown command / parse error; wrong address output while
  `Randomize Addresses: false`; `dial`/`disconnect` fails with a real console error; `gene`
  rejects the target-before-`add` order.

## 8. EMI check (client with EMI 1.1.24 installed)

- [ ] Open the EMI recipe browser and search `crystallizing` (or a crystal item, e.g. transfer
      crystal). Expected: two Doomgate categories — **Crystallizer** and **Advanced
      Crystallizer** — with water tank/input + slots for the basic Crystallizer and lava tank/
      input + slots for the Advanced Crystallizer. `transfer_crystal` uses `minecraft:water`;
      `advanced_transfer_crystal` uses `minecraft:lava`. No liquidizing categories or tabs.
- **Failure:** a liquidizing tab/category appears (stale jar from before cleanup); categories
  missing or empty (EMI plugin not loaded / jar mismatch); client crash. If EMI is not installed
  in the test client, record "static-only / not run".

## 9. Report back

Copy this table into your reply and fill Pass/Fail plus any exact error text/log line:

| Step | Pass/Fail | Notes or log line |
|---|---|---|
| 1. Setup / fresh world / give items | | |
| 2. Build gate A + DHD opens | | |
| 3. Build gate B in Nether | | |
| 4. Dial A→B, kawoosh, travel + return | | |
| 4. Reverse dial B→A, travel both ways | | |
| 4. Optional 8-chevron dial (config-gated) | | |
| 5. Unknown / incomplete / duplicate symbol | | |
| 6. Disconnect (dialing-side DHD; command side/bypass) | | |
| 6. Iris install / close / open / block travel | | |
| 6. Transporter rings + remote/panel (same-dim, no crystals needed) | | |
| 6. Break: survival connected refusal; creative connected break/cleanup | | |
| 7. Commands smoke (`settings get`, `address`, `dial`, `gene` syntax) | | |
| 8. EMI Crystallizer / Advanced Crystallizer | | |

Include at the top: jar filename + build/commit if known, `Randomize Addresses` value from
`settings get`, singleplayer vs server, creative vs survival, client vs dedicated, and whether
EMI was installed.

**Send the full log file:** `logs/latest.log` in your Minecraft instance folder (dev run:
`run/logs/latest.log`). Before sending, you can pre-filter the usual failure signatures:

```sh
grep -nE 'Mixin apply|Could not assign Space Location|Missing model' logs/latest.log
```

Also check `crash-reports/` if the client/server crashed. If a check fails, include the last
~30 log lines around the failure timestamp and the exact on-screen message.

---

Source tracing: block/item ids (`classic_stargate_ring_block`, `classic_stargate_chevron_block`,
`classic_stargate_base_block`, `classic_dhd`, `copper_iris`, `basic_interface`,
`goauld_transport_rings`, `goauld_ring_panel`, `goauld_ring_remote`, crystals) verified in
`BlockInit.java` / `ItemInit.java` at `doomgate-sj` `d68b363`; command literals and argument
order verified in `CommandInit.java` at `d68b363`; addresses/config defaults/footprint and GUI
flow from `SJ-FINAL-VERIFY` §§3–4 and `SJ-FINAL-REPORT` §7.
