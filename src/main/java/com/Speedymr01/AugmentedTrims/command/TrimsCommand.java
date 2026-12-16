package com.Speedymr01.AugmentedTrims.command;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import com.Speedymr01.AugmentedTrims.AugmentedTrims;
import com.Speedymr01.AugmentedTrims.ability.Ability;
import com.Speedymr01.AugmentedTrims.config.MaterialPowers;
import com.Speedymr01.AugmentedTrims.config.TrimTier;
import com.Speedymr01.AugmentedTrims.config.TrimPowerConfig;
import com.Speedymr01.AugmentedTrims.power.TrimPowerApplier;
import com.Speedymr01.AugmentedTrims.trim.TrimScanner;

import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

/**
 * {@code /trims [info [player] | reload | give <formless|material> [player] [armour] | cooldown [player]]}
 */
public final class TrimsCommand implements CommandExecutor, TabCompleter {

    private static final String PERMISSION_ADMIN = "augmentedtrims.admin";

    /** The four pieces given by {@code /trims give <material> [player] true}. */
    private static final List<Material> ARMOUR_SET = List.of(
            Material.IRON_HELMET, Material.IRON_CHESTPLATE,
            Material.IRON_LEGGINGS, Material.IRON_BOOTS);

    /** Trim pattern stamped on the armour given by the command. */
    private static final String ARMOUR_TRIM_PATTERN = "sentry";

    private final AugmentedTrims plugin;
    private final TrimPowerConfig trimConfig;
    private final TrimPowerApplier applier;

    public TrimsCommand(AugmentedTrims plugin, TrimPowerConfig trimConfig, TrimPowerApplier applier) {
        this.plugin = plugin;
        this.trimConfig = trimConfig;
        this.applier = applier;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "info" : args[0].toLowerCase(Locale.ROOT);

        switch (sub) {
            case "reload" -> {
                if (!admin(sender)) {
                    return true;
                }
                plugin.reloadTrimPlugin();
                sender.sendMessage(message("messages.reloaded"));
                return true;
            }
            case "give" -> {
                return give(sender, args);
            }
            case "cooldown" -> {
                return clearCooldown(sender, args);
            }
            case "info" -> {
                return showInfo(sender, args);
            }
            case "empdebug" -> {
                if (!admin(sender)) {
                    return true;
                }
                return new EmpDebugCommand(plugin).run(sender, args);
            }
            default -> {
                sender.sendMessage(message("messages.no-permission"));
                return true;
            }
        }
    }

    // ------------------------------------------------------------------ give

    private boolean give(CommandSender sender, String[] args) {
        if (!admin(sender)) {
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(message("messages.give-usage"));
            return true;
        }

        // /trims give <formless|material> [player] [armour]
        // The trailing armour flag may also stand in for the player, in which case the sender
        // is the target. A real online player named like a flag always wins over the flag.
        Player target = null;
        boolean withArmour = false;
        if (args.length == 2) {
            if (sender instanceof Player player) {
                target = player;
            } else {
                sender.sendMessage(message("messages.give-usage"));
                return true;
            }
        } else {
            Player named = Bukkit.getPlayerExact(args[2]);
            Boolean flag = parseFlag(args[2]);
            if (named != null) {
                target = named;
                if (args.length >= 4) {
                    Boolean trailing = parseFlag(args[3]);
                    if (trailing == null) {
                        sender.sendMessage(message("messages.give-usage"));
                        return true;
                    }
                    withArmour = trailing;
                }
            } else if (flag != null && args.length == 3) {
                if (sender instanceof Player player) {
                    target = player;
                    withArmour = flag;
                } else {
                    sender.sendMessage(message("messages.give-usage"));
                    return true;
                }
            } else if (flag != null) {
                sender.sendMessage(message("messages.give-usage"));
                return true;
            } else {
                sender.sendMessage(message("messages.player-not-found", "%player%", args[2]));
                return true;
            }
        }

        String requested = args[1].toLowerCase(Locale.ROOT);
        boolean formless = requested.equals("formless") || requested.equals("none");
        ItemStack star;
        if (formless) {
            star = plugin.starFactory().createFormless();
        } else {
            Optional<Ability> ability = plugin.abilityManager().ability(requested);
            if (ability.isEmpty()) {
                sender.sendMessage(message("messages.give-usage"));
                return true;
            }
            star = plugin.starFactory().createAttuned(
                    requested, plugin.recipes().defaultCooldownSeconds(requested));
        }

        // Resolve the armour before handing anything out, so a material this server does not
        // know never leaves the player with a star and no armour.
        List<ItemStack> armour = List.of();
        if (withArmour && !formless) {
            Optional<List<ItemStack>> trimmed = trimmedArmour(requested);
            if (trimmed.isEmpty()) {
                sender.sendMessage(message("messages.give-no-trim-material", "%material%", requested));
                return true;
            }
            armour = trimmed.get();
        }

        giveItems(target, List.of(star));

        String itemName = formless
                ? "Formless Star"
                : "Attuned star: " + plugin.starFactory().displayName(requested);
        sender.sendMessage(message("messages.give",
                "%amount%", String.valueOf(star.getAmount()),
                "%item%", itemName,
                "%player%", target.getName()));

        if (withArmour && formless) {
            sender.sendMessage(message("messages.give-formless"));
        } else if (!armour.isEmpty()) {
            giveItems(target, armour);
            sender.sendMessage(message("messages.give-armour",
                    "%amount%", String.valueOf(armour.size()),
                    "%material%", plugin.starFactory().displayName(requested),
                    "%player%", target.getName()));
        }
        return true;
    }

