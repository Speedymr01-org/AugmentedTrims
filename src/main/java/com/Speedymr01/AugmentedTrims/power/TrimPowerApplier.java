package com.Speedymr01.AugmentedTrims.power;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.Speedymr01.AugmentedTrims.AugmentedTrims;
import com.Speedymr01.AugmentedTrims.config.EffectDefinition;
import com.Speedymr01.AugmentedTrims.config.MaterialPowers;
import com.Speedymr01.AugmentedTrims.config.TrimPowerConfig;
import com.Speedymr01.AugmentedTrims.config.TrimTier;
import com.Speedymr01.AugmentedTrims.trim.TrimScanner;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Applies the configured powers for whatever trims a player is wearing.
 *
 * <p>Runs on the main thread only. Tracked per player so effects can be removed again the
 * moment the matching piece is taken off (see {@code settings.remove-on-unequip}).
 *
 * <p>A player standing inside another player's negation field keeps nothing: every tier that
 * does not itself negate is skipped, so its effects expire naturally or are removed at once.
 */
public final class TrimPowerApplier {

    /** A negation field: where it is and how far it reaches. */
    private record Aura(World world, Location location, double radius) {
    }

    /**
     * Vanilla flashes the night vision brightness whenever less than 10 seconds of it are left,
     * so the refresh-sized duration (interval + buffer, ~3 s) made the screen flicker. Every trim
     * grants at least this long (30 s) instead: it is re-applied on each refresh, so it lasts
     * forever while the armour is worn, and {@code remove-on-unequip} still removes it the
     * moment the last amethyst piece comes off.
     */
    private static final int NIGHT_VISION_MIN_TICKS = 600;

    private final AugmentedTrims plugin;
    private final TrimPowerConfig trimConfig;

    private final Map<UUID, Set<PotionEffectType>> granted = new HashMap<>();
    private final Set<UUID> suppressedLastRefresh = new HashSet<>();

    private int intervalTicks;
    private int bufferTicks;
    private boolean ambient;
    private boolean particles;
    private boolean icon;
    private boolean removeOnUnequip;
    private boolean debug;

    public TrimPowerApplier(AugmentedTrims plugin, TrimPowerConfig trimConfig) {
        this.plugin = plugin;
        this.trimConfig = trimConfig;
        reloadSettings();
    }

    /** Re-reads {@code settings} from config.yml. */
    public void reloadSettings() {
        var config = plugin.getConfig();
        this.intervalTicks = Math.max(5, config.getInt("settings.refresh-interval-ticks", 20));
        this.bufferTicks = Math.max(0, config.getInt("settings.duration-buffer-ticks", 40));
        this.ambient = config.getBoolean("settings.ambient", true);
        this.particles = config.getBoolean("settings.particles", false);
        this.icon = config.getBoolean("settings.icon", true);
        this.removeOnUnequip = config.getBoolean("settings.remove-on-unequip", true);
        this.debug = config.getBoolean("settings.debug", false);
    }

    public int intervalTicks() {
        return intervalTicks;
    }

    public void refreshAll() {
        // One pass for the fields, then one per player: a field only depends on where everyone is.
        Map<UUID, Aura> auras = collectAuras();
        for (Player player : Bukkit.getOnlinePlayers()) {
            refresh(player, isCovered(player, auras));
        }
    }

    /** Recomputes and applies the powers for a single player. Safe to call every tick. */
    public void refresh(Player player) {
        refresh(player, isSuppressed(player));
    }

    /** @return whether another player's negation field is covering this player right now */
    public boolean isSuppressed(Player player) {
        return isCovered(player, collectAuras());
    }

