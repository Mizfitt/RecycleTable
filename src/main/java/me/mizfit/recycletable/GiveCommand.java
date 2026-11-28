package me.mizfit.recycletable;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;
import java.util.function.Supplier;

/**
 * /recycletable give <player> <item> [amount]
 *
 * Meant for shops and admins: items are built by the plugin itself, so they
 * always match the table recipe and are recognised as genuine components.
 */
public final class GiveCommand {

    private GiveCommand() {}

    private static final Map<String, Supplier<ItemStack>> ITEMS = new LinkedHashMap<>();
    static {
        ITEMS.put("table",             RecyclingTableItem::createItem);
        ITEMS.put("disassembler",      CustomItems::createDisassembler);
        ITEMS.put("analyzer",          CustomItems::createAnalyzer);
        ITEMS.put("codex",             CustomItems::createCodex);
        ITEMS.put("chassis",           CustomItems::createChassis);
        ITEMS.put("resonator",         CustomItems::createResonator);
        ITEMS.put("catalyst",          CustomItems::createCatalyst);
        ITEMS.put("recall_chamber",    CustomItems::createRecallChamber);
        ITEMS.put("complexity_engine", CustomItems::createComplexityEngine);
    }

    public static final String USAGE = "/recycletable give <player> <item> [amount]";

    /** args[0] is "give". */
    public static void execute(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(ChatColor.YELLOW + "Usage: " + USAGE);
            sender.sendMessage(ChatColor.GRAY + "Items: " + String.join(", ", ITEMS.keySet()));
            return;
        }

        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "Player " + args[1] + " is not online.");
            return;
        }

        Supplier<ItemStack> factory = ITEMS.get(args[2].toLowerCase(Locale.ROOT));
        if (factory == null) {
            sender.sendMessage(ChatColor.RED + "Unknown item " + args[2] + ". Items: " + String.join(", ", ITEMS.keySet()));
            return;
        }

        int amount = 1;
        if (args.length >= 4) {
            try { amount = Integer.parseInt(args[3]); }
            catch (NumberFormatException ex) { amount = -1; }
            if (amount < 1 || amount > 2304) {
                sender.sendMessage(ChatColor.RED + "Amount must be a number from 1 to 2304.");
                return;
            }
        }

        ItemStack template = factory.get();
        String name = template.getItemMeta().getDisplayName();
        int left = amount;
        boolean dropped = false;
        while (left > 0) {
            ItemStack stack = template.clone();
            int n = Math.min(left, stack.getMaxStackSize());
            stack.setAmount(n);
            left -= n;
            // Anything that doesn't fit is dropped at the player's feet rather than lost
            for (ItemStack over : target.getInventory().addItem(stack).values()) {
                target.getWorld().dropItemNaturally(target.getLocation(), over);
                dropped = true;
            }
        }

        target.sendMessage(ChatColor.GREEN + "You received " + amount + "x " + name + ChatColor.GREEN + "."
                + (dropped ? ChatColor.YELLOW + " Your inventory was full, so some were dropped at your feet." : ""));
        if (sender != target)
            sender.sendMessage(ChatColor.GREEN + "Gave " + amount + "x " + ChatColor.stripColor(name) + " to " + target.getName() + ".");
    }

    /** args[0] is "give". */
    public static List<String> tabComplete(String[] args) {
        List<String> options = new ArrayList<>();
        if (args.length == 2) Bukkit.getOnlinePlayers().forEach(p -> options.add(p.getName()));
        else if (args.length == 3) options.addAll(ITEMS.keySet());
        else if (args.length == 4) options.addAll(Arrays.asList("1", "8", "64"));
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        options.removeIf(o -> !o.toLowerCase(Locale.ROOT).startsWith(typed));
        return options;
    }
}
