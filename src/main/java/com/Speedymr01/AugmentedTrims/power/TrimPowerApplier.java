package com.Speedymr01.AugmentedTrims.power;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.Speedymr01.AugmentedTrims.AugmentedTrims;
import com.Speedymr01.AugmentedTrims.config.TrimPowerConfig;
import com.Speedymr01.AugmentedTrims.trim.TrimScanner;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;

/**
 * Tracks the lapis negation field: who opens one, who is standing inside someone else's, and
 * the one-time notice when a player starts being covered.
 *
 * <p>Potion-effect passive powers have been removed; the negation field is the one trim power
 * left and is configured in {@code trims.yml}. Runs on the main thread only.
 *
 * <p>A player standing inside another player's negation field cannot cast non-lapis ability
 * stars (the field does not affect any other trim behaviour).
 */
public final class TrimPowerApplier {

    /** A negation field: where it is and how far it reaches. */
    private record Aura(World world, Location location, double radius) {
    }

    private final AugmentedTrims plugin;
    private final TrimPowerConfig trimConfig;
    private final Set<UUID> suppressedLastRefresh = new HashSet<>();

    private int intervalTicks;

    public TrimPowerApplier(AugmentedTrims plugin, TrimPowerConfig trimConfig) {
        this.plugin = plugin;
        this.trimConfig = trimConfig;
        reloadSettings();
    }

    /** Re-reads {@code settings} from config.yml. */
    public void reloadSettings() {
        var config = plugin.getConfig();
        this.intervalTicks = Math.max(5, config.getInt("settings.refresh-interval-ticks", 20));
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

    /** Recomputes the negation state for a single player. Safe to call every tick. */
    public void refresh(Player player) {
        refresh(player, isSuppressed(player));
    }

    /** @return whether another player's negation field is covering this player right now */
    public boolean isSuppressed(Player player) {
        return isCovered(player, collectAuras());
    }

    private void refresh(Player player, boolean suppressed) {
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
                "&5A lapis negation field blocks your non-lapis ability stars.");
        player.sendMessage(LegacyComponentSerializer.legacyAmpersand().deserialize(prefix + text));
    }

    /** Drops tracked state without touching the player (quits, respawns). */
    public void forget(Player player) {
        suppressedLastRefresh.remove(player.getUniqueId());
    }
}
