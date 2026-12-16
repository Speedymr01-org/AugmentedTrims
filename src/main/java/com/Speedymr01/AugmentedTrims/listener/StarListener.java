package com.Speedymr01.AugmentedTrims.listener;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import com.Speedymr01.AugmentedTrims.AugmentedTrims;
import com.Speedymr01.AugmentedTrims.ability.Ability;
import com.Speedymr01.AugmentedTrims.ability.AbilityManager;
import com.Speedymr01.AugmentedTrims.ability.impl.DiamondFacetGuard;
import com.Speedymr01.AugmentedTrims.ability.impl.QuartzRefract;
import com.Speedymr01.AugmentedTrims.craft.StarRecipes;
import com.Speedymr01.AugmentedTrims.star.AbilityStarFactory;
import com.Speedymr01.AugmentedTrims.star.AttunementTemplates;
import com.Speedymr01.AugmentedTrims.star.StarCooldownService;
import com.Speedymr01.AugmentedTrims.star.StarKeys;
import com.Speedymr01.AugmentedTrims.trim.TrimScanner;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.event.inventory.SmithItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.SmithingInventory;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.persistence.PersistentDataType;

/** Ability Star interaction, crafting guards, attunement smithing and projectile reflection. */
public final class StarListener implements Listener {
    private final AugmentedTrims plugin;
    private final AbilityStarFactory starFactory;
    private final AbilityManager abilityManager;
    private final StarCooldownService cooldowns;
    private final StarRecipes recipes;
    private final QuartzRefract quartz;
    private final DiamondFacetGuard diamond;

    public StarListener(AugmentedTrims plugin, AbilityStarFactory starFactory, AbilityManager abilityManager,
                        StarCooldownService cooldowns, StarRecipes recipes, QuartzRefract quartz,
                        DiamondFacetGuard diamond) {
        this.plugin = plugin;
        this.starFactory = starFactory;
        this.abilityManager = abilityManager;
        this.cooldowns = cooldowns;
        this.recipes = recipes;
        this.quartz = quartz;
        this.diamond = diamond;
    }

    // ---------------------------------------------------------------- casting

    @EventHandler(priority = EventPriority.LOWEST)
    @SuppressWarnings("deprecation") // No replacement exists: BlockType#isInteractable is deprecated too.
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        ItemStack item = event.getItem();
        if (!starFactory.isStar(item)) {
            return;
        }
        if (action == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null
                && event.getClickedBlock().getType().asBlockType().isInteractable()) {
            // Let chests, doors, buttons etc. behave normally while holding a star.
            return;
        }

        event.setCancelled(true);
        Player player = event.getPlayer();

        Optional<String> materialKey = starFactory.abilityOf(item);
        if (materialKey.isEmpty()) {
            message(player, "messages.ability.not-attuned");
            return;
        }
        String material = materialKey.get();
        Optional<Ability> ability = abilityManager.ability(material);
        if (ability.isEmpty()) {
            message(player, "messages.ability.not-attuned");
            return;
        }

