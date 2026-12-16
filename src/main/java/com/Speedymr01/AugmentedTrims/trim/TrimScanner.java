package com.Speedymr01.AugmentedTrims.trim;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.Speedymr01.AugmentedTrims.star.AbilityStarFactory;
import com.Speedymr01.AugmentedTrims.star.StarKeys;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.persistence.PersistentDataType;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;

/**
 * Reads the trim materials and attunement tiers currently worn on a player's four armour slots.
 *
 * <p>Materials are resolved to {@link NamespacedKey}s through the registry rather than
 * compile-time constants, which is what keeps this plugin working across Minecraft drops
 * that add new trim materials.
 *
 * <p>A trimmed piece with no saved attunement tier counts as tier 1, so armour trimmed
 * before tiers existed keeps working.
 */
public final class TrimScanner {

    /** Highest attunement tier a piece or a set can reach. */
    public static final int MAX_TIER = 4;

    private TrimScanner() {
    }

    /** @return material key -&gt; number of worn armour pieces carrying that trim, insertion ordered. */
    public static Map<NamespacedKey, Integer> countEquipped(Player player) {
        Map<NamespacedKey, Integer> counts = new LinkedHashMap<>();
        for (ItemStack piece : player.getInventory().getArmorContents()) {
            NamespacedKey key = materialKey(piece);
            if (key != null) {
                counts.merge(key, 1, Integer::sum);
            }
        }
        return counts;
    }

    /**
     * The tier a set of trimmed armour of one material gives a star.
     *
     * <p>It is the lowest attunement tier among the worn pieces of that material, capped by the
     * number of pieces worn: a full set of four is needed to reach tier 4, and a mixed set
     * (4, 4, 3, 4) only reaches tier 3.
     *
     * @return 0 when no piece of that material is worn
     */
    public static int armourTier(Player player, NamespacedKey material) {
        if (material == null) {
            return 0;
        }
        int pieces = 0;
        int minTier = Integer.MAX_VALUE;
        for (ItemStack piece : player.getInventory().getArmorContents()) {
            if (!material.equals(materialKey(piece))) {
                continue;
            }
            pieces++;
            minTier = Math.min(minTier, tierOf(piece));
        }
        if (pieces == 0 || minTier == Integer.MAX_VALUE) {
            return 0;
        }
        return Math.min(pieces, minTier);
    }

    /** @return the trim material key of a single item, or {@code null} if it has no trim. */
    public static NamespacedKey materialKey(ItemStack piece) {
        if (piece == null || piece.getType().isAir()) {
            return null;
        }
        if (!(piece.getItemMeta() instanceof ArmorMeta meta) || !meta.hasTrim()) {
            return null;
        }
        ArmorTrim trim = meta.getTrim();
        if (trim == null) {
            return null;
        }
        // Registry.TRIM_MATERIAL is deprecated since 1.20.6; RegistryAccess is the
        // supported path. Trim materials can exist without a key, hence the null check.
        Registry<TrimMaterial> registry = RegistryAccess.registryAccess().getRegistry(RegistryKey.TRIM_MATERIAL);
        return registry.getKey(trim.getMaterial());
    }

    /**
     * @return the attunement tier of a trimmed armour piece (1-4); 0 when the item is not a
     *         trimmed armour piece. A trimmed piece without a saved tier counts as tier 1.
     */
    public static int tierOf(ItemStack piece) {
        if (piece == null || piece.getType().isAir()) {
            return 0;
        }
        if (!(piece.getItemMeta() instanceof ArmorMeta meta) || !meta.hasTrim()) {
            return 0;
        }
        Integer tier = meta.getPersistentDataContainer().get(StarKeys.ARMOUR_TIER, PersistentDataType.INTEGER);
        return tier == null ? 1 : clamp(tier);
    }

    /**
     * Returns a copy of an armour piece carrying the given attunement tier (1-4).
     *
     * <p>The tier is saved in the item's persistent data and shown in its lore as a gold line
     * ({@code Half Attuned (tier 2/4)}). An existing tier line is replaced, never duplicated, so
     * other lore lines on the piece are kept.
     */
    public static ItemStack withTier(ItemStack piece, int tier) {
        if (piece == null) {
            return null;
        }
        int clamped = clamp(tier);
        ItemStack copy = piece.clone();
        if (copy.getItemMeta() instanceof ArmorMeta meta) {
            meta.getPersistentDataContainer().set(StarKeys.ARMOUR_TIER, PersistentDataType.INTEGER, clamped);
            List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
            lore.removeIf(TrimScanner::isTierLoreLine);
            lore.add(AbilityStarFactory.tierLine(clamped));
            meta.lore(lore);
            copy.setItemMeta(meta);
        }
        return copy;
    }

    /**
     * Stamps the saved tier and its lore line onto worn trimmed armour that is missing them (or
     * whose lore line does not match its saved tier), in place. This brings armour trimmed
     * before tiers existed, and armour stamped before the lore line existed, up to date the
     * next time it is worn. Pieces already showing their tier are untouched.
     *
     * @return whether any worn piece was rewritten
     */
    public static boolean ensureTierLabels(Player player) {
        ItemStack[] contents = player.getInventory().getArmorContents();
        boolean changed = false;
        for (int i = 0; i < contents.length; i++) {
            ItemStack piece = contents[i];
            if (piece == null || piece.getType().isAir()) {
                continue;
            }
            if (!(piece.getItemMeta() instanceof ArmorMeta meta) || !meta.hasTrim()) {
                continue;
            }
            int tier = tierOf(piece);
            boolean hasTier = meta.getPersistentDataContainer()
                    .has(StarKeys.ARMOUR_TIER, PersistentDataType.INTEGER);
            if (hasTier && hasMatchingTierLine(meta.lore(), tier)) {
                continue;
            }
            contents[i] = withTier(piece, tier);
            changed = true;
        }
        if (changed) {
            player.getInventory().setArmorContents(contents);
        }
        return changed;
    }

    /** @return whether a lore line is one of our attunement tier lines */
    private static boolean isTierLoreLine(Component line) {
        return isTierText(PlainTextComponentSerializer.plainText().serialize(line));
    }

    private static boolean isTierText(String plain) {
        for (int tier = 1; tier <= MAX_TIER; tier++) {
            if (plain.equals(AbilityStarFactory.tierLineText(tier))) {
                return true;
            }
        }
        return false;
    }

    /** @return whether the lore has our tier line and it names the given tier (no stale lines) */
    private static boolean hasMatchingTierLine(List<Component> lore, int tier) {
        if (lore == null) {
            return false;
        }
        String wanted = AbilityStarFactory.tierLineText(tier);
        boolean found = false;
        for (Component line : lore) {
            String plain = PlainTextComponentSerializer.plainText().serialize(line);
            if (!isTierText(plain)) {
                continue;
            }
            if (!plain.equals(wanted)) {
                return false;
            }
            found = true;
        }
        return found;
    }

    private static int clamp(int tier) {
        return Math.max(1, Math.min(MAX_TIER, tier));
    }
}
