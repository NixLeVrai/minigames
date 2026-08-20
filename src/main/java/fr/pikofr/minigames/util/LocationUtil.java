package fr.pikofr.minigames.util;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Petites fonctions pour sauvegarder/charger des Location dans un
 * ConfigurationSection (YAML), sans dépendre de la sérialisation Bukkit
 * native (ce qui rend les fichiers plus lisibles à la main).
 */
public final class LocationUtil {

    private LocationUtil() {
    }

    public static void save(ConfigurationSection section, String path, Location location) {
        if (location == null || location.getWorld() == null) {
            return;
        }
        section.set(path + ".world", location.getWorld().getName());
        section.set(path + ".x", location.getX());
        section.set(path + ".y", location.getY());
        section.set(path + ".z", location.getZ());
        section.set(path + ".yaw", location.getYaw());
        section.set(path + ".pitch", location.getPitch());
    }

    public static Location load(ConfigurationSection section, String path) {
        if (section == null || !section.isSet(path + ".world")) {
            return null;
        }
        String worldName = section.getString(path + ".world");
        World world = Bukkit.getWorld(worldName == null ? "" : worldName);
        if (world == null) {
            return null;
        }
        double x = section.getDouble(path + ".x");
        double y = section.getDouble(path + ".y");
        double z = section.getDouble(path + ".z");
        float yaw = (float) section.getDouble(path + ".yaw");
        float pitch = (float) section.getDouble(path + ".pitch");
        return new Location(world, x, y, z, yaw, pitch);
    }
}
