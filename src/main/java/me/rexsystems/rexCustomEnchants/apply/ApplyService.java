package me.rexsystems.rexCustomEnchants.apply;

import me.rexsystems.rexCustomEnchants.RexCustomEnchants;
import me.rexsystems.rexCustomEnchants.api.event.EnchantApplyEvent;
import me.rexsystems.rexCustomEnchants.config.Settings;
import me.rexsystems.rexCustomEnchants.core.ApplyRules;
import me.rexsystems.rexCustomEnchants.core.BookRoll;
import me.rexsystems.rexCustomEnchants.core.EnchantDefinition;
import me.rexsystems.rexCustomEnchants.core.ItemGroups;
import me.rexsystems.rexCustomEnchants.core.LoreLayout;
import me.rexsystems.rexCustomEnchants.core.Rarity;
import me.rexsystems.rexCustomEnchants.item.ItemService;
import me.rexsystems.rexCustomEnchants.item.SpecialItems;
import me.rexsystems.rexCustomEnchants.item.SpecialType;
import me.rexsystems.rexCustomEnchants.util.Messages;
import me.rexsystems.rexCustomEnchants.util.Sounds;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * What happens when a player drops a book, dust, scroll or orb onto an item.
 * Every method returns the new cursor and target, so the caller writes both
 * back at once and nothing can be duplicated.
 */
public final class ApplyService {

    /** The new cursor and target after a use. {@code handled} false means "not ours, let the click through". */
    public record Outcome(boolean handled, ItemStack cursor, ItemStack target) {
        static Outcome pass() {
            return new Outcome(false, null, null);
        }

        static Outcome keep(ItemStack cursor, ItemStack target) {
            return new Outcome(true, cursor, target);
        }
    }

    private final RexCustomEnchants plugin;

    public ApplyService(RexCustomEnchants plugin) {
        this.plugin = plugin;
    }

    private ItemService items() {
        return plugin.items();
    }

    private SpecialItems special() {
        return plugin.specialItems();
    }

    private Settings settings() {
        return plugin.settings();
    }

    public Outcome use(Player player, ItemStack cursor, ItemStack target) {
        if (ItemService.isEmpty(cursor) || ItemService.isEmpty(target)) {
            return Outcome.pass();
        }
        SpecialType type = special().type(cursor);
        if (type == null || type == SpecialType.MYSTERY_DUST) {
            return Outcome.pass();
        }
        SpecialType targetType = special().type(target);
        boolean targetIsBook = targetType == SpecialType.BOOK;
        if (type == SpecialType.DUST || type == SpecialType.RANDOMIZER_SCROLL) {
            if (!targetIsBook) {
                return Outcome.pass();
            }
        } else if (targetType != null || items().group(target) == null) {
            // Books and scrolls only go on real gear.
            return Outcome.pass();
        }
        if (!player.hasPermission("rexcustomenchants.use")) {
            Messages.send(player, settings(), "no-permission");
            return Outcome.keep(cursor, target);
        }
        if (target.getAmount() > 1) {
            Messages.send(player, settings(), "stacked");
            return Outcome.keep(cursor, target);
        }
        return switch (type) {
            case BOOK -> applyBook(player, cursor, target);
            case DUST -> applyDust(player, cursor, target);
            case RANDOMIZER_SCROLL -> randomize(player, cursor, target);
            case WHITE_SCROLL -> whiteScroll(player, cursor, target);
            case HOLY_SCROLL -> holyScroll(player, cursor, target);
            case BLACK_SCROLL -> blackScroll(player, cursor, target);
            case TRANSMOG_SCROLL -> transmog(player, cursor, target);
            case ORB -> orb(player, cursor, target);
            default -> Outcome.pass();
        };
    }

    // ------------------------------------------------------------------ books

