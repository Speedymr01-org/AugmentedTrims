package com.Speedymr01.AugmentedTrims.ability.impl;

import java.util.ArrayList;
import java.util.List;

import com.Speedymr01.AugmentedTrims.ability.Ability;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * Amethyst - Resonance.
 *
 * <p>A sonar ping: every living entity inside the radius is outlined by the vanilla glowing
 * effect, which is visible through walls. The ping itself is drawn as a ring that expands from
 * the caster to the full radius over half a second, so the reach is readable even when nothing
 * is found.
 *
 * <p>Glowing only reveals position - not gear, health or what is behind the entity - and it is
 * applied to mobs only when {@code only-players} is turned off. No per-tick state is kept: the
 * effect times out on its own and the ring animation cancels itself.
 */
public final class AmethystResonance implements Ability {

    /** How many ticks the expanding ring takes to reach the full radius. */
    private static final int PULSE_TICKS = 10;

    private final JavaPlugin plugin;

    public AmethystResonance(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public String materialKey() {
        return "amethyst";
    }

    @Override
    public int cooldownSeconds(int tier) {
        return plugin.getConfig().getInt("abilities.amethyst.tiers." + tier + ".cooldown", 40);
    }

    @Override
    public boolean cast(Player player, int tier) {
        var config = plugin.getConfig();
        String base = "abilities.amethyst.tiers." + tier + ".";
        double radius = Math.max(1.0, config.getDouble(base + "radius", 10.0));
        int seconds = Math.max(1, config.getInt(base + "duration-seconds", 5));
        boolean onlyPlayers = config.getBoolean("abilities.amethyst.only-players", true);
        boolean includeSelf = config.getBoolean("abilities.amethyst.include-self", false);

        List<LivingEntity> revealed = new ArrayList<>();
        Location centre = player.getLocation();
        double reachSquared = radius * radius;
        for (Entity entity : player.getWorld().getNearbyEntities(centre, radius, radius, radius)) {
            if (!(entity instanceof LivingEntity living) || living.isDead()) {
                continue;
            }
            // getNearbyEntities is a cube; only keep what is really inside the ping's sphere.
            if (living.getLocation().distanceSquared(centre) > reachSquared) {
                continue;
            }
            if (living.getUniqueId().equals(player.getUniqueId())) {
                if (includeSelf) {
                    revealed.add(living);
                }
                continue;
            }
            if (onlyPlayers && !(living instanceof Player)) {
                continue;
            }
            revealed.add(living);
        }

        if (revealed.isEmpty()) {
            return false;
        }

        PotionEffect glow = new PotionEffect(PotionEffectType.GLOWING, seconds * 20, 0,
                false, false, true);
        for (LivingEntity target : revealed) {
            target.addPotionEffect(glow);
        }

        if (config.getBoolean("abilities.amethyst.visual", true)) {
            pulse(player, radius);
        }
        return true;
    }

    /** Expands a thin ring of sparks from the caster out to the full radius. */
    private void pulse(Player player, double radius) {
        World world = player.getWorld();
        Location centre = player.getLocation();        world.playSound(centre, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 2.0f, 1.2f);

        new BukkitRunnable() {
            private int tick;

            @Override
            public void run() {
                if (++tick > PULSE_TICKS || !player.isOnline()) {
                    cancel();
                    return;
                }
                double ring = radius * tick / PULSE_TICKS;
                int points = Math.max(12, (int) Math.ceil(ring * 6.0));
                for (int i = 0; i < points; i++) {
                    double angle = Math.PI * 2.0 * i / points;
                    Location point = centre.clone().add(Math.cos(angle) * ring, 0.15,
                            Math.sin(angle) * ring);
                    world.spawnParticle(Particle.END_ROD, point, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    @Override
    public String failureMessagePath(Player player, int tier) {
        return "messages.ability.nothing-to-reveal";
    }
}
