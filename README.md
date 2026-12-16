# AugmentedTrims

Trimmed armour and Ability Stars are **attuned** to a trim material. Attunement has four tiers,
and an attuned star casts that material's ability at the tier it can actually reach.

```
tier 1 -> Part Attuned
tier 2 -> Half Attuned
tier 3 -> Mostly Attuned
tier 4 -> Fully Attuned
```

Potion-effect passive powers have been removed for now. The one trim power that remains is the
lapis negation field (see below).

## Requirements

- Paper **26.1.2** or newer (single jar covers the whole 26.x line)
- Java 21+

## Install

1. Drop `AugmentedTrims-<version>.jar` into `plugins/`.
2. Start the server — `config.yml` and `trims.yml` are generated in `plugins/AugmentedTrims/`.
3. Edit them to taste, then `/trims reload`.

## Help book

Every player receives a written book once, on their first join, that explains attunement, stars,
armour tiers, casting, material items, the lapis field and all abilities in short pages. Players
can get it again with `/trims help-book`, and admins can give it to someone with
`/trims help-book <player>`. Set `settings.help-book-on-first-join: false` in `config.yml` to
stop the automatic first-join book.

## Attunement

### Trimmed armour

Applying a vanilla armour trim to a piece makes it **Part Attuned** (tier 1). Applying a trim
again always resets the piece to tier 1. Each trimmed piece shows its tier in its lore as a gold
line (`Part Attuned (tier 1/4)` ... `Fully Attuned (tier 4/4)`); re-trimming or attuning
replaces that line and keeps any other lore on the piece. Trimmed armour from versions before
tiers existed counts as tier 1 and gets the line the next time it is worn.

Raise a piece's tier at a smithing table with:

```
template slot   Attunement Template
equipment slot  the trimmed armour piece
mineral slot    an item of the armour's own trim material (e.g. diamond)
```

- The mineral item is consumed. The tier rises by one, up to **Fully Attuned** (tier 4).
- The Attunement Template comes back with **one use spent** and disappears after its last use.
  - Regular Attunement Template: **2 uses**
  - Advanced Attunement Template: **4 uses** (1 in 8 found templates is advanced)
- No result is shown for untrimmed armour, a material that does not match the trim, or a piece
  already at tier 4.

### Ability Stars

Stars are **not crafted**. A formless star is found in desert temple chests. Attune it at a
smithing table with a vanilla **netherite upgrade template**, the star, and the material's item
(ingot / shard / clump). The template is consumed and the star becomes **Part Attuned** (tier 1).
A plain nether star cannot be attuned.

Raise an attuned star's tier with the same recipe — netherite upgrade template, the attuned star
and an item of the **same** material. The tier rises by one (up to 4) and the netherite upgrade
template is **returned undamaged**. Using a different material item re-attunes the star to that
material at tier 1 (consuming the template as usual).

### Casting tier

Casting needs matching trim armour worn, and uses the lower of:

- the **star's tier**, and
- the **armour's tier**, which is the lowest attunement tier among the worn pieces of that
  material, capped by how many pieces are worn.

So a full set of four is needed to use tier 4, and a mixed set only reaches its weakest piece:

```
4444 armour + tier 4 star -> tier 4
4434 armour + tier 4 star -> tier 3
4424 armour + tier 4 star -> tier 2
4444 armour + tier 2 star -> tier 2
```

A star shows its tier on its lore (`Part Attuned (tier 1/4)`, ..., `Fully Attuned (tier 4/4)`).
Old trimmed armour and old attuned stars from before tiers existed count as tier 1.

## Desert temple loot

Desert pyramid chests can add:

| Item | Per temple | Notes |
|---|---|---|
| Formless Star | 1 in 8 temples | Attunes to any material at a smithing table |
| Attunement Template | 1 in 6 temples | 1 in 8 of them is an advanced (4 use) template |

Odds are per temple and spread across the four chests of the pyramid, so opening every chest
gives the listed per-temple chance. Tune (or disable with `0`) under `loot.desert-temple` in
`config.yml`.

## Abilities

