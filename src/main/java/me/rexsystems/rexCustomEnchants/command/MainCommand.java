package me.rexsystems.rexCustomEnchants.command;

import me.rexsystems.rexCustomEnchants.RexCustomEnchants;
import me.rexsystems.rexCustomEnchants.config.Settings;
import me.rexsystems.rexCustomEnchants.core.EnchantDefinition;
import me.rexsystems.rexCustomEnchants.core.Numbers;
import me.rexsystems.rexCustomEnchants.core.Rarity;
import me.rexsystems.rexCustomEnchants.item.ItemService;
import me.rexsystems.rexCustomEnchants.item.SpecialType;
import me.rexsystems.rexCustomEnchants.menu.AlchemistMenu;
import me.rexsystems.rexCustomEnchants.menu.EnchanterMenu;
import me.rexsystems.rexCustomEnchants.menu.ListMenu;
import me.rexsystems.rexCustomEnchants.menu.TinkererMenu;
import me.rexsystems.rexCustomEnchants.util.Messages;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * /ce and the menu commands (/enchanter, /tinkerer, /alchemist, /enchants).
 */
public final class MainCommand implements TabExecutor {

    private static final List<String> ADMIN = List.of("give", "remove", "clear", "book", "randombook", "dust",
            "mysterydust", "scroll", "orb", "reload");
    private static final List<String> PLAYER = List.of("help", "info", "list", "enchanter", "tinkerer", "alchemist");

    private final RexCustomEnchants plugin;

    public MainCommand(RexCustomEnchants plugin) {
        this.plugin = plugin;
    }

    private Settings settings() {
        return plugin.settings();
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
                             @NotNull String[] args) {
        String name = command.getName().toLowerCase(Locale.ROOT);
        switch (name) {
            case "enchanter" -> openMenu(sender, "enchanter");
            case "tinkerer" -> openMenu(sender, "tinkerer");
            case "alchemist" -> openMenu(sender, "alchemist");
            case "enchants" -> openMenu(sender, "list");
            default -> root(sender, args);
        }
        return true;
    }

    private void root(CommandSender sender, String[] args) {
        if (args.length == 0) {
            if (sender instanceof Player && settings().enchanterEnabled
                    && sender.hasPermission("rexcustomenchants.enchanter")) {
                openMenu(sender, "enchanter");
            } else {
                help(sender);
            }
            return;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (ADMIN.contains(sub)) {
            String permission = sub.equals("reload") ? "rexcustomenchants.reload" : "rexcustomenchants.admin";
            if (!sender.hasPermission(permission)) {
                Messages.send(sender, settings(), "no-permission");
                return;
            }
        }
        switch (sub) {
            case "help" -> help(sender);
            case "info" -> info(sender);
            case "list" -> list(sender);
            case "enchanter", "tinkerer", "alchemist" -> openMenu(sender, sub);
            case "reload" -> reload(sender);
            case "give" -> give(sender, args);
            case "remove" -> remove(sender, args);
            case "clear" -> clear(sender, args);
            case "book" -> book(sender, args);
            case "randombook" -> randomBook(sender, args);
            case "dust" -> dust(sender, args);
            case "mysterydust" -> mysteryDust(sender, args);
            case "scroll" -> scroll(sender, args);
            case "orb" -> orb(sender, args);
            default -> help(sender);
        }
    }

    // ------------------------------------------------------------------ player commands

    private void help(CommandSender sender) {
        Messages.sendList(sender, settings(), "help");
        if (sender.hasPermission("rexcustomenchants.admin")) {
            Messages.sendList(sender, settings(), "admin-help");
        }
    }

    private void openMenu(CommandSender sender, String menu) {
        if (!(sender instanceof Player player)) {
            Messages.send(sender, settings(), "player-only");
            return;
        }
        String permission = "rexcustomenchants." + menu;
        if (!player.hasPermission(permission)) {
            Messages.send(player, settings(), "no-permission");
            return;
        }
        switch (menu) {
            case "enchanter" -> {
                if (!settings().enchanterEnabled) {
                    Messages.send(player, settings(), "menu-disabled");
                    return;
                }
                new EnchanterMenu(plugin, player).open();
            }
            case "tinkerer" -> {
                if (!settings().tinkererEnabled) {
                    Messages.send(player, settings(), "menu-disabled");
                    return;
                }
                new TinkererMenu(plugin, player).open();
            }
            case "alchemist" -> {
                if (!settings().alchemistEnabled) {
                    Messages.send(player, settings(), "menu-disabled");
                    return;
                }
                new AlchemistMenu(plugin, player).open();
            }
            default -> new ListMenu(plugin, player, 0, null).open();
        }
    }

    private void info(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            Messages.send(sender, settings(), "player-only");
            return;
        }
        ItemStack item = player.getInventory().getItemInMainHand();
        if (ItemService.isEmpty(item)) {
            Messages.send(player, settings(), "hold-item");
            return;
        }
        Map<String, Integer> enchants = plugin.items().enchants(item);
        if (enchants.isEmpty()) {
            Messages.send(player, settings(), "no-custom-enchants");
            return;
        }
        Messages.send(player, settings(), "info-header", Messages.of(
                "used", String.valueOf(plugin.items().usedSlots(item)),
                "max", String.valueOf(plugin.items().maxSlots(player, item))));
        for (Map.Entry<String, Integer> entry : enchants.entrySet()) {
            EnchantDefinition definition = plugin.registry().get(entry.getKey());
            if (definition == null) {
                continue;
            }
            Map<String, String> values = plugin.apply().values(definition, entry.getValue());
            player.sendMessage(Messages.component(settings().message("info-line"), values));
        }
    }

