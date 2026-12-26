# DOOMGATE — Theme & Flavor Bible

Authoritative for all names, textures, and player-facing text. Subsequent waves must use these strings verbatim. `SPEC.md` owns mechanics; this file owns presentation. Mod title **Doomgate**, modid `doomgate`, package `io.github.lo3chan.doomgate`.

---

## 1. Final name table

All registry names are lowercase `snake_case` under the `doomgate:` namespace. Display names are Title Case as written here.

| Registry id | Kind | English display name | Notes |
|---|---|---|---|
| `doomgate:gate_block` | Block (+ automatic block item) | **Doomgate Ring Block** | Gunmetal ring segment; 60-cell vertical band (51 ring blocks + 9 locksockets replacing cells — see SPEC/factcheck). The assembled structure is called the **Doomgate Ring**. |
| `doomgate:chevron_block` | Block (+ automatic block item) | **Rune Locksocket** | Replaces 9 ring-band cells; emerald-green rune core. In code/docs: chevron / locksocket. |
| `doomgate:dhd_block` | Block (+ automatic block item) | **Doom Dialer** | Pedestal console; GUI title "Doom Dialer". In code/docs: DHD / Dialer. |
| `doomgate:iris_block` | Block (+ automatic block item) | **Doomgate Iris Block** | Stretch feature only (SPEC); iron shutter in the aperture. Drop first if cut. |

**Horizon:** the green arcane-fire event horizon is block-entity + render state inside the aperture. **No `doomgate:horizon` block/item registration.** It has no item and is never placeable.

**Items:** **none beyond the automatic block items above** — no consumables, no glyph items, no address memorabilia item, no ore/ingot/gem/tool/weapon/armor/food. If the written-book address backup from `docs/BRAINSTORM-hy41.md` is implemented, it uses vanilla `minecraft:written_book` with `minecraft:writable_book`, not a new item.

**Entities:** **none** — no custom entities, mobs, or projectiles.

---

## 2. Visual identity

- **Ring:** gunmetal/iron segments with dark steel trim and recessed panel seams; heavy, engineered, crown-like silhouette. Emerald-green rune cores sit in the 9 Rune Locksockets and ignite sequentially during dialing (fault state flashes crimson).
- **Event horizon:** **green arcane-fire**, swirling translucent teal-green with bright crest highlights. Explicitly **not** Stargate blue — zero blue-dominant tones; keep green channel dominant (`G > B > R`) on every horizon pixel so it never reads as SJ blue.
- **Doom Dialer:** iron pedestal crowned by a circular sorcery-sigil inlaid with circuit traces; a stylized angular **mask emblem** (original geometric visage, no Marvel likeness) at the center. Glyphs are original geometric **runes**, not SJ glyph art.
- **Textures:** procedural/simple pixel-art textures only (generated in code or flat 16×16/32×32 originals, optionally tinted from vanilla iron/stone). No copied Marvel, SJ, or IP assets, logos, fonts, or glyph sheets.

### Texture palette (hex)

| Role | Hex | Use |
|---|---|---|
| Gunmetal base | `#3A3E45` | Ring block face, Dialer body |
| Iron highlight | `#555B63` | Bevels, rivets, worn edges |
| Worn edge | `#6E757E` | Minimal edge wear only |
| Dark steel trim | `#23262B` | Panel borders, trim, Dialer base |
| Deep recess / shadow | `#15171A` | Seams, mask eye-slits |
| Deep emerald | `#1B7F4B` | Unlit rune socket bed |
| Emerald glow | `#2FD47A` | Lit locksocket core, Dialer circuit lines |
| Hot core highlight | `#9BFFC4` | Rune specular / active chevron |
| Horizon void | `#0E3B32` | Deepest horizon layer |
| Arcane teal-green | `#19A882` | Horizon body (green-dominant) |
| Arcane-fire crest | `#5FFFC0` | Edge fire, kawoosh surge |
| Inner flash | `#C4FFE8` | Brief establish flash only |
| Fault crimson | `#C83232` | Unknown-address error flash (not identity palette) |
| Offline amber | `#D08B2A` | Offline / timeout warning only |

---

## 3. Flavor voice

Register: **imperious masked monarch** — terse, commanding, theatrical, never jokey. "Doom commands the threshold." Use **the Monarch** / **his majesty** in prose; never dump Marvel proper nouns. All lines below are original; copy verbatim into lang files.

