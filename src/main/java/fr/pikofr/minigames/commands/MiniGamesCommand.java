package fr.pikofr.minigames.commands;

import fr.pikofr.minigames.MiniGamesPlugin;
import fr.pikofr.minigames.util.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class MiniGamesCommand implements CommandExecutor {

    private final MiniGamesPlugin plugin;

    public MiniGamesCommand(MiniGamesPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String action;
        if (label.equalsIgnoreCase("hub") || label.equalsIgnoreCase("spawn")) {
            action = "hub";
        } else if (args.length > 0) {
            action = args[0].toLowerCase();
        } else {
            action = "help";
        }

        switch (action) {
            case "sethub":
                return handleSetHub(sender);
            case "hub":
                return handleHub(sender);
            default:
                MessageUtil.send(sender, "Utilisation: /minigames <hub|sethub>");
                return true;
        }
    }

    private boolean handleSetHub(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            MessageUtil.error(sender, "Seul un joueur peut faire cela.");
            return true;
        }
        if (!sender.hasPermission("minigames.admin")) {
            MessageUtil.error(sender, "Tu n'as pas la permission de faire cela.");
            return true;
        }
        plugin.setHubLocation(player.getLocation());
        MessageUtil.send(player, "Hub défini à ta position actuelle.");
        return true;
    }

    private boolean handleHub(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            MessageUtil.error(sender, "Seul un joueur peut faire cela.");
            return true;
        }
        if (plugin.getHubLocation() == null) {
            MessageUtil.error(player, "Le hub n'a pas encore été configuré (voir /minigames sethub).");
            return true;
        }
        player.teleport(plugin.getHubLocation());
        MessageUtil.send(player, "Téléportation au hub.");
        return true;
    }
}