| Ability | Material | What it does |
|---|---|---|
| Arrow Torrent | Iron | A stream of arrows along your crosshair, blocked by terrain (2–4 arrows/s for 3–5 s) |
| Facet Guard | Diamond | For 5–6 s every hit you take is capped at 8 / 6 / 4 / 3 damage and knockback is dropped. Void and `/kill` are never capped |
| Gilded Step | Gold | Dash 6 / 9 / 12 / 15 blocks along your crosshair and gain **Speed V** for 10 s (max 30 s). Stops at walls and refuses a landing with no floor (14–20 s) |
| Resonance | Amethyst | Sonar ping: players within 10 / 15 / 20 / 25 blocks glow through walls for 5–8 s (28–40 s) |
| Verdant Pact | Emerald | Heals you and players within 8 / 12 / 16 / 20 blocks for 2–5 ♥ plus Regeneration I; refused when nobody is hurt (45–60 s) |
| Rune Anchor | Lapis | Stamp a rune, then cast again (6–12 s later, within 45–240 s) to snap back to it. Dropped on death |
| Refract | Quartz | Incoming projectiles are deflected back at the shooter along a solved arc; tier 4 homes |
| Thunderstrike | Copper | Lightning on the block you look at, no fire, 15 armour-ignoring damage in a 3 block radius |
| Cobweb Shot | Resin | Throws a single cobweb that lands as a real block; no damage |
| Dread Aura | Netherite | **Toggle.** While on, players within 1 / 2.5 / 4 / 5.5 blocks (tiers 1–4) get blindness + nausea for 5 s |
| EMP | Redstone | Pulse in a 4 / 6 / 8 / 10 block sphere: redstone reads powered, lamps light, TNT primes, 55 s. **Pistons break and drop as an item, levers and buttons toggle (a lever that is on goes off), doors and gates toggle.** The plugin works the wire network out itself, so the pulse really travels along the wires and powers what they feed - even outside the sphere. Dispensers dispense, droppers drop, note blocks play. **Nothing is ever placed in the world.** Held for `abilities.redstone.pulse-ticks` (default 20 = 1 s). Set `abilities.redstone.real-sources: true` to let the vanilla engine do it instead, with temporary blocks of redstone |
| | | The range is shown as a **wall of red sparks** on the shell of the sphere: they appear at once, sink straight down with no sideways movement, slow down and fade. The density is the same on every radius. Tune with `abilities.redstone.range-visual` and `range-visual-density` |

Attuned stars read `Attuned star: <Material>` (aqua), show their tier on the lore and glint.
Right-click with one in your main hand to cast — a green `Ability activated.`, a red
`Ability on cooldown.` or, when you wear no matching trim armour,
`You need <Material> trim armour to power this star.`

- Cooldowns are tracked in memory, per material, and mirror onto the vanilla item cooldown
  display. They survive armour swaps, dropping the star, re-attuning and relogging; a server
  restart clears them.
- Without armour of that material the star shows a permanent cooldown until you wear some.
- Dying or logging out cancels an active ability; the cooldown keeps running.
- Diamond's Facet Guard caps the **base** damage of every hit while it is up, so armour and
  protection push the real hit even lower. It stops burst, not a swarm: ten zombies at 2 damage
  each still kill you. Tune the cap with `abilities.diamond.tiers.<tier>.max-damage`.
- Gold's Gilded Step is a block raycast, not a raw teleport: it stops just short of the first
  wall, needs a floor within `abilities.gold.landing-search` blocks of the aim point, and shortens
  itself in three steps before refusing. A successful step clears fall distance and grants Speed V
  (amplifier 4) for `abilities.gold.speed-seconds` seconds — default 10, capped at 30, `0` disables
  the boost. A refused step grants no speed and spends no cooldown.
- Amethyst's Resonance is applied to players only by default (`abilities.amethyst.only-players`);
  set it to `false` to outline every mob too. Glowing shows position through walls but reveals
  nothing else, and the ping is refused - and free - when nobody is in range.
- Emerald's Verdant Pact sets health directly (`Player#setHealth`), so it cannot be cancelled like
  an instant-health effect. It heals the whole sphere, tops it up with Regeneration I, and is
  refused - with no cooldown - when every player in range is already at full health.
- Lapis is the negation material. `trims.yml` gives a set of **4 worn lapis-trimmed pieces** a
  `negate-trims: 6.0` field: inside another player's field non-lapis ability stars cannot be
  cast, and you get one notice when a field starts covering you. Lapis stars keep working inside
  a field, so a full lapis set is the counter to itself. A player is never affected by their own
  field. The field is piece-count based; attunement tiers do not change it.
- Lapis' Rune Anchor is a two-stage cast: the first press stamps the rune and spends the
  cooldown, the second (after 6–12 s, within 45–240 s) returns you. The rune is dropped when you
  die, when you return from another world, or when its spot no longer has two free blocks.
- An armed rune is **marked for its whole lifetime**: a pulsing lapis-blue ring on the ground
  with a slow swirl rising above it and an enchant glyph at the heart, so anyone nearby can see
  a rune is there and where it is. The marker disappears the moment the rune does (return,
  expiry, death, logout, refused spot). Tune it with `abilities.lapis.marker.interval-ticks`,
  `ring-radius` and `swirl-height` (0 = ring only) — changes apply on `/trims reload`.
