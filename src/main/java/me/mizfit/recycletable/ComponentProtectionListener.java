package me.mizfit.recycletable;

import org.bukkit.ChatColor;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.enchantment.PrepareItemEnchantEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;

import java.util.Locale;

/**
 * The 8 Recycling Table components are ordinary items underneath (piston,
 * book, iron ingot, ...). This stops them being placed, used up, or eaten by
 * other recipes so they can only go into the Recycling Table recipe.
 */
public class ComponentProtectionListener implements Listener {

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (!CustomItems.isComponent(e.getItemInHand())) return;
        e.setCancelled(true);
        e.getPlayer().sendMessage(ChatColor.RED + "Recycling Table components can't be placed.");
    }

    /** Blocks throwing (ender eye), lighting fires (fire charge) and other item uses. */
    @EventHandler(priority = EventPriority.LOW)
    public void onUse(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (!CustomItems.isComponent(e.getItem())) return;
        e.setUseItemInHand(Event.Result.DENY);

        // Blocks that take the held item into themselves; other blocks (chests, the
        // Recycling Table) still open normally while holding a component.
        Block b = e.getClickedBlock();
        if (b != null && (b.getType() == Material.CHISELED_BOOKSHELF || b.getType() == Material.DECORATED_POT))
            e.setUseInteractedBlock(Event.Result.DENY);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDispense(BlockDispenseEvent e) {
        if (CustomItems.isComponent(e.getItem())) e.setCancelled(true);
    }

    /** Only this plugin's own recipes may use components or Recycling Tables as ingredients. */
    @EventHandler
    public void onPrepareCraft(PrepareItemCraftEvent e) {
        Recipe r = e.getRecipe();
        if (r == null) return;
        String ours = RecycleTable.getInstance().getName().toLowerCase(Locale.ROOT);
        if (r instanceof Keyed && ((Keyed) r).getKey().getNamespace().equals(ours)) {
            if (((Keyed) r).getKey().getKey().equals(RecipeRegistry.RECYCLING_TABLE_KEY)
                    && !hasOneOfEachComponent(e.getInventory().getMatrix()))
                e.getInventory().setResult(null);
            return;
        }
        for (ItemStack i : e.getInventory().getMatrix()) {
            if (CustomItems.isComponent(i) || RecyclingTableItem.isRecyclingTable(i)) {
                e.getInventory().setResult(null);
                return;
            }
        }
    }

    /** Outer 8 slots must hold all 8 different components; the centre must be a plain crafting table. */
    private static boolean hasOneOfEachComponent(ItemStack[] matrix) {
        if (matrix.length != 9 || RecyclingTableItem.isRecyclingTable(matrix[4])) return false;
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (int i = 0; i < 9; i++) {
            if (i == 4) continue;
            String id = CustomItems.getId(matrix[i]);
            if (id == null || !ids.add(id)) return false;
        }
        return ids.size() == 8;
    }

    /** Stops repairing with a Sorting Chassis (iron ingot) and renaming, which would break the recipe match. */
    @EventHandler
    public void onPrepareAnvil(PrepareAnvilEvent e) {
        for (ItemStack i : e.getInventory().getContents()) {
            if (CustomItems.isComponent(i) || RecyclingTableItem.isRecyclingTable(i)) {
                e.setResult(null);
                return;
            }
        }
    }

    /** The Crafter's Codex is a book underneath and would otherwise enchant into an enchanted book. */
    @EventHandler(ignoreCancelled = true)
    public void onPrepareEnchant(PrepareItemEnchantEvent e) {
        if (CustomItems.isComponent(e.getItem())) e.setCancelled(true);
    }

    @EventHandler
    public void onOpen(InventoryOpenEvent e) {
        RecyclingTableItem.upgradeItems(e.getInventory());
    }
}
