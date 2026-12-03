package com.vortex.blackjack.table;

import com.vortex.blackjack.config.ConfigManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * When features.hide-other-players is on, hides from every seated player the
 * players near their table who are not seated at it, so passers-by cannot
 * stand in front of the cards. Players at the same table stay visible.
 * <p>
 * Uses the plugin-scoped {@link Player#hidePlayer(Plugin, Player)}, so it
 * never reveals a player another plugin (such as a vanish plugin) has hidden.
 */
public final class SeatedPlayerVisibility {
    private static final long PERIOD_TICKS = 10L;

    private final Plugin plugin;
    private final TableManager tableManager;
    private final ConfigManager configManager;
    // viewer -> players this class has hidden from them
    private final Map<UUID, Set<UUID>> hidden = new HashMap<>();
    private BukkitTask task;

    public SeatedPlayerVisibility(Plugin plugin, TableManager tableManager, ConfigManager configManager) {
        this.plugin = plugin;
        this.tableManager = tableManager;
        this.configManager = configManager;
    }

    public void start() {
        stop();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::update, PERIOD_TICKS, PERIOD_TICKS);
    }

    /** Stops updating and shows every player this class hid. */
    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (Map.Entry<UUID, Set<UUID>> entry : hidden.entrySet()) {
            Player viewer = Bukkit.getPlayer(entry.getKey());
            if (viewer == null) {
                continue;
            }
            for (UUID targetId : entry.getValue()) {
                Player target = Bukkit.getPlayer(targetId);
                if (target != null) {
                    viewer.showPlayer(plugin, target);
                }
            }
        }
        hidden.clear();
    }

    /** Forgets a player who left: the server drops their hidden list itself. */
    public void forget(Player player) {
        hidden.remove(player.getUniqueId());
    }

    private void update() {
        boolean enabled = configManager.isHideOtherPlayersEnabled();
        double radius = configManager.getHideOtherPlayersRadius();
        double radiusSquared = radius * radius;

        for (Player viewer : Bukkit.getOnlinePlayers()) {
            BlackjackTable table = enabled ? tableManager.getPlayerTable(viewer) : null;
            Set<UUID> shouldHide = new HashSet<>();
            if (table != null) {
                Location center = table.getCenterLocation();
                for (Player target : Bukkit.getOnlinePlayers()) {
                    if (target == viewer || tableManager.getPlayerTable(target) == table) {
                        continue;
                    }
                    if (target.getWorld().equals(center.getWorld())
                            && target.getLocation().distanceSquared(center) <= radiusSquared) {
                        shouldHide.add(target.getUniqueId());
                    }
                }
            }

            Set<UUID> current = hidden.computeIfAbsent(viewer.getUniqueId(), id -> new HashSet<>());
            Iterator<UUID> it = current.iterator();
            while (it.hasNext()) {
                UUID targetId = it.next();
                if (shouldHide.contains(targetId)) {
                    continue;
                }
                Player target = Bukkit.getPlayer(targetId);
                if (target != null) {
                    viewer.showPlayer(plugin, target);
                    it.remove();
                }
                // An offline target stays listed: the viewer keeps hiding them
                // until they return, and is then shown them here.
            }
            for (UUID targetId : shouldHide) {
                if (current.add(targetId)) {
                    Player target = Bukkit.getPlayer(targetId);
                    if (target != null) {
                        viewer.hidePlayer(plugin, target);
                    }
                }
            }
            if (current.isEmpty()) {
                hidden.remove(viewer.getUniqueId());
            }
        }
    }
}
