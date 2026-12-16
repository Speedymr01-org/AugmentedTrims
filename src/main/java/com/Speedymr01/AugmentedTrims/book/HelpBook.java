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
 *
 * <p>Only dark colours are used: the book page is drawn on the tan scroll background, so
 * white and light greys are hard to read there. Body text is black, headings dark red, recipe
 * and key lines dark blue and highlights dark green.
 */
public final class HelpBook {

    public static final String TITLE = "Augmented Trims";
    public static final String AUTHOR = "AugmentedTrims";

    /** One page per entry, in order, using '&' colour codes and one element per book line. */
    private static final List<Component> PAGES = List.of(
            page(
                    "&4&lAugmented Trims",
                    "&0Armour and stars are",
                    "&0attuned to a trim",
                    "&0material.",
                    "&0Tiers:",
                    "&11 &0Part Attuned",
                    "&12 &0Half Attuned",
                    "&13 &0Mostly Attuned",
                    "&14 &0Fully Attuned",
                    "&0Right-click an",
                    "&0attuned star to cast",
                    "&0its ability!"),
            page(
                    "&4&lFormless Stars",
                    "&0Found in desert",
                    "&0temple chests.",
                    "&1Attune at a",
                    "&1smithing table:",
                    "&1Netherite upgrade",
                    "&1template",
                    "&1+ formless star",
                    "&1+ material item",
                    "&0Gives tier 1 star.",
                    "&0Plain nether stars",
                    "&0do not work."),
            page(
                    "&4&lUpgrading Stars",
                    "&0Same recipe, but use",
                    "&0an attuned star and",
                    "&0the SAME material",
                    "&0item.",
                    "&0Tier goes up by 1,",
                    "&0up to tier 4.",
                    "&2Template returned,",
                    "&2not used up!",
                    "&0Other material:",
                    "&0resets to tier 1."),
            page(
                    "&4&lTrimmed Armour",
                    "&0Trimming makes it",
                    "&0Part Attuned (1).",
                    "&0Re-trim resets it.",
                    "&1Upgrade at a",
                    "&1smithing table:",
                    "&1Attunement Template",
                    "&1+ trimmed armour",
                    "&1+ its trim material",
                    "&0Tier +1, max 4.",
                    "&0Template uses: 2,",
                    "&0or 4 if advanced."),
            page(
                    "&4&lCasting",
                    "&0Hold a star and",
                    "&0right-click to cast.",
                    "&0Needs matching trim",
                    "&0armour worn.",
                    "&1Cast tier = lower of",
                    "&1star tier and",
                    "&1armour tier.",
                    "&0Armour tier = lowest",
                    "&0piece tier, capped",
                    "&0by pieces worn.",
                    "&0Tier 4 needs all 4."),
            page(
                    "&4&lMaterial Items",
                    "&0Copper ingot",
                    "&0Iron ingot",
                    "&0Gold ingot",
                    "&0Diamond",
                    "&0Emerald",
                    "&0Lapis lazuli",
                    "&0Netherite ingot",
                    "&0Amethyst shard",
                    "&0Quartz",
                    "&0Redstone",
                    "&0Resin clump"),
            page(
                    "&4&lLapis Field",
                    "&0Wearing all 4 lapis",
                    "&0trimmed pieces opens",
                    "&0a 6 block field.",
                    "&0Inside it, other",
                    "&0players cannot cast",
                    "&0non-lapis stars.",
                    "&0Lapis stars still",
                    "&0work inside it.",
                    "&0Your own field never",
                    "&0affects you."),
            page(
                    "&4&lAbilities 1/4",
                    "&1Iron &0Arrow Torrent",
                    "&0Arrows stream along",
                    "&0your crosshair.",
                    "&1Diamond &0Facet Guard",
                    "&0Hits on you are",
                    "&0capped for 5-6s.",
                    "&1Gold &0Gilded Step",
                    "&0Dash along your aim,",
                    "&0stops at walls and",
                    "&0needs a floor.",
                    "&0Then Speed V!"),
            page(
                    "&4&lAbilities 2/4",
                    "&1Amethyst &0Resonance",
                    "&0Nearby players glow",
                    "&0through walls.",
                    "&1Emerald &0Verdant Pact",
                    "&0Heals you and nearby",
                    "&0players.",
                    "&1Lapis &0Rune Anchor",
                    "&0Stamp a rune, cast",
                    "&0again to teleport",
                    "&0back to it."),
            page(
                    "&4&lAbilities 3/4",
                    "&1Quartz &0Refract",
                    "&0Deflects incoming",
                    "&0projectiles back.",
                    "&1Copper &0Thunderstrike",
                    "&0Lightning and heavy",
                    "&0damage at your aim.",
                    "&1Resin &0Cobweb Shot",
                    "&0Throws a cobweb that",
                    "&0lands as a block."),
            page(
                    "&4&lAbilities 4/4",
                    "&1Netherite &0Dread Aura",
                    "&0Toggle: players near",
                    "&0you get blindness",
                    "&0and nausea.",
                    "&1Redstone &0EMP",
                    "&0Pulses redstone:",
                    "&0flips levers, doors,",
                    "&0pistons and lamps.",
                    "&0Never places blocks."),
            page(
                    "&4&lTips",
                    "&1/trims info",
                    "&0Shows your worn trim",
                    "&0tiers and if you are",
                    "&0in a lapis field.",
                    "&0Higher tiers are",
                    "&0stronger. A full set",
                    "&0of 4 is needed for",
                    "&0tier 4.",
                    "&2Have fun!"));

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
