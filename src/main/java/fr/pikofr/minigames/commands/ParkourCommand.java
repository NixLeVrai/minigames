package fr.pikofr.minigames.commands;

import fr.pikofr.minigames.parkour.ParkourArena;
import fr.pikofr.minigames.parkour.ParkourManager;
import fr.pikofr.minigames.parkour.ParkourRecord;
import fr.pikofr.minigames.util.MessageUtil;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class ParkourCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS = Arrays.asList(
            "create", "delete", "list", "setstart", "addcheckpoint", "clearcheckpoints",
            "setfinish", "setlobby", "join", "leave", "reset", "top"
    );
    private static final List<String> ADMIN_SUBCOMMANDS = Arrays.asList(
            "create", "delete", "setstart", "addcheckpoint", "clearcheckpoints", "setfinish", "setlobby"
    );

    private final ParkourManager manager;

    public ParkourCommand(ParkourManager manager) {
        this.manager = manager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            MessageUtil.send(sender, "Utilisation: /parkour <create|delete|list|setstart|addcheckpoint|setfinish|setlobby|join|leave|reset|top>");
            return true;
        }
        String sub = args[0].toLowerCase();

        if (ADMIN_SUBCOMMANDS.contains(sub) && !sender.hasPermission("minigames.parkour.admin")) {
            MessageUtil.error(sender, "Tu n'as pas la permission d'administrer les parcours.");
            return true;
        }

        switch (sub) {
            case "create":
                return handleCreate(sender, args);
            case "delete":
                return handleDelete(sender, args);
            case "list":
                return handleList(sender);
            case "setstart":
                return withPlayerAndArena(sender, args, (p, a) -> {
                    a.setStartLocation(p.getLocation());
                    manager.markDirty();
                    MessageUtil.send(p, "Départ défini pour '" + a.getName() + "'.");
                });
            case "addcheckpoint":
                return withPlayerAndArena(sender, args, (p, a) -> {
                    a.addCheckpoint(p.getLocation());
                    manager.markDirty();
                    MessageUtil.send(p, "Checkpoint #" + a.getCheckpoints().size() + " ajouté à '" + a.getName() + "'.");
                });
            case "clearcheckpoints":
                return withPlayerAndArena(sender, args, (p, a) -> {
                    a.clearCheckpoints();
                    manager.markDirty();
                    MessageUtil.send(p, "Checkpoints réinitialisés pour '" + a.getName() + "'.");
                });
            case "setfinish":
                return withPlayerAndArena(sender, args, (p, a) -> {
                    a.setFinishLocation(p.getLocation());
                    manager.markDirty();
                    MessageUtil.send(p, "Arrivée définie pour '" + a.getName() + "'.");
                });
            case "setlobby":
                return withPlayerAndArena(sender, args, (p, a) -> {
                    a.setLobbyLocation(p.getLocation());
                    manager.markDirty();
                    MessageUtil.send(p, "Lobby de sortie défini pour '" + a.getName() + "'.");
                });
            case "join":
                return handleJoin(sender, args);
            case "leave":
                return handleLeave(sender);
            case "reset":
                return handleReset(sender);
            case "top":
                return handleTop(sender, args);
            default:
                MessageUtil.error(sender, "Sous-commande inconnue: " + sub);
                return true;
        }
    }

    private boolean handleCreate(CommandSender sender, String[] args) {
        if (args.length < 2) {
            MessageUtil.error(sender, "Utilisation: /parkour create <nom>");
            return true;
        }
        boolean created = manager.createArena(args[1]);
        if (created) {
            MessageUtil.send(sender, "Parcours '" + args[1] + "' créé. Configure-le avec setstart/addcheckpoint/setfinish.");
        } else {
            MessageUtil.error(sender, "Un parcours avec ce nom existe déjà.");
        }
        return true;
    }

    private boolean handleDelete(CommandSender sender, String[] args) {
        if (args.length < 2) {
            MessageUtil.error(sender, "Utilisation: /parkour delete <nom>");
            return true;
        }
        if (manager.deleteArena(args[1])) {
            MessageUtil.send(sender, "Parcours '" + args[1] + "' supprimé.");
        } else {
            MessageUtil.error(sender, "Ce parcours n'existe pas.");
        }
        return true;
    }

    private boolean handleList(CommandSender sender) {
        if (manager.getArenas().isEmpty()) {
            MessageUtil.send(sender, "Aucun parcours n'a été créé.");
            return true;
        }
        String names = manager.getArenas().keySet().stream().collect(Collectors.joining(", "));
        MessageUtil.send(sender, "Parcours disponibles: " + names);
        return true;
    }

    private boolean handleJoin(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.error(sender, "Seul un joueur peut faire cela.");
            return true;
        }
        if (args.length < 2) {
            MessageUtil.error(sender, "Utilisation: /parkour join <nom>");
            return true;
        }
        ParkourArena arena = manager.getArena(args[1]);
        if (arena == null) {
            MessageUtil.error(sender, "Ce parcours n'existe pas.");
            return true;
        }
        manager.join(player, arena);
        return true;
    }

    private boolean handleLeave(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            MessageUtil.error(sender, "Seul un joueur peut faire cela.");
            return true;
        }
        manager.leave(player, true);
        return true;
    }

    private boolean handleReset(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            MessageUtil.error(sender, "Seul un joueur peut faire cela.");
            return true;
        }
        manager.resetSession(player);
        return true;
    }

    private boolean handleTop(CommandSender sender, String[] args) {
        if (args.length < 2) {
            MessageUtil.error(sender, "Utilisation: /parkour top <nom>");
            return true;
        }
        ParkourArena arena = manager.getArena(args[1]);
        if (arena == null) {
            MessageUtil.error(sender, "Ce parcours n'existe pas.");
            return true;
        }
        List<ParkourRecord> top = manager.getTop(arena.getName(), 10);
        if (top.isEmpty()) {
            MessageUtil.send(sender, "Aucun temps enregistré pour '" + arena.getName() + "'.");
            return true;
        }
        sender.sendMessage(MessageUtil.PREFIX + ChatColor.GOLD + "Meilleurs temps - " + arena.getName());
        int rank = 1;
        for (ParkourRecord record : top) {
            sender.sendMessage(ChatColor.YELLOW + " " + rank + ". " + ChatColor.WHITE + record.getPlayerName()
                    + ChatColor.GRAY + " - " + ChatColor.AQUA + ParkourRecord.format(record.getMillis()));
            rank++;
        }
        return true;
    }

    private boolean withPlayerAndArena(CommandSender sender, String[] args, java.util.function.BiConsumer<Player, ParkourArena> action) {
        if (!(sender instanceof Player player)) {
            MessageUtil.error(sender, "Seul un joueur peut faire cela.");
            return true;
        }
        if (args.length < 2) {
            MessageUtil.error(sender, "Utilisation: /parkour " + args[0] + " <nom>");
            return true;
        }
        ParkourArena arena = manager.getArena(args[1]);
        if (arena == null) {
            MessageUtil.error(sender, "Ce parcours n'existe pas.");
            return true;
        }
        action.accept(player, arena);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String partial = args[0].toLowerCase();
            return SUBCOMMANDS.stream().filter(s -> s.startsWith(partial)).collect(Collectors.toList());
        }
        if (args.length == 2 && !args[0].equalsIgnoreCase("create")) {
            String partial = args[1].toLowerCase();
            return manager.getArenas().keySet().stream().filter(s -> s.startsWith(partial)).collect(Collectors.toList());
        }
        return new ArrayList<>();
    }
}
