package me.drawn.config;

import me.drawn.WorldViewDistance;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class ConfigManager {

    public static final int MIN_DISTANCE = 3;
    public static final int MAX_DISTANCE = 32;

    private final WorldViewDistance plugin;
    private WorldDistanceSettings defaults = WorldDistanceSettings.EMPTY;
    private final Map<String, WorldDistanceSettings> worldSettings = new HashMap<>();
    private final Map<String, WorldDistanceSettings> temporaryOverrides = new ConcurrentHashMap<>();

    public ConfigManager(WorldViewDistance plugin) {
        this.plugin = plugin;
    }

    public void load() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();

        worldSettings.clear();
        defaults = WorldDistanceSettings.EMPTY;

        FileConfiguration config = plugin.getConfig();

        defaults = readSettings(config.getConfigurationSection("defaults"));
        if (defaults == null) {
            defaults = WorldDistanceSettings.EMPTY;
        }

        ConfigurationSection worldsSection = config.getConfigurationSection("worlds");
        if (worldsSection != null) {
            for (String worldName : worldsSection.getKeys(false)) {
                WorldDistanceSettings settings = readSettings(worldsSection.getConfigurationSection(worldName));
                if (settings != null && !settings.isEmpty()) {
                    worldSettings.put(worldName, settings);
                }
            }
        }

    }

    public void clearTemporaryOverrides() {
        temporaryOverrides.clear();
    }

    public WorldDistanceSettings getPersistedSettings(String worldName) {
        WorldDistanceSettings world = worldSettings.get(worldName);
        if (world == null) {
            return defaults;
        }
        return defaults.mergeOverlay(world);
    }

    public WorldDistanceSettings getEffectiveSettings(String worldName) {
        WorldDistanceSettings persisted = getPersistedSettings(worldName);
        WorldDistanceSettings temp = temporaryOverrides.get(worldName);
        return persisted.mergeOverlay(temp);
    }

    public @Nullable WorldDistanceSettings getTemporaryOverride(String worldName) {
        return temporaryOverrides.get(worldName);
    }

    public WorldDistanceSettings getDefaults() {
        return defaults;
    }

    public void setTemporaryOverride(String worldName, WorldDistanceSettings settings) {
        if (settings == null || settings.isEmpty()) {
            temporaryOverrides.remove(worldName);
            return;
        }
        WorldDistanceSettings existing = temporaryOverrides.get(worldName);
        if (existing != null) {
            settings = existing.mergeOverlay(settings);
        }
        temporaryOverrides.put(worldName, settings);
    }

    public void clearTemporaryOverride(String worldName) {
        temporaryOverrides.remove(worldName);
    }

    public void setPermanentSettings(String worldName, WorldDistanceSettings settings) {
        if (settings == null || settings.isEmpty()) {
            worldSettings.remove(worldName);
            removeWorldFromConfig(worldName);
            return;
        }

        WorldDistanceSettings existing = worldSettings.get(worldName);
        WorldDistanceSettings merged = existing != null ? existing.mergeOverlay(settings) : settings;
        worldSettings.put(worldName, merged);
        writeWorldToConfig(worldName, merged);
    }

    public void removePermanentField(String worldName, boolean view, boolean simulation) {
        WorldDistanceSettings existing = worldSettings.get(worldName);
        if (existing == null) {
            existing = WorldDistanceSettings.EMPTY;
        }

        WorldDistanceSettings updated = existing;
        if (view) {
            updated = updated.withoutView();
        }
        if (simulation) {
            updated = updated.withoutSimulation();
        }

        if (updated.isEmpty()) {
            worldSettings.remove(worldName);
            removeWorldFromConfig(worldName);
        } else {
            worldSettings.put(worldName, updated);
            writeWorldToConfig(worldName, updated);
        }
    }

    public void removeTemporaryField(String worldName, boolean view, boolean simulation) {
        WorldDistanceSettings existing = temporaryOverrides.get(worldName);
        if (existing == null) {
            return;
        }

        WorldDistanceSettings updated = existing;
        if (view) {
            updated = updated.withoutView();
        }
        if (simulation) {
            updated = updated.withoutSimulation();
        }

        if (updated.isEmpty()) {
            temporaryOverrides.remove(worldName);
        } else {
            temporaryOverrides.put(worldName, updated);
        }
    }

    public void resetWorld(boolean permanent, boolean temporary, String worldName) {
        if (permanent) {
            worldSettings.remove(worldName);
            removeWorldFromConfig(worldName);
        }
        if (temporary) {
            temporaryOverrides.remove(worldName);
        }
    }

    public Set<String> getConfiguredWorlds() {
        return Collections.unmodifiableSet(worldSettings.keySet());
    }

    public Map<String, WorldDistanceSettings> getWorldSettingsView() {
        return Collections.unmodifiableMap(worldSettings);
    }

    public static boolean isValidDistance(int value) {
        return value >= MIN_DISTANCE && value <= MAX_DISTANCE;
    }

    @Nullable
    private WorldDistanceSettings readSettings(@Nullable ConfigurationSection section) {
        if (section == null) {
            return null;
        }

        Integer view = readOptionalInt(section, "view-distance");
        Integer simulation = readOptionalInt(section, "simulation-distance");
        return new WorldDistanceSettings(view, simulation);
    }

    @Nullable
    private Integer readOptionalInt(ConfigurationSection section, String path) {
        if (!section.contains(path)) {
            return null;
        }
        Object raw = section.get(path);
        if (raw == null || "null".equalsIgnoreCase(String.valueOf(raw))) {
            return null;
        }
        return section.getInt(path);
    }

    private void writeWorldToConfig(String worldName, WorldDistanceSettings settings) {
        FileConfiguration config = plugin.getConfig();
        String base = "worlds." + worldName;

        if (settings.viewDistance() != null) {
            config.set(base + ".view-distance", settings.viewDistance());
        } else {
            config.set(base + ".view-distance", null);
        }

        if (settings.simulationDistance() != null) {
            config.set(base + ".simulation-distance", settings.simulationDistance());
        } else {
            config.set(base + ".simulation-distance", null);
        }

        plugin.saveConfig();
    }

    private void removeWorldFromConfig(String worldName) {
        FileConfiguration config = plugin.getConfig();
        config.set("worlds." + worldName, null);
        plugin.saveConfig();
    }
}