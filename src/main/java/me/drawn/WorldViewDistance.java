package me.drawn;

import me.drawn.command.WvdCommand;
import me.drawn.config.ConfigManager;
import me.drawn.config.MessagesManager;
import me.drawn.listener.PlayerDistanceListener;
import me.drawn.manager.DistanceManager;
import me.drawn.util.Messages;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public final class WorldViewDistance extends JavaPlugin {

    private ConfigManager configManager;
    private MessagesManager messagesManager;
    private DistanceManager distanceManager;
    private Messages messages;

    @Override
    public void onEnable() {
        configManager = new ConfigManager(this);
        messagesManager = new MessagesManager(this);

        reloadPluginData();

        distanceManager = new DistanceManager(configManager);
        messages = new Messages(messagesManager);

        Bukkit.getPluginManager().registerEvents(new PlayerDistanceListener(distanceManager), this);

        WvdCommand command = new WvdCommand(configManager, distanceManager, messages, this::reloadPluginData);
        var pluginCommand = getCommand("worldviewdistance");
        if (pluginCommand != null) {
            pluginCommand.setExecutor(command);
            pluginCommand.setTabCompleter(command);
        } else {
            getLogger().severe("Command 'worldviewdistance' not found in plugin.yml.");
        }

        distanceManager.applyToAllOnlinePlayers();
        getLogger().info("WorldViewDistance enabled — " + configManager.getConfiguredWorlds().size() + " world(s) configured.");
    }

    @Override
    public void onDisable() {
        getLogger().info("WorldViewDistance disabled.");
    }

    public void reloadPluginData() {
        configManager.load();
        messagesManager.load();
    }

    public ConfigManager getConfigManager() {
        return configManager;
    } // oe

    public DistanceManager getDistanceManager() {
        return distanceManager;
    }
}
