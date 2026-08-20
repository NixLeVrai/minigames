package fr.pikofr.minigames.commands;

import fr.pikofr.minigames.bedwars.BedwarsArena;
import fr.pikofr.minigames.bedwars.BedwarsManager;
import fr.pikofr.minigames.bedwars.BedwarsTeam;
import fr.pikofr.minigames.util.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class BedwarsCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS = Arrays.asList(
            "create", "delete", "list", "addteam", "setbed", "setspawn",
            "addgenerator", "setlobby", "join", "leave", "start", "shop"
    );
    private static final List<String> ADMIN_SUBCOMMANDS = Arrays.asList(
            "create", "delete", "addteam", "setbed", "setspawn", "addgenerator", "setlobby", "start"
    );
    private static final List<String> GENERATOR_TYPES = Arrays.asList("IRON_INGOT", "GOLD_INGOT", "DIAMOND", "EMERALD");

    private final BedwarsManager manager;

    public BedwarsCommand(BedwarsManager manager) {
        this.manager = manager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            MessageUtil.send(sender, "Utilisation: /bedwars <create|delete|list|addteam|setbed|setspawn|addgenerator|setlobby|join|leave|start|shop>");
            return true;
        }
        String sub = args[0].toLowerCase();

        if (ADMIN_SUBCOMMANDS.contains(sub) && !sender.hasPermission("minigames.bedwars.admin")) {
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
            case "addteam":
                return handleAddTeam(sender, args);
            case "setbed":
                return handleSetBed(sender, args);
            case "setspawn":
                return handleSetSpawn(sender, args);
            case "addgenerator":
                return handleAddGenerator(sender, args);
            case "setlobby":
                return handleSetLobby(sender, args);
            case "join":
                return handleJoin(sender, args);
            case "leave":
                return handleLeave(sender);
            case "start":
                return handleStart(sender, args);
            case "shop":
                return handleShop(sender);
            default:
                MessageUtil.error(sender, "Sous-commande inconnue: " + sub);
                return true;
        }
    }

    private boolean handleCreate(CommandSender sender, String[] args) {
        if (args.length < 2) {
            MessageUtil.error(sender, "Utilisation: /bedwars create <nom>");
            return true;
        }
        if (manager.createArena(args[1])) {
            MessageUtil.send(sender, "Arène '" + args[1] + "' créée. Ajoute des équipes avec /bedwars addteam.");
        } else {
            MessageUtil.error(sender, "Une arène avec ce nom existe déjà.");
        }
        return true;
    }

    private boolean handleDelete(CommandSender sender, String[] args) {
        if (args.length < 2) {
            MessageUtil.error(sender, "Utilisation: /bedwars delete <nom>");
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
            MessageUtil.send(sender, "Aucune arène de bedwars n'a été créée.");
            return true;
        }
        String names = manager.getArenas().keySet().stream().collect(Collectors.joining(", "));
        MessageUtil.send(sender, "Arènes disponibles: " + names);
        return true;
    }

    private boolean handleAddTeam(CommandSender sender, String[] args) {
        if (args.length < 4) {
            MessageUtil.error(sender, "Utilisation: /bedwars addteam <arène> <nomEquipe> <couleur>");
            return true;
        }
        BedwarsArena arena = manager.getArena(args[1]);
        if (arena == null) {
            MessageUtil.error(sender, "Cette arène n'existe pas.");
            return true;
        }
        String error = manager.addTeam(arena, args[2], args[3]);
        if (error == null) {
            MessageUtil.send(sender, "Équipe '" + args[2] + "' ajoutée à '" + arena.getName() + "'.");
        } else {
            MessageUtil.error(sender, error);
        }
        return true;
    }

    private boolean handleSetBed(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.error(sender, "Seul un joueur peut faire cela.");
            return true;
        }
        if (args.length < 3) {
            MessageUtil.error(sender, "Utilisation: /bedwars setbed <arène> <équipe>");
            return true;
        }
        BedwarsTeam team = resolveTeam(sender, args[1], args[2]);
        if (team == null) {
            return true;
        }
        String error = manager.setBed(player, team);
        if (error == null) {
            MessageUtil.send(player, "Lit défini pour l'équipe '" + team.getName() + "'.");
        } else {
            MessageUtil.error(player, error);
        }
        return true;
    }

    private boolean handleSetSpawn(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.error(sender, "Seul un joueur peut faire cela.");
            return true;
        }
        if (args.length < 3) {
            MessageUtil.error(sender, "Utilisation: /bedwars setspawn <arène> <équipe>");
            return true;
        }
        BedwarsTeam team = resolveTeam(sender, args[1], args[2]);
        if (team == null) {
            return true;
        }
        manager.setSpawn(team, player.getLocation());
        MessageUtil.send(player, "Spawn défini pour l'équipe '" + team.getName() + "'.");
        return true;
    }

    private boolean handleAddGenerator(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.error(sender, "Seul un joueur peut faire cela.");
            return true;
        }
        if (args.length < 3) {
            MessageUtil.error(sender, "Utilisation: /bedwars addgenerator <arène> <IRON_INGOT|GOLD_INGOT|DIAMOND|EMERALD>");
            return true;
        }
        BedwarsArena arena = manager.getArena(args[1]);
        if (arena == null) {
            MessageUtil.error(sender, "Cette arène n'existe pas.");
            return true;
        }
        String error = manager.addGenerator(arena, player.getLocation(), args[2]);
        if (error == null) {
            MessageUtil.send(player, "Générateur (" + args[2].toUpperCase() + ") ajouté à '" + arena.getName() + "'.");
        } else {
            MessageUtil.error(player, error);
        }
        return true;
    }

    private boolean handleSetLobby(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.error(sender, "Seul un joueur peut faire cela.");
            return true;
        }
        if (args.length < 2) {
            MessageUtil.error(sender, "Utilisation: /bedwars setlobby <arène>");
            return true;
        }
        BedwarsArena arena = manager.getArena(args[1]);
        if (arena == null) {
            MessageUtil.error(sender, "Cette arène n'existe pas.");
            return true;
        }
        manager.setLobby(arena, player.getLocation());
        MessageUtil.send(player, "Lobby défini pour '" + arena.getName() + "'.");
        return true;
    }

    private boolean handleJoin(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            MessageUtil.error(sender, "Seul un joueur peut faire cela.");
            return true;
        }
        if (args.length < 2) {
            MessageUtil.error(sender, "Utilisation: /bedwars join <arène> [équipe]");
            return true;
        }
        BedwarsArena arena = manager.getArena(args[1]);
        if (arena == null) {
            MessageUtil.error(sender, "Cette arène n'existe pas.");
            return true;
        }
        String teamName = args.length >= 3 ? args[2] : null;
        String error = manager.join(player, arena, teamName);
        if (error != null) {
            MessageUtil.error(player, error);
        }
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
            MessageUtil.error(sender, "Utilisation: /bedwars start <arène>");
            return true;
        }
        BedwarsArena arena = manager.getArena(args[1]);
        if (arena == null) {
            MessageUtil.error(sender, "Cette arène n'existe pas.");
            return true;
        }
        if (manager.forceStart(arena)) {
            MessageUtil.send(sender, "Partie forcée sur '" + arena.getName() + "'.");
        } else {
            MessageUtil.error(sender, "Il faut au moins 2 joueurs répartis sur 2 équipes pour forcer le lancement.");
        }
        return true;
    }

    private boolean handleShop(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            MessageUtil.error(sender, "Seul un joueur peut faire cela.");
            return true;
        }
        manager.openShop(player);
        return true;
    }

    private BedwarsTeam resolveTeam(CommandSender sender, String arenaName, String teamName) {
        BedwarsArena arena = manager.getArena(arenaName);
        if (arena == null) {
            MessageUtil.error(sender, "Cette arène n'existe pas.");
            return null;
        }
        BedwarsTeam team = arena.getTeams().get(teamName.toLowerCase());
        if (team == null) {
            MessageUtil.error(sender, "Cette équipe n'existe pas. Crée-la avec /bedwars addteam.");
            return null;
        }
        return team;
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
        if (args.length == 3 && args[0].equalsIgnoreCase("addgenerator")) {
            String partial = args[2].toUpperCase();
            return GENERATOR_TYPES.stream().filter(s -> s.startsWith(partial)).collect(Collectors.toList());
        }
        if (args.length == 3 && (args[0].equalsIgnoreCase("setbed") || args[0].equalsIgnoreCase("setspawn") || args[0].equalsIgnoreCase("join"))) {
            BedwarsArena arena = manager.getArena(args[1]);
            if (arena != null) {
                String partial = args[2].toLowerCase();
                return arena.getTeams().keySet().stream().filter(s -> s.startsWith(partial)).collect(Collectors.toList());
            }
        }
        return new ArrayList<>();
    }
}
