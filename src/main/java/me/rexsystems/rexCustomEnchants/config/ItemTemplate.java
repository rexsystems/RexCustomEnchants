package me.rexsystems.rexCustomEnchants.config;

import java.util.List;

/** Material, model data, name and lore of a special item from config.yml. */
public record ItemTemplate(String material, int customModelData, String name, List<String> lore) {
}
