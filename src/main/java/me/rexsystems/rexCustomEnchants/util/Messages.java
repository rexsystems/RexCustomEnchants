package me.rexsystems.rexCustomEnchants.util;

import me.rexsystems.rexCustomEnchants.config.Settings;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Sends configured messages. Placeholder values are inserted as MiniMessage,
 * so anything typed by a player must go through {@link #plain(String)} first.
 */
public final class Messages {

    private Messages() {
    }

    public static Map<String, String> of(String... pairs) {
        Map<String, String> map = new HashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            map.put(pairs[i], pairs[i + 1] == null ? "" : pairs[i + 1]);
        }
        return map;
    }

    /** Escapes text from players so it can't add colors or click events. */
    public static String plain(String text) {
        return TextParser.escapeValue(text);
    }

    public static String fill(String text, Map<String, String> placeholders) {
        String out = text == null ? "" : text;
        if (placeholders != null) {
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                out = out.replace("{" + entry.getKey() + "}", entry.getValue());
            }
        }
        return out;
    }

    public static Component component(String text, Map<String, String> placeholders) {
        return TextParser.parse(fill(text, placeholders));
    }

    public static void send(CommandSender sender, Settings settings, String key, Map<String, String> placeholders) {
        if (sender == null) {
            return;
        }
        String message = settings.message(key);
        if (message.isBlank()) {
            return;
        }
        sender.sendMessage(component(message, placeholders));
    }

    public static void send(CommandSender sender, Settings settings, String key) {
        send(sender, settings, key, null);
    }

    public static void sendList(CommandSender sender, Settings settings, String key) {
        List<String> lines = settings.messageList(key);
        for (String line : lines) {
            sender.sendMessage(TextParser.parse(line));
        }
    }

    public static void actionBar(Player player, String text, Map<String, String> placeholders) {
        if (player != null && text != null && !text.isBlank()) {
            player.sendActionBar(component(text, placeholders));
        }
    }
}