    private void list(CommandSender sender) {
        Messages.send(sender, settings(), "list-header", Messages.of("count",
                String.valueOf(plugin.registry().all().size())));
        for (EnchantDefinition definition : plugin.registry().sorted()) {
            Map<String, String> values = plugin.apply().values(definition, definition.maxLevel());
            sender.sendMessage(Messages.component(settings().message("list-line"), values));
        }
    }

    private void reload(CommandSender sender) {
        plugin.reload();
        Messages.send(sender, settings(), "reloaded", Messages.of(
                "count", String.valueOf(plugin.registry().all().size()),
                "rarities", String.valueOf(plugin.registry().rarities().size())));
        if (!plugin.registry().warnings().isEmpty()) {
            Messages.send(sender, settings(), "reload-warnings", Messages.of("count",
                    String.valueOf(plugin.registry().warnings().size())));
        }
    }

    // ------------------------------------------------------------------ admin: held item

    private void give(CommandSender sender, String[] args) {
        if (args.length < 3) {
            help(sender);
            return;
        }
        Player target = player(sender, args[1]);
        EnchantDefinition definition = enchant(sender, args[2]);
        if (target == null || definition == null) {
            return;
        }
        Integer level = args.length > 3 ? number(sender, args[3]) : Integer.valueOf(1);
        if (level == null) {
            return;
        }
        ItemStack item = target.getInventory().getItemInMainHand();
        if (ItemService.isEmpty(item)) {
            Messages.send(sender, settings(), "hold-item");
            return;
        }
        int clamped = Math.max(1, Math.min(level, me.rexsystems.rexCustomEnchants.core.EnchantCodec.MAX_LEVEL));
        Map<String, Integer> enchants = new LinkedHashMap<>(plugin.items().enchants(item));
        enchants.put(definition.id(), clamped);
        plugin.items().setEnchants(item, enchants);
        target.getInventory().setItemInMainHand(item);
        Map<String, String> values = plugin.apply().values(definition, clamped);
        values.put("player", Messages.plain(target.getName()));
        Messages.send(sender, settings(), "enchant-added", values);
    }

    private void remove(CommandSender sender, String[] args) {
        if (args.length < 3) {
            help(sender);
            return;
        }
        Player target = player(sender, args[1]);
        EnchantDefinition definition = enchant(sender, args[2]);
        if (target == null || definition == null) {
            return;
        }
        ItemStack item = target.getInventory().getItemInMainHand();
        Map<String, Integer> enchants = new LinkedHashMap<>(plugin.items().enchants(item));
        if (enchants.remove(definition.id()) == null) {
            Messages.send(sender, settings(), "no-custom-enchants");
            return;
        }
        plugin.items().setEnchants(item, enchants);
        target.getInventory().setItemInMainHand(item);
        Map<String, String> values = plugin.apply().values(definition, 1);
        values.put("player", Messages.plain(target.getName()));
        Messages.send(sender, settings(), "enchant-removed", values);
    }

