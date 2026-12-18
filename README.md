# AugmentedTrims

AugmentedTrims turns vanilla armour trims into **attuned armour** and adds eleven **Ability
Stars** — one per trim material — that let players cast powerful abilities tied to the trim
they wear.

Trim an armour piece and it becomes attuned to that material. Find a **Formless Star** in a
desert temple, attune it at a smithing table, and you can cast that material's ability while
wearing matching trimmed armour. Every star and every armour piece climbs four tiers of
attunement:

| Tier | Name |
|---|---|
| 1 | Part Attuned |
| 2 | Half Attuned |
| 3 | Mostly Attuned |
| 4 | Fully Attuned |

Higher tiers make abilities stronger — longer range, bigger effects, shorter cooldowns — and
the tier an ability is cast at depends on both your star and the armour you are wearing.

## Features

- **11 abilities**, one for each trim material: Iron, Diamond, Gold, Amethyst, Emerald, Lapis,
  Quartz, Copper, Resin, Netherite and Redstone.
- **Armour attunement** — applying any vanilla trim makes a piece Part Attuned, and an
  **Attunement Template** raises its tier up to Fully Attuned.
- **Attunable stars** — found as Formless Stars in desert temple loot, attuned and upgraded at
  a smithing table using the vanilla netherite upgrade template.
- **Tier on the item** — stars and trimmed armour show their attunement tier in their lore.
- **Lapis negation field** — a full set of lapis-trimmed armour blocks other players' non-lapis
  stars nearby, and lapis stars still work inside it.
- **Built-in help book** — every player gets a written book on their first join explaining
  everything, and can request a new copy at any time.
- **Configurable** — loot odds, ability tuning, cooldowns, visuals and the lapis field are all
  in `config.yml` / `trims.yml`, hot-reloadable with `/trims reload`.

## Requirements

- **Paper** server, version **26.1.2** or newer (one jar covers the whole 26.x line)
- **Java 21** or newer

## Installation

1. Drop `AugmentedTrims-<version>.jar` into your server's `plugins/` folder.
2. Start the server. `config.yml` and `trims.yml` are generated in `plugins/AugmentedTrims/`.
3. Optionally edit them to suit your server, then run `/trims reload`.
4. Every player receives the help book on their first join — no setup needed.

## How it works

### Trimmed armour

- Applying a vanilla armour trim to a piece makes it **Part Attuned** (tier 1). Re-applying a
  trim always resets the piece to tier 1.
- Each trimmed piece displays its tier in its lore as a gold line, for example
  `Half Attuned (tier 2/4)`. Other lore on the piece is kept.
- Raise a piece's tier at a smithing table:

```
Template slot:   Attunement Template
Equipment slot:  the trimmed armour piece
Addition slot:   an item of the armour's own trim material (e.g. diamond)
```

- The material item is consumed and the tier rises by one, up to **Fully Attuned** (tier 4).
- The Attunement Template is returned with **one use spent** and disappears after its last use:
  - **Attunement Template**: 2 uses
  - **Advanced Attunement Template**: 4 uses (1 in 8 found templates is advanced)
- No result is shown for untrimmed armour, a material that does not match the trim, or a piece
  already at tier 4.

### Ability Stars

Stars are not crafted — they are found, then attuned.

**Attuning a Formless Star** at a smithing table:

```
Template slot:   Netherite Upgrade Smithing Template (the vanilla one)
Equipment slot:  Formless Star
Addition slot:   an item of the material you want (see the material list below)
```

- The template is consumed and the star becomes **Part Attuned** (tier 1) for that material.
- A plain vanilla nether star cannot be attuned.

**Upgrading an attuned star** uses the same layout with the attuned star and an item of the
**same** material:

- The star's tier rises by one, up to tier 4.
- The netherite upgrade template is **returned undamaged** — it is not consumed.
- Using a *different* material item re-attunes the star to that material at tier 1 (and
  consumes the template as usual).

### Material items

The addition slot accepts these items for each trim material:

| Trim material | Item |
|---|---|
| Copper | Copper ingot |
| Iron | Iron ingot |
| Gold | Gold ingot |
| Diamond | Diamond |
| Emerald | Emerald |
| Lapis | Lapis lazuli |
| Netherite | Netherite ingot |
| Amethyst | Amethyst shard |
| Quartz | Quartz |
| Redstone | Redstone |
| Resin | Resin clump |

### Casting

Hold an attuned star in your main hand and right-click to cast. Casting requires worn armour
trimmed in the star's material.

The **cast tier** is the lower of:

- the **star's tier**, and
- the **armour's tier** — the lowest attunement tier among the worn pieces of that material,
  capped by how many pieces you wear.

So a full set of four is needed to reach tier 4, and a mixed set only reaches its weakest piece:

```
4444 armour + tier 4 star -> tier 4
4434 armour + tier 4 star -> tier 3
4424 armour + tier 4 star -> tier 2
4444 armour + tier 2 star -> tier 2
```

While casting you see `Ability activated.` in green, `Ability on cooldown.` in red, or
`You need <Material> trim armour to power this star.` when your trim set does not match.

