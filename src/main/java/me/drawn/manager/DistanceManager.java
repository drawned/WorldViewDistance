package me.drawn.manager;

import me.drawn.config.ConfigManager;
import me.drawn.config.WorldDistanceSettings;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;

public final class DistanceManager {

    private final ConfigManager config;

    public DistanceManager(ConfigManager config) {
        this.config = config;
    }

    public void applyToPlayer(Player player) {
        WorldDistanceSettings settings = config.getEffectiveSettings(player.getWorld().getName());
        applySettings(player, settings);
    }

    public void applyToWorld(World world) {
        WorldDistanceSettings settings = config.getEffectiveSettings(world.getName());
        for (Player player : world.getPlayers()) {
            applySettings(player, settings);
        }
    }

    public void applyToAllOnlinePlayers() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            applyToPlayer(player);
        }
    }

    private void applySettings(Player player, WorldDistanceSettings settings) {
        // -1 clears the per-player override so Paper uses this world's own distance.
        player.setViewDistance(settings.viewDistance() != null ? settings.viewDistance() : -1);
        player.setSimulationDistance(settings.simulationDistance() != null ? settings.simulationDistance() : -1);
    }
}