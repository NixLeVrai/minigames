package fr.pikofr.minigames.commands;

import fr.pikofr.minigames.fireball.FireballArena;
import fr.pikofr.minigames.fireball.FireballManager;
import fr.pikofr.minigames.util.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;

public class FireballCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS = Arrays.asList(
            "create", "delete", "list", "setfloor", "addspawn",
            "setlobby", "setminplayers", "join", "leave", "start"
    );
    private static final List<String> ADMIN_SUBCOMMANDS = Arrays.asList(
            "create", "delete", "setfloor", "addspawn", "setlobby", "setminplayers", "start"
    );

    private final FireballManager manager;

    public FireballCommand(FireballManager manager) {
        this.manager = manager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            MessageUtil.send(sender, "Utilisation: /fireball <create|delete|list|setfloor|addspawn|setlobby|setminplayers|join|leave|start>");
            return true;
        }
        String sub = args[0].toLowerCase();

        if (ADMIN_SUBCOMMANDS.contains(sub) && !sender.hasPermission("minigames.fireball.admin")) {
            MessageUtil.error(sender, "Tu n'as pas la permission d'administrer les arènes.");
            return true;
        }

        switch (sub) {
            case "create":
                return handleCreate(sender, args);
            case "delete":
                return handleDelete(sender, args);
            case "list":
                return handleList(sender);
            case "setfloor":
                return withPlayerAndArena(sender, args, (p, a) -> {
                    a.setFloorReference(p.getLocation());
                    manager.markDirty();
                    MessageUtil.send(p, "Niveau de plateforme défini pour '" + a.getName() + "'.");
                });
            case "addspawn":
                return withPlayerAndArena(sender, args, (p, a) -> {
                    a.addSpawnPoint(p.getLocation());
                    manager.markDirty();
                    MessageUtil.send(p, "Spawn #" + a.getSpawnPoints().size() + " ajouté à '" + a.getName() + "'.");
                });
            case "setlobby":
                return withPlayerAndArena(sender, args, (p, a) -> {
                    a.setLobbyLocation(p.getLocation());
                    manager.markDirty();
                    MessageUtil.send(p, "Lobby défini pour '" + a.getName() + "'.");
                });
            case "setminplayers":
                return handleSetMinPlayers(sender, args);
            case "join":
                return handleJoin(sender, args);
            case "leave":
                return handleLeave(sender);
            case "start":
                return handleStart(sender, args);
            default:
                MessageUtil.error(sender, "Sous-commande inconnue: " + sub);
                return true;
        }
    }

    private boolean handleCreate(CommandSender sender, String[] args) {
        if (args.length < 2) {
            MessageUtil.error(sender, "Utilisation: /fireball create <nom>");
            return true;
        }
        if (manager.createArena(args[1])) {
            MessageUtil.send(sender, "Arène '" + args[1] + "' créée. Configure-la avec setfloor/addspawn/setlobby.");
        } else {
            MessageUtil.error(sender, "Une arène avec ce nom existe déjà.");
        }
        return true;
    }

    private boolean handleDelete(CommandSender sender, String[] args) {
        if (args.length < 2) {
            MessageUtil.error(sender, "Utilisation: /fireball delete <nom>");
            return true;
        }
        if (manager.deleteArena(args[1])) {
            MessageUtil.send(sender, "Arène '" + args[1] + "' supprimée.");
        } else {
            MessageUtil.error(sender, "Cette arène n'existe pas.");
        }
        return true;
    }

    private boolean handleList(CommandSender sender) {
        if (manager.getArenas().isEmpty()) {
            MessageUtil.send(sender, "Aucune arène de fireball fight n'a été créée.");
            return true;
        }
        String names = manager.getArenas().keySet().stream().collect(Collectors.joining(", "));
        MessageUtil.send(sender, "Arènes disponibles: " + names);
        return true;
    }

    private boolean handleSetMinPlayers(CommandSender sender, String[] args) {
        if (args.length < 3) {
            MessageUtil.error(sender, "Utilisation: /fireball setminplayers <nom> <nombre>");
            return true;
        }
        FireballArena arena = manager.getArena(args[1]);
        if (arena == null) {
            MessageUtil.error(sender, "Cette arène n'existe pas.");
            return true;
        }
        try {
            int value = Integer.parseInt(args[2]);
            arena.setMinPlayersOverride(Math.max(2, value));
            manager.markDirty();
            MessageUtil.send(sender, "Minimum de joueurs pour '" + arena.getName() + "' fixé à " + arena.getMinPlayersOverride() + ".");
        } catch (NumberFormatException e) {
            MessageUtil.error(sender, "Le nombre de joueurs doit être un entier.");
        }
        return true;
    }

    private boolean handleJoin(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.error(sender, "Seul un joueur peut faire cela.");
            return true;
        }
        if (args.length < 2) {
            MessageUtil.error(sender, "Utilisation: /fireball join <nom>");
            return true;
        }
        FireballArena arena = manager.getArena(args[1]);
        if (arena == null) {
            MessageUtil.error(sender, "Cette arène n'existe pas.");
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

    private boolean handleStart(CommandSender sender, String[] args) {
        if (args.length < 2) {
            MessageUtil.error(sender, "Utilisation: /fireball start <nom>");
            return true;
        }
        FireballArena arena = manager.getArena(args[1]);
        if (arena == null) {
            MessageUtil.error(sender, "Cette arène n'existe pas.");
            return true;
        }
        if (manager.forceStart(arena)) {
            MessageUtil.send(sender, "Partie forcée sur '" + arena.getName() + "'.");
        } else {
            MessageUtil.error(sender, "Il faut au moins 2 joueurs inscrits pour forcer le lancement.");
        }
        return true;
    }

    private boolean withPlayerAndArena(CommandSender sender, String[] args, BiConsumer<Player, FireballArena> action) {
        if (!(sender instanceof Player player)) {
            MessageUtil.error(sender, "Seul un joueur peut faire cela.");
            return true;
        }
        if (args.length < 2) {
            MessageUtil.error(sender, "Utilisation: /fireball " + args[0] + " <nom>");
            return true;
        }
        FireballArena arena = manager.getArena(args[1]);
        if (arena == null) {
            MessageUtil.error(sender, "Cette arène n'existe pas.");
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
