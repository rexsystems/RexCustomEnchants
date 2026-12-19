package me.rexsystems.rexCustomEnchants.util;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

/** Runs work on the right thread on both Paper and Folia. */
public final class SchedulerUtils {

    private static final boolean FOLIA = classExists("io.papermc.paper.threadedregions.RegionizedServer");

    private SchedulerUtils() {
    }

    public static boolean isFolia() {
        return FOLIA;
    }

    private static boolean classExists(String name) {
        try {
            Class.forName(name);
            return true;
        } catch (ClassNotFoundException ignored) {
            return false;
        }
    }

    public static void runSync(Plugin plugin, Runnable task) {
        if (plugin == null || task == null || !plugin.isEnabled()) {
            return;
        }
        Bukkit.getGlobalRegionScheduler().run(plugin, scheduledTask -> task.run());
    }

    public static ScheduledTask runSyncTimer(Plugin plugin, Runnable task, long delayTicks, long periodTicks) {
        return Bukkit.getGlobalRegionScheduler().runAtFixedRate(plugin, scheduledTask -> task.run(),
                Math.max(1L, delayTicks), Math.max(1L, periodTicks));
    }

    public static void runAtLocation(Plugin plugin, Location location, Runnable task) {
        if (plugin == null || task == null || !plugin.isEnabled()) {
            return;
        }
        if (location == null || location.getWorld() == null) {
            runSync(plugin, task);
            return;
        }
        Bukkit.getRegionScheduler().run(plugin, location, scheduledTask -> task.run());
    }

    public static void runAtLocationLater(Plugin plugin, Location location, Runnable task, long delayTicks) {
        if (plugin == null || task == null || location == null || location.getWorld() == null || !plugin.isEnabled()) {
            return;
        }
        Bukkit.getRegionScheduler().runDelayed(plugin, location, scheduledTask -> task.run(), Math.max(1L, delayTicks));
    }

    /** Runs on the entity's own thread; does nothing once the entity is gone. */
    public static void runForEntity(Plugin plugin, Entity entity, Runnable task) {
        if (entity == null || task == null || plugin == null || !plugin.isEnabled()) {
            return;
        }
        entity.getScheduler().run(plugin, scheduledTask -> task.run(), null);
    }

    public static void runForEntityLater(Plugin plugin, Entity entity, Runnable task, long delayTicks) {
        if (entity == null || task == null || plugin == null || !plugin.isEnabled()) {
            return;
        }
        entity.getScheduler().runDelayed(plugin, scheduledTask -> task.run(), null, Math.max(1L, delayTicks));
    }

    public static ScheduledTask runForEntityTimer(Plugin plugin, Entity entity, java.util.function.Consumer<ScheduledTask> task,
                                                  Runnable retired, long delayTicks, long periodTicks) {
        if (entity == null || task == null || plugin == null || !plugin.isEnabled()) {
            return null;
        }
        return entity.getScheduler().runAtFixedRate(plugin, task, retired, Math.max(1L, delayTicks),
                Math.max(1L, periodTicks));
    }
}
