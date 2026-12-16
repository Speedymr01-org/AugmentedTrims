package com.Speedymr01.AugmentedTrims.listener;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

import com.Speedymr01.AugmentedTrims.AugmentedTrims;
import com.Speedymr01.AugmentedTrims.star.AttunementTemplates;

import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.LootGenerateEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.loot.LootTable;

/**
 * Adds the desert temple loot: formless Ability Stars and Attunement Templates.
 *
 * <p>Odds are configured per temple and spread across the four chests a desert pyramid has, so
 * a visitor who opens every chest sees the configured per-temple chance. Only the vanilla
 * {@code chests/desert_pyramid} loot table is touched.
 */
public final class LootListener implements Listener {

    private static final NamespacedKey DESERT_PYRAMID = NamespacedKey.minecraft("chests/desert_pyramid");
    private static final int DESERT_PYRAMID_CHESTS = 4;

    private final AugmentedTrims plugin;

    public LootListener(AugmentedTrims plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true)
    public void onLootGenerate(LootGenerateEvent event) {
        LootTable table = event.getLootTable();
        if (table == null || !DESERT_PYRAMID.equals(table.getKey())) {
            return;
        }
        var config = plugin.getConfig();
        double starChance = perChestChance(
                config.getDouble("loot.desert-temple.star-odds", 8.0), DESERT_PYRAMID_CHESTS);
        double templateChance = perChestChance(
                config.getDouble("loot.desert-temple.template-odds", 6.0), DESERT_PYRAMID_CHESTS);
        double advancedChance = oneInChance(
                config.getDouble("loot.desert-temple.advanced-template-odds", 8.0));

        Random random = ThreadLocalRandom.current();
        List<ItemStack> loot = new ArrayList<>(event.getLoot());
        boolean changed = false;
        if (starChance > 0.0 && random.nextDouble() < starChance) {
            loot.add(plugin.starFactory().createFormless());
            changed = true;
        }
        if (templateChance > 0.0 && random.nextDouble() < templateChance) {
            boolean advanced = advancedChance > 0.0 && random.nextDouble() < advancedChance;
            loot.add(AttunementTemplates.create(advanced));
            changed = true;
        }
        if (changed) {
            event.setLoot(loot);
        }
    }

    /**
     * Chance for a single chest so that opening all {@code chests} of one structure gives a
     * {@code 1 / oneIn} chance in total: {@code 1 - (1 - 1/oneIn)^(1/chests)}.
     */
    private static double perChestChance(double oneIn, int chests) {
        if (oneIn <= 0.0 || chests <= 0) {
            return 0.0;
        }
        if (oneIn <= 1.0) {
            return 1.0;
        }
        return 1.0 - Math.pow(1.0 - 1.0 / oneIn, 1.0 / chests);
    }

    private static double oneInChance(double oneIn) {
        if (oneIn <= 0.0) {
            return 0.0;
        }
        if (oneIn <= 1.0) {
            return 1.0;
        }
        return 1.0 / oneIn;
    }
}