### Mod description (2 sentences, for `neoforge.mods.toml` and README)
> Doom commands the threshold: from iron and emerald, his majesty's servants raise ring and locksocket by hand. Every rune is a royal decree, and every horizon burns green at his word.

### Advancements (minimal set of 5)

| Advancement id | Name | Description |
|---|---|---|
| `doomgate:first_segment` | **A Fraction of Iron** | The first ring block is laid before the monarch's eye. |
| `doomgate:ring_crowned` | **The Ring Is Crowned** | Ring and locksockets align; the threshold answers. |
| `doomgate:first_dial` | **Speak the Rune** | Seven runes are spoken, and green fire stirs. |
| `doomgate:first_travel` | **Cross the Threshold** | His majesty steps through arcane fire and emerges unscathed. |
| `doomgate:two_gates` | **Two Domains, One Decree** | Two gates acknowledge one crown; distance yields. |

Triggers: ring block placed / complete ring detected / first dial initiated / first traversal / two gates linked. No extra advancement items.

### Doom Dialer GUI strings

| Key suffix | Context | String |
|---|---|---|
| `title` | GUI title | **Doom Dialer** |
| `error.unknown_address` | Unknown address | No gate answers that address. |
| `error.destination_offline` | Destination unloaded/offline | That gate is offline. |
| `status.gatewarm` | Kawoosh / gatewarm phase | Gatewarming — arcane fire surges; stand clear. |

Optional extra error strings if implemented (same register, short): `Interdimensional dialing is forbidden.` · `That gate is already engaged.` · `The threshold timed out.`

### Dialing status lines (5)

1. `Rune accepted: <n> of 7.`
2. `Locksocket <n> ignites.`
3. `Seven runes sealed. The Dialer seeks a gate.`
4. `Gatewarming — arcane fire gathers.`
5. `Threshold open. Step forward by royal leave.`

`<n>` is the 1-based rune/locksocket index. Keep status lines under ~48 characters so they fit chat/GUI overlays.

---

## 4. Progression flavor (no new mechanics)

- Constructing a gate is a **tribute of iron and emerald**: iron for the ring's bulk, emerald-light for the locksockets' burning cores. "Emerald" is the visual metaphor for the rune glow — actual recipes use only vanilla `minecraft:iron_ingot`, `minecraft:stone_bricks`, `minecraft:diamond`, `minecraft:redstone`, `minecraft:ender_pearl` (plus `minecraft:iron_bars` for the stretch iris). **Do not add an emerald ingredient** or imply one in tooltips/advancements.
- Flavor framing for milestones: the first ring block is a **tribute laid**; the completed ring is **crowned**; dialing is **speaking the rune decree**; the open horizon is a **threshold granted by royal leave**; a second gate **binds two domains to one crown**.
- The Dialer's address book is knowledge, not an item: a gate reveals its own address, and approaching a gate commits its address to memory. No custom consumables, no XP gates, no new ores or progression tiers.

---

## 5. Hard rules for builders

1. **Vanilla-only registrations:** no custom ores, weapons, tools, armor, food, mobs, or other items. Registry surface is exactly the four blocks in §1 (+ their automatic block items) and nothing else; the horizon is render/BE state, not a block.
2. **Corrected vanilla recipe ids:** every recipe ingredient is `minecraft:*`. Use **`minecraft:redstone`** (never `minecraft:redstone_dust`) and **`minecraft:writable_book`** (never `minecraft:book_and_quill`) if the written-book inscription backup is implemented.
3. **No Marvel proper-noun dumping:** no "Doctor Doom", "Victor Von Doom", "Latveria", "Baxter Building", etc. in flavor text, names, tooltips, or comments. Write **the Monarch** / **his majesty**. "Doomgate", "Doomgate Ring Block", and "Doom Dialer" are the user-chosen names and are the only permitted uses of "Doom".
4. **No copied assets or text:** zero assets, textures, glyph sheets, dialogue, or slogans copied from Marvel, Stargate, Stargate Journey, or Instant Teleport. All runes and the mask emblem are original procedural/simple art.
5. **Palette discipline:** green arcane-fire horizon only; no blue/cyan-dominant portal visuals.
6. **Identifiers and i18n:** all registry names lowercase `snake_case` under `doomgate:`; display names exactly as in §1. All player-facing text goes through lang files (`Component.translatable`), never hardcoded in Java.
