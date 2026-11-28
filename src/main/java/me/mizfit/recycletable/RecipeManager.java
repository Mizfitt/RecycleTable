package me.mizfit.recycletable;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.inventory.*;
import java.util.*;

/**
 * Indexes crafting recipes and turns a recycled stack into whole-number outputs.
 *
 * Recycling works in whole recipe groups only: a material is broken down into
 * its ingredients only as many times as it divides evenly, and the remainder
 * is returned as-is. Each recipe is first reduced to its smallest whole ratio
 * (2 planks → 4 sticks becomes 1 plank per 2 sticks). Example: 27 sticks →
 * 13 planks + 1 stick → 3 logs + 1 plank + 1 stick. Leftovers of the same
 * material are pooled before the next breakdown, so nothing is lost to rounding
 * and nothing is created from it.
 *
 * Breakdown stops at:
 *  - materials with no crafting recipe (logs, ores, mob drops, ...)
 *  - materials listed in recycling.base-materials (ingots, gems, leather, ...)
 *  - recipes that would loop back (iron block ↔ ingot, kelp ↔ kelp block):
 *    only the "unpacking" direction (block → 9 items) is used.
 *
 * Recipes that accept several materials (sticks from any planks) pick the
 * option matching the recycled item's wood/colour prefix, so a spruce fence
 * returns spruce, not oak.
 *
 * Only shaped and shapeless crafting recipes are indexed: smelting, smithing,
 * stonecutting etc. would run backwards (ingot → ore) when reversed.
 */
public class RecipeManager {

    private static final List<String> DEFAULT_BASE_MATERIALS = Arrays.asList(
            "*_INGOT", "DIAMOND", "EMERALD", "LAPIS_LAZULI", "REDSTONE", "COAL", "CHARCOAL",
            "QUARTZ", "AMETHYST_SHARD", "NETHERITE_SCRAP", "LEATHER", "STRING", "SLIME_BALL",
            "HONEYCOMB", "GLOWSTONE_DUST", "BONE_MEAL", "WHEAT", "*_DYE");

    private static final Map<Material, RecipeData> recipes       = new HashMap<>();
    private static final Set<Material>             blacklist     = new HashSet<>();
    private static final Set<Material>             baseMaterials = new HashSet<>();

    // ── Init ─────────────────────────────────────────────────────────────────

    public static void initialize() {
        loadBlacklist();
        loadBaseMaterials();
        generateAllRecipes();
    }

    private static void loadBlacklist() {
        blacklist.clear();
        for (String s : RecycleTable.getInstance().getConfig().getStringList("blacklist")) {
            try { blacklist.add(Material.valueOf(s.toUpperCase(Locale.ROOT))); }
            catch (Exception ex) {
                Bukkit.getLogger().warning("[RecycleTable] Unknown blacklist material: " + s);
            }
        }
    }

    private static void loadBaseMaterials() {
        baseMaterials.clear();
        FileConfiguration cfg = RecycleTable.getInstance().getConfig();
        List<String> patterns = cfg.isList("recycling.base-materials")
                ? cfg.getStringList("recycling.base-materials") : DEFAULT_BASE_MATERIALS;
        for (String raw : patterns) {
            String p = raw.trim().toUpperCase(Locale.ROOT);
            boolean matched = false;
            for (Material m : Material.values()) {
                if (m.name().startsWith("LEGACY_")) continue;
                if (matchesPattern(m.name(), p)) { baseMaterials.add(m); matched = true; }
            }
            if (!matched) Bukkit.getLogger().warning("[RecycleTable] base-materials entry matched nothing: " + raw);
        }
    }

    /** Supports exact names plus a leading and/or trailing * wildcard. */
    private static boolean matchesPattern(String name, String p) {
        boolean head = p.startsWith("*"), tail = p.endsWith("*") && p.length() > 1;
        String core = p.substring(head ? 1 : 0, tail ? p.length() - 1 : p.length());
        if (head && tail) return name.contains(core);
        if (head) return name.endsWith(core);
        if (tail) return name.startsWith(core);
        return name.equals(core);
    }

    // ── Recipe indexing ───────────────────────────────────────────────────────

