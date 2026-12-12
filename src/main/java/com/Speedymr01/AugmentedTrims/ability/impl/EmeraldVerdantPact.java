package com.Speedymr01.AugmentedTrims.ability.impl;

import java.util.ArrayList;
import java.util.List;

import com.Speedymr01.AugmentedTrims.ability.Ability;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Emerald - Verdant Pact.
 *
 * <p>Heals every player inside the radius, the caster included, and tops the heal up with a short
 * Regeneration. Health is set directly rather than through {@code INSTANT_HEALTH}, because an
 * instant-health effect can be cancelled or capped by other plugins while {@link Player#setHealth}
 * cannot.
 *
 * <p>The cast is refused - and the cooldown is not spent - when every player in range is already
 * at full health, so a support cast is never wasted on a group that does not need it.
 */
public final class EmeraldVerdantPact implements Ability {

    private final JavaPlugin plugin;

    public EmeraldVerdantPact(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public String materialKey() {
        return "emerald";
    }

    @Override
    public int cooldownSeconds(int tier) {
        return plugin.getConfig().getInt("abilities.emerald.tiers." + tier + ".cooldown", 60);
    }

    @Override
    public boolean cast(Player player, int tier) {
        var config = plugin.getConfig();
        String base = "abilities.emerald.tiers." + tier + ".";
        double radius = Math.max(1.0, config.getDouble(base + "radius", 8.0));
        double heal = Math.max(0.0, config.getDouble(base + "heal", 4.0));
        int regenSeconds = Math.max(0, config.getInt(base + "regeneration-seconds", 4));
        boolean includeSelf = config.getBoolean("abilities.emerald.include-self", true);

        Location centre = player.getLocation();
        double reachSquared = radius * radius;
        List<Player> targets = new ArrayList<>();
        boolean anyHurt = false;

        for (Entity entity : player.getWorld().getNearbyEntities(centre, radius, radius, radius)) {
            if (!(entity instanceof Player target) || target.isDead()) {
                continue;
            }
            if (!includeSelf && target.getUniqueId().equals(player.getUniqueId())) {
                continue;
            }
            // getNearbyEntities is a cube; only keep what is really inside the pact's sphere.
            if (target.getLocation().distanceSquared(centre) > reachSquared) {
                continue;
            }
            targets.add(target);
            if (target.getHealth() < maxHealth(target)) {
                anyHurt = true;
            }
        }

        if (!anyHurt) {
            return false;
        }

        PotionEffect regeneration = new PotionEffect(PotionEffectType.REGENERATION,
                regenSeconds * 20, 0, false, false, true);
        for (Player target : targets) {
            double max = maxHealth(target);
            // setHealth rejects 0, so a full-health heal can never round down to nothing.
            target.setHealth(Math.max(0.5, Math.min(max, target.getHealth() + heal)));
            if (regenSeconds > 0) {
                target.addPotionEffect(regeneration);
            }
            if (config.getBoolean("abilities.emerald.visual", true)) {
                target.getWorld().spawnParticle(Particle.HAPPY_VILLAGER,
                        target.getLocation().add(0, 1.0, 0), 12, 0.4, 0.6, 0.4, 0.0);
            }
        }

        if (config.getBoolean("abilities.emerald.visual", true)) {
            player.getWorld().playSound(centre, Sound.ENTITY_VILLAGER_YES, 1.2f, 1.2f);
        }
        return true;
    }

    @Override
    public String failureMessagePath(Player player, int tier) {
        return "messages.ability.nobody-to-heal";
    }

    /** {@code Damageable#getMaxHealth()} is deprecated; read the attribute instead. */
    private static double maxHealth(Player player) {
        AttributeInstance attribute = player.getAttribute(Attribute.MAX_HEALTH);
        return attribute == null ? 20.0 : attribute.getValue();
    }
}