- Netherite's Dread Aura is a toggle: right-click to turn it on, right-click again to turn it
  off, one second cooldown either way. Its radius uses the lower of the tier the star was cast
  at and the worn netherite armour's tier. The five second blindness/nausea is re-applied while
  someone is in range and simply runs out when they leave it.
- The aura shows its reach as a **sparse ring of dark sparks** around the wearer: a horizontal
  ring, one spark per point, each sinking a little before it fades. A new lot of sparks fades in
  exactly when the last one has faded, so the ring is always there. Tune it with
  `abilities.netherite.visual`, `visual-spacing`, `visual-fall` and `visual-ticks`.
- Stars cannot be used to craft beacons.

## Commands

| Command | Permission | Description |
|---|---|---|
| `/trims info` | `augmentedtrims.use` (default: everyone) | Show your worn trims, piece counts and set attunement tier |
| `/trims info <player>` | `augmentedtrims.admin` | Inspect another player |
| `/trims help-book [player]` | `augmentedtrims.use` (self) / `augmentedtrims.admin` (another player) | Give the written help book. Every player also receives it once automatically on their first join |
| `/trims reload` | `augmentedtrims.admin` | Reload `config.yml` + `trims.yml` |
| `/trims give <formless\|material\|template\|advanced-template> [player] [armour] [tier]` | `augmentedtrims.admin` | Give a custom item: `formless` gives a Formless Star, a material (e.g. `lapis`) gives an attuned star, `template` gives an Attunement Template (2 uses) and `advanced-template` an Advanced one (4 uses). For a material star, `armour` set to `true` also gives a full iron armour set trimmed in that material, and `tier` (1–4, default 1) sets the attunement tier of the star and armour. The optional parts may be given in any order, e.g. `/trims give lapis true 4`, `/trims give diamond Steve true 2` or `/trims give template Steve` |
| `/trims cooldown [player]` | `augmentedtrims.admin` | Clear ability cooldowns |
| `/trims empdebug [apply] [radius] [ticks]` | `augmentedtrims.admin` | Debug the redstone EMP: lists every block the pulse would flip. `apply` really flips them and holds them for `ticks` (default 40) |

Aliases: `/trim`, `/augtrims`

## Configuration

`config.yml` holds refresh settings, desert temple loot odds and ability tuning under
`abilities:`. On startup the file is synced with the copy bundled in the jar: keys you have
edited are never touched, keys added by a newer version are inserted with their comments, and
keys the plugin no longer uses are removed. The log reports exactly what changed, and a file
that fails to parse is left alone.

```yaml
settings:
  refresh-interval-ticks: 20       # how often armour/negation is re-evaluated (20 = 1s)
  help-book-on-first-join: true    # hand every player the help book once, on first join

loot:
  desert-temple:
    star-odds: 8               # 1 in 8 temples holds a formless star
    template-odds: 6           # 1 in 6 temples holds an Attunement Template
    advanced-template-odds: 8  # 1 in 8 templates is advanced (4 uses instead of 2)
```

`trims.yml` now only configures the lapis negation field:

```yaml
materials:
  lapis:
    tiers:
      "4":
        negate-trims: 6.0
```

- Tiers are keyed by worn piece count (1–4). `negate-trims` is the field radius in blocks, or
  `true` for the default 6. Omitting it (or a tier without it) means no field; entries with no
  `negate-trims` are ignored, so old passive-effect entries left in an existing file are
  harmless.
- Unknown materials are logged and skipped, never fatal.

### Why new trim materials need no update

Materials are resolved through Paper's registry (`RegistryKey.TRIM_MATERIAL`) by
`NamespacedKey`, never as compile-time constants. When a Minecraft drop adds a trim
material, its item can be used to attune stars and trimmed armour of that material with no
plugin rebuild — abilities are the only part that needs code.

The same reasoning drives the version policy: `api-version: '26.1.2'` is a **minimum**
marker, so this one jar loads on 26.1.2, 26.2, 26.3, and the compiled-against version is
pinned to the oldest supported (`26.1.2.build.74-stable`) rather than a version *range*
that would silently resolve to the newest API.

## Building

```powershell
./build.ps1     # picks JDK 25+ (JAVA_HOME or a system install) and runs mvn clean package
```

Releases are cut by pushing a tag; CI builds the jar, creates the GitHub release, and
(backend-version bumps only) publishes to Modrinth:

```powershell
git tag v1.0.0
git push origin v1.0.0
```

## Notes / limitations

- Only the four armour slots are scanned (no elytra, no held items).
- Attunement tiers live on the item (persistent data), so an armour piece keeps its tier
  through repairs, renaming and enchanting. Re-trimming a piece resets it to tier 1.
- A formless star or attuned star of a material with no ability (or a material the server does
  not know) simply cannot be cast.
- The lapis field only stops non-lapis star casts; it no longer removes potion effects because
  the passive powers were removed.

## License

MIT