    private static void generateAllRecipes() {
        recipes.clear();
        RecycleDebug.resetIndex(); // [DEBUG-RECYCLE]

        // Vanilla recipes are registered first, so the first shaped/shapeless
        // recipe seen for a material is the canonical vanilla one.
        Iterator<Recipe> iter = Bukkit.recipeIterator();
        while (iter.hasNext()) {
            Recipe rec;
            try { rec = iter.next(); }
            catch (Throwable ignored) { continue; }
            if (rec == null) continue;

            Material resultMat = rec.getResult().getType();
            if (resultMat == Material.AIR || !resultMat.isItem()) continue;
            if (blacklist.contains(resultMat)) continue;
            if (!(rec instanceof ShapedRecipe) && !(rec instanceof ShapelessRecipe)) continue;

            RecycleDebug.recordCandidate(resultMat, rec); // [DEBUG-RECYCLE]
            if (recipes.containsKey(resultMat)) continue; // first recipe wins

            List<Ingredient> ingredients = new ArrayList<>();
            try {
                if (rec instanceof ShapedRecipe) {
                    ShapedRecipe shaped = (ShapedRecipe) rec;
                    Map<Character, RecipeChoice> choices = shaped.getChoiceMap();
                    for (String row : shaped.getShape())
                        for (char c : row.toCharArray()) {
                            if (c == ' ') continue;
                            List<Material> opts = optionsOf(choices.get(c));
                            if (!opts.isEmpty()) ingredients.add(new Ingredient(opts, 1));
                        }
                } else {
                    for (RecipeChoice ch : ((ShapelessRecipe) rec).getChoiceList()) {
                        List<Material> opts = optionsOf(ch);
                        if (!opts.isEmpty()) ingredients.add(new Ingredient(opts, 1));
                    }
                }
            } catch (Throwable ignored) { continue; }

            if (ingredients.isEmpty()) continue;
            RecipeData data = new RecipeData(ingredients, Math.max(1, rec.getResult().getAmount()));
            recipes.put(resultMat, data);
            RecycleDebug.recordChosen(resultMat, rec, data.getIngredients(), data.getResultAmount()); // [DEBUG-RECYCLE]
        }

        // Items without a crafting recipe get a self-reference so lookups never return null.
        for (Material mat : Material.values()) {
            if (mat == Material.AIR || !mat.isItem() || blacklist.contains(mat)) continue;
            if (!recipes.containsKey(mat))
                recipes.put(mat, new RecipeData(
                        Collections.singletonList(new Ingredient(Collections.singletonList(mat), 1)), 1));
        }

        Bukkit.getLogger().info("[RecycleTable] Indexed " + recipes.size() + " recipes.");
    }

    @SuppressWarnings("deprecation")
    private static List<Material> optionsOf(RecipeChoice ch) {
        List<Material> out = new ArrayList<>();
        if (ch == null) return out;
        if (ch instanceof RecipeChoice.MaterialChoice) {
            for (Material m : ((RecipeChoice.MaterialChoice) ch).getChoices())
                if (m != Material.AIR && m.isItem() && !out.contains(m)) out.add(m);
        } else if (ch instanceof RecipeChoice.ExactChoice) {
            for (ItemStack is : ((RecipeChoice.ExactChoice) ch).getChoices())
                if (is != null && is.getType() != Material.AIR && !out.contains(is.getType())) out.add(is.getType());
        } else {
            try {
                ItemStack is = ch.getItemStack();
                if (is != null && is.getType() != Material.AIR) out.add(is.getType());
            } catch (Throwable ignored) {}
        }
        return out;
    }

    // ── Public API ────────────────────────────────────────────────────────────

    public static boolean isBlacklisted(Material m) { return blacklist.contains(m); }
    public static RecipeData getRecipeFor(Material m) {
        return blacklist.contains(m) ? null : recipes.get(m);
    }
    public static int getRecipeCount() { return recipes.size(); }

    /**
     * How many of this item make up one whole recipe group (3 for fences,
     * 2 for stairs, 1 for tools and items that are not broken down).
     * A stack must be a multiple of this to be recycled.
     */
    public static int getBatchSize(ItemStack item) {
        if (item == null || item.getType() == Material.AIR) return 1;
        if (CompatibilityUtils.getDurabilityFactor(item) < 0.999) return 1;
        Unit u = unitFor(item.getType(), item.getType().name());
        return u == null ? 1 : u.out;
    }

