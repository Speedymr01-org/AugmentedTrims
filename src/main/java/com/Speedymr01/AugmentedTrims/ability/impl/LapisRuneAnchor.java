package com.Speedymr01.AugmentedTrims.ability.impl;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.Speedymr01.AugmentedTrims.ability.Ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Lapis - Rune Anchor.
 *
 * <p>The first cast stamps a rune where the caster stands. Once the ability's cooldown is up and
 * the rune has not expired, the next cast snaps the caster back to it and consumes the rune.
 * The arming delay is the balance: this is an escape that has to be planned, not a panic button.
 *
 * <p>A return is refused - without spending the cooldown - when the rune is in another world or
 * no longer has two free blocks to stand in. Either way the rune is dropped, so the player is
 * never stuck unable to place a new one.
 */
public final class LapisRuneAnchor implements Ability {

    private record Anchor(Location location, long expiresAt, float yaw, float pitch) {
    }

    private final JavaPlugin plugin;
    private final Map<UUID, Anchor> anchors = new HashMap<>();
    private final Set<UUID> recalled = new HashSet<>();
    private String lastFailure;

    public LapisRuneAnchor(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public String materialKey() {
        return "lapis";
    }

    @Override
    public int cooldownSeconds(int tier) {
        return plugin.getConfig().getInt("abilities.lapis.tiers." + tier + ".cooldown", 12);
    }

    @Override
    public boolean cast(Player player, int tier) {
        lastFailure = null;
        recalled.remove(player.getUniqueId());

        Anchor anchor = anchors.get(player.getUniqueId());
        if (anchor != null) {
            if (Bukkit.getCurrentTick() > anchor.expiresAt()) {
                anchors.remove(player.getUniqueId());
            } else {
                return recall(player, anchor);
            }
        }

        String base = "abilities.lapis.tiers." + tier + ".";
        double lifetime = Math.max(1.0, plugin.getConfig().getDouble(base + "lifetime-seconds", 45.0));
        Location where = player.getLocation();

        anchors.put(player.getUniqueId(), new Anchor(where.clone(),
                Bukkit.getCurrentTick() + (long) Math.ceil(lifetime * 20.0),
                where.getYaw(), where.getPitch()));

        if (visual()) {
            stamp(where);
        }
        return true;
    }

    private boolean recall(Player player, Anchor anchor) {
        World world = anchor.location().getWorld();
        if (world == null || !world.equals(player.getWorld())) {
            anchors.remove(player.getUniqueId());
            lastFailure = "messages.ability.rune-other-world";
            return false;
        }

        Location spot = standingRoom(world, anchor);
        if (spot == null) {
            anchors.remove(player.getUniqueId());
            lastFailure = "messages.ability.rune-blocked";
            return false;
        }

        anchors.remove(player.getUniqueId());
        recalled.add(player.getUniqueId());
        player.teleport(spot);
        player.setFallDistance(0.0f);
        if (visual()) {
            arrival(anchor.location(), spot);
        }
        return true;
    }

    /**
     * The rune's own column with two free blocks, trying up to two blocks above it so a single
     * placed block does not invalidate the whole rune.
     */
    private Location standingRoom(World world, Anchor anchor) {
        Location base = anchor.location();
        for (int dy = 0; dy <= 2; dy++) {
            Block feet = world.getBlockAt(base.getBlockX(), base.getBlockY() + dy, base.getBlockZ());
            Block head = world.getBlockAt(base.getBlockX(), base.getBlockY() + dy + 1, base.getBlockZ());
            if (feet.isPassable() && head.isPassable()) {
                return new Location(world, base.getX(), feet.getY(), base.getZ(),
                        anchor.yaw(), anchor.pitch());
            }
        }
        return null;
    }

    private void stamp(Location where) {
        World world = where.getWorld();
        world.playSound(where, Sound.BLOCK_ENCHANTMENT_TABLE_USE, 0.9f, 1.3f);
        int points = 28;
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2.0 * i / points;
            Location point = where.clone().add(Math.cos(angle) * 1.1, 0.15, Math.sin(angle) * 1.1);
            world.spawnParticle(Particle.ENCHANT, point, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    private void arrival(Location rune, Location spot) {
        World world = spot.getWorld();
        world.playSound(spot, Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 1.5f);
        world.spawnParticle(Particle.REVERSE_PORTAL, spot.clone().add(0, 1.0, 0), 30, 0.3, 0.6, 0.3, 0.02);
        world.spawnParticle(Particle.ENCHANT, rune.clone().add(0, 0.2, 0), 20, 0.5, 0.2, 0.5, 0.0);
    }

    private boolean visual() {
        return plugin.getConfig().getBoolean("abilities.lapis.visual", true);
    }

    @Override
    public String successMessagePath(Player player, int tier) {
        return recalled.contains(player.getUniqueId())
                ? "messages.ability.rune-returned"
                : "messages.ability.rune-placed";
    }

    @Override
    public String failureMessagePath(Player player, int tier) {
        return lastFailure;
    }

    @Override
    public void cancel(Player player) {
        anchors.remove(player.getUniqueId());
        recalled.remove(player.getUniqueId());
    }

    @Override
    public void shutdown() {
        anchors.clear();
        recalled.clear();
    }
}