    private Outcome applyBook(Player player, ItemStack cursor, ItemStack target) {
        SpecialItems.Book book = special().book(cursor);
        EnchantDefinition definition = book == null ? null : plugin.registry().get(book.enchant());
        if (definition == null) {
            Messages.send(player, settings(), "unknown-enchant", Messages.of("enchant",
                    Messages.plain(book == null ? "?" : book.enchant())));
            return Outcome.keep(cursor, target);
        }
        Map<String, String> values = values(definition, book.level());
        Map<String, Integer> existing = items().enchants(target);
        ApplyRules.Check check = ApplyRules.check(items().group(target), existing, definition, book.level(),
                items().maxSlots(player, target), settings().combineSameLevel, plugin.registry()::get);
        if (!check.allowed()) {
            refuse(player, check, definition, values);
            return Outcome.keep(cursor, target);
        }
        values.put("level", LoreLayout.levelText(check.resultLevel(), definition.maxLevel(), settings().lore));

        EnchantApplyEvent event = new EnchantApplyEvent(player, target.clone(), definition, check.resultLevel(),
                book.success(), book.destroy());
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return Outcome.keep(cursor, target);
        }
        ItemStack newCursor = takeOne(cursor);
        BookRoll.Outcome roll = BookRoll.outcome(event.getSuccess(), event.getDestroy(), ThreadLocalRandom.current());
        switch (roll) {
            case SUCCESS -> {
                Map<String, Integer> updated = new LinkedHashMap<>(existing);
                updated.put(definition.id(), check.resultLevel());
                items().setEnchants(target, updated);
                Messages.send(player, settings(), check.usesSlot() ? "applied" : "upgraded", values);
                Sounds.play(player, settings().sound("success"));
                return Outcome.keep(newCursor, target);
            }
            case FAIL -> {
                if (settings().failureRemovesSlot && items().maxSlots(player, target) > 1) {
                    items().setBonusSlots(target, items().bonusSlots(target) - 1);
                    Messages.send(player, settings(), "failed-slot", values);
                } else {
                    Messages.send(player, settings(), "failed", values);
                }
                Sounds.play(player, settings().sound("fail"));
                return Outcome.keep(newCursor, target);
            }
            default -> {
                if (items().isProtected(target)) {
                    items().setFlag(target, plugin.keys().protectedFlag, false);
                    Messages.send(player, settings(), "saved-by-scroll", values);
                    Sounds.play(player, settings().sound("fail"));
                    return Outcome.keep(newCursor, target);
                }
                Messages.send(player, settings(), "destroyed", values);
                Sounds.play(player, settings().sound("destroy"));
                return Outcome.keep(newCursor, null);
            }
        }
    }

    private void refuse(Player player, ApplyRules.Check check, EnchantDefinition definition, Map<String, String> values) {
        String key = switch (check.result()) {
            case WRONG_ITEM -> "wrong-item";
            case TOO_HIGH -> "too-high";
            case ALREADY_HAS -> "already-has";
            case CONFLICT -> "conflict";
            case NO_SLOTS -> "no-slots";
            default -> "disabled";
        };
        if (check.result() == ApplyRules.Result.ALREADY_HAS) {
            values.put("level", LoreLayout.levelText(check.resultLevel(), definition.maxLevel(), settings().lore));
        }
        if (check.conflictWith() != null) {
            EnchantDefinition other = plugin.registry().get(check.conflictWith());
            Rarity rarity = other == null ? null : plugin.registry().rarity(other.rarity());
            values.put("other", other == null ? check.conflictWith()
                    : (rarity == null ? "" : rarity.color()) + other.name());
        }
        Messages.send(player, settings(), key, values);
        Sounds.play(player, settings().sound("fail"));
    }

    // ------------------------------------------------------------------ dust

    private Outcome applyDust(Player player, ItemStack cursor, ItemStack target) {
        SpecialItems.Book book = special().book(target);
        EnchantDefinition definition = book == null ? null : plugin.registry().get(book.enchant());
        if (definition == null) {
            return Outcome.keep(cursor, target);
        }
        String dustRarity = special().rarityOf(cursor);
        if (dustRarity != null && !dustRarity.equals("any") && !dustRarity.equals(definition.rarity())) {
            Rarity rarity = plugin.registry().rarity(dustRarity);
            Messages.send(player, settings(), "dust-wrong-rarity", Messages.of(
                    "color", rarity == null ? "" : rarity.color(), "rarity", rarity == null ? dustRarity : rarity.name()));
            return Outcome.keep(cursor, target);
        }
        if (book.success() >= 100) {
            Messages.send(player, settings(), "dust-full");
            return Outcome.keep(cursor, target);
        }
        int success = BookRoll.addDust(book.success(), special().percentOf(cursor));
        ItemStack newBook = special().withChances(target, success, book.destroy());
        Messages.send(player, settings(), "dust-applied", Messages.of("success", String.valueOf(success)));
        Sounds.play(player, settings().sound("success"));
        return Outcome.keep(takeOne(cursor), newBook);
    }

    private Outcome randomize(Player player, ItemStack cursor, ItemStack target) {
        SpecialItems.Book book = special().book(target);
        EnchantDefinition definition = book == null ? null : plugin.registry().get(book.enchant());
        Rarity rarity = definition == null ? null : plugin.registry().rarity(definition.rarity());
        if (rarity == null) {
            return Outcome.keep(cursor, target);
        }
        int success = BookRoll.percent(rarity.successMin(), rarity.successMax(), ThreadLocalRandom.current());
        ItemStack newBook = special().withChances(target, success, book.destroy());
        Messages.send(player, settings(), "randomizer-applied", Messages.of("success", String.valueOf(success)));
        Sounds.play(player, settings().sound("success"));
        return Outcome.keep(takeOne(cursor), newBook);
    }

    // ------------------------------------------------------------------ scrolls

    private Outcome whiteScroll(Player player, ItemStack cursor, ItemStack target) {
        if (items().isProtected(target)) {
            Messages.send(player, settings(), "white-already");
            return Outcome.keep(cursor, target);
        }
        items().setFlag(target, plugin.keys().protectedFlag, true);
        Messages.send(player, settings(), "white-applied");
        Sounds.play(player, settings().sound("success"));
        return Outcome.keep(takeOne(cursor), target);
    }

    private Outcome holyScroll(Player player, ItemStack cursor, ItemStack target) {
        if (items().isHoly(target)) {
            Messages.send(player, settings(), "holy-already");
            return Outcome.keep(cursor, target);
        }
        items().setFlag(target, plugin.keys().holy, true);
        Messages.send(player, settings(), "holy-applied");
        Sounds.play(player, settings().sound("success"));
        return Outcome.keep(takeOne(cursor), target);
    }

    private Outcome blackScroll(Player player, ItemStack cursor, ItemStack target) {
        Map<String, Integer> existing = items().enchants(target);
        List<String> known = new ArrayList<>();
        for (String id : existing.keySet()) {
            if (plugin.registry().get(id) != null) {
                known.add(id);
            }
        }
        if (known.isEmpty()) {
            Messages.send(player, settings(), "black-empty");
            return Outcome.keep(cursor, target);
        }
        String id = known.get(ThreadLocalRandom.current().nextInt(known.size()));
        EnchantDefinition definition = plugin.registry().get(id);
        int level = Math.min(existing.get(id), definition.maxLevel());
        Map<String, Integer> updated = new LinkedHashMap<>(existing);
        updated.remove(id);
        items().setEnchants(target, updated);
        give(player, special().createBook(definition, level, settings().blackSuccess, settings().blackDestroy));
        Messages.send(player, settings(), "black-applied", values(definition, level));
        Sounds.play(player, settings().sound("success"));
        return Outcome.keep(takeOne(cursor), target);
    }

    private Outcome transmog(Player player, ItemStack cursor, ItemStack target) {
        if (!items().hasEnchants(target)) {
            Messages.send(player, settings(), "no-custom-enchants");
            return Outcome.keep(cursor, target);
        }
        items().setFlag(target, plugin.keys().sorted, true);
        Messages.send(player, settings(), "transmog-applied");
        Sounds.play(player, settings().sound("success"));
        return Outcome.keep(takeOne(cursor), target);
    }

    private Outcome orb(Player player, ItemStack cursor, ItemStack target) {
        int bonus = items().bonusSlots(target);
        int cap = Math.max(0, settings().slotsMax - settings().slotsDefault);
        int fresh = Math.min(cap, bonus + special().slotsOf(cursor));
        if (fresh <= bonus) {
            Messages.send(player, settings(), "orb-full");
            return Outcome.keep(cursor, target);
        }
        items().setBonusSlots(target, fresh);
        Messages.send(player, settings(), "orb-applied", Messages.of("slots",
                String.valueOf(items().maxSlots(player, target))));
        Sounds.play(player, settings().sound("success"));
        return Outcome.keep(takeOne(cursor), target);
    }

    // ------------------------------------------------------------------ mystery dust

    /** Opens one mystery dust. Returns the leftover stack (or null) and gives the dust. */
    public ItemStack openMysteryDust(Player player, ItemStack mystery) {
        String rarityId = special().rarityOf(mystery);
        Rarity rarity = plugin.registry().rarity(rarityId);
        if (rarity == null) {
            return mystery;
        }
        int percent = BookRoll.percent(rarity.dustMin(), rarity.dustMax(), ThreadLocalRandom.current());
        give(player, special().createDust(rarity.id(), Math.max(1, percent)));
        Messages.send(player, settings(), "dust-revealed", Messages.of("color", rarity.color(), "rarity", rarity.name(),
                "percent", String.valueOf(percent)));
        Sounds.play(player, settings().sound("success"));
        return takeOne(mystery);
    }

    // ------------------------------------------------------------------ helpers

    public Map<String, String> values(EnchantDefinition definition, int level) {
        Rarity rarity = plugin.registry().rarity(definition.rarity());
        Map<String, String> values = new java.util.HashMap<>();
        values.put("color", rarity == null ? "" : rarity.color());
        values.put("rarity", rarity == null ? definition.rarity() : rarity.name());
        values.put("name", definition.name());
        values.put("id", definition.id());
        values.put("level", LoreLayout.levelText(level, definition.maxLevel(), settings().lore));
        values.put("max_level", String.valueOf(definition.maxLevel()));
        values.put("applies", String.join(", ", ItemGroups.describe(definition.groups())));
        return values;
    }

    public static ItemStack takeOne(ItemStack stack) {
        if (stack == null || stack.getAmount() <= 1) {
            return null;
        }
        ItemStack copy = stack.clone();
        copy.setAmount(stack.getAmount() - 1);
        return copy;
    }

    /** Gives an item, dropping what doesn't fit. Returns true when something dropped. */
    public boolean give(Player player, ItemStack item) {
        if (ItemService.isEmpty(item)) {
            return false;
        }
        boolean dropped = false;
        for (ItemStack rest : player.getInventory().addItem(item).values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), rest);
            dropped = true;
        }
        if (dropped) {
            Messages.send(player, settings(), "inventory-full");
        }
        return dropped;
    }
}