    /**
     * Returns the whole-number output for recycling the full stack.
     * Damaged items (durability < 1) return a scaled share of their recipe,
     * rounded down, with a random roll per material if everything rounds to 0.
     */
    public static Map<Material, Integer> recycle(ItemStack item, double durability) {
        Map<Material, Integer> counts = new LinkedHashMap<>();
        if (item == null || item.getType() == Material.AIR) return counts;

        Material top = item.getType();
        int n = item.getAmount();
        String hint = top.name();
        RecycleDebug.line(0, ChatColor.WHITE + "Start: " + n + "x " + top.name() + ", durability " + RecycleDebug.fmt(durability)); // [DEBUG-RECYCLE]

        Unit topUnit = durability < 0.999 ? unitFor(top, hint) : null;
        if (topUnit != null) {
            RecycleDebug.recipeInfo(1, top); // [DEBUG-RECYCLE]
            RecycleDebug.line(1, "Damaged item: each ingredient x " + RecycleDebug.fmt(durability) + ", rounded down"); // [DEBUG-RECYCLE]
            Map<Material, Double> exact = new LinkedHashMap<>();
            for (Map.Entry<Material, Integer> e : topUnit.in.entrySet()) {
                double v = (double) e.getValue() * n * durability / topUnit.out;
                exact.put(e.getKey(), v);
                int whole = (int) Math.floor(v);
                RecycleDebug.line(2, e.getKey().name() + ": " + RecycleDebug.fmt(v) + " -> " + whole); // [DEBUG-RECYCLE]
                if (whole > 0) counts.merge(e.getKey(), whole, Integer::sum);
            }
            if (counts.isEmpty()) {
                // e.g. 12% diamond pickaxe: diamonds 0.36 → 36% chance of 1, sticks 0.24 → 24% chance of 1
                for (Map.Entry<Material, Double> e : exact.entrySet())
                    if (Math.random() < e.getValue()) counts.put(e.getKey(), 1);
                if (counts.isEmpty() && !exact.isEmpty())
                    counts.put(Collections.max(exact.entrySet(), Map.Entry.comparingByValue()).getKey(), 1);
                RecycleDebug.line(2, "Everything rounded to 0, random roll gave " + counts); // [DEBUG-RECYCLE]
            }
        } else {
            counts.put(top, n);
        }

        condense(counts, hint);
        if (RecycleDebug.tracing()) { RecycleDebug.line(0, ChatColor.WHITE + "Not broken down further:"); counts.keySet().forEach(m -> RecycleDebug.line(1, m.name() + ": " + keepReason(m, hint))); } // [DEBUG-RECYCLE]
        return counts;
    }

    // ── Whole-group breakdown ─────────────────────────────────────────────────

    /** Repeatedly breaks materials into ingredients in whole groups until nothing more divides evenly. */
    private static void condense(Map<Material, Integer> counts, String hint) {
        Set<Material> shown = new HashSet<>(); // [DEBUG-RECYCLE]
        boolean changed = true;
        int passes = 0;
        while (changed && passes++ < 64) {
            changed = false;
            for (Material m : new ArrayList<>(counts.keySet())) {
                int have = counts.getOrDefault(m, 0);
                if (have <= 0) continue;
                Unit u = unitFor(m, hint);
                if (u == null) continue;
                int groups = have / u.out;
                if (groups == 0) continue;

                int left = have - groups * u.out;
                if (left > 0) counts.put(m, left); else counts.remove(m);
                for (Map.Entry<Material, Integer> e : u.in.entrySet())
                    counts.merge(e.getKey(), e.getValue() * groups, Integer::sum);
                changed = true;

                if (shown.add(m)) RecycleDebug.recipeInfo(1, m); // [DEBUG-RECYCLE]
                RecycleDebug.line(2, have + "x " + m.name() + " in groups of " + u.out + " = " + groups + " group(s) of " + u.in + ", " + left + " left over"); // [DEBUG-RECYCLE]
            }
        }
    }

    /** Smallest whole breakdown of m, or null if m should not be broken down. */
    private static Unit unitFor(Material m, String hint) {
        Unit u = rawUnit(m, hint);
        if (u == null) return null;
        for (Material x : u.in.keySet())
            if (reaches(x, m, hint, new HashSet<>(), 0)) return null;
        return u;
    }

