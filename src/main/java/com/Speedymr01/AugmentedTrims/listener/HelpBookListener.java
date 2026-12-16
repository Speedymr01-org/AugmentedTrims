package com.Speedymr01.AugmentedTrims.listener;

import com.Speedymr01.AugmentedTrims.AugmentedTrims;
import com.Speedymr01.AugmentedTrims.book.HelpBook;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.persistence.PersistentDataType;

/**
 * Hands every player the AugmentedTrims help book once, on their first join.
 *
 * <p>Whether a player already received it is remembered in their persistent data (which is
 * saved with the player), so it is given once per player ever. Operators can hand it out again
 * with {@code /trims help-book [player]}.
 */
public final class HelpBookListener implements Listener {

    private final AugmentedTrims plugin;
    private final NamespacedKey givenKey;

    public HelpBookListener(AugmentedTrims plugin) {
        this.plugin = plugin;
        this.givenKey = new NamespacedKey(plugin, "help_book_given");
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (!plugin.getConfig().getBoolean("settings.help-book-on-first-join", true)) {
            return;
        }
        Player player = event.getPlayer();
        if (player.getPersistentDataContainer().has(givenKey, PersistentDataType.BYTE)) {
            return;
        }
        // Next tick, so the player's inventory exists and the rest of join handling is done.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (player.getPersistentDataContainer().has(givenKey, PersistentDataType.BYTE)) {
                return;
            }
            HelpBook.give(player);
            player.getPersistentDataContainer().set(givenKey, PersistentDataType.BYTE, (byte) 1);
        });
    }
}
