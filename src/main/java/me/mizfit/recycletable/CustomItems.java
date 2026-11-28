package me.mizfit.recycletable;

import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Factory for all 8 Recycling Table crafting components.
 * Each item is tagged with a PDC key so it can be reliably identified
 * regardless of display name or lore changes.
 */
public class CustomItems {

    // Unique IDs stored in each item's PersistentDataContainer
    public static final String ID_DISASSEMBLER = "mechanical_disassembler";
    public static final String ID_ANALYZER     = "component_analyzer";
    public static final String ID_CODEX        = "crafters_codex";
    public static final String ID_CHASSIS      = "sorting_chassis";
    public static final String ID_RESONATOR    = "arcane_resonator";
    public static final String ID_CATALYST     = "salvage_catalyst";
    public static final String ID_RECALL       = "recall_chamber";
    public static final String ID_COMPLEXITY   = "complexity_engine";

    private static NamespacedKey key;

    /** Lazily initialised — safe to call after onEnable. */
    public static NamespacedKey getKey() {
        if (key == null) key = new NamespacedKey(RecycleTable.getInstance(), "component_id");
        return key;
    }

    /** Returns true if the given ItemStack is the specified component (by PDC tag). */
    public static boolean is(ItemStack item, String id) {
        if (item == null || !item.hasItemMeta()) return false;
        String stored = item.getItemMeta()
                .getPersistentDataContainer()
                .get(getKey(), PersistentDataType.STRING);
        return id.equals(stored);
    }

    /** The component's ID (e.g. "recall_chamber"), or null if it isn't a component. */
    public static String getId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(getKey(), PersistentDataType.STRING);
    }

    /** Returns true if the item is any of the 8 Recycling Table components. */
    public static boolean isComponent(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(getKey(), PersistentDataType.STRING);
    }

    /** A fresh copy of the component with this ID, or null if the ID is unknown. */
    public static ItemStack create(String id) {
        if (id == null) return null;
        switch (id) {
            case ID_DISASSEMBLER: return createDisassembler();
            case ID_ANALYZER:     return createAnalyzer();
            case ID_CODEX:        return createCodex();
            case ID_CHASSIS:      return createChassis();
            case ID_RESONATOR:    return createResonator();
            case ID_CATALYST:     return createCatalyst();
            case ID_RECALL:       return createRecallChamber();
            case ID_COMPLEXITY:   return createComplexityEngine();
            default:              return null;
        }
    }

    // ── Private builder ───────────────────────────────────────────────────────

    /**
     * Builds a component. The lore is the short "what it does" line in
     * yellow, a blank line, then the flavour text, then the footer.
     */
    private static ItemStack make(String id, Material mat, String name, String purpose, String... flavour) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta  = item.getItemMeta();
        meta.setDisplayName(name);
        List<String> lore = new ArrayList<>();
        lore.add(ChatColor.YELLOW + purpose);
        lore.add("");
        lore.addAll(Arrays.asList(flavour));
        meta.setLore(lore);
        meta.getPersistentDataContainer().set(getKey(), PersistentDataType.STRING, id);
        RecyclingTableItem.applyGlint(meta);
        item.setItemMeta(meta);
        return item;
    }

    // ── The 8 components ─────────────────────────────────────────────────────

    public static ItemStack createDisassembler() {
        return make(ID_DISASSEMBLER, Material.PISTON,
            ChatColor.GOLD + "Mechanical Disassembler",
            "Its pistons pull apart what hands once joined.",
            ChatColor.GRAY  + "A marvel of iron and motion,",
            ChatColor.GRAY  + "its pistons hunger to pull apart",
            ChatColor.GRAY  + "what hands once carefully joined.",
            "",
            ChatColor.DARK_GRAY + "[ Recycling Component ]"
        );
    }

    public static ItemStack createAnalyzer() {
        return make(ID_ANALYZER, Material.COMPARATOR,
            ChatColor.GREEN + "Component Analyzer",
            "Reads the hidden blueprint of every crafted item.",
            ChatColor.GRAY  + "Redstone logic courses through",
            ChatColor.GRAY  + "its circuits, reading the hidden",
            ChatColor.GRAY  + "blueprint of every crafted thing.",
            "",
            ChatColor.DARK_GRAY + "[ Recycling Component ]"
        );
    }

    public static ItemStack createCodex() {
        return make(ID_CODEX, Material.BOOK,
            ChatColor.AQUA  + "Crafter's Codex",
            "Every recipe ever written - read to unbuild.",
            ChatColor.GRAY  + "Every recipe ever written lives",
            ChatColor.GRAY  + "within these pages — read not to",
            ChatColor.GRAY  + "build, but to unbuild.",
            "",
            ChatColor.DARK_GRAY + "[ Recycling Component ]"
        );
    }

    public static ItemStack createChassis() {
        return make(ID_CHASSIS, Material.IRON_INGOT,
            ChatColor.WHITE + "Sorting Chassis",
            "The iron frame that guides each fragment home.",
            ChatColor.GRAY  + "The iron skeleton that holds all",
            ChatColor.GRAY  + "other components in place, guiding",
            ChatColor.GRAY  + "each fragment to its rightful slot.",
            "",
            ChatColor.DARK_GRAY + "[ Recycling Component ]"
        );
    }

    public static ItemStack createResonator() {
        return make(ID_RESONATOR, Material.ENDER_EYE,
            ChatColor.DARK_PURPLE + "Arcane Resonator",
            "Hums with energy that unravels matter.",
            ChatColor.GRAY  + "Drawn from the heart of the Nether",
            ChatColor.GRAY  + "and the silence of the End, it hums",
            ChatColor.GRAY  + "with energy that unravels matter.",
            "",
            ChatColor.DARK_GRAY + "[ Recycling Component ]"
        );
    }

    public static ItemStack createCatalyst() {
        return make(ID_CATALYST, Material.FIRE_CHARGE,
            ChatColor.RED   + "Salvage Catalyst",
            "The first spark that starts the breakdown.",
            ChatColor.GRAY  + "The first spark in a long chain",
            ChatColor.GRAY  + "of reactions. Without it, the other",
            ChatColor.GRAY  + "seven components are just metal.",
            "",
            ChatColor.DARK_GRAY + "[ Recycling Component ]"
        );
    }

    public static ItemStack createRecallChamber() {
        return make(ID_RECALL, Material.AMETHYST_SHARD,
            ChatColor.LIGHT_PURPLE + "Recall Chamber",
            "Holds overflow so nothing is ever lost.",
            ChatColor.GRAY  + "When the output overflows, nothing",
            ChatColor.GRAY  + "is lost. This crystal lattice holds",
            ChatColor.GRAY  + "what the table cannot yet release.",
            "",
            ChatColor.DARK_GRAY + "[ Recycling Component ]"
        );
    }

    public static ItemStack createComplexityEngine() {
        return make(ID_COMPLEXITY, Material.TARGET,
            ChatColor.YELLOW + "Complexity Engine",
            "Weighs every item to time its recycling.",
            ChatColor.GRAY   + "Four comparators orbit a scoring",
            ChatColor.GRAY   + "dial that weighs every item against",
            ChatColor.GRAY   + "the universe of things ever made.",
            "",
            ChatColor.DARK_GRAY + "[ Recycling Component ]"
        );
    }
}
