package fr.pikofr.minigames.util;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

public final class MessageUtil {

    public static final String PREFIX = ChatColor.DARK_AQUA + "[MiniGames] " + ChatColor.RESET;

    private MessageUtil() {
    }

    public static String color(String message) {
        return ChatColor.translateAlternateColorCodes('&', message);
    }

    public static void send(CommandSender sender, String message) {
        sender.sendMessage(PREFIX + color(message));
    }

    public static void error(CommandSender sender, String message) {
        sender.sendMessage(PREFIX + ChatColor.RED + color(message));
    }
}
