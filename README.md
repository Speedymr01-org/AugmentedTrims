# AugmentedTrims

Armour trims that actually *do* something. Each trim material grants a tiered set of
powers, and the more armour pieces share that material, the stronger the effect — one
piece is a hint of a buff, a full same-material set is a real build.

```
1 piece  -> tier 1  (subtle)
2 pieces -> tier 2
3 pieces -> tier 3
4 pieces -> tier 4  (strongest)
```

Mixing materials is supported: each material's piece count is evaluated independently, so
a copper helmet + copper boots (`copper x2` → tier 2) and a netherite chestplate
(`netherite x1` → tier 1) both apply their own powers.

## Requirements

- Paper **26.1.2** or newer (single jar covers the whole 26.x line)
- Java 21+

## Install

1. Drop `AugmentedTrims-<version>.jar` into `plugins/`.
2. Start the server — `config.yml` and `trims.yml` are generated in `plugins/AugmentedTrims/`.
3. Edit `trims.yml` to taste, then `/trims reload`.

## Ability Stars

Trim powers are passive. Active abilities come from **Ability Stars**: a nether star attuned
to a trim material.

**Craft a formless star** (3×3, checkerboard of ghast tears and glass blocks):

```
T G T      T = ghast tear (5)
G T G      G = glass block (4)
T G T
```

**Attune it** at a smithing table with a vanilla netherite upgrade template, the star, and
the material's item (ingot / shard / clump). The template is consumed. Attuning an already
attuned star re-attunes it. A plain nether star cannot be attuned — it must be crafted.

| Ability | Material | What it does |
|---|---|---|
| Arrow Torrent | Iron | A stream of arrows along your crosshair, blocked by terrain (2–4 arrows/s for 3–5 s) |
| Facet Guard | Diamond | For 5–6 s every hit you take is capped at 8 / 6 / 4 / 3 damage and knockback is dropped. Void and `/kill` are never capped |
| Gilded Step | Gold | Dash 6 / 9 / 12 / 15 blocks along your crosshair. Stops at walls and refuses a landing with no floor (14–20 s) |
| Resonance | Amethyst | Sonar ping: players within 10 / 15 / 20 / 25 blocks glow through walls for 5–8 s (28–40 s) |
| Verdant Pact | Emerald | Heals you and players within 8 / 12 / 16 / 20 blocks for 2–5 ♥ plus Regeneration I; refused when nobody is hurt (45–60 s) |
| Rune Anchor | Lapis | Stamp a rune, then cast again (6–12 s later, within 45–240 s) to snap back to it. Dropped on death |
| Refract | Quartz | Incoming projectiles are deflected back at the shooter along a solved arc; tier 4 homes |
| Thunderstrike | Copper | Lightning on the block you look at, no fire, 15 armour-ignoring damage in a 3 block radius |
| Cobweb Shot | Resin | Throws a single cobweb that lands as a real block; no damage |
| Dread Aura | Netherite | **Toggle.** While on, players within 1 / 2.5 / 4 / 5.5 blocks (tiers 1–4) get blindness + nausea for 5 s |
| EMP | Redstone | Pulse in a 4 / 6 / 8 / 10 block sphere: redstone reads powered, lamps light, TNT primes, 55 s. **Pistons break and drop as an item, levers and buttons toggle (a lever that is on goes off), doors and gates toggle.** The plugin works the wire network out itself, so the pulse really travels along the wires and powers what they feed - even outside the sphere. Dispensers dispense, droppers drop, note blocks play. **Nothing is ever placed in the world.** Held for `abilities.redstone.pulse-ticks` (default 20 = 1 s). Set `abilities.redstone.real-sources: true` to let the vanilla engine do it instead, with temporary blocks of redstone |
| | | The range is shown as a **wall of red sparks** on the shell of the sphere: they appear at once, sink straight down with no sideways movement, slow down and fade. The density is the same on every radius. Tune with `abilities.redstone.range-visual` and `range-visual-density` |

Attuned stars read `Attuned star: <Material>` (aqua) and glint. Right-click with one in your
main hand to cast — a green `Ability activated.`, a red `Ability on cooldown.` or, when you wear
no matching trim armour, `You need <Material> trim armour to power this star.`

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
  itself in three steps before refusing. Landing clears fall distance.
- Amethyst's Resonance is applied to players only by default (`abilities.amethyst.only-players`);
  set it to `false` to outline every mob too. Glowing shows position through walls but reveals
  nothing else, and the ping is refused - and free - when nobody is in range.
- Emerald's Verdant Pact sets health directly (`Player#setHealth`), so it cannot be cancelled like
  an instant-health effect. It heals the whole sphere, tops it up with Regeneration I, and is
  refused - with no cooldown - when every player in range is already at full health.
