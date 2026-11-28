package me.mizfit.recycletable;

import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Arrays;

public class RecyclingTableItem {
    public static final String DISPLAY_NAME = ChatColor.GOLD + "Recycling Table";
    private static final String TABLE_ID    = "recycling_table";

    private static NamespacedKey tableKey;

    private static NamespacedKey getTableKey() {
        if (tableKey == null)
            tableKey = new NamespacedKey(RecycleTable.getInstance(), "item_id");
        return tableKey;
    }

    public static ItemStack createItem() {
        ItemStack table = new ItemStack(Material.CRAFTING_TABLE);
        ItemMeta meta   = table.getItemMeta();
        meta.setDisplayName(DISPLAY_NAME);
        meta.setLore(Arrays.asList(
                ChatColor.GRAY   + "Right-click to open the Recycling Table GUI",
                ChatColor.GRAY   + "Place items on the left; results appear on the right",
                ChatColor.YELLOW + "Press Recycle to start processing",
                ChatColor.AQUA   + "Place this block to make it permanent"
        ));
        meta.getPersistentDataContainer().set(getTableKey(), PersistentDataType.STRING, TABLE_ID);
        applyGlint(meta);
        table.setItemMeta(meta);
        return table;
    }

    /**
     * Enchanted shimmer without a real enchantment (a real one could be
     * recycled into a book). setEnchantmentGlintOverride exists on 1.20.5+,
     * newer than the API this compiles against, so it is called reflectively.
     */
    public static void applyGlint(ItemMeta meta) {
        try {
            meta.getClass().getMethod("setEnchantmentGlintOverride", Boolean.class).invoke(meta, Boolean.TRUE);
        } catch (ReflectiveOperationException ignored) {}
    }

    /**
     * Brings tables and components made by older versions up to date
     * (shimmer, current name and lore). Needed because the table recipe
     * matches components exactly, so an outdated component would no longer
     * fit the recipe.
     */
    public static void upgradeItems(Inventory inv) {
        ItemStack[] contents = inv.getContents();
        for (int i = 0; i < contents.length; i++) {
            ItemStack it = contents[i];
            if (!isRecyclingTable(it) && !CustomItems.isComponent(it)) continue;
            ItemMeta before = it.getItemMeta();
            ItemMeta after;
            ItemStack fresh = CustomItems.create(CustomItems.getId(it));
            if (fresh != null && fresh.getType() == it.getType()) {
                after = fresh.getItemMeta();
            } else {
                after = before.clone();
                applyGlint(after);
            }
            if (after.equals(before)) continue;
            it.setItemMeta(after);
            inv.setItem(i, it);
        }
    }

    public static boolean isRecyclingTable(ItemStack i) {
        if (i == null || i.getType() != Material.CRAFTING_TABLE || !i.hasItemMeta()) return false;
        // PDC check first (reliable for items crafted after this version)
        String stored = i.getItemMeta().getPersistentDataContainer()
                .get(getTableKey(), PersistentDataType.STRING);
        if (TABLE_ID.equals(stored)) return true;
        // Fallback: display-name check for tables placed before PDC was added
        return i.getItemMeta().hasDisplayName() && DISPLAY_NAME.equals(i.getItemMeta().getDisplayName());
    }

    public static void giveTo(Player p, int amount) {
        ItemStack i = createItem();
        i.setAmount(amount);
        p.getInventory().addItem(i);
    }
}
