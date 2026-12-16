package com.Speedymr01.AugmentedTrims.star;

import org.bukkit.NamespacedKey;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * PDC keys shared across the star and attunement system. Initialised once from {@code onEnable}.
 */
public final class StarKeys {

    public static NamespacedKey STAR;
    public static NamespacedKey ABILITY;
    public static NamespacedKey TIER;
    public static NamespacedKey ARMOUR_TIER;
    public static NamespacedKey TEMPLATE;
    public static NamespacedKey TEMPLATE_USES;
    public static NamespacedKey TEMPLATE_MAX_USES;
    public static NamespacedKey REFLECTED;
    public static NamespacedKey ABILITY_ARROW;
    public static NamespacedKey RESIN_WEB;

    private StarKeys() {
    }

    public static void init(JavaPlugin plugin) {
        STAR = new NamespacedKey(plugin, "star");
        ABILITY = new NamespacedKey(plugin, "ability");
        TIER = new NamespacedKey(plugin, "tier");
        ARMOUR_TIER = new NamespacedKey(plugin, "armour_tier");
        TEMPLATE = new NamespacedKey(plugin, "template");
        TEMPLATE_USES = new NamespacedKey(plugin, "template_uses");
        TEMPLATE_MAX_USES = new NamespacedKey(plugin, "template_max_uses");
        REFLECTED = new NamespacedKey(plugin, "reflected");
        ABILITY_ARROW = new NamespacedKey(plugin, "ability_arrow");
        RESIN_WEB = new NamespacedKey(plugin, "resin_web");
    }
}
