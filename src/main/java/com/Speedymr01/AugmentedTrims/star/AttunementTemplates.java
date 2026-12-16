package com.Speedymr01.AugmentedTrims.star;

import java.util.List;
import java.util.Optional;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * Builds and inspects Attunement Templates.
 *
 * <p>A template uses the vanilla netherite upgrade template item as its base, marked with
 * {@code augmentedtrims:template} so it is never mistaken for the plain item. A regular
 * template has 2 uses and an advanced one 4; each armour attunement spends one use and the
 * template is handed back showing the remaining uses.
 */
public final class AttunementTemplates {

    public static final int REGULAR_USES = 2;
    public static final int ADVANCED_USES = 4;

    private static final Material BASE = Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE;

    private AttunementTemplates() {
    }

    public static ItemStack create(boolean advanced) {
        int uses = advanced ? ADVANCED_USES : REGULAR_USES;
        return create(uses, uses);
    }

    public static boolean isTemplate(ItemStack stack) {
        if (stack == null || stack.getType() != BASE || !stack.hasItemMeta()) {
            return false;
        }
        return stack.getItemMeta().getPersistentDataContainer()
                .has(StarKeys.TEMPLATE, PersistentDataType.BYTE);
    }

    /** @return remaining uses of a template, 0 when the item is not one of ours. */
    public static int remainingUses(ItemStack template) {
        if (!isTemplate(template)) {
            return 0;
        }
        Integer uses = template.getItemMeta().getPersistentDataContainer()
                .get(StarKeys.TEMPLATE_USES, PersistentDataType.INTEGER);
        return uses == null ? 1 : Math.max(1, uses);
    }

    /** @return total uses a template started with, 0 when the item is not one of ours. */
    public static int maxUses(ItemStack template) {
        if (!isTemplate(template)) {
            return 0;
        }
        Integer max = template.getItemMeta().getPersistentDataContainer()
                .get(StarKeys.TEMPLATE_MAX_USES, PersistentDataType.INTEGER);
        return max == null ? REGULAR_USES : Math.max(1, max);
    }

    public static boolean isAdvanced(ItemStack template) {
        return isTemplate(template) && maxUses(template) >= ADVANCED_USES;
    }

    /**
     * Spends one use of a template.
     *
     * @return the template with one use less, or empty when that was its last use
     */
    public static Optional<ItemStack> spendOneUse(ItemStack template) {
        if (!isTemplate(template)) {
            return Optional.empty();
        }
        int remaining = remainingUses(template) - 1;
        if (remaining <= 0) {
            return Optional.empty();
        }
        return Optional.of(create(remaining, maxUses(template)));
    }

    private static ItemStack create(int remainingUses, int maxUses) {
        int max = Math.max(1, maxUses);
        int remaining = Math.max(1, Math.min(max, remainingUses));
        boolean advanced = max >= ADVANCED_USES;

        ItemStack stack = new ItemStack(BASE);
        stack.editMeta(meta -> {
            meta.displayName(styled(Component.text(
                    advanced ? "Advanced Attunement Template" : "Attunement Template",
                    advanced ? NamedTextColor.GOLD : NamedTextColor.LIGHT_PURPLE)));
            meta.lore(List.of(
                    styled(Component.text("Attunes trimmed armour at a smithing table.", NamedTextColor.GRAY)),
                    styled(Component.text("Uses left: " + remaining + "/" + max, NamedTextColor.DARK_GRAY))));
            if (advanced) {
                meta.setEnchantmentGlintOverride(true);
            }
            meta.setMaxStackSize(1);
            var pdc = meta.getPersistentDataContainer();
            pdc.set(StarKeys.TEMPLATE, PersistentDataType.BYTE, (byte) 1);
            pdc.set(StarKeys.TEMPLATE_USES, PersistentDataType.INTEGER, remaining);
            pdc.set(StarKeys.TEMPLATE_MAX_USES, PersistentDataType.INTEGER, max);
        });
        return stack;
    }

    private static Component styled(Component component) {
        return component.decoration(TextDecoration.ITALIC, false);
    }
}
