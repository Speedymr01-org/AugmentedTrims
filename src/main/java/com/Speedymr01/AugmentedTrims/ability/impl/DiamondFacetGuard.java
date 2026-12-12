package com.Speedymr01.AugmentedTrims.ability.impl;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.Speedymr01.AugmentedTrims.ability.Ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

/**
 * Diamond - Facet Guard.
 *
 * <p>For a few seconds every hit the caster takes is capped at a fixed amount, so a single
 * burst (a Thunderstrike, a creeper, a critical axe hit) cannot take them from full health to
 * dead. Knockback is dropped while the guard is up.
 *
 * <p>The cap is applied to the hit's base damage, the number before armour and enchantment
 * reductions, so armour can only ever push the real hit further below the cap - never above it.
 * Ten small hits still add up: the guard stops burst, it does not stop a swarm.
 *
 * <p>The window is held in memory and checked lazily when the player is damaged, so there is no
 * repeating task; the entry is dropped the first time it is looked at after it expired.
 */
public final class DiamondFacetGuard implements Ability {

    /** Damage that is not a hit but a removal, and therefore never capped. */
    private static final Set<EntityDamageEvent.DamageCause> UNCAPPED = Set.of(
            EntityDamageEvent.DamageCause.VOID,
            EntityDamageEvent.DamageCause.KILL,
            EntityDamageEvent.DamageCause.SUICIDE,
            EntityDamageEvent.DamageCause.WORLD_BORDER);

    /** One active window: when it ends (server ticks) and the damage ceiling. */
    private record Guard(long expiresAt, double maxDamage) {
    }

    private final JavaPlugin plugin;
    private final Map<UUID, Guard> guards = new HashMap<>();

    public DiamondFacetGuard(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public String materialKey() {
        return "diamond";
    }

    @Override
    public int cooldownSeconds(int tier) {
        return plugin.getConfig().getInt("abilities.diamond.tiers." + tier + ".cooldown", 75);
    }

    @Override
    public boolean cast(Player player, int tier) {
        String base = "abilities.diamond.tiers." + tier + ".";
        double duration = Math.max(0.5, plugin.getConfig().getDouble(base + "duration-seconds", 5.0));
        double maxDamage = Math.max(1.0, plugin.getConfig().getDouble(base + "max-damage", 8.0));

        guards.put(player.getUniqueId(),
                new Guard(Bukkit.getCurrentTick() + (long) Math.ceil(duration * 20.0), maxDamage));

        if (visual()) {
            Location centre = player.getLocation().add(0, 1, 0);
            player.getWorld().playSound(centre, Sound.ITEM_ARMOR_EQUIP_DIAMOND, 1.0f, 1.4f);
            player.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, centre, 24, 0.5, 0.75, 0.5, 0.02);
        }
        return true;
    }

    /**
     * Caps an incoming hit and drops its knockback. Called from the star listener; a no-op when
     * the player has no guard up.
     */
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (UNCAPPED.contains(event.getCause())) {
            return;
        }
        Guard guard = active(player);
        if (guard == null) {
            return;
        }

        // Read before vanilla applies knockback, then put it back next tick.
        Vector velocity = player.getVelocity().clone();
        boolean capped = event.getDamage() > guard.maxDamage();
        if (capped) {
            event.setDamage(guard.maxDamage());
        }
        restoreVelocity(player, velocity);

        if (capped && visual()) {
            Location centre = player.getLocation().add(0, 1, 0);
            player.getWorld().playSound(centre, Sound.ITEM_SHIELD_BLOCK, 0.8f, 1.5f);
            player.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, centre, 10, 0.35, 0.5, 0.35, 0.05);
        }
    }

    /** @return the guard window for this player, or null when there is none or it expired */
    private Guard active(Player player) {
        Guard guard = guards.get(player.getUniqueId());
        if (guard == null) {
            return null;
        }
        if (Bukkit.getCurrentTick() > guard.expiresAt()) {
            guards.remove(player.getUniqueId());
            return null;
        }
        return guard;
    }

    private void restoreVelocity(Player player, Vector velocity) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && !player.isDead()) {
                player.setVelocity(velocity);
            }
        });
    }

    private boolean visual() {
        return plugin.getConfig().getBoolean("abilities.diamond.visual", true);
    }

    @Override
    public String successMessagePath(Player player, int tier) {
        return "messages.ability.facet-guard";
    }

    @Override
    public void cancel(Player player) {
        guards.remove(player.getUniqueId());
    }

    @Override
    public void shutdown() {
        guards.clear();
    }
}
