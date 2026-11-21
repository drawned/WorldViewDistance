package me.drawn.config;

import me.drawn.WorldViewDistance;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

public final class MessagesManager {

    private final WorldViewDistance plugin;
    private final Map<String, String> messages = new HashMap<>();

    public MessagesManager(WorldViewDistance plugin) {
        this.plugin = plugin;
    }

    public void load() {
        messages.clear();

        File file = new File(plugin.getDataFolder(), "messages.yml");
        if (!file.exists()) {
            plugin.saveResource("messages.yml", false);
        }

        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        for (String key : config.getKeys(true)) {
            if (!config.isString(key)) {
                continue;
            }
            messages.put(key, config.getString(key, ""));
        }
    }

    public String message(String key) {
        String template = messages.getOrDefault(key, key);
        String prefix = messages.getOrDefault("prefix", "");
        return prefix + template;
    }

    public String rawMessage(String key) {
        return messages.getOrDefault(key, key);
    }
}