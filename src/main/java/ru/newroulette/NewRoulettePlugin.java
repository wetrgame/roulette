package ru.newroulette;

import org.bukkit.plugin.java.JavaPlugin;

public class NewRoulettePlugin extends JavaPlugin {

    private RouletteManager manager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.manager = new RouletteManager(this);

        RouletteCommand cmd = new RouletteCommand(this, manager);
        getCommand("roulette").setExecutor(cmd);
        getCommand("roulette").setTabCompleter(cmd);

        getLogger().info("NewRoulette включён.");
    }

    @Override
    public void onDisable() {
        if (manager != null) manager.stopAll();
        getLogger().info("NewRoulette выключен.");
    }
}
