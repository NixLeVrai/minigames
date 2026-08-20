package fr.pikofr.minigames.setup;

import fr.pikofr.minigames.bedwars.BedwarsArena;
import fr.pikofr.minigames.bedwars.BedwarsManager;
import fr.pikofr.minigames.bedwars.BedwarsTeam;
import fr.pikofr.minigames.fireball.FireballArena;
import fr.pikofr.minigames.fireball.FireballManager;
import fr.pikofr.minigames.parkour.ParkourArena;
import fr.pikofr.minigames.parkour.ParkourManager;
import fr.pikofr.minigames.spleef.SpleefArena;
import fr.pikofr.minigames.spleef.SpleefManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Bed;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * Construit d'un coup quatre petites arènes de démonstration (une par mini-jeu),
 * déjà entièrement configurées, pour tester le plugin sans tout paramétrer à la main.
 */
public class QuickSetupService {

    private static final String DEMO_NAME = "demo";
    /** Altitude fixe, bien au-dessus du terrain, pour garantir un vrai vide sous les plateformes. */
    private static final int BUILD_Y = 250;

    private final ParkourManager parkourManager;
    private final SpleefManager spleefManager;
    private final BedwarsManager bedwarsManager;
    private final FireballManager fireballManager;

    public QuickSetupService(ParkourManager parkourManager, SpleefManager spleefManager,
                              BedwarsManager bedwarsManager, FireballManager fireballManager) {
        this.parkourManager = parkourManager;
        this.spleefManager = spleefManager;
        this.bedwarsManager = bedwarsManager;
        this.fireballManager = fireballManager;
    }

    /** Construit les 4 arènes de démo près du joueur et renvoie un résumé à lui afficher. */
    public List<String> setup(Player player) {
        World world = player.getWorld();
        int ox = player.getLocation().getBlockX();
        int oz = player.getLocation().getBlockZ();

        parkourManager.deleteArena(DEMO_NAME);
        spleefManager.deleteArena(DEMO_NAME);
        bedwarsManager.deleteArena(DEMO_NAME);
        fireballManager.deleteArena(DEMO_NAME);

        buildParkour(world, ox, oz);
        buildSpleef(world, ox + 80, oz);
        buildBedwars(world, ox + 220, oz);
        buildFireball(world, ox + 380, oz);

        return List.of(
                "&aMap de démo créée ! Elle flotte à Y=" + BUILD_Y + ", à l'est de ta position.",
                "&7- /parkour join demo",
                "&7- /spleef join demo",
                "&7- /bedwars join demo (2 équipes : rouge et bleue)",
                "&7- /fireball join demo"
        );
    }

    // ----------------------------------------------------------------
    // Parkour : ligne de plots avec 3 checkpoints et une arrivée
    // ----------------------------------------------------------------

    private void buildParkour(World world, int baseX, int baseZ) {
        int floorY = BUILD_Y - 1;

        // Plateforme de départ 3x3.
        fillFlat(world, baseX - 1, floorY, baseZ - 1, baseX + 1, floorY, baseZ + 1, Material.QUARTZ_BLOCK);

        parkourManager.createArena(DEMO_NAME);
        ParkourArena arena = parkourManager.getArena(DEMO_NAME);
        Location start = new Location(world, baseX + 0.5, BUILD_Y, baseZ + 0.5);
        arena.setStartLocation(start);
        arena.setLobbyLocation(start);

        int steps = 10;
        int x = baseX;
        int z = baseZ;
        int[] xOffsets = {0, 1, 0, -1};
        for (int i = 1; i <= steps; i++) {
            z += 2;
            x += xOffsets[i % xOffsets.length];
            Material material = (i == steps) ? Material.EMERALD_BLOCK : Material.SMOOTH_QUARTZ;
            world.getBlockAt(x, floorY, z).setType(material, false);

            Location standing = new Location(world, x + 0.5, BUILD_Y, z + 0.5);
            if (i == steps) {
                arena.setFinishLocation(standing);
            } else if (i % 3 == 0) {
                arena.addCheckpoint(standing);
            }
        }

        parkourManager.markDirty();
    }

    // ----------------------------------------------------------------
    // Spleef : plateforme 9x9 de neige flottante
    // ----------------------------------------------------------------

    private void buildSpleef(World world, int baseX, int baseZ) {
        int floorY = BUILD_Y - 1;
        int size = 9;

        fillFlat(world, baseX, floorY, baseZ, baseX + size - 1, floorY, baseZ + size - 1, Material.SNOW_BLOCK);
        // Bloc de lobby juste à côté, hors de la zone de jeu.
        world.getBlockAt(baseX + size / 2, floorY, baseZ - 3).setType(Material.STONE, false);

        spleefManager.createArena(DEMO_NAME);
        SpleefArena arena = spleefManager.getArena(DEMO_NAME);
        // pos1/pos2 doivent être la hauteur "debout sur le sol" (comme /spleef setpos1 en jeu),
        // recomputeFloorSnapshot retombe ensuite tout seul sur le bloc du sol juste en dessous.
        arena.setPos1(new Location(world, baseX, BUILD_Y, baseZ));
        arena.setPos2(new Location(world, baseX + size - 1, BUILD_Y, baseZ + size - 1));
        arena.setLobbyLocation(new Location(world, baseX + size / 2 + 0.5, BUILD_Y, baseZ - 3 + 0.5));
        arena.addSpawnPoint(new Location(world, baseX + 1.5, BUILD_Y, baseZ + 1.5));
        arena.addSpawnPoint(new Location(world, baseX + size - 1.5, BUILD_Y, baseZ + 1.5));
        arena.addSpawnPoint(new Location(world, baseX + 1.5, BUILD_Y, baseZ + size - 1.5));
        arena.addSpawnPoint(new Location(world, baseX + size - 1.5, BUILD_Y, baseZ + size - 1.5));

        spleefManager.recomputeFloorSnapshot(arena);
    }

