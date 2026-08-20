package fr.pikofr.minigames.bedwars;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Collections;

public class ShopItem {

    private final int slot;
    private final Material material;
    private final int amount;
    private final String displayName;
    private final Material costMaterial;
    private final int costAmount;

    public ShopItem(int slot, Material material, int amount, String displayName, Material costMaterial, int costAmount) {
        this.slot = slot;
        this.material = material;
        this.amount = amount;
        this.displayName = displayName;
        this.costMaterial = costMaterial;
        this.costAmount = costAmount;
    }

    public int getSlot() {
        return slot;
    }

    public Material getMaterial() {
        return material;
    }

    public int getAmount() {
        return amount;
    }

    public Material getCostMaterial() {
        return costMaterial;
    }

    public int getCostAmount() {
        return costAmount;
    }

    public ItemStack toDisplayStack() {
        ItemStack stack = new ItemStack(material, amount);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§b" + displayName);
            meta.setLore(Collections.singletonList("§7Coût: §f" + costAmount + " x " + prettify(costMaterial)));
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private static String prettify(Material material) {
        String name = material.name().toLowerCase().replace('_', ' ');
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }
}
