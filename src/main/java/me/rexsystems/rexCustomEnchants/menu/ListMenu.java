package me.rexsystems.rexCustomEnchants.menu;

import me.rexsystems.rexCustomEnchants.RexCustomEnchants;
import me.rexsystems.rexCustomEnchants.core.EnchantDefinition;
import me.rexsystems.rexCustomEnchants.core.ItemGroups;
import me.rexsystems.rexCustomEnchants.core.Rarity;
import me.rexsystems.rexCustomEnchants.item.SpecialItems;
import me.rexsystems.rexCustomEnchants.util.Sounds;
import me.rexsystems.rexCustomEnchants.util.TextParser;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Every custom enchant, paged, with a rarity filter. */
public final class ListMenu extends Menu {

    private static final int PAGE_SIZE = 45;
    private static final int PREVIOUS = 45;
    private static final int FILTER = 49;
    private static final int NEXT = 53;

    private final int page;
    private final String rarity;
    private final List<EnchantDefinition> shown;

    public ListMenu(RexCustomEnchants plugin, Player player, int page, String rarity) {
        super(plugin, player);
        this.rarity = rarity;
        List<EnchantDefinition> all = new ArrayList<>();
        for (EnchantDefinition definition : plugin.registry().sorted()) {
            if (definition.enabled() && (rarity == null || definition.rarity().equals(rarity))) {
                all.add(definition);
            }
        }
        int pages = Math.max(1, (all.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        this.page = Math.max(0, Math.min(page, pages - 1));
        this.shown = all.subList(this.page * PAGE_SIZE, Math.min(all.size(), (this.page + 1) * PAGE_SIZE));
        ConfigurationSection section = plugin.settings().menu("list");
        create(6, section.getString("title", "Custom enchants").replace("{page}", String.valueOf(this.page + 1))
                .replace("{pages}", String.valueOf(pages)));
        render(pages);
    }

    private void render(int pages) {
        ConfigurationSection section = plugin.settings().menu("list");
        ItemStack filler = filler();
        for (int i = PAGE_SIZE; i < 54; i++) {
            inventory.setItem(i, filler);
        }
        boolean admin = player.hasPermission("rexcustomenchants.admin");
        for (int i = 0; i < shown.size(); i++) {
            inventory.setItem(i, entry(shown.get(i), section, admin));
        }
        if (page > 0) {
            inventory.setItem(PREVIOUS, icon(Material.ARROW, section.getString("previous", "Previous"), List.of(), Map.of()));
        }
        if (page < pages - 1) {
            inventory.setItem(NEXT, icon(Material.ARROW, section.getString("next", "Next"), List.of(), Map.of()));
        }
        Rarity current = rarity == null ? null : plugin.registry().rarity(rarity);
        String label = current == null ? section.getString("filter-all", "All") : current.display();
        inventory.setItem(FILTER, icon(Material.HOPPER, section.getString("filter", "Rarity: {rarity}"),
                List.of(section.getString("filter-hint", "")), Map.of("rarity", label)));
    }

    private ItemStack entry(EnchantDefinition definition, ConfigurationSection section, boolean admin) {
        Rarity r = plugin.registry().rarity(definition.rarity());
        Material material = SpecialItems.material(r == null ? "ENCHANTED_BOOK" : r.material(), Material.ENCHANTED_BOOK);
        ItemStack item = new ItemStack(material);
        Map<String, String> values = Map.of(
                "color", r == null ? "" : r.color(),
                "rarity", r == null ? definition.rarity() : r.name(),
                "name", definition.name(),
                "max_level", String.valueOf(definition.maxLevel()),
                "applies", String.join(", ", ItemGroups.describe(definition.groups())));
        String descriptionFormat = section.getString("description-format", "<!italic><gray>{line}");
        item.editMeta(meta -> {
            meta.displayName(TextParser.parse("<!italic>" + values.get("color") + "<bold>" + definition.name()));
            List<Component> lore = new ArrayList<>();
            for (String line : section.getStringList("item-lore")) {
                if (line.contains("{description}")) {
                    for (String desc : definition.describe(definition.maxLevel())) {
                        lore.add(TextParser.parse(descriptionFormat.replace("{line}", desc)));
                    }
                    continue;
                }
                lore.add(TextParser.parse(fill(line, values)));
            }
            if (admin) {
                lore.add(Component.empty());
                lore.add(TextParser.parse(section.getString("admin-hint", "")));
            }
            meta.lore(lore);
            meta.setEnchantmentGlintOverride(true);
            meta.addItemFlags(ItemFlag.values());
        });
        return item;
    }

    @Override
    public void onClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (event.getClickedInventory() != inventory) {
            return;
        }
        int slot = event.getSlot();
        if (slot == PREVIOUS && page > 0) {
            Sounds.play(player, plugin.settings().sound("click"));
            new ListMenu(plugin, player, page - 1, rarity).open();
        } else if (slot == NEXT) {
            Sounds.play(player, plugin.settings().sound("click"));
            new ListMenu(plugin, player, page + 1, rarity).open();
        } else if (slot == FILTER) {
            Sounds.play(player, plugin.settings().sound("click"));
            new ListMenu(plugin, player, 0, nextRarity()).open();
        } else if (slot < shown.size() && event.getClick() == ClickType.RIGHT
                && player.hasPermission("rexcustomenchants.admin")) {
            EnchantDefinition definition = shown.get(slot);
            plugin.apply().give(player, plugin.specialItems().createBook(definition, definition.maxLevel(), 100, 0));
            Sounds.play(player, plugin.settings().sound("buy"));
        }
    }

    private String nextRarity() {
        List<String> ids = new ArrayList<>(plugin.registry().rarities().keySet());
        if (rarity == null) {
            return ids.isEmpty() ? null : ids.get(0);
        }
        int index = ids.indexOf(rarity);
        return index < 0 || index + 1 >= ids.size() ? null : ids.get(index + 1);
    }
}
