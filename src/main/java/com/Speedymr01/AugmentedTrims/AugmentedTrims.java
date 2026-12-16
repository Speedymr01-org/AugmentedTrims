package com.Speedymr01.AugmentedTrims;

import com.Speedymr01.AugmentedTrims.ability.Ability;
import com.Speedymr01.AugmentedTrims.ability.AbilityManager;
import com.Speedymr01.AugmentedTrims.ability.impl.AmethystResonance;
import com.Speedymr01.AugmentedTrims.ability.impl.CopperThunderstrike;
import com.Speedymr01.AugmentedTrims.ability.impl.DiamondFacetGuard;
import com.Speedymr01.AugmentedTrims.ability.impl.EmeraldVerdantPact;
import com.Speedymr01.AugmentedTrims.ability.impl.GoldGildedStep;
import com.Speedymr01.AugmentedTrims.ability.impl.IronArrowTorrent;
import com.Speedymr01.AugmentedTrims.ability.impl.LapisRuneAnchor;
import com.Speedymr01.AugmentedTrims.ability.impl.NetheriteAura;
import com.Speedymr01.AugmentedTrims.ability.impl.QuartzRefract;
import com.Speedymr01.AugmentedTrims.ability.impl.RedstoneEmp;
import com.Speedymr01.AugmentedTrims.ability.impl.ResinCobweb;
import com.Speedymr01.AugmentedTrims.command.TrimsCommand;
import com.Speedymr01.AugmentedTrims.config.ConfigUpdater;
import com.Speedymr01.AugmentedTrims.config.TrimPowerConfig;
import com.Speedymr01.AugmentedTrims.craft.StarRecipes;
import com.Speedymr01.AugmentedTrims.listener.HelpBookListener;
import com.Speedymr01.AugmentedTrims.listener.LootListener;
import com.Speedymr01.AugmentedTrims.listener.StarListener;
import com.Speedymr01.AugmentedTrims.listener.TrimListener;
import com.Speedymr01.AugmentedTrims.power.TrimPowerApplier;
import com.Speedymr01.AugmentedTrims.star.AbilityStarFactory;
import com.Speedymr01.AugmentedTrims.star.StarCooldownService;
import com.Speedymr01.AugmentedTrims.star.StarKeys;
import com.Speedymr01.AugmentedTrims.trim.TrimScanner;

import java.util.Map;

import org.bstats.bukkit.Metrics;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * AugmentedTrims - trimmed armour and Ability Stars are attuned to a material and tier, and
 * attuned stars cast that material's ability. The only remaining trim power is the lapis
 * negation field, configured in {@code trims.yml}.
 *
 * <p>Everything is data driven: {@code config.yml} holds ability tuning and loot odds, and
 * materials are resolved through the registry by key, so drops that add trim materials need no
 * plugin update.
 */
public final class AugmentedTrims extends JavaPlugin {

    /** bStats plugin id for AugmentedTrims (https://bstats.org/what-is-my-plugin-id). */
    private static final int BSTATS_PLUGIN_ID = 36085;

    private TrimPowerConfig trimConfig;
    private TrimPowerApplier applier;
    private AbilityStarFactory starFactory;
    private StarCooldownService cooldowns;
    private AbilityManager abilityManager;
    private StarRecipes recipes;
    private RedstoneEmp redstoneEmp;
    private BukkitTask refreshTask;
    private Metrics metrics;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        // Upgrade the owner's config.yml in place: keep every edited value, add new keys, drop
        // keys that no longer exist. Runs before anything reads the config.
        ConfigUpdater.sync(this, "config.yml", "config.yml");
        reloadConfig();
        syncMetrics();
        StarKeys.init(this);

        this.trimConfig = TrimPowerConfig.load(this);
        this.applier = new TrimPowerApplier(this, trimConfig);
        this.starFactory = new AbilityStarFactory(this, trimConfig);
        this.cooldowns = new StarCooldownService(this);

