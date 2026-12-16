package com.Speedymr01.AugmentedTrims.ability.impl;

import com.Speedymr01.AugmentedTrims.ability.Ability;

import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/**
 * Gold - Gilded Step.
 *
 * <p>Blinks the caster along their crosshair. The path is a block raycast, so the step stops just
 * short of the first wall instead of passing through it, and the landing column is searched for a
 * floor to stand on. A step that finds no floor within {@code landing-search} blocks is shortened
 * (75 %, 50 %, 25 % of the distance); if none of those has a floor either, nothing happens and the
 * cooldown is not spent.
 *
 * <p>Fall distance is cleared on arrival, so a step off a ledge does not hurt, and the caster
 * gets Speed V for {@code abilities.gold.speed-seconds} seconds (capped at 30). There is no
 * scheduler and no state: the ability is a single teleport.
 */
public final class GoldGildedStep implements Ability {

    /** Speed V = amplifier 4 (level = amplifier + 1). */
    private static final int SPEED_AMPLIFIER = 4;
    /** Hard cap on the Speed duration, whatever the config says. */
    private static final int MAX_SPEED_SECONDS = 30;
    private static final int DEFAULT_SPEED_SECONDS = 10;

    private final JavaPlugin plugin;

    public GoldGildedStep(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public String materialKey() {
        return "gold";
    }

    @Override
    public int cooldownSeconds(int tier) {
        return plugin.getConfig().getInt("abilities.gold.tiers." + tier + ".cooldown", 20);
    }

    @Override
    public boolean cast(Player player, int tier) {
        if (player.isInsideVehicle()) {
            return false;
        }

        String base = "abilities.gold.tiers." + tier + ".";
        double distance = Math.max(1.0, plugin.getConfig().getDouble(base + "distance", 6.0));
        int search = Math.max(1, plugin.getConfig().getInt("abilities.gold.landing-search", 4));

        Location origin = player.getLocation();
        Location eye = player.getEyeLocation();
        Vector direction = eye.getDirection().normalize();

        // Stop the step at the first block in the way, half a block short of its face.
        double reach = distance;
        RayTraceResult hit = player.getWorld().rayTraceBlocks(eye, direction, distance,
                FluidCollisionMode.NEVER, true);
        if (hit != null && hit.getHitPosition() != null) {
            reach = Math.max(0.0, eye.toVector().distance(hit.getHitPosition()) - 0.6);
        }

        Location landing = null;
        for (double factor : new double[] { 1.0, 0.75, 0.5, 0.25 }) {
            Vector point = eye.toVector().add(direction.clone().multiply(reach * factor));
            landing = groundSpot(player.getWorld(), point, search, origin);
            if (landing != null) {
                break;
            }
        }
        if (landing == null || landing.distanceSquared(origin) < 0.25) {
            return false;
        }

        player.teleport(landing);
        player.setFallDistance(0.0f);
        applySpeed(player);
        if (visual()) {
            feedback(origin, landing);
        }
        return true;
    }

    /**
     * Grants Speed V for the configured seconds after a successful step. The duration is capped
     * at {@value #MAX_SPEED_SECONDS} seconds; a configured 0 or less disables the speed boost.
     */
    private void applySpeed(Player player) {
        int seconds = plugin.getConfig().getInt("abilities.gold.speed-seconds", DEFAULT_SPEED_SECONDS);
        seconds = Math.max(0, Math.min(MAX_SPEED_SECONDS, seconds));
        if (seconds <= 0) {
            return;
        }
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, seconds * 20, SPEED_AMPLIFIER,
                false, false, true));
    }

    /**
     * Finds a spot in the aim point's column whose feet and head are free and which has a solid
     * block underneath. Standing on a slab or a stair uses the top of its bounding box, so the
     * caster is never left floating.
     */
    private Location groundSpot(World world, Vector point, int search, Location origin) {
        int x = point.getBlockX();
        int z = point.getBlockZ();
        int top = Math.min(world.getMaxHeight() - 2, point.getBlockY() + 1);
        int bottom = Math.max(world.getMinHeight() + 1, point.getBlockY() - search);

        for (int y = top; y >= bottom; y--) {
            Block feet = world.getBlockAt(x, y, z);
            Block head = world.getBlockAt(x, y + 1, z);
            if (!feet.isPassable() || !head.isPassable()) {
                continue;
            }
            Block below = world.getBlockAt(x, y - 1, z);
            if (!below.getType().isSolid()) {
                continue;
            }
            return new Location(world, x + 0.5, below.getBoundingBox().getMaxY(), z + 0.5,
                    origin.getYaw(), origin.getPitch());
        }
        return null;
    }

    private void feedback(Location from, Location to) {
        World world = from.getWorld();
        world.playSound(from, Sound.ENTITY_ENDERMAN_TELEPORT, 0.7f, 1.5f);
        world.playSound(to, Sound.ITEM_ARMOR_EQUIP_GOLD, 0.8f, 1.6f);

        Vector delta = to.toVector().subtract(from.toVector());
        int steps = Math.max(1, (int) Math.ceil(delta.length() / 0.6));
        for (int i = 1; i <= steps; i++) {
            Location point = from.clone().add(delta.clone().multiply((double) i / steps));
            world.spawnParticle(Particle.CLOUD, point.add(0, 1.0, 0), 2, 0.08, 0.12, 0.08, 0.0);
        }
        world.spawnParticle(Particle.END_ROD, to.clone().add(0, 1.0, 0), 10, 0.25, 0.35, 0.25, 0.01);
    }

    private boolean visual() {
        return plugin.getConfig().getBoolean("abilities.gold.visual", true);
    }

    @Override
    public String failureMessagePath(Player player, int tier) {
        return "messages.ability.no-landing";
    }
}