    private void refresh(Player player, boolean suppressed) {
        Map<NamespacedKey, Integer> counts = TrimScanner.countEquipped(player);
        Set<PotionEffectType> now = new HashSet<>();
        int duration = intervalTicks + bufferTicks;

        counts.forEach((material, pieces) -> {
            MaterialPowers powers = trimConfig.powers(material).orElse(null);
            if (powers == null) {
                if (debug) {
                    plugin.getLogger().info("No powers configured for trim material " + material.getKey());
                }
                return;
            }

            TrimTier tier = powers.tierFor(pieces).orElse(null);
            if (tier == null) {
                if (debug) {
                    plugin.getLogger().info("No tier at or below " + pieces + " piece(s) for " + material.getKey());
                }
                return;
            }

            if (suppressed && !tier.negates()) {
                if (debug) {
                    plugin.getLogger().info(player.getName() + ": " + material.getKey()
                            + " x" + pieces + " suppressed by a negation field");
                }
                return;
            }

            if (debug) {
                plugin.getLogger().info(player.getName() + ": " + material.getKey() + " x" + pieces
                        + " -> tier " + tier.pieces() + " (" + tier.effects().size() + " effect(s))");
            }

            for (EffectDefinition definition : tier.effects()) {
                now.add(definition.effectType());
                int effectDuration = definition.hasExplicitDuration() ? definition.durationTicks() : duration;
                if (definition.effectType().equals(PotionEffectType.NIGHT_VISION)) {
                    // Below 10 s vanilla flickers the screen; never hand out a flashing night vision.
                    effectDuration = Math.max(effectDuration, NIGHT_VISION_MIN_TICKS);
                }
                player.addPotionEffect(new PotionEffect(
                        definition.effectType(), effectDuration, definition.amplifier(), ambient, particles, icon));
            }
        });

        Set<PotionEffectType> previous = granted.getOrDefault(player.getUniqueId(), Set.of());
        if (removeOnUnequip) {
            for (PotionEffectType type : previous) {
                if (!now.contains(type)) {
                    player.removePotionEffect(type);
                }
            }
        }

        if (now.isEmpty()) {
            granted.remove(player.getUniqueId());
        } else {
            granted.put(player.getUniqueId(), now);
        }

        notifySuppression(player, suppressed);
    }

    /** Every field currently open, keyed by the player wearing the trim that opens it. */
    private Map<UUID, Aura> collectAuras() {
        Map<UUID, Aura> auras = new HashMap<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            double radius = negationRadius(player);
            if (radius > 0.0) {
                auras.put(player.getUniqueId(),
                        new Aura(player.getWorld(), player.getLocation().clone(), radius));
            }
        }
        return auras;
    }

    private double negationRadius(Player player) {
        double radius = 0.0;
        for (Map.Entry<NamespacedKey, Integer> entry : TrimScanner.countEquipped(player).entrySet()) {
            radius = Math.max(radius, trimConfig.negationRadius(entry.getKey(), entry.getValue()));
        }
        return radius;
    }

    /** A player is never covered by their own field, only by someone else's. */
    private static boolean isCovered(Player player, Map<UUID, Aura> auras) {
        for (Map.Entry<UUID, Aura> entry : auras.entrySet()) {
            if (entry.getKey().equals(player.getUniqueId())) {
                continue;
            }
            Aura aura = entry.getValue();
            if (!aura.world().equals(player.getWorld())) {
                continue;
            }
            if (aura.location().distanceSquared(player.getLocation()) <= aura.radius() * aura.radius()) {
                return true;
            }
        }
        return false;
    }

    /** Tells a player once when a negation field starts covering them. */
    private void notifySuppression(Player player, boolean suppressed) {
        UUID id = player.getUniqueId();
        if (!suppressed) {
            suppressedLastRefresh.remove(id);
            return;
        }
        if (!suppressedLastRefresh.add(id)) {
            return;
        }
        String prefix = plugin.getConfig().getString("messages.prefix", "");
        String text = plugin.getConfig().getString("messages.negation.entered",
                "&5A lapis negation field suppresses your trim powers.");
        player.sendMessage(LegacyComponentSerializer.legacyAmpersand().deserialize(prefix + text));
    }

    /** Drops tracked state without touching the player (quits, respawns). */
    public void forget(Player player) {
        granted.remove(player.getUniqueId());
        suppressedLastRefresh.remove(player.getUniqueId());
    }

    /** @return the effect types currently granted by trims, for display. */
    public Set<PotionEffectType> activeEffects(Player player) {
        return Set.copyOf(granted.getOrDefault(player.getUniqueId(), Set.of()));
    }
}
