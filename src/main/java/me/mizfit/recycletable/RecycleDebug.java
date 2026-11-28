package me.mizfit.recycletable;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;

import java.util.*;

/**
 * TEMPORARY debug tracer for recycling results.
 *
 * Enabled with `dev.debug-recycle: true` in config.yml. When on, every processed
 * item prints a step-by-step breakdown (recipe chosen, ingredient math, rounding,
 * durability scaling) to the owning player's chat and the server console.
 * `/recycletable debug` explains the held item without recycling it.
 *
 * TO REMOVE: delete this file, then delete every line tagged [DEBUG-RECYCLE]
 * (search the project for that tag) and the `debug-recycle` config entry.
 */
public final class RecycleDebug {

    private RecycleDebug() {}

    /** All crafting recipes seen per result material, in iterator order. */
    private static final Map<Material, List<String>> candidates = new HashMap<>();
    /** Recipe key RecipeManager actually indexed per material. */
    private static final Map<Material, String> chosenKey = new HashMap<>();
    /** Human-readable summary of that recipe's ingredients and yield. */
    private static final Map<Material, String> chosenSummary = new HashMap<>();

    private static List<String> trace = null;

    public static boolean enabled() {
        return RecycleTable.getInstance().getConfig().getBoolean("dev.debug-recycle", false);
    }

    public static boolean tracing() { return trace != null; }

    // ── Recipe index bookkeeping ──────────────────────────────────────────────

    public static void resetIndex() {
        candidates.clear();
        chosenKey.clear();
        chosenSummary.clear();
    }

    public static void recordCandidate(Material result, Recipe rec) {
        candidates.computeIfAbsent(result, k -> new ArrayList<>()).add(describe(rec));
    }

    public static void recordChosen(Material result, Recipe rec, List<ItemStack> ingredients, int yield) {
        StringBuilder sb = new StringBuilder("makes ").append(yield).append(" from ");
        for (int i = 0; i < ingredients.size(); i++) {
            ItemStack is = ingredients.get(i);
            if (i > 0) sb.append(", ");
            sb.append(is.getAmount()).append("x ").append(is.getType().name());
        }
        chosenKey.put(result, describe(rec));
        chosenSummary.put(result, sb.toString());
    }

    private static String describe(Recipe rec) {
        String key = rec instanceof Keyed ? ((Keyed) rec).getKey().toString() : "?";
        return key + " [" + rec.getClass().getSimpleName() + "]";
    }

    // ── Trace ─────────────────────────────────────────────────────────────────

    public static void begin(String header) {
        trace = new ArrayList<>();
        trace.add(ChatColor.GOLD + "==== Recycle debug: " + header + " ====");
    }

    public static void line(int depth, String msg) {
        if (trace == null) return;
        StringBuilder sb = new StringBuilder(ChatColor.GRAY.toString());
        for (int i = 0; i < depth; i++) sb.append("   ");
        trace.add(sb.append(msg).toString());
    }

    /** Shows which recipe was used for a material and which alternatives were ignored. */
    public static void recipeInfo(int depth, Material mat) {
        if (trace == null) return;
        String key = chosenKey.get(mat);
        if (key == null) {
            line(depth, ChatColor.WHITE + mat.name() + ": no crafting recipe (base material)");
            return;
        }
        line(depth, ChatColor.WHITE + mat.name() + " recipe " + ChatColor.AQUA + key
                + ChatColor.WHITE + " " + chosenSummary.get(mat));
        List<String> all = candidates.get(mat);
        if (all != null && all.size() > 1) {
            List<String> others = new ArrayList<>(all);
            others.remove(key);
            line(depth, ChatColor.DARK_GRAY + "(ignored " + others.size() + " other recipe(s): "
                    + String.join(", ", others) + ")");
        }
    }

    public static void end(Player player) {
        if (trace == null) return;
        List<String> lines = trace;
        trace = null;
        for (String l : lines) {
            Bukkit.getLogger().info("[RecycleDebug] " + ChatColor.stripColor(l));
            if (player != null) player.sendMessage(l);
        }
    }

    public static String fmt(double d) {
        return String.format(Locale.ROOT, "%.3f", d);
    }

    /** `/recycletable debug`: explain the held item without consuming it. */
    public static void explainHand(Player p) {
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (hand.getType() == Material.AIR) {
            p.sendMessage(ChatColor.RED + "Hold the item you want explained.");
            return;
        }
        begin(hand.getAmount() + "x " + hand.getType().name() + " (dry run, nothing consumed)");
        List<ItemStack> raw = RecipeManager.decomposeToRaw(hand);
        double dur = CompatibilityUtils.getDurabilityFactor(hand);
        line(0, ChatColor.WHITE + "Step 3: scale by stack size " + hand.getAmount()
                + " and durability factor " + fmt(dur));
        for (ItemStack r : raw) {
            double scaled = (double) r.getAmount() * hand.getAmount() * dur;
            line(1, r.getType().name() + ": " + r.getAmount() + " x " + hand.getAmount()
                    + " x " + fmt(dur) + " = " + fmt(scaled) + "  -> floor " + (int) Math.floor(scaled));
        }
        end(p);
    }
}
