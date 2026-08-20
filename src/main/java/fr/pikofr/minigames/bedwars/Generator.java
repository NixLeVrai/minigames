package fr.pikofr.minigames.bedwars;

import org.bukkit.Location;
import org.bukkit.Material;

public class Generator {

    private final Location location;
    private final Material material;

    public Generator(Location location, Material material) {
        this.location = location;
        this.material = material;
    }

    public Location getLocation() {
        return location;
    }

    public Material getMaterial() {
        return material;
    }
}
