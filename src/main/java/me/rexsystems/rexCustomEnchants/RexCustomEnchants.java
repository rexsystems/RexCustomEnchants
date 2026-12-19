package me.rexsystems.rexCustomEnchants;

import me.rexsystems.rexCustomEnchants.api.RexCustomEnchantsAPI;
import me.rexsystems.rexCustomEnchants.apply.ApplyListener;
import me.rexsystems.rexCustomEnchants.apply.ApplyService;
import me.rexsystems.rexCustomEnchants.command.MainCommand;
import me.rexsystems.rexCustomEnchants.config.ConfigAutoUpdater;
import me.rexsystems.rexCustomEnchants.config.Settings;
import me.rexsystems.rexCustomEnchants.effect.EffectRegistry;
import me.rexsystems.rexCustomEnchants.effect.TriggerEngine;
import me.rexsystems.rexCustomEnchants.hook.PlaceholderHook;
import me.rexsystems.rexCustomEnchants.hook.VaultHook;
import me.rexsystems.rexCustomEnchants.hook.Wallet;
import me.rexsystems.rexCustomEnchants.item.ItemService;
import me.rexsystems.rexCustomEnchants.item.Keys;
import me.rexsystems.rexCustomEnchants.item.SpecialItems;
import me.rexsystems.rexCustomEnchants.listener.CombatListener;
import me.rexsystems.rexCustomEnchants.listener.DeathListener;
import me.rexsystems.rexCustomEnchants.listener.MiningListener;
import me.rexsystems.rexCustomEnchants.listener.MiscListener;
import me.rexsystems.rexCustomEnchants.listener.PassiveService;
import me.rexsystems.rexCustomEnchants.listener.VanillaListener;
import me.rexsystems.rexCustomEnchants.menu.MenuListener;
import me.rexsystems.rexCustomEnchants.registry.EnchantRegistry;
import me.rexsystems.rexCustomEnchants.util.SchedulerUtils;
import org.bstats.bukkit.Metrics;
import org.bstats.charts.SimplePie;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.List;

public final class RexCustomEnchants extends JavaPlugin {

    /** bStats plugin id. 0 turns metrics off until an id is registered on bstats.org. */
    private static final int BSTATS_PLUGIN_ID = 36151;

    private static final List<String> DEFAULT_ENCHANT_FILES = List.of(
            "enchants/weapons.yml", "enchants/armor.yml", "enchants/tools.yml", "enchants/ranged.yml");

    private volatile Settings settings;
    private volatile EnchantRegistry registry;
    private Keys keys;
    private EffectRegistry effects;
    private TriggerEngine engine;
    private ItemService items;
    private SpecialItems specialItems;
    private ApplyService apply;
    private Wallet wallet;
    private VaultHook vault;
    private MiningListener mining;
    private CombatListener combat;
    private PassiveService passive;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        new ConfigAutoUpdater(this).update();
        reloadConfig();
        saveDefaultEnchants();

        keys = new Keys(this);
        effects = new EffectRegistry(getLogger());
        engine = new TriggerEngine(this);
        items = new ItemService(this);
        specialItems = new SpecialItems(this);
        apply = new ApplyService(this);
        wallet = new Wallet(this);
        loadData();

        PluginManager pm = getServer().getPluginManager();
        if (pm.getPlugin("Vault") != null) {
            vault = new VaultHook();
        }

        mining = new MiningListener(this);
        mining.loadSmelting();
        combat = new CombatListener(this);
        passive = new PassiveService(this);
        pm.registerEvents(combat, this);
        pm.registerEvents(new DeathListener(this, combat), this);
        pm.registerEvents(mining, this);
        pm.registerEvents(new MiscListener(this, mining), this);
        pm.registerEvents(passive, this);
        pm.registerEvents(new VanillaListener(this), this);
        pm.registerEvents(new ApplyListener(this), this);
        pm.registerEvents(new MenuListener(), this);

        MainCommand command = new MainCommand(this);
        for (String name : List.of("rexcustomenchants", "enchanter", "tinkerer", "alchemist", "enchants")) {
            PluginCommand pluginCommand = getCommand(name);
            if (pluginCommand != null) {
                pluginCommand.setExecutor(command);
                pluginCommand.setTabCompleter(command);
            }
        }

        if (pm.getPlugin("PlaceholderAPI") != null) {
            try {
                new PlaceholderHook(this).register();
            } catch (Throwable error) {
                getLogger().warning("PlaceholderAPI hook failed: " + error.getMessage());
            }
        }

        passive.startAll();
        SchedulerUtils.runSyncTimer(this, () -> {
            combat.cleanup();
            mining.cleanup();
        }, 1200L, 1200L);

        RexCustomEnchantsAPI.init(this);
        startMetrics();
        getLogger().info("Loaded " + registry.all().size() + " custom enchants in " + registry.rarities().size()
                + " rarities" + (SchedulerUtils.isFolia() ? " (Folia)." : "."));
    }

    @Override
    public void onDisable() {
        MenuListener.closeAll();
        if (passive != null) {
            passive.stopAll();
        }
        RexCustomEnchantsAPI.init(null);
    }

    /** Reloads config.yml and the enchant files. Items keep their enchants: they are stored on the items. */
    public void reload() {
        reloadConfig();
        new ConfigAutoUpdater(this).update();
        reloadConfig();
        loadData();
        effects.clearWarnings();
        engine.clear();
    }

    private void loadData() {
        settings = new Settings(getConfig());
        registry = EnchantRegistry.load(getConfig(), new File(getDataFolder(), "enchants"), effects::has, getLogger());
    }

    /** Writes the default enchant files on first start only, so deleted files stay deleted. */
    private void saveDefaultEnchants() {
        File folder = new File(getDataFolder(), "enchants");
        if (folder.isDirectory()) {
            return;
        }
        for (String file : DEFAULT_ENCHANT_FILES) {
            saveResource(file, false);
        }
    }

    private void startMetrics() {
        if (BSTATS_PLUGIN_ID <= 0) {
            return;
        }
        try {
            Metrics metrics = new Metrics(this, BSTATS_PLUGIN_ID);
            metrics.addCustomChart(new SimplePie("enchant_count", () -> {
                int count = registry.all().size();
                if (count < 25) return "<25";
                if (count < 75) return "25-74";
                if (count < 150) return "75-149";
                return "150+";
            }));
            metrics.addCustomChart(new SimplePie("currency", () -> settings.currency.name()));
            metrics.addCustomChart(new SimplePie("folia", () -> String.valueOf(SchedulerUtils.isFolia())));
        } catch (Throwable error) {
            getLogger().fine("bStats not started: " + error.getMessage());
        }
    }

    // ------------------------------------------------------------------ getters

    public Settings settings() {
        return settings;
    }

    public EnchantRegistry registry() {
        return registry;
    }

    public Keys keys() {
        return keys;
    }

    public EffectRegistry effects() {
        return effects;
    }

    public TriggerEngine engine() {
        return engine;
    }

    public ItemService items() {
        return items;
    }

    public SpecialItems specialItems() {
        return specialItems;
    }

    public ApplyService apply() {
        return apply;
    }

    public Wallet wallet() {
        return wallet;
    }

    public VaultHook vault() {
        return vault;
    }

    public MiningListener mining() {
        return mining;
    }
}
