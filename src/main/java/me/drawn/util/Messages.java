package me.drawn.util;

import me.drawn.config.MessagesManager;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.Map;

public final class Messages {

    private final MessagesManager messagesManager;

    public Messages(MessagesManager messagesManager) {
        this.messagesManager = messagesManager;
    }

    public void reload() {
        messagesManager.load();
    }

    public String rawMessage(String key) {
        return messagesManager.rawMessage(key);
    }

    public void send(CommandSender sender, String key) {
        sender.sendMessage(colorize(messagesManager.message(key)));
    }

    public void send(CommandSender sender, String key, Map<String, String> placeholders) {
        sender.sendMessage(colorize(apply(messagesManager.message(key), placeholders)));
    }

    public void sendRaw(CommandSender sender, String key) {
        sender.sendMessage(colorize(messagesManager.rawMessage(key)));
    }

    public void sendRaw(CommandSender sender, String key, Map<String, String> placeholders) {
        sender.sendMessage(colorize(apply(messagesManager.rawMessage(key), placeholders)));
    }

    public String format(String key, Map<String, String> placeholders) {
        return colorize(apply(messagesManager.message(key), placeholders));
    }

    public String formatRaw(String key, Map<String, String> placeholders) {
        return colorize(apply(messagesManager.rawMessage(key), placeholders));
    }

    public String modeLabel(boolean permanent) {
        return rawMessage(permanent ? "mode-permanent" : "mode-temporary");
    }

    public String modeLabel(boolean clearTemp, boolean clearPerm) {
        if (clearTemp && clearPerm) {
            return rawMessage("mode-both-layers");
        }
        return rawMessage(clearTemp ? "mode-temporary" : "mode-permanent");
    }

    public String formatOptionalValue(Integer value) {
        return value != null ? "&f" + value : rawMessage("value-default");
    }

    private String apply(String template, Map<String, String> placeholders) {
        String result = template;
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            result = result.replace('%' + entry.getKey() + '%', entry.getValue());
        }
        return result;
    }

    private String colorize(String message) {
        return ChatColor.translateAlternateColorCodes('&', message);
    }

    public String stripColors(String input) {
        return ChatColor.stripColor(colorize(input));
    }
}