    // ----------------------------------------------------------------
    // Bedwars : deux îlots (rouge/bleu) reliés par un pont, avec générateurs
    // ----------------------------------------------------------------

    private void buildBedwars(World world, int baseX, int baseZ) {
        int floorY = BUILD_Y - 1;
        int redX = baseX;
        int blueX = baseX + 24;

        fillFlat(world, redX - 2, floorY, baseZ - 2, redX + 2, floorY, baseZ + 2, Material.RED_TERRACOTTA);
        fillFlat(world, blueX - 2, floorY, baseZ - 2, blueX + 2, floorY, baseZ + 2, Material.BLUE_TERRACOTTA);
        // Pont central.
        fillFlat(world, redX + 3, floorY, baseZ, blueX - 3, floorY, baseZ, Material.OAK_PLANKS);
        // Petite plateforme de lobby, en hauteur au-dessus du pont.
        world.getBlockAt(baseX + 12, floorY + 3, baseZ).setType(Material.STONE, false);

        bedwarsManager.createArena(DEMO_NAME);
        BedwarsArena arena = bedwarsManager.getArena(DEMO_NAME);
        bedwarsManager.setLobby(arena, new Location(world, baseX + 12.5, floorY + 4, baseZ + 0.5));

        bedwarsManager.addTeam(arena, "rouge", "RED");
        bedwarsManager.addTeam(arena, "bleue", "BLUE");
        BedwarsTeam red = arena.getTeams().get("rouge");
        BedwarsTeam blue = arena.getTeams().get("bleue");

        placeBed(world, red, Material.RED_BED, redX, floorY, baseZ - 1, BlockFace.NORTH);
        placeBed(world, blue, Material.BLUE_BED, blueX, floorY, baseZ - 1, BlockFace.NORTH);

        bedwarsManager.setSpawn(red, new Location(world, redX + 0.5, BUILD_Y, baseZ + 1.5));
        bedwarsManager.setSpawn(blue, new Location(world, blueX + 0.5, BUILD_Y, baseZ + 1.5));

        bedwarsManager.addGenerator(arena, new Location(world, redX + 0.5, BUILD_Y, baseZ + 0.5), "IRON_INGOT");
        bedwarsManager.addGenerator(arena, new Location(world, blueX + 0.5, BUILD_Y, baseZ + 0.5), "IRON_INGOT");
        bedwarsManager.addGenerator(arena, new Location(world, baseX + 12.5, floorY + 1, baseZ + 0.5), "DIAMOND");

        bedwarsManager.markDirty();
    }

    /** Place un lit à deux blocs (pied + tête) et l'enregistre directement pour l'équipe. */
    private void placeBed(World world, BedwarsTeam team, Material bedMaterial, int x, int y, int z, BlockFace facing) {
        Block foot = world.getBlockAt(x, y + 1, z);
        Block head = foot.getRelative(facing);

        Bed footData = (Bed) Bukkit.createBlockData(bedMaterial);
        footData.setPart(Bed.Part.FOOT);
        footData.setFacing(facing);
        foot.setBlockData(footData, false);

        Bed headData = (Bed) Bukkit.createBlockData(bedMaterial);
        headData.setPart(Bed.Part.HEAD);
        headData.setFacing(facing);
        head.setBlockData(headData, false);

        team.getBedBlocks().clear();
        team.getBedBlocks().add(foot.getLocation());
        team.getBedBlocks().add(head.getLocation());
    }

    // ----------------------------------------------------------------
    // Fireball Fight : plateforme 11x11 flottante
    // ----------------------------------------------------------------

    private void buildFireball(World world, int baseX, int baseZ) {
        int floorY = BUILD_Y - 1;
        int size = 11;

        fillFlat(world, baseX, floorY, baseZ, baseX + size - 1, floorY, baseZ + size - 1, Material.STONE_BRICKS);
        world.getBlockAt(baseX + size / 2, floorY, baseZ - 3).setType(Material.STONE, false);

        fireballManager.createArena(DEMO_NAME);
        FireballArena arena = fireballManager.getArena(DEMO_NAME);
        arena.setFloorReference(new Location(world, baseX + size / 2.0, BUILD_Y, baseZ + size / 2.0));
        arena.setLobbyLocation(new Location(world, baseX + size / 2 + 0.5, BUILD_Y, baseZ - 3 + 0.5));
        arena.addSpawnPoint(new Location(world, baseX + 1.5, BUILD_Y, baseZ + 1.5));
        arena.addSpawnPoint(new Location(world, baseX + size - 1.5, BUILD_Y, baseZ + 1.5));
        arena.addSpawnPoint(new Location(world, baseX + 1.5, BUILD_Y, baseZ + size - 1.5));
        arena.addSpawnPoint(new Location(world, baseX + size - 1.5, BUILD_Y, baseZ + size - 1.5));
        arena.addSpawnPoint(new Location(world, baseX + size / 2.0, BUILD_Y, baseZ + 1.5));
        arena.addSpawnPoint(new Location(world, baseX + size / 2.0, BUILD_Y, baseZ + size - 1.5));

        fireballManager.markDirty();
    }

    // ----------------------------------------------------------------
    // Utilitaire
    // ----------------------------------------------------------------

    private void fillFlat(World world, int x1, int y, int z1, int x2, int y2unused, int z2, Material material) {
        int minX = Math.min(x1, x2);
        int maxX = Math.max(x1, x2);
        int minZ = Math.min(z1, z2);
        int maxZ = Math.max(z1, z2);
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                world.getBlockAt(x, y, z).setType(material, false);
            }
        }
    }
}