    private void clear(CommandSender sender, String[] args) {
        if (args.length < 2) {
            help(sender);
            return;
        }
        Player target = player(sender, args[1]);
        if (target == null) {
            return;
        }
        ItemStack item = target.getInventory().getItemInMainHand();
        if (ItemService.isEmpty(item)) {
            Messages.send(sender, settings(), "hold-item");
            return;
        }
        plugin.items().setEnchants(item, Map.of());
        target.getInventory().setItemInMainHand(item);
        Messages.send(sender, settings(), "enchants-cleared", Messages.of("player", Messages.plain(target.getName())));
    }

    // ------------------------------------------------------------------ admin: items

    private void book(CommandSender sender, String[] args) {
        if (args.length < 3) {
            help(sender);
            return;
        }
        Player target = player(sender, args[1]);
        EnchantDefinition definition = enchant(sender, args[2]);
        if (target == null || definition == null) {
            return;
        }
        Integer level = args.length > 3 ? number(sender, args[3]) : Integer.valueOf(1);
        Integer success = args.length > 4 ? number(sender, args[4]) : null;
        Integer destroy = args.length > 5 ? number(sender, args[5]) : null;
        Integer amount = args.length > 6 ? number(sender, args[6]) : Integer.valueOf(1);
        if (level == null || amount == null || (args.length > 4 && success == null) || (args.length > 5 && destroy == null)) {
            return;
        }
        int lvl = Math.max(1, Math.min(level, definition.maxLevel()));
        ItemStack book = success == null
                ? plugin.specialItems().rollBook(definition, lvl)
                : plugin.specialItems().createBook(definition, lvl, clampPercent(success),
                destroy == null ? 0 : clampPercent(destroy));
        hand(sender, target, book, amount);
    }

    private void randomBook(CommandSender sender, String[] args) {
        if (args.length < 3) {
            help(sender);
            return;
        }
        Player target = player(sender, args[1]);
        Rarity rarity = rarity(sender, args[2]);
        Integer amount = args.length > 3 ? number(sender, args[3]) : Integer.valueOf(1);
        if (target == null || rarity == null || amount == null) {
            return;
        }
        int count = Math.max(1, Math.min(64, amount));
        for (int i = 0; i < count; i++) {
            ItemStack book = plugin.specialItems().randomBook(rarity.id());
            if (book == null) {
                Messages.send(sender, settings(), "unknown-rarity", Messages.of("rarity", Messages.plain(args[2])));
                return;
            }
            plugin.apply().give(target, book);
        }
        Messages.send(sender, settings(), "given", Messages.of("player", Messages.plain(target.getName()),
                "item", count + "x " + rarity.display() + " book"));
    }

    private void dust(CommandSender sender, String[] args) {
        if (args.length < 4) {
            help(sender);
            return;
        }
        Player target = player(sender, args[1]);
        String rarityId = args[2].toLowerCase(Locale.ROOT);
        Rarity rarity = rarityId.equals("any") ? null : rarity(sender, args[2]);
        Integer percent = number(sender, args[3]);
        Integer amount = args.length > 4 ? number(sender, args[4]) : Integer.valueOf(1);
        if (target == null || (rarity == null && !rarityId.equals("any")) || percent == null || amount == null) {
            return;
        }
        hand(sender, target, plugin.specialItems().createDust(rarity == null ? "any" : rarity.id(),
                clampPercent(percent)), amount);
    }

    private void mysteryDust(CommandSender sender, String[] args) {
        if (args.length < 3) {
            help(sender);
            return;
        }
        Player target = player(sender, args[1]);
        Rarity rarity = rarity(sender, args[2]);
        Integer amount = args.length > 3 ? number(sender, args[3]) : Integer.valueOf(1);
        if (target == null || rarity == null || amount == null) {
            return;
        }
        hand(sender, target, plugin.specialItems().createMysteryDust(rarity), amount);
    }

    private void scroll(CommandSender sender, String[] args) {
        if (args.length < 3) {
            help(sender);
            return;
        }
        Player target = player(sender, args[1]);
        SpecialType type = SpecialType.scroll(args[2]);
        if (type == null) {
            Messages.send(sender, settings(), "unknown-scroll");
            return;
        }
        Integer amount = args.length > 3 ? number(sender, args[3]) : Integer.valueOf(1);
        if (target == null || amount == null) {
            return;
        }
        hand(sender, target, plugin.specialItems().createScroll(type), amount);
    }

