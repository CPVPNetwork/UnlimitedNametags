package org.alexdev.unlimitednametags.listeners;

import org.alexdev.unlimitednametags.UnlimitedNameTags;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Keeps {@link TrackerManager} in sync with who can see whom by polling
 * {@link Player#getTrackedBy()} every few ticks.
 * <p>
 * This replaces Paper's PlayerTrackEntityEvent, which fires in the middle of the
 * server's entity tracker tick; spawning/removing nametag displays from inside it
 * could crash the server. Polling runs outside the tracker tick, on the main thread
 * (or on each target's region thread on Folia), so it is safe on Spigot, Paper and Folia.
 */
public class TrackerListener implements Listener {

    private static final long PERIOD_TICKS = 5L;

    private final UnlimitedNameTags plugin;

    public TrackerListener(@NotNull UnlimitedNameTags plugin) {
        this.plugin = plugin;
        startCheckTask();
    }

    private void startCheckTask() {
        plugin.getTaskScheduler().runTaskTimer(() -> {
            for (Player target : Bukkit.getOnlinePlayers()) {
                if (plugin.isFolia()) {
                    // getTrackedBy() must be read on the thread that owns the target
                    plugin.getTaskScheduler().runTask(target, () -> syncViewers(target));
                } else {
                    syncViewers(target);
                }
            }
        }, 1L, PERIOD_TICKS);
    }

    private void syncViewers(@NotNull Player target) {
        if (!target.isOnline()) {
            return;
        }

        final Set<Player> current = new HashSet<>(target.getTrackedBy());
        current.remove(target);

        final List<Player> cached = plugin.getTrackerManager().getWhoTracks(target);

        for (Player viewer : cached) {
            if (!current.contains(viewer)) {
                plugin.getTrackerManager().handleRemove(viewer, target);
            }
        }

        final Set<Player> cachedSet = new HashSet<>(cached);
        for (Player viewer : current) {
            if (!cachedSet.contains(viewer) && viewer.isOnline()) {
                plugin.getTrackerManager().handleAdd(viewer, target);
            }
        }
    }

    @EventHandler
    public void onQuit(@NotNull PlayerQuitEvent event) {
        plugin.getTrackerManager().handleQuit(event.getPlayer());
    }

}