- Cooldowns are tracked per material and mirror onto the vanilla item cooldown display. They
  survive armour swaps, dropping the star, re-attuning and relogging; restarting the server
  clears them.
- Without matching trim armour, the star shows a permanent cooldown until you wear some.
- Dying or logging out cancels an active ability; the cooldown keeps running.
- Armour tiers are stored on the item, so they survive repairs, renaming and enchanting.
  Trimmed armour and attuned stars from older versions count as tier 1.
- Only the four armour slots count (no elytra or held items).

## Abilities

| Ability | Material | What it does |
|---|---|---|
| Arrow Torrent | Iron | A stream of arrows along your crosshair, blocked by terrain (2–4 arrows/s for 3–5 s) |
| Facet Guard | Diamond | For 5–6 s every hit you take is capped at 8 / 6 / 4 / 3 damage and knockback is dropped. Void and `/kill` are never capped |
| Gilded Step | Gold | Dash 6 / 9 / 12 / 15 blocks along your crosshair, then gain **Speed V** for 10 s (up to 30 s). Stops at walls and refuses a landing with no floor (14–20 s) |
| Resonance | Amethyst | Sonar ping: players within 10 / 15 / 20 / 25 blocks glow through walls for 5–8 s (28–40 s) |
| Verdant Pact | Emerald | Heals you and players within 8 / 12 / 16 / 20 blocks for 2–5 ♥ plus Regeneration I; refused when nobody is hurt (45–60 s) |
| Rune Anchor | Lapis | Stamp a rune, then cast again (6–12 s later, within 45–240 s) to snap back to it. Dropped on death |
| Refract | Quartz | Incoming projectiles are deflected back at the shooter along a solved arc; tier 4 homes |
| Thunderstrike | Copper | Lightning on the block you look at, no fire, 15 armour-ignoring damage in a 3 block radius |
| Cobweb Shot | Resin | Throws a single cobweb that lands as a real block; no damage |
| Dread Aura | Netherite | **Toggle.** While on, players within 1 / 2.5 / 4 / 5.5 blocks (tiers 1–4) get blindness + nausea for 5 s |
| EMP | Redstone | Pulse in a 4 / 6 / 8 / 10 block sphere: redstone reads powered, lamps light, levers and buttons toggle, doors and gates toggle, pistons extend and retract (pistons break and drop as an item), TNT primes, dispensers dispense, droppers drop and note blocks play. **Nothing is ever placed in the world** |

Ability notes:

- **Facet Guard** caps the *base* damage of every hit while it is up, so armour and protection
  push the real hit even lower. It stops burst damage, not a swarm — ten zombies at 2 damage
  each still kill you. Tune the cap with `abilities.diamond.tiers.<tier>.max-damage`.
- **Gilded Step** is a block raycast, not a raw teleport: it stops just short of the first
  wall, needs a floor within `abilities.gold.landing-search` blocks of the aim point, and
  shortens itself in three steps before refusing. A successful step clears fall distance and
  grants Speed V for `abilities.gold.speed-seconds` seconds (default 10, capped at 30, `0`
  disables the boost). A refused step grants no speed and spends no cooldown.
- **Resonance** is applied to players only by default (`abilities.amethyst.only-players`); set
  it to `false` to outline every mob as well. Glowing shows position through walls but reveals
  nothing else, and the ping is refused — and free — when nobody is in range.
- **Verdant Pact** heals the whole sphere and tops it up with Regeneration I. It is refused,
  with no cooldown, when every player in range is already at full health.
- **Rune Anchor** is a two-stage cast: the first press stamps the rune and spends the cooldown,
  the second (after 6–12 s, within 45–240 s) returns you. The rune is dropped when you die, when
  you return from another world, or when its spot no longer has two free blocks. An armed rune
  is marked the whole time it exists by a pulsing lapis-blue ring with a rising swirl and an
  enchant glyph, visible to everyone nearby. Tune it under `abilities.lapis.marker.*`.
- **Dread Aura** is a toggle: right-click to turn it on, right-click again to turn it off, one
  second cooldown either way. Its radius uses the lower of the cast tier and the worn netherite
  armour's tier. The five second blindness and nausea is re-applied while someone is in range
  and simply runs out when they leave. The reach is shown as a sparse ring of dark sparks
  around the wearer, tunable under `abilities.netherite.visual*`.
- **EMP** works the wire network out itself, so the pulse really travels along the wires and
  powers what they feed — even outside the sphere. The range is shown as a wall of red sparks
  on the shell of the sphere, tunable with `abilities.redstone.range-visual` and
  `range-visual-density`. Set `abilities.redstone.real-sources: true` to let the vanilla
  engine do it instead, with temporary blocks of redstone.
- Stars cannot be used to craft beacons.
- A star of a material with no ability, or a material the server does not know, simply cannot
  be cast.

## Lapis negation field

Lapis is the negation material. Wearing a full set of **4 lapis-trimmed pieces** opens a
6 block field around you:

- Inside another player's field, non-lapis ability stars cannot be cast, and you get one
  notice when a field starts covering you.
