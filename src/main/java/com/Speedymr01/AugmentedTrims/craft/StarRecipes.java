package com.Speedymr01.AugmentedTrims.craft;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import com.Speedymr01.AugmentedTrims.ability.AbilityManager;
import com.Speedymr01.AugmentedTrims.star.AbilityStarFactory;
import com.Speedymr01.AugmentedTrims.star.AttunementTemplates;
import com.Speedymr01.AugmentedTrims.trim.TrimScanner;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.SmithingTransformRecipe;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Resolves the attunement smithing combinations.
 *
 * <p>Stars are not crafted: they are found formless in desert temple chests and attuned at a
 * smithing table with a netherite upgrade template and the material's item. Attuning an
 * attuned star with the same material raises its tier by one and hands the netherite upgrade
 * template back undamaged.
 *
 * <p>Trimmed armour is attuned with an Attunement Template, the armour piece and the item of
 * the armour's own trim material. That raises the piece's attunement tier by one; the
 * template is handed back with one use spent.
 */
public final class StarRecipes {

    /** Result of the star smithing recipe. */
    public record SmithingOutcome(ItemStack result, boolean keepTemplate) {
    }

    /** Trim material id -> the item used in the smithing addition slot. */
    private static final Map<String, Material> MATERIAL_ITEMS = new LinkedHashMap<>();

    static {
        MATERIAL_ITEMS.put("copper", Material.COPPER_INGOT);
        MATERIAL_ITEMS.put("iron", Material.IRON_INGOT);
        MATERIAL_ITEMS.put("gold", Material.GOLD_INGOT);
        MATERIAL_ITEMS.put("diamond", Material.DIAMOND);
        MATERIAL_ITEMS.put("emerald", Material.EMERALD);
        MATERIAL_ITEMS.put("lapis", Material.LAPIS_LAZULI);
        MATERIAL_ITEMS.put("netherite", Material.NETHERITE_INGOT);
        MATERIAL_ITEMS.put("amethyst", Material.AMETHYST_SHARD);
        MATERIAL_ITEMS.put("quartz", Material.QUARTZ);
        MATERIAL_ITEMS.put("redstone", Material.REDSTONE);
        MATERIAL_ITEMS.put("resin", Material.RESIN_CLUMP);
    }

    private final JavaPlugin plugin;
    private final AbilityStarFactory starFactory;
    private final AbilityManager abilityManager;

    public StarRecipes(JavaPlugin plugin, AbilityStarFactory starFactory, AbilityManager abilityManager) {
        this.plugin = plugin;
        this.starFactory = starFactory;
        this.abilityManager = abilityManager;
    }

    public static Optional<String> materialFor(Material material) {
        return MATERIAL_ITEMS.entrySet().stream()
                .filter(entry -> entry.getValue() == material)
                .map(Map.Entry::getKey)
                .findFirst();
    }

    public static boolean isMaterialItem(Material material) {
        return MATERIAL_ITEMS.containsValue(material);
    }

    /** Cooldown used for the star's default {@code use_cooldown} overlay for its tier. */
    public int defaultCooldownSeconds(String materialKey, int tier) {
        int clamped = Math.max(1, Math.min(AbilityStarFactory.MAX_TIER, tier));
        return abilityManager.ability(materialKey)
                .map(ability -> ability.cooldownSeconds(clamped))
                .orElse(60);
    }

    public void register() {
        registerSmithingRecipe();
    }

    /**
     * Registers the vanilla-shaped attune recipe. It only makes a nether star a valid base in
     * the smithing table; the real result is always computed in {@code PrepareSmithingEvent}.
     */
    private void registerSmithingRecipe() {
        NamespacedKey key = new NamespacedKey(plugin, "attune_star");
        RecipeChoice template = new RecipeChoice.MaterialChoice(Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE);
        RecipeChoice base = new RecipeChoice.MaterialChoice(Material.NETHER_STAR);
        RecipeChoice addition = new RecipeChoice.MaterialChoice(new ArrayList<>(MATERIAL_ITEMS.values()));

        Bukkit.addRecipe(new SmithingTransformRecipe(key, starFactory.createFormless(), template, base, addition));
    }

    /**
     * @return the star result for a netherite upgrade template + star + material item, or empty
     *         when the combination is not an attunement. When the star is already attuned to
     *         that material the tier rises by one and the template is kept; a formless star
     *         (or one attuned to another material) starts at tier 1 and consumes the template.
     */
    public Optional<SmithingOutcome> starSmithingResult(ItemStack base, ItemStack template, ItemStack addition) {
        if (base == null || template == null || addition == null) {
            return Optional.empty();
        }
        if (template.getType() != Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE) {
            return Optional.empty();
        }
        if (AttunementTemplates.isTemplate(template)) {
            return Optional.empty();
        }
        if (!starFactory.isStar(base)) {
            return Optional.empty();
        }
        Optional<String> materialOpt = materialFor(addition.getType());
        if (materialOpt.isEmpty()) {
            return Optional.empty();
        }
        String material = materialOpt.get().toLowerCase(Locale.ROOT);

        Optional<String> attuned = starFactory.abilityOf(base);
        if (attuned.isPresent() && attuned.get().equalsIgnoreCase(material)) {
            int tier = starFactory.tierOf(base);
            if (tier >= AbilityStarFactory.MAX_TIER) {
                return Optional.empty();
            }
            int nextTier = tier + 1;
            return Optional.of(new SmithingOutcome(
                    starFactory.createAttuned(material, nextTier, defaultCooldownSeconds(material, nextTier)),
                    true));
        }
        // First attunement (or re-attuning to another material): tier 1, template consumed as vanilla.
        return Optional.of(new SmithingOutcome(
                starFactory.createAttuned(material, 1, defaultCooldownSeconds(material, 1)), false));
    }

    /**
     * @return the armour result for an Attunement Template + trimmed armour + its trim material
     *         item, or empty when the combination is not a valid armour attunement
     */
    public Optional<ItemStack> armourAttunementResult(ItemStack base, ItemStack template, ItemStack addition) {
        if (!AttunementTemplates.isTemplate(template)) {
            return Optional.empty();
        }
        if (base == null || base.getType().isAir() || addition == null) {
            return Optional.empty();
        }
        NamespacedKey trimMaterial = TrimScanner.materialKey(base);
        if (trimMaterial == null) {
            return Optional.empty();
        }
        Optional<String> additionMaterial = materialFor(addition.getType());
        if (additionMaterial.isEmpty() || !additionMaterial.get().equalsIgnoreCase(trimMaterial.getKey())) {
            return Optional.empty();
        }
        int tier = TrimScanner.tierOf(base);
        if (tier <= 0 || tier >= AbilityStarFactory.MAX_TIER) {
            return Optional.empty();
        }
        return Optional.of(TrimScanner.withTier(base, tier + 1));
    }

    public List<Material> materialItems() {
        return new ArrayList<>(MATERIAL_ITEMS.values());
    }
}