    /** Hands items to the target, dropping whatever does not fit at their feet. */
    private static void giveItems(Player target, List<ItemStack> items) {
        for (ItemStack item : items) {
            Map<Integer, ItemStack> leftover = target.getInventory().addItem(item);
            leftover.values().forEach(rest -> target.getWorld().dropItemNaturally(target.getLocation(), rest));
        }
    }

    /** @return {@code TRUE}/{@code FALSE} for a flag token, {@code null} for anything else. */
    private static Boolean parseFlag(String token) {
        if (token == null) {
            return null;
        }
        String value = token.toLowerCase(Locale.ROOT);
        if (value.equals("true")) {
            return Boolean.TRUE;
        }
        if (value.equals("false")) {
            return Boolean.FALSE;
        }
        return null;
    }

    /**
     * Builds the four-piece iron armour set carrying a trim of the given material.
     *
     * @return the pieces, or empty when this server's trim registries do not know the material
     *         or the pattern (a future renames a trim id, for example)
     */
    private static Optional<List<ItemStack>> trimmedArmour(String materialKey) {
        Registry<TrimMaterial> materials =
                RegistryAccess.registryAccess().getRegistry(RegistryKey.TRIM_MATERIAL);
        Registry<TrimPattern> patterns =
                RegistryAccess.registryAccess().getRegistry(RegistryKey.TRIM_PATTERN);
        TrimMaterial material = lookup(materials, materialKey);
        TrimPattern pattern = lookup(patterns, ARMOUR_TRIM_PATTERN);
        if (material == null || pattern == null) {
            return Optional.empty();
        }

        ArmorTrim trim = new ArmorTrim(material, pattern);
        List<ItemStack> pieces = new ArrayList<>(ARMOUR_SET.size());
        for (Material type : ARMOUR_SET) {
            ItemStack piece = new ItemStack(type);
            if (piece.getItemMeta() instanceof ArmorMeta meta) {
                meta.setTrim(trim);
                piece.setItemMeta(meta);
            }
            pieces.add(piece);
        }
        return Optional.of(pieces);
    }

    private static <T extends Keyed> T lookup(Registry<T> registry, String key) {
        NamespacedKey id = NamespacedKey.fromString(key.toLowerCase(Locale.ROOT));
        if (id == null) {
            return null;
        }
        try {
            return registry.get(id);
        } catch (RuntimeException ex) {
            // A registry that throws for an unknown key is the same as one that returns null.
            return null;
        }
    }

    // -------------------------------------------------------------- cooldown

    private boolean clearCooldown(CommandSender sender, String[] args) {
        if (!admin(sender)) {
            return true;
        }

        Player target;
        if (args.length >= 2) {
            target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                sender.sendMessage(message("messages.player-not-found", "%player%", args[1]));
                return true;
            }
        } else if (sender instanceof Player player) {
            target = player;
        } else {
            sender.sendMessage(message("messages.player-not-found", "%player%", "?"));
            return true;
        }

        plugin.cooldowns().clearAll(target);
        sender.sendMessage(message("messages.cooldown-cleared", "%player%", target.getName()));
        return true;
    }

    // ------------------------------------------------------------------ info

    private boolean showInfo(CommandSender sender, String[] args) {
        Player target;
        if (args.length >= 2) {
            if (!sender.hasPermission(PERMISSION_ADMIN)) {
                sender.sendMessage(message("messages.no-permission"));
                return true;
            }
            target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                sender.sendMessage(message("messages.player-not-found", "%player%", args[1]));
                return true;
            }
        } else if (sender instanceof Player player) {
            target = player;
        } else {
            sender.sendMessage(message("messages.no-permission"));
            return true;
        }

        sender.sendMessage(message("messages.header", "%player%", target.getName()));

        Map<NamespacedKey, Integer> counts = TrimScanner.countEquipped(target);
        if (counts.isEmpty()) {
            sender.sendMessage(message("messages.no-trims"));
            return true;
        }

        boolean any = false;
        for (Map.Entry<NamespacedKey, Integer> entry : counts.entrySet()) {
            Optional<MaterialPowers> powers = trimConfig.powers(entry.getKey());
            Optional<TrimTier> tier = powers.flatMap(p -> p.tierFor(entry.getValue()));
            if (tier.isPresent() && powers.isPresent()) {
                any = true;
                sender.sendMessage(message("messages.line",
                        "%material%", powers.get().displayOrId(),
                        "%pieces%", String.valueOf(entry.getValue()),
                        "%tier%", String.valueOf(tier.get().pieces())));
            } else {
                sender.sendMessage(message("messages.line-unknown",
                        "%material%", entry.getKey().getKey(),
                        "%pieces%", String.valueOf(entry.getValue())));
            }
        }

        if (!any) {
            sender.sendMessage(message("messages.no-trims"));
        }
        if (applier.isSuppressed(target)) {
            sender.sendMessage(message("messages.suppressed"));
        }
        return true;
    }

    private boolean admin(CommandSender sender) {
        if (sender.hasPermission(PERMISSION_ADMIN)) {
            return true;
        }
        sender.sendMessage(message("messages.no-permission"));
        return false;
    }

    private net.kyori.adventure.text.Component message(String path, String... replacements) {
        String prefix = plugin.getConfig().getString("messages.prefix", "");
        String raw = plugin.getConfig().getString(path, path);
        String text = prefix + raw;
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            text = text.replace(replacements[i], replacements[i + 1]);
        }
        return LegacyComponentSerializer.legacyAmpersand().deserialize(text);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission(PERMISSION_ADMIN)) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            return filter(List.of("info", "reload", "give", "cooldown"), args[0]);
        }
        if (args.length == 2) {
            if (args[0].equalsIgnoreCase("give")) {
                List<String> options = new ArrayList<>();
                options.add("formless");
                plugin.abilityManager().all().stream()
                        .map(Ability::materialKey)
                        .sorted()
                        .forEach(options::add);
                return filter(options, args[1]);
            }
            if (args[0].equalsIgnoreCase("info") || args[0].equalsIgnoreCase("cooldown")) {
                return filter(onlineNames(), args[1]);
            }
            return Collections.emptyList();
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            List<String> options = new ArrayList<>(onlineNames());
            options.add("true");
            options.add("false");
            return filter(options, args[2]);
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("give")) {
            return filter(List.of("true", "false"), args[3]);
        }
        return Collections.emptyList();
    }

    private static List<String> onlineNames() {
        return Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
    }

    private static List<String> filter(List<String> options, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> result = new ArrayList<>();
        for (String option : options) {
            if (option.toLowerCase(Locale.ROOT).startsWith(lower)) {
                result.add(option);
            }
        }
        return result;
    }
}