- Lapis is the negation material. `trims.yml` gives its tier 4 a `negate-trims: 6.0` field:
  inside another player's field every tier that does not itself negate is skipped, so those
  powers are removed at once, and non-lapis stars cannot be cast. You get one notice when a
  field starts covering you. Lapis stars keep working inside a field, so a full lapis set is
  the counter to itself. A player is never affected by their own field.
- Lapis' Rune Anchor is a two-stage cast: the first press stamps the rune and spends the
  cooldown, the second (after 6–12 s, within 45–240 s) returns you. The rune is dropped when you
  die, when you return from another world, or when its spot no longer has two free blocks.
- An armed rune is **marked for its whole lifetime**: a pulsing lapis-blue ring on the ground
  with a slow swirl rising above it and an enchant glyph at the heart, so anyone nearby can see
  a rune is there and where it is. The marker disappears the moment the rune does (return,
  expiry, death, logout, refused spot). Tune it with `abilities.lapis.marker.interval-ticks`,
  `ring-radius` and `swirl-height` (0 = ring only) — changes apply on `/trims reload`.
- Netherite's Dread Aura is a toggle: right-click to turn it on, right-click again to turn it
  off, one second cooldown either way. The five second blindness/nausea is re-applied while
  someone is in range and simply runs out when they leave it.
- The aura shows its reach as a **sparse ring of dark sparks** around the wearer: a horizontal
  ring, one spark per point, each sinking a little before it fades. A new lot of sparks fades in
  exactly when the last one has faded, so the ring is always there. Tune it with
  `abilities.netherite.visual`, `visual-spacing`, `visual-fall` and `visual-ticks`.
- Stars cannot be used to craft beacons.

## Commands

| Command | Permission | Description |
|---|---|---|
| `/trims info` | `augmentedtrims.use` (default: everyone) | Show your worn trims and their tiers |
| `/trims info <player>` | `augmentedtrims.admin` | Inspect another player |
| `/trims reload` | `augmentedtrims.admin` | Reload `config.yml` + `trims.yml` |
| `/trims give <formless\|material> [player] [armour]` | `augmentedtrims.admin` | Give a formless or attuned star. With `armour` set to `true` the target also gets a full iron armour set trimmed in that material (tier 4); omitted or `false` gives only the star. The flag can stand in for the player to target yourself, e.g. `/trims give lapis true` |
| `/trims cooldown [player]` | `augmentedtrims.admin` | Clear ability cooldowns |
| `/trims empdebug [apply] [radius] [ticks]` | `augmentedtrims.admin` | Debug the redstone EMP: lists every block the pulse would flip. `apply` really flips them and holds them for `ticks` (default 40) |

Aliases: `/trim`, `/augtrims`

## Configuration

`config.yml` holds refresh/visual settings plus ability tuning under `abilities:`. On startup the
file is synced with the copy bundled in the jar: keys you have edited are never touched, keys
added by a newer version are inserted with their comments, and keys the plugin no longer uses are
removed. The log reports exactly what changed, and a file that fails to parse is left alone.

```yaml
settings:
  refresh-interval-ticks: 20   # how often armour is re-evaluated (20 = 1s)
  duration-buffer-ticks: 40    # prevents effect flicker between refreshes
  ambient: true
  particles: false
  icon: true
  remove-on-unequip: true      # strip the effect the moment the piece comes off
  debug: false
```

`trims.yml` holds the power table. Every entry is a vanilla trim material id, tiers are
keyed by piece count, and effects are vanilla potion effect ids:

```yaml
materials:
  copper:
    tiers:
      "1":
        effects:
          - type: speed
            amplifier: 0
      "4":
        effects:
          - type: speed
            amplifier: 1
          - type: jump_boost
            amplifier: 0
```

- Missing tiers fall back to the **highest configured tier at or below** the piece count,
  so authoring only `1` and `4` is enough.
- `amplifier: 0` is level I. `duration-ticks` is optional (defaults to the refresh interval).
  Night vision is always given at least 600 ticks (30 s) and re-applied every refresh, so it
  never flashes (vanilla flickers night vision under 10 s left) and is endless while the armour
  is worn; taking the armour off removes it when `settings.remove-on-unequip` is on.
- Unknown materials/effects are logged and skipped, never fatal.

### Why new trim materials need no update

Materials are resolved through Paper's registry (`RegistryKey.TRIM_MATERIAL`) by
`NamespacedKey`, never as compile-time constants. When a Minecraft drop adds a trim
material, an operator adds a `trims.yml` entry — no plugin rebuild, no new release.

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

- Trim-granted effects are tracked per player. With `remove-on-unequip: true` the plugin
  removes the effect type when it stops granting it, which will also clear that effect if
  the player had it from another source. Set it to `false` if that matters to you.
- Only the four armour slots are scanned (no elytra, no held items).

## License

MIT