    private void orb(CommandSender sender, String[] args) {
        if (args.length < 3) {
            help(sender);
            return;
        }
        Player target = player(sender, args[1]);
        Integer slots = number(sender, args[2]);
        Integer amount = args.length > 3 ? number(sender, args[3]) : Integer.valueOf(1);
        if (target == null || slots == null || amount == null) {
            return;
        }
        hand(sender, target, plugin.specialItems().createOrb(slots), amount);
    }

    private void hand(CommandSender sender, Player target, ItemStack item, int amount) {
        int count = Math.max(1, Math.min(2304, amount));
        String name = item.getItemMeta().hasDisplayName()
                ? net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().serialize(item.getItemMeta().displayName())
                : item.getType().name();
        while (count > 0) {
            ItemStack stack = item.clone();
            int size = Math.min(count, stack.getMaxStackSize());
            stack.setAmount(size);
            count -= size;
            plugin.apply().give(target, stack);
        }
        Messages.send(sender, settings(), "given", Messages.of("player", Messages.plain(target.getName()),
                "item", Math.max(1, Math.min(2304, amount)) + "x " + name));
    }

    // ------------------------------------------------------------------ parsing

    private Player player(CommandSender sender, String name) {
        Player player = Bukkit.getPlayerExact(name);
        if (player == null) {
            Messages.send(sender, settings(), "player-not-found", Messages.of("player", Messages.plain(name)));
        }
        return player;
    }

    private EnchantDefinition enchant(CommandSender sender, String id) {
        EnchantDefinition definition = plugin.registry().get(id);
        if (definition == null) {
            Messages.send(sender, settings(), "unknown-enchant", Messages.of("enchant", Messages.plain(id)));
        }
        return definition;
    }

    private Rarity rarity(CommandSender sender, String id) {
        Rarity rarity = plugin.registry().rarity(id);
        if (rarity == null) {
            Messages.send(sender, settings(), "unknown-rarity", Messages.of("rarity", Messages.plain(id)));
        }
        return rarity;
    }

    private Integer number(CommandSender sender, String raw) {
        int value = Numbers.parseInt(raw, Integer.MIN_VALUE);
        if (value == Integer.MIN_VALUE || value < 0) {
            Messages.send(sender, settings(), "not-a-number", Messages.of("value", Messages.plain(raw)));
            return null;
        }
        return value;
    }

    private static int clampPercent(int value) {
        return Math.max(0, Math.min(100, value));
    }

    // ------------------------------------------------------------------ tab completion

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias,
                                      @NotNull String[] args) {
        if (!command.getName().equalsIgnoreCase("rexcustomenchants")) {
            return List.of();
        }
        boolean admin = sender.hasPermission("rexcustomenchants.admin");
        if (args.length == 1) {
            List<String> options = new ArrayList<>(PLAYER);
            if (admin) {
                options.addAll(ADMIN);
            } else if (sender.hasPermission("rexcustomenchants.reload")) {
                options.add("reload");
            }
            return filter(options.stream(), args[0]);
        }
        if (!admin) {
            return List.of();
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2 && !sub.equals("reload")) {
            return filter(Bukkit.getOnlinePlayers().stream().map(Player::getName), args[1]);
        }
        if (args.length == 3) {
            return switch (sub) {
                case "give", "remove", "book" -> filter(plugin.registry().all().stream().map(EnchantDefinition::id), args[2]);
                case "randombook", "mysterydust" -> filter(plugin.registry().rarities().keySet().stream(), args[2]);
                case "dust" -> filter(Stream.concat(Stream.of("any"), plugin.registry().rarities().keySet().stream()), args[2]);
                case "scroll" -> filter(Stream.of("white", "black", "transmog", "holy", "randomizer"), args[2]);
                case "orb" -> filter(Stream.of("1", "2", "3"), args[2]);
                default -> List.of();
            };
        }
        if (args.length == 4 && (sub.equals("give") || sub.equals("book"))) {
            EnchantDefinition definition = plugin.registry().get(args[2]);
            if (definition != null) {
                List<String> levels = new ArrayList<>();
                for (int i = 1; i <= definition.maxLevel(); i++) {
                    levels.add(String.valueOf(i));
                }
                return filter(levels.stream(), args[3]);
            }
        }
        return List.of();
    }

    private static List<String> filter(Stream<String> options, String typed) {
        String lower = typed.toLowerCase(Locale.ROOT);
        return options.filter(option -> option.toLowerCase(Locale.ROOT).startsWith(lower)).sorted()
                .collect(Collectors.toList());
    }
}
