package me.rexsystems.rexCustomEnchants.util;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.entity.Player;

public final class Sounds {

    private Sounds() {
    }

    /** Plays a sound by its key, like minecraft:block.anvil.land. Blank or bad keys play nothing. */
    public static void play(Player player, String key) {
        if (player == null || key == null || key.isBlank()) {
            return;
        }
        try {
            player.playSound(Sound.sound(Key.key(key.trim().toLowerCase(java.util.Locale.ROOT)), Sound.Source.MASTER, 1f, 1f));
        } catch (Exception ignored) {
            // bad key in config
        }
    }
}