    private static Unit rawUnit(Material m, String hint) {
        if (blacklist.contains(m) || baseMaterials.contains(m)) return null;
        RecipeData r = recipes.get(m);
        if (r == null || r.isSelfRef(m)) return null;

        Map<Material, Integer> in = new LinkedHashMap<>();
        for (Ingredient ing : r.ingredients) in.merge(pickOption(ing.options, hint), ing.amount, Integer::sum);
        if (in.containsKey(m)) return null;

        // Reversible pairs (block ↔ ingot): only break down in the unpacking
        // direction, i.e. skip "1 block → 9 items" when the block is made of m.
        int totalIn = 0;
        for (int v : in.values()) totalIn += v;
        if (r.resultAmount > totalIn) {
            for (Material x : in.keySet()) {
                RecipeData rx = recipes.get(x);
                if (rx == null) continue;
                for (Ingredient i : rx.ingredients) if (i.options.contains(m)) return null;
            }
        }

        int g = r.resultAmount;
        for (int v : in.values()) g = gcd(g, v);
        Map<Material, Integer> scaled = new LinkedHashMap<>();
        for (Map.Entry<Material, Integer> e : in.entrySet()) scaled.put(e.getKey(), e.getValue() / g);
        return new Unit(r.resultAmount / g, scaled);
    }

    private static boolean reaches(Material from, Material target, String hint, Set<Material> visited, int depth) {
        if (from == target) return true;
        if (depth > 12 || !visited.add(from)) return false;
        Unit u = rawUnit(from, hint);
        if (u == null) return false;
        for (Material x : u.in.keySet())
            if (reaches(x, target, hint, visited, depth + 1)) return true;
        return false;
    }

    /** Picks the option sharing the most leading name words with the item (SPRUCE_FENCE → SPRUCE_PLANKS), shortest name on ties. */
    private static Material pickOption(List<Material> options, String hint) {
        if (options.size() == 1) return options.get(0);
        String[] h = hint.split("_");
        Material best = options.get(0);
        int bestScore = -1;
        for (Material o : options) {
            String[] t = o.name().split("_");
            int s = 0;
            while (s < t.length && s < h.length && t[s].equals(h[s])) s++;
            if (s > bestScore || (s == bestScore && o.name().length() < best.name().length())) {
                best = o;
                bestScore = s;
            }
        }
        return best;
    }

    private static int gcd(int a, int b) { return b == 0 ? a : gcd(b, a % b); }

    // [DEBUG-RECYCLE] whole method
    private static String keepReason(Material m, String hint) {
        if (blacklist.contains(m)) return "blacklisted";
        if (baseMaterials.contains(m)) return "base material (recycling.base-materials)";
        RecipeData r = recipes.get(m);
        if (r == null || r.isSelfRef(m)) return "no crafting recipe";
        Unit raw = rawUnit(m, hint);
        if (raw == null) return "recipe would loop back (e.g. block <-> ingot)";
        if (unitFor(m, hint) == null) return "recipe loops back to itself";
        return "not enough for a whole group (needs " + raw.out + ")";
    }

    // ── Data ──────────────────────────────────────────────────────────────────

    private static final class Unit {
        final int out;
        final Map<Material, Integer> in;
        Unit(int out, Map<Material, Integer> in) { this.out = out; this.in = in; }
    }

    static final class Ingredient {
        final List<Material> options;
        final int amount;
        Ingredient(List<Material> options, int amount) { this.options = options; this.amount = amount; }
    }

    public static class RecipeData {
        private final List<Ingredient> ingredients;
        private final int resultAmount;
        RecipeData(List<Ingredient> i, int r) { ingredients = i; resultAmount = r; }

        /** Ingredients merged by their default (first) option. */
        public List<ItemStack> getIngredients() {
            Map<Material, Integer> merged = new LinkedHashMap<>();
            for (Ingredient i : ingredients) merged.merge(i.options.get(0), i.amount, Integer::sum);
            List<ItemStack> out = new ArrayList<>();
            merged.forEach((m, a) -> out.add(new ItemStack(m, a)));
            return out;
        }
        public int getResultAmount() { return resultAmount; }

        boolean isSelfRef(Material mat) {
            return ingredients.size() == 1 && ingredients.get(0).options.contains(mat);
        }
    }
}
