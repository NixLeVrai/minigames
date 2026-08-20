package fr.pikofr.minigames.bedwars;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/**
 * Marqueur utilisé pour reconnaître de façon fiable l'inventaire de la
 * boutique Bedwars dans les événements de clic, sans dépendre du titre
 * (évite toute dépendance à des méthodes dépréciées de l'API).
 */
public class ShopHolder implements InventoryHolder {

    private Inventory inventory;

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