- Lapis stars keep working inside a field, so a full lapis set is the counter to itself.
- A player is never affected by their own field.
- The field is piece-count based; attunement tiers do not change it.

The field is configured in `trims.yml`:

```yaml
materials:
  lapis:
    tiers:
      "4":
        negate-trims: 6.0
```

Tiers are keyed by worn piece count (1–4). `negate-trims` is the field radius in blocks, or
`true` for the default 6. Omitting it means no field.

## Desert temple loot

Desert pyramid chests can add two items:

| Item | Per temple | Notes |
|---|---|---|
| Formless Star | 1 in 8 temples | Attunes to any material at a smithing table |
| Attunement Template | 1 in 6 temples | 1 in 8 of them is an advanced (4 use) template |

Odds are per temple and spread across the four chests of the pyramid, so opening every chest
gives the listed per-temple chance. Tune or disable (with `0`) under `loot.desert-temple` in
`config.yml`.

## Help book

Every player receives a written book once, on their first join, that explains attunement,
stars, armour tiers, casting, material items, the lapis field and all of the abilities in short
pages. Players can get it again with `/trims help-book`, and admins can give it to someone with
`/trims help-book <player>`. Set `settings.help-book-on-first-join: false` in `config.yml` to
stop the automatic first-join book.

## Commands & permissions

| Command | Permission | Description |
|---|---|---|
| `/trims info` | `augmentedtrims.use` (default: everyone) | Show your worn trims, piece counts and set attunement tier |
| `/trims info <player>` | `augmentedtrims.admin` | Inspect another player |
| `/trims help-book [player]` | `augmentedtrims.use` (self) / `augmentedtrims.admin` (another player) | Give the written help book |
| `/trims reload` | `augmentedtrims.admin` | Reload `config.yml` and `trims.yml` |
| `/trims give <formless\|material\|template\|advanced-template> [player] [armour] [tier]` | `augmentedtrims.admin` | Give a custom item. `formless` gives a Formless Star; a material (e.g. `lapis`) gives an attuned star; `template` gives an Attunement Template (2 uses) and `advanced-template` an Advanced one (4 uses). For a material star, `armour` set to `true` also gives a full iron armour set trimmed in that material, and `tier` (1–4, default 1) sets the attunement tier of the star and armour. Optional parts may be given in any order, e.g. `/trims give lapis true 4`, `/trims give diamond Steve true 2` or `/trims give template Steve` |
| `/trims cooldown [player]` | `augmentedtrims.admin` | Clear ability cooldowns |
| `/trims empdebug [apply] [radius] [ticks]` | `augmentedtrims.admin` | Debug the redstone EMP: lists every block the pulse would flip. `apply` really flips them and holds them for `ticks` (default 40) |

Aliases: `/trim`, `/augtrims`

## Configuration

`config.yml` holds refresh settings, desert temple loot odds and all ability tuning under
`abilities:`:

```yaml
settings:
  refresh-interval-ticks: 20       # how often armour/negation is re-evaluated (20 = 1s)
  help-book-on-first-join: true    # hand every player the help book once, on first join
  metrics: true                    # anonymous bStats usage statistics; false opts out

loot:
  desert-temple:
    star-odds: 8                   # 1 in 8 temples holds a formless star
    template-odds: 6               # 1 in 6 temples holds an Attunement Template
    advanced-template-odds: 8      # 1 in 8 templates is advanced (4 uses instead of 2)
```

Every ability has its own block under `abilities:` with cooldown, range, duration, damage and
visual settings per tier. `trims.yml` configures the lapis negation field.

Both files can be edited while the server is running and applied with `/trims reload`. On
startup, `config.yml` is kept in step with the version bundled in the jar: values you have
edited are kept, newly added keys are inserted with their comments, and obsolete keys are
removed. A file that fails to parse is left alone. Unknown materials in `trims.yml` are logged
and skipped, never fatal.

Trim materials are resolved through Paper's registry, so a new trim material added by a
Minecraft drop works with attuned stars and armour of that material without a plugin update
(only an ability for it needs code).

## Metrics

AugmentedTrims sends anonymous usage statistics through
[bStats](https://bstats.org/plugin/bukkit/AugmentedTrims/36085) (plugin id 36085): server
version, player count, and plugin version. No player names, chat or world data are collected.

Metrics are **opt-out**. Set `settings.metrics: false` in `config.yml` to stop them completely —
nothing is started and nothing is sent. You can also opt out of all bStats-enabled plugins at
once by setting `enabled: false` in `plugins/bStats/config.yml`. Changing the option takes
effect with `/trims reload` or a server restart.

bStats sends its first submission after a random 3–6 minute delay once the server has started,
then repeats every 30 minutes while the server runs (with a random offset on the first repeat).
The bStats API rate-limits requests per address. If the log shows
`Could not submit bStats metrics data ... HTTP response code: 429`, that one submission was
skipped by bStats because the server (or the shared IP it runs on) made too many requests in a
short period. It is harmless and the next scheduled submission tries again. To stop these
failures being logged without opting out, set `logFailedRequests: false` in
`plugins/bStats/config.yml`.

## License

CC-BY-SA-4.0
