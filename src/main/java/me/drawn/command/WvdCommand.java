package me.drawn.command;

import me.drawn.config.ConfigManager;
import me.drawn.config.WorldDistanceSettings;
import me.drawn.manager.DistanceManager;
import me.drawn.util.Messages;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

public final class WvdCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS = List.of(
            "help", "reload", "info", "list", "set", "unset", "reset"
    );
    private static final List<String> TYPES = List.of("view", "simulation", "both");
    private static final List<String> MODES = List.of("temp", "perm");

    private final ConfigManager config;
    private final DistanceManager distanceManager;
    private final Messages messages;
    private final Runnable reloadAction;

    public WvdCommand(ConfigManager config, DistanceManager distanceManager, Messages messages, Runnable reloadAction) {
        this.config = config;
        this.distanceManager = distanceManager;
        this.messages = messages;
        this.reloadAction = reloadAction;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("worldviewdistance.admin")) {
            messages.send(sender, "no-permission");
            return true;
        }

        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        return switch (args[0].toLowerCase(Locale.ROOT)) {
            case "help", "?" -> {
                sendHelp(sender);
                yield true;
            }
            case "reload" -> handleReload(sender);
            case "info" -> handleInfo(sender, args);
            case "list" -> handleList(sender);
            case "set" -> handleSet(sender, args);
            case "unset" -> handleUnset(sender, args);
            case "reset" -> handleReset(sender, args);
            default -> {
                messages.send(sender, "unknown-subcommand");
                sendHelp(sender);
                yield true;
            }
        };
    }

    private boolean handleReload(CommandSender sender) {
        reloadAction.run();
        distanceManager.applyToAllOnlinePlayers();

        messages.send(sender, "reload-success", Map.of(
                "worlds", String.valueOf(config.getConfiguredWorlds().size()),
                "players", String.valueOf(Bukkit.getOnlinePlayers().size())
        ));
        return true;
    }

    private boolean handleInfo(CommandSender sender, String[] args) {
        if (args.length < 2) {
            if (sender instanceof org.bukkit.entity.Player player) {
                showWorldInfo(sender, player.getWorld());
                return true;
            }
            messages.send(sender, "player-only");
            return true;
        }

        World world = Bukkit.getWorld(args[1]);
        if (world == null) {
            messages.send(sender, "unknown-world", Map.of("world", args[1]));
            return true;
        }

        showWorldInfo(sender, world);
        return true;
    }

    private void showWorldInfo(CommandSender sender, World world) {
        String worldName = world.getName();
        WorldDistanceSettings effective = config.getEffectiveSettings(worldName);
        WorldDistanceSettings persisted = config.getPersistedSettings(worldName);
        WorldDistanceSettings temp = config.getTemporaryOverride(worldName);

        messages.sendRaw(sender, "info-header", Map.of("world", worldName));

        if (effective.viewDistance() != null) {
            messages.sendRaw(sender, "info-view", Map.of("value", String.valueOf(effective.viewDistance())));
        } else {
            messages.sendRaw(sender, "info-view-default");
        }

        if (effective.simulationDistance() != null) {
            messages.sendRaw(sender, "info-simulation", Map.of("value", String.valueOf(effective.simulationDistance())));
        } else {
            messages.sendRaw(sender, "info-simulation-default");
        }

        String tempKey = temp != null && !temp.isEmpty() ? "info-temp-active" : "info-temp-none";
        messages.sendRaw(sender, "info-temp", Map.of("status", messages.stripColors(messages.rawMessage(tempKey))));

        messages.sendRaw(sender, "info-persisted", Map.of(
                "view", messages.formatOptionalValue(persisted.viewDistance()),
                "sim", messages.formatOptionalValue(persisted.simulationDistance())
        ));
        messages.sendRaw(sender, "info-server", Map.of(
                "view", String.valueOf(world.getViewDistance()),
                "sim", String.valueOf(world.getSimulationDistance())
        ));
    }

    private boolean handleList(CommandSender sender) {
        Map<String, WorldDistanceSettings> worlds = config.getWorldSettingsView();

        messages.sendRaw(sender, "list-header", Map.of("count", String.valueOf(worlds.size())));

        if (worlds.isEmpty()) {
            messages.sendRaw(sender, "list-empty");
            WorldDistanceSettings defaults = config.getDefaults();
            if (!defaults.isEmpty()) {
                messages.sendRaw(sender, "list-entry-default", Map.of(
                        "world", "defaults",
                        "view", formatValue(defaults.viewDistance()),
                        "sim", formatValue(defaults.simulationDistance())
                ));
            }
            return true;
        }

        worlds.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> messages.sendRaw(sender, "list-entry", Map.of(
                        "world", entry.getKey(),
                        "view", formatValue(entry.getValue().viewDistance()),
                        "sim", formatValue(entry.getValue().simulationDistance())
                )));

        return true;
    }

    private String formatValue(Integer value) {
        return value != null ? String.valueOf(value) : messages.rawMessage("value-none");
    }

    private boolean handleSet(CommandSender sender, String[] args) {
        // set <world> <type> <value...> [mode]
        if (args.length < 4) {
            sendHelp(sender);
            return true;
        }

        World world = Bukkit.getWorld(args[1]);
        if (world == null) {
            messages.send(sender, "unknown-world", Map.of("world", args[1]));
            return true;
        }

        String type = args[2].toLowerCase(Locale.ROOT);
        String mode = parseMode(args, 3, type);
        if (mode == null) {
            messages.send(sender, "invalid-mode");
            return true;
        }

        String worldName = world.getName();
        boolean permanent = "perm".equals(mode);

        return switch (type) {
            case "view" -> setSingle(sender, world, worldName, true, false, args[3], permanent);
            case "simulation", "sim" -> setSingle(sender, world, worldName, false, true, args[3], permanent);
            case "both" -> {
                if (args.length < 5) {
                    sendHelp(sender);
                    yield true;
                }
                yield setBoth(sender, world, worldName, args[3], args[4], permanent);
            }
            default -> {
                messages.send(sender, "invalid-type");
                yield true;
            }
        };
    }

    private boolean setSingle(CommandSender sender, World world, String worldName,
                                boolean view, boolean simulation, String valueArg, boolean permanent) {
        Integer value = parseDistance(valueArg, sender);
        if (value == null) {
            return true;
        }

        WorldDistanceSettings patch = view
                ? new WorldDistanceSettings(value, null)
                : new WorldDistanceSettings(null, value);

        applyUpdate(world, worldName, patch, permanent);

        String typeLabel = view ? "view-distance" : "simulation-distance";
        messages.send(sender, "set-success", Map.of(
                "type", typeLabel,
                "world", worldName,
                "value", String.valueOf(value),
                "mode", messages.modeLabel(permanent)
        ));
        return true;
    }

    private boolean setBoth(CommandSender sender, World world, String worldName,
                            String viewArg, String simArg, boolean permanent) {
        Integer view = parseDistance(viewArg, sender);
        if (view == null) {
            return true;
        }

        Integer sim = parseDistance(simArg, sender);
        if (sim == null) {
            return true;
        }

        WorldDistanceSettings patch = new WorldDistanceSettings(view, sim);
        applyUpdate(world, worldName, patch, permanent);

        messages.send(sender, "set-both-success", Map.of(
                "world", worldName,
                "view", String.valueOf(view),
                "sim", String.valueOf(sim),
                "mode", messages.modeLabel(permanent)
        ));
        return true;
    }

    private void applyUpdate(World world, String worldName, WorldDistanceSettings patch, boolean permanent) {
        if (permanent) {
            config.setPermanentSettings(worldName, patch);
        } else {
            config.setTemporaryOverride(worldName, patch);
        }
        distanceManager.applyToWorld(world);
    }

    private boolean handleUnset(CommandSender sender, String[] args) {
        // unset <world> [type] [mode]
        if (args.length < 2) {
            sendHelp(sender);
            return true;
        }

        String worldName = args[1];
        if (Bukkit.getWorld(worldName) == null && !config.getConfiguredWorlds().contains(worldName)
                && config.getTemporaryOverride(worldName) == null) {
            messages.send(sender, "unknown-world", Map.of("world", worldName));
            return true;
        }

        String type = "both";
        String modeArg = null;

        if (args.length >= 3) {
            String arg2 = args[2].toLowerCase(Locale.ROOT);
            if (TYPES.contains(arg2) || "sim".equals(arg2)) {
                type = arg2;
                if (args.length >= 4) {
                    modeArg = args[3].toLowerCase(Locale.ROOT);
                }
            } else if (MODES.contains(arg2)) {
                modeArg = arg2;
            }
        }

        boolean clearView = "both".equals(type) || "view".equals(type);
        boolean clearSim = "both".equals(type) || "simulation".equals(type) || "sim".equals(type);

        boolean clearTemp = modeArg == null || "temp".equals(modeArg);
        boolean clearPerm = modeArg == null || "perm".equals(modeArg);

        if (modeArg != null && !MODES.contains(modeArg)) {
            messages.send(sender, "invalid-mode");
            return true;
        }

        if (clearTemp) {
            config.removeTemporaryField(worldName, clearView, clearSim);
        }
        if (clearPerm) {
            config.removePermanentField(worldName, clearView, clearSim);
        }

        World world = Bukkit.getWorld(worldName);
        if (world != null) {
            distanceManager.applyToWorld(world);
        }

        messages.send(sender, "unset-success", Map.of(
                "type", type,
                "world", worldName,
                "mode", messages.modeLabel(clearTemp, clearPerm)
        ));
        return true;
    }

    private boolean handleReset(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sendHelp(sender);
            return true;
        }

        String worldName = args[1];
        World world = Bukkit.getWorld(worldName);
        if (world == null && !config.getConfiguredWorlds().contains(worldName)
                && config.getTemporaryOverride(worldName) == null) {
            messages.send(sender, "unknown-world", Map.of("world", worldName));
            return true;
        }

        boolean clearTemp = true;
        boolean clearPerm = true;

        if (args.length >= 3) {
            String mode = args[2].toLowerCase(Locale.ROOT);
            if (!MODES.contains(mode)) {
                messages.send(sender, "invalid-mode");
                return true;
            }
            clearTemp = "temp".equals(mode);
            clearPerm = "perm".equals(mode);
        }

        config.resetWorld(clearPerm, clearTemp, worldName);

        if (world != null) {
            distanceManager.applyToWorld(world);
        }

        messages.send(sender, "reset-success", Map.of(
                "world", worldName,
                "mode", messages.modeLabel(clearTemp, clearPerm)
        ));
        return true;
    }

    @Nullable
    private Integer parseDistance(String raw, CommandSender sender) {
        try {
            int value = Integer.parseInt(raw);
            if (!ConfigManager.isValidDistance(value)) {
                messages.send(sender, "invalid-distance", Map.of(
                        "value", raw,
                        "min", String.valueOf(ConfigManager.MIN_DISTANCE),
                        "max", String.valueOf(ConfigManager.MAX_DISTANCE)
                ));
                return null;
            }
            return value;
        } catch (NumberFormatException ex) {
            messages.send(sender, "invalid-distance", Map.of(
                    "value", raw,
                    "min", String.valueOf(ConfigManager.MIN_DISTANCE),
                    "max", String.valueOf(ConfigManager.MAX_DISTANCE)
            ));
            return null;
        }
    }

    @Nullable
    private String parseMode(String[] args, int valueStartIndex, String type) {
        int modeIndex = "both".equals(type) ? valueStartIndex + 2 : valueStartIndex + 1;
        if (args.length > modeIndex) {
            String mode = args[modeIndex].toLowerCase(Locale.ROOT);
            if (MODES.contains(mode)) {
                return mode;
            }
            return null;
        }
        return "perm";
    }

    private void sendHelp(CommandSender sender) {
        messages.sendRaw(sender, "help-header");
        messages.sendRaw(sender, "help-reload");
        messages.sendRaw(sender, "help-info");
        messages.sendRaw(sender, "help-list");
        messages.sendRaw(sender, "help-set");
        messages.sendRaw(sender, "help-unset");
        messages.sendRaw(sender, "help-reset");
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("worldviewdistance.admin")) {
            return Collections.emptyList();
        }

        if (args.length == 1) {
            return filter(SUBCOMMANDS, args[0]);
        }

        String sub = args[0].toLowerCase(Locale.ROOT);

        if (args.length == 2) {
            return switch (sub) {
                case "info", "set", "unset", "reset" -> filter(worldNames(), args[1]);
                default -> Collections.emptyList();
            };
        }

        if (args.length == 3) {
            return switch (sub) {
                case "set" -> filter(TYPES, args[2]);
                case "unset" -> filter(concat(TYPES, MODES), args[2]);
                case "reset" -> filter(MODES, args[2]);
                default -> Collections.emptyList();
            };
        }

        if (args.length == 4 && "set".equals(sub)) {
            String type = args[2].toLowerCase(Locale.ROOT);
            if ("both".equals(type)) {
                return filter(distanceSuggestions(), args[3]);
            }
            return filter(concat(distanceSuggestions(), MODES), args[3]);
        }

        if (args.length == 5 && "set".equals(sub) && "both".equalsIgnoreCase(args[2])) {
            return filter(concat(distanceSuggestions(), MODES), args[4]);
        }

        if (args.length == 4 && "unset".equals(sub)) {
            if (TYPES.contains(args[2].toLowerCase(Locale.ROOT))) {
                return filter(MODES, args[3]);
            }
        }

        return Collections.emptyList();
    }

    private List<String> worldNames() {
        return Bukkit.getWorlds().stream()
                .map(World::getName)
                .collect(Collectors.toList());
    }

    private List<String> distanceSuggestions() {
        return List.of("6", "8", "10", "12", "16", "32");
    }

    private List<String> concat(List<String> first, List<String> second) {
        List<String> merged = new ArrayList<>(first);
        merged.addAll(second);
        return merged;
    }

    private List<String> filter(List<String> options, String input) {
        String lower = input.toLowerCase(Locale.ROOT);
        return options.stream()
                .filter(option -> option.toLowerCase(Locale.ROOT).startsWith(lower))
                .collect(Collectors.toList());
    }

}