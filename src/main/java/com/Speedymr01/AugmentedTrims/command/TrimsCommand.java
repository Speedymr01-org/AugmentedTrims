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
import com.Speedymr01.AugmentedTrims.book.HelpBook;
import com.Speedymr01.AugmentedTrims.power.TrimPowerApplier;
import com.Speedymr01.AugmentedTrims.star.AbilityStarFactory;
import com.Speedymr01.AugmentedTrims.star.AttunementTemplates;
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
 * {@code /trims [info [player] | reload | give <formless|material|template|advanced-template> [player] [armour] [tier] | cooldown [player] | help-book [player]]}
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
    private final TrimPowerApplier applier;

    public TrimsCommand(AugmentedTrims plugin, TrimPowerApplier applier) {
        this.plugin = plugin;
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
            case "help-book", "book" -> {
                return giveHelpBook(sender, args);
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

        String requested = args[1].toLowerCase(Locale.ROOT);
        boolean formless = requested.equals("formless") || requested.equals("none");
        boolean template = isTemplateKind(requested);
        if (!formless && !template && plugin.abilityManager().ability(requested).isEmpty()) {
            sender.sendMessage(message("messages.give-usage"));
            return true;
        }

        // /trims give <formless|material|template|advanced-template> [player] [armour] [tier]
        // The optional parts may be given in any order; a real online player named like a
        // flag or a number always wins over the flag/number. The tier applies to both the
        // star and the armour set.
        Player target = null;
        boolean withArmour = false;
        boolean hasArmourFlag = false;
        int tier = 1;
        boolean hasTier = false;
        for (int i = 2; i < args.length; i++) {
            String token = args[i];
            Player named = Bukkit.getPlayerExact(token);
            Boolean flag = parseFlag(token);
            Integer parsedTier = parseTier(token);
            if (named != null && target == null) {
                target = named;
            } else if (flag != null && !hasArmourFlag) {
                withArmour = flag;
                hasArmourFlag = true;
            } else if (parsedTier != null && !hasTier) {
                tier = parsedTier;
                hasTier = true;
            } else if (named == null && flag == null && parsedTier == null) {
                sender.sendMessage(message("messages.player-not-found", "%player%", token));
                return true;
            } else {
                sender.sendMessage(message("messages.give-usage"));
                return true;
            }
        }
        if (target == null) {
            if (sender instanceof Player player) {
                target = player;
            } else {
                sender.sendMessage(message("messages.give-usage"));
                return true;
            }
        }

        // Attunement templates have no trim material, armour set or attunement tier.
        if (template && (withArmour || hasTier)) {
            sender.sendMessage(message("messages.give-usage"));
            return true;
        }

        // Build everything before handing anything out, so a material this server does not
        // know never leaves the player with only half of what was asked for.
        ItemStack item;
        String itemName;
        if (formless) {
            item = plugin.starFactory().createFormless();
            itemName = "Formless Star";
        } else if (template) {
            boolean advanced = isAdvancedTemplateKind(requested);
            item = AttunementTemplates.create(advanced);
            itemName = advanced ? "Advanced Attunement Template" : "Attunement Template";
        } else {
            item = plugin.starFactory().createAttuned(requested, tier,
                    plugin.recipes().defaultCooldownSeconds(requested, tier));
            itemName = "Attuned star: " + plugin.starFactory().displayName(requested);
        }

        List<ItemStack> armour = List.of();
        if (withArmour && !formless) {
            Optional<List<ItemStack>> trimmed = trimmedArmour(requested, tier);
            if (trimmed.isEmpty()) {
                sender.sendMessage(message("messages.give-no-trim-material", "%material%", requested));
                return true;
            }
            armour = trimmed.get();
        }

        giveItems(target, List.of(item));
        sender.sendMessage(message("messages.give",
                "%amount%", String.valueOf(item.getAmount()),
                "%item%", itemName,
                "%player%", target.getName()));

        if (withArmour && formless) {
            sender.sendMessage(message("messages.give-formless"));
        } else if (!armour.isEmpty()) {
            giveItems(target, armour);
            sender.sendMessage(message("messages.give-armour",
                    "%amount%", String.valueOf(armour.size()),
                    "%material%", plugin.starFactory().displayName(requested),
                    "%tier%", String.valueOf(tier),
                    "%player%", target.getName()));
        }
        return true;
    }

    /** @return whether a give kind token asks for an Attunement Template rather than a star */
    private static boolean isTemplateKind(String lowered) {
        return lowered.equals("template") || lowered.equals("attunement-template")
                || isAdvancedTemplateKind(lowered);
    }

    /** @return whether an Attunement Template token asks for the advanced (4 use) template */
    private static boolean isAdvancedTemplateKind(String lowered) {
        return lowered.equals("advanced-template") || lowered.equals("advanced")
                || lowered.equals("template-advanced");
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

    /** @return 1-4 for a tier token, {@code null} for anything else. */
    private static Integer parseTier(String token) {
        if (token == null || token.length() != 1) {
            return null;
        }
        char c = token.charAt(0);
        if (c < '1' || c > '4') {
            return null;
        }
        return c - '0';
    }

    /**
     * Builds the four-piece iron armour set carrying a trim of the given material at the given
     * attunement tier.
     *
     * @return the pieces, or empty when this server's trim registries do not know the material
     *         or the pattern (a future renames a trim id, for example)
     */
    private static Optional<List<ItemStack>> trimmedArmour(String materialKey, int tier) {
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
            pieces.add(TrimScanner.withTier(piece, tier));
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

    // ------------------------------------------------------------- help book

    private boolean giveHelpBook(CommandSender sender, String[] args) {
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
            sender.sendMessage(message("messages.help-book-usage"));
            return true;
        }
        HelpBook.give(target);
        sender.sendMessage(message("messages.help-book", "%player%", target.getName()));
        return true;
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

        for (Map.Entry<NamespacedKey, Integer> entry : counts.entrySet()) {
            int tier = TrimScanner.armourTier(target, entry.getKey());
            sender.sendMessage(message("messages.line",
                    "%material%", plugin.starFactory().displayName(entry.getKey().getKey()),
                    "%pieces%", String.valueOf(entry.getValue()),
                    "%tier%", String.valueOf(tier),
                    "%tier_name%", AbilityStarFactory.tierName(tier)));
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
            return filter(List.of("info", "reload", "give", "cooldown", "help-book"), args[0]);
        }
        if (args.length == 2) {
            if (args[0].equalsIgnoreCase("give")) {
                List<String> options = new ArrayList<>();
                options.add("formless");
                options.add("template");
                options.add("advanced-template");
                plugin.abilityManager().all().stream()
                        .map(Ability::materialKey)
                        .sorted()
                        .forEach(options::add);
                return filter(options, args[1]);
            }
            if (args[0].equalsIgnoreCase("info") || args[0].equalsIgnoreCase("cooldown")
                    || args[0].equalsIgnoreCase("help-book") || args[0].equalsIgnoreCase("book")) {
                return filter(onlineNames(), args[1]);
            }
            return Collections.emptyList();
        }
        if (args.length >= 3 && args[0].equalsIgnoreCase("give")) {
            String kind = args[1].toLowerCase(Locale.ROOT);
            if (isTemplateKind(kind)) {
                // Templates only take a target player: no armour flag, no tier.
                return args.length == 3 ? filter(onlineNames(), args[2]) : Collections.emptyList();
            }
            if (args.length <= 5) {
                List<String> options = new ArrayList<>(onlineNames());
                options.add("true");
                options.add("false");
                options.addAll(List.of("1", "2", "3", "4"));
                return filter(options, args[args.length - 1]);
            }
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