        NamespacedKey key = NamespacedKey.minecraft(material);
        int pieces = TrimScanner.countEquipped(player).getOrDefault(key, 0);
        int starTier = starFactory.tierOf(item);
        int armourTier = TrimScanner.armourTier(player, key);
        if (pieces <= 0 || armourTier <= 0) {
            // Without matching trim armour the star has no power at all.
            logCast(player, material, pieces, starTier, armourTier, 0, "no-armour");
            message(player, "messages.ability.no-armour", material);
            return;
        }
        // The star must be attuned to the tier and so must the armour: the lower of the two wins.
        // A full set of four is needed to use tier 4 and a mixed set only reaches its weakest piece.
        int tier = Math.max(1, Math.min(starTier, armourTier));
        // A lapis negation field cuts every material that does not itself negate. Lapis stars
        // keep working, so the anti-magic set is the counter to itself.
        if (!plugin.trimConfig().providesNegation(key, pieces)
                && plugin.applier().isSuppressed(player)) {
            logCast(player, material, pieces, starTier, armourTier, tier, "suppressed");
            message(player, "messages.ability.suppressed");
            return;
        }
        if (cooldowns.isOnCooldown(player, material)) {
            logCast(player, material, pieces, starTier, armourTier, tier, "cooldown");
            message(player, "messages.ability.on-cooldown");
            return;
        }
        if (!ability.get().cast(player, tier)) {
            logCast(player, material, pieces, starTier, armourTier, tier, "no-target");
            String failure = ability.get().failureMessagePath(player, tier);
            message(player, failure == null ? "messages.ability.no-target" : failure);
            return;
        }
        logCast(player, material, pieces, starTier, armourTier, tier, "ok");
        cooldowns.start(player, material, ability.get().cooldownSeconds(tier));
        cooldowns.reconcile(player, material, true);
        String path = ability.get().successMessagePath(player, tier);
        message(player, path == null ? "messages.ability.activated" : path);
    }

    /** Every cast attempt is logged, so a "nothing happened" report can be traced. */
    private void logCast(Player player, String material, int pieces, int starTier, int armourTier,
                         int tier, String result) {
        plugin.getLogger().info("CAST player=" + player.getName()
                + " material=" + material
                + " pieces=" + pieces
                + " starTier=" + starTier
                + " armourTier=" + armourTier
                + " tier=" + tier
                + " result=" + result);
    }

    // ------------------------------------------------------------- crafting

    @EventHandler
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        ItemStack result = event.getInventory().getResult();
        if (result == null || result.getType() != Material.BEACON) {
            return;
        }
        for (ItemStack ingredient : event.getInventory().getMatrix()) {
            if (starFactory.isStar(ingredient)) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }

    @EventHandler
    public void onPrepareSmithing(PrepareSmithingEvent event) {
        var inventory = event.getInventory();
        ItemStack template = inventory.getInputTemplate();
        ItemStack base = inventory.getInputEquipment();
        ItemStack addition = inventory.getInputMineral();

        // Attunement Template + trimmed armour + the armour's trim material item.
        if (AttunementTemplates.isTemplate(template)) {
            event.setResult(recipes.armourAttunementResult(base, template, addition).orElse(null));
            return;
        }

        // Netherite upgrade template + star + a material item: attune or raise the star's tier.
        if (template != null && template.getType() == Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE
                && base != null && base.getType() == Material.NETHER_STAR) {
            // A plain nether star must not become a star just by matching our registered recipe.
            if (!starFactory.isStar(base)) {
                event.setResult(null);
                return;
            }
            event.setResult(recipes.starSmithingResult(base, template, addition)
                    .map(StarRecipes.SmithingOutcome::result)
                    .orElse(null));
            return;
        }

        // Applying a vanilla armour trim to any armour: the piece starts at attunement tier 1
        // (re-trimming always resets it). A netherite upgrade also carries a trim over to the
        // upgraded piece, but it is not a trim application, so it must not reset the tier.
        if (!isTrimTemplate(template)) {
            return;
        }
        ItemStack result = event.getResult();
        if (result != null && !result.isEmpty()
                && result.getItemMeta() instanceof ArmorMeta armorMeta && armorMeta.hasTrim()) {
            event.setResult(TrimScanner.withTier(result, 1));
        }
    }

    /**
     * @return whether this is a vanilla armour trim pattern template (e.g. Sentry, Bolt), the
     *         only templates a trim application uses. The netherite upgrade template is not
     *         one, and our Attunement Template is handled before this check.
     */
    private static boolean isTrimTemplate(ItemStack template) {
        return template != null
                && template.getType().name().endsWith("_ARMOR_TRIM_SMITHING_TEMPLATE");
    }

    /**
     * Hands the template back after a smithing take when our recipes keep it: the netherite
     * upgrade template for a star tier-up (undamaged) and the Attunement Template for an
     * armour attunement (one use spent, gone after its last use).
     *
     * <p>Vanilla consumes one of every input when the result is taken, so the template is put
     * back on the next tick, once that consumption has happened.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSmithItem(SmithItemEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!(event.getView().getTopInventory() instanceof SmithingInventory inventory)) {
            return;
        }
        ItemStack template = inventory.getInputTemplate();
        ItemStack base = inventory.getInputEquipment();
        ItemStack addition = inventory.getInputMineral();
        if (template == null || base == null || addition == null) {
            return;
        }

        ItemStack restore = null;
        if (AttunementTemplates.isTemplate(template)) {
            if (recipes.armourAttunementResult(base, template, addition).isPresent()) {
                restore = AttunementTemplates.spendOneUse(template).orElse(null);
            }
        } else if (template.getType() == Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE) {
            Optional<StarRecipes.SmithingOutcome> outcome = recipes.starSmithingResult(base, template, addition);
            if (outcome.isPresent() && outcome.get().keepTemplate()) {
                restore = new ItemStack(Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE);
            }
        }
        if (restore == null) {
            return;
        }
        ItemStack toRestore = restore;
        ItemStack before = template.clone();
        Bukkit.getScheduler().runTask(plugin, () -> restoreTemplate(player, inventory, toRestore, before));
    }

    /** Puts a kept template back into the template slot, or into the player's inventory. */
    private static void restoreTemplate(Player player, SmithingInventory inventory, ItemStack restore,
                                        ItemStack before) {
        if (!player.isOnline()) {
            return;
        }
        boolean stillOpen = player.getOpenInventory() != null
                && player.getOpenInventory().getTopInventory() == inventory;
        if (stillOpen) {
            ItemStack current = inventory.getInputTemplate();
            // Vanilla consumes one of the template slot when the result is really taken. If the
            // click did not take it (a cancelled/refused take), the slot still holds the same
            // count and nothing is restored, so no template can ever be duplicated.
            boolean consumed = current == null || current.isEmpty()
                    || (current.isSimilar(before) && current.getAmount() < before.getAmount());
            if (!consumed) {
                return;
            }
            if (current == null || current.isEmpty()) {
                inventory.setInputTemplate(restore);
                return;
            }
            if (current.isSimilar(restore) && current.getAmount() < current.getMaxStackSize()) {
                ItemStack merged = current.clone();
                merged.setAmount(current.getAmount() + 1);
                inventory.setInputTemplate(merged);
                return;
            }
        }
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(restore);
        leftover.values().forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
    }

    // --------------------------------------------------------------- defence

    /**
     * Diamond - Facet Guard. Runs at LOW so the cap is in place before later handlers read the
     * damage, and before Quartz cancels a reflected projectile's hit.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onFacetGuardDamage(EntityDamageEvent event) {
        diamond.onDamage(event);
    }

    // ----------------------------------------------------------- projectiles

    @EventHandler(ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent event) {
        Projectile projectile = event.getEntity();
        if (projectile instanceof ThrownPotion || projectile instanceof FishHook) {
            return;
        }

        int antiLoop = plugin.getConfig()
                .getInt("abilities.quartz.projectile.reflection-min-interval-ticks", 10);

        if (!QuartzRefract.isRecentlyReflected(projectile, antiLoop)
                && event.getHitEntity() instanceof Player reflector
                && quartz.canReflect(reflector)) {
            event.setCancelled(true);
            quartz.tryReflect(projectile, reflector);
            return;
        }

        removeOurArrowOnBlockHit(projectile, event);
    }

    /** Backup for damage that vanilla applies outside the hit event (e.g. arrow melee damage). */
    @EventHandler(ignoreCancelled = true)
    public void onProjectileDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Projectile projectile)
                || !(event.getEntity() instanceof Player victim)) {
            return;
        }
        if (projectile instanceof ThrownPotion || projectile instanceof FishHook) {
            return;
        }

        int antiLoop = plugin.getConfig()
                .getInt("abilities.quartz.projectile.reflection-min-interval-ticks", 10);
        if (QuartzRefract.isRecentlyReflected(projectile, antiLoop) || !quartz.canReflect(victim)) {
            return;
        }

        event.setCancelled(true);
        quartz.tryReflect(projectile, victim);
    }

    private void removeOurArrowOnBlockHit(Projectile projectile, ProjectileHitEvent event) {
        if (event.getHitBlock() == null) {
            return;
        }
        if (projectile.getPersistentDataContainer().has(StarKeys.ABILITY_ARROW, PersistentDataType.STRING)) {
            projectile.remove();
        }
    }

    // ------------------------------------------------------------- lifecycle
    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        abilityManager.cancelAll(event.getEntity());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        abilityManager.cancelAll(event.getPlayer());
        cooldowns.forget(event.getPlayer());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        cooldowns.resetVisuals(event.getPlayer());
    }

    private void message(Player player, String path) {
        message(player, path, null);
    }

    /** @param material when set, {@code %material%} in the message is replaced by it */
    private void message(Player player, String path, String material) {
        String prefix = plugin.getConfig().getString("messages.prefix", "");
        String text = plugin.getConfig().getString(path);
        if (text == null) {
            // Config written by an older version: fall back to the generic success message.
            text = plugin.getConfig().getString("messages.ability.activated", path);
        }
        if (material != null) {
            text = text.replace("%material%", pretty(material));
        }
        player.sendMessage(LegacyComponentSerializer.legacyAmpersand().deserialize(prefix + text));
    }

    /** "redstone" -> "Redstone". */
    private static String pretty(String material) {
        if (material.isEmpty()) {
            return material;
        }
        return Character.toUpperCase(material.charAt(0)) + material.substring(1).toLowerCase(Locale.ROOT);
    }
}
