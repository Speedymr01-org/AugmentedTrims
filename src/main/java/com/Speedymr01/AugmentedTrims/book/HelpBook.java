package com.Speedymr01.AugmentedTrims.book;

import java.util.List;
import java.util.Map;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;

/**
 * Builds the written help book handed to new players on their first join (and by
 * {@code /trims help-book}). Pages are kept narrow and short so nothing is cut off in the
 * book screen.
 */
public final class HelpBook {

    public static final String TITLE = "Augmented Trims";
    public static final String AUTHOR = "AugmentedTrims";

    /** One page per entry, in order, using '&' colour codes and one element per book line. */
    private static final List<Component> PAGES = List.of(
            page(
                    "&6&lAugmented Trims",
                    "&7Armour and stars are",
                    "&7attuned to a trim",
                    "&7material.",
                    "&7Tiers:",
                    "&f1 &7Part Attuned",
                    "&f2 &7Half Attuned",
                    "&f3 &7Mostly Attuned",
                    "&f4 &7Fully Attuned",
                    "&7Right-click an",
                    "&7attuned star to cast",
                    "&7its ability!"),
            page(
                    "&6&lFormless Stars",
                    "&7Found in desert",
                    "&7temple chests.",
                    "&eAttune at a",
                    "&esmithing table:",
                    "&fNetherite upgrade",
                    "&ftemplate",
                    "&f+ formless star",
                    "&f+ material item",
                    "&7Gives tier 1 star.",
                    "&7Plain nether stars",
                    "&7do not work."),
            page(
                    "&6&lUpgrading Stars",
                    "&7Same recipe, but use",
                    "&7an attuned star and",
                    "&7the SAME material",
                    "&7item.",
                    "&7Tier goes up by 1,",
                    "&7up to tier 4.",
                    "&aTemplate returned,",
                    "&anot used up!",
                    "&7Other material:",
                    "&7resets to tier 1."),
            page(
                    "&6&lTrimmed Armour",
                    "&7Trimming makes it",
                    "&7Part Attuned (1).",
                    "&7Re-trim resets it.",
                    "&eUpgrade at a",
                    "&esmithing table:",
                    "&fAttunement Template",
                    "&f+ trimmed armour",
                    "&f+ its trim material",
                    "&7Tier +1, max 4.",
                    "&7Template uses: 2,",
                    "&7or 4 if advanced."),
            page(
                    "&6&lCasting",
                    "&7Hold a star and",
                    "&7right-click to cast.",
                    "&7Needs matching trim",
                    "&7armour worn.",
                    "&eCast tier = lower of",
                    "&estar tier and",
                    "&earmour tier.",
                    "&7Armour tier = lowest",
                    "&7piece tier, capped",
                    "&7by pieces worn.",
                    "&7Tier 4 needs all 4."),
            page(
                    "&6&lMaterial Items",
                    "&fCopper ingot",
                    "&fIron ingot",
                    "&fGold ingot",
                    "&fDiamond",
                    "&fEmerald",
                    "&fLapis lazuli",
                    "&fNetherite ingot",
                    "&fAmethyst shard",
                    "&fQuartz",
                    "&fRedstone",
                    "&fResin clump"),
            page(
                    "&6&lLapis Field",
                    "&7Wearing all 4 lapis",
                    "&7trimmed pieces opens",
                    "&7a 6 block field.",
                    "&7Inside it, other",
                    "&7players cannot cast",
                    "&7non-lapis stars.",
                    "&7Lapis stars still",
                    "&7work inside it.",
                    "&7Your own field never",
                    "&7affects you."),
            page(
                    "&6&lAbilities 1/4",
                    "&bIron &fArrow Torrent",
                    "&7Arrows stream along",
                    "&7your crosshair.",
                    "&bDiamond &fFacet Guard",
                    "&7Hits on you are",
                    "&7capped for 5-6s.",
                    "&bGold &fGilded Step",
                    "&7Dash along your aim.",
                    "&7Stops at walls and",
                    "&7needs a floor."),
            page(
                    "&6&lAbilities 2/4",
                    "&bAmethyst &fResonance",
                    "&7Nearby players glow",
                    "&7through walls.",
                    "&bEmerald &fVerdant Pact",
                    "&7Heals you and nearby",
                    "&7players.",
                    "&bLapis &fRune Anchor",
                    "&7Stamp a rune, cast",
                    "&7again to teleport",
                    "&7back to it."),
            page(
                    "&6&lAbilities 3/4",
                    "&bQuartz &fRefract",
                    "&7Deflects incoming",
                    "&7projectiles back.",
                    "&bCopper &fThunderstrike",
                    "&7Lightning and heavy",
                    "&7damage at your aim.",
                    "&bResin &fCobweb Shot",
                    "&7Throws a cobweb that",
                    "&7lands as a block."),
            page(
                    "&6&lAbilities 4/4",
                    "&bNetherite &fDread Aura",
                    "&7Toggle: players near",
                    "&7you get blindness",
                    "&7and nausea.",
                    "&bRedstone &fEMP",
                    "&7Pulses redstone:",
                    "&7flips levers, doors,",
                    "&7pistons and lamps.",
                    "&7Never places blocks."),
            page(
                    "&6&lTips",
                    "&f/trims info",
                    "&7Shows your worn trim",
                    "&7tiers and if you are",
                    "&7in a lapis field.",
                    "&7Higher tiers are",
                    "&7stronger. A full set",
                    "&7of 4 is needed for",
                    "&7tier 4.",
                    "&6Have fun!"));

    private HelpBook() {
    }

    /** Builds a fresh copy of the help book. */
    public static ItemStack create() {
        ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
        if (book.getItemMeta() instanceof BookMeta meta) {
            meta.setTitle(TITLE);
            meta.setAuthor(AUTHOR);
            meta.addPages(PAGES.toArray(new Component[0]));
            book.setItemMeta(meta);
        }
        return book;
    }

    /** Gives a player the help book, dropping it at their feet if their inventory is full. */
    public static void give(Player player) {
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(create());
        leftover.values().forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
    }

    /** Joins lines with newlines (a newline is how a written book page starts a new line). */
    private static Component page(String... lines) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(String.join("\n", lines));
    }
}