        QuartzRefract quartz = new QuartzRefract(this);
        DiamondFacetGuard diamondGuard = new DiamondFacetGuard(this);
        this.abilityManager = new AbilityManager();
        abilityManager.register(new IronArrowTorrent(this));
        abilityManager.register(quartz);
        abilityManager.register(new CopperThunderstrike(this));
        abilityManager.register(new ResinCobweb(this));
        abilityManager.register(new NetheriteAura(this));
        abilityManager.register(diamondGuard);
        abilityManager.register(new GoldGildedStep(this));
        abilityManager.register(new AmethystResonance(this));
        abilityManager.register(new EmeraldVerdantPact(this));
        abilityManager.register(new LapisRuneAnchor(this));
        this.redstoneEmp = new RedstoneEmp(this);
        abilityManager.register(redstoneEmp);

        this.recipes = new StarRecipes(this, starFactory, abilityManager);
        recipes.register();

        getServer().getPluginManager().registerEvents(new TrimListener(this, applier), this);
        getServer().getPluginManager().registerEvents(new LootListener(this), this);
        getServer().getPluginManager().registerEvents(new HelpBookListener(this), this);
        getServer().getPluginManager().registerEvents(
                new StarListener(this, starFactory, abilityManager, cooldowns, recipes, quartz, diamondGuard), this);

        PluginCommand command = getCommand("trims");
        if (command != null) {
            TrimsCommand executor = new TrimsCommand(this, applier);
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        } else {
            getLogger().warning("Command 'trims' is missing from plugin.yml - /trims will not work.");
        }

        startRefreshTask();
        getLogger().info("Enabled - " + abilityManager.all().size() + " abilities, refresh every "
                + applier.intervalTicks() + " tick(s).");
    }

    @Override
    public void onDisable() {
        stopRefreshTask();
        if (abilityManager != null) {
            abilityManager.shutdown();
        }
        if (redstoneEmp != null) {
            // A pulse that is still running must not leave a piston without its head behind.
            redstoneEmp.restoreAll();
        }
    }

    /** Reloads config.yml and trims.yml, then restarts the refresh task with the new interval. */
    public void reloadTrimPlugin() {
        reloadConfig();
        syncMetrics();
        trimConfig.reload();
        applier.reloadSettings();
        startRefreshTask();
        getLogger().info("Reloaded config.yml and " + TrimPowerConfig.FILE_NAME);
    }

    /**
     * Starts or stops the optional bStats metrics according to {@code settings.metrics} (default
     * true). Setting it to false opts the server out; nothing is sent while it is false.
     */
    private void syncMetrics() {
        boolean enabled = getConfig().getBoolean("settings.metrics", true);
        if (enabled && metrics == null) {
            this.metrics = new Metrics(this, BSTATS_PLUGIN_ID);
        } else if (!enabled && metrics != null) {
            metrics.shutdown();
            this.metrics = null;
        }
    }

    private void startRefreshTask() {
        stopRefreshTask();
        int interval = Math.max(5, applier.intervalTicks());
        refreshTask = getServer().getScheduler().runTaskTimer(this, this::tick, interval, interval);
    }

    private void stopRefreshTask() {
        if (refreshTask != null) {
            refreshTask.cancel();
            refreshTask = null;
        }
    }

    /** One second of upkeep: the lapis negation notice plus the star cooldown overlays. */
    private void tick() {
        applier.refreshAll();
        for (Player player : Bukkit.getOnlinePlayers()) {
            Map<NamespacedKey, Integer> counts = TrimScanner.countEquipped(player);
            for (Ability ability : abilityManager.all()) {
                String material = ability.materialKey();
                boolean hasArmour = counts.getOrDefault(NamespacedKey.minecraft(material), 0) > 0;
                cooldowns.reconcile(player, material, hasArmour);
            }
        }
    }

    public TrimPowerConfig trimConfig() {
        return trimConfig;
    }

    public TrimPowerApplier applier() {
        return applier;
    }

    public AbilityStarFactory starFactory() {
        return starFactory;
    }

    public StarCooldownService cooldowns() {
        return cooldowns;
    }

    public AbilityManager abilityManager() {
        return abilityManager;
    }

    public StarRecipes recipes() {
        return recipes;
    }

    /** The redstone EMP ability, kept around so {@code /trims empdebug} can inspect it. */
    public RedstoneEmp redstoneEmp() {
        return redstoneEmp;
    }
}
