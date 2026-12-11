package com.vortex.blackjack.table;

import com.vortex.blackjack.config.ConfigManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SeatedPlayerVisibilityTest {

    private final Plugin plugin = mock(Plugin.class);
    private final TableManager tableManager = mock(TableManager.class);
    private final ConfigManager config = mock(ConfigManager.class);
    private final World world = mock(World.class);
    private final World otherWorld = mock(World.class);
    private final BlackjackTable table = mock(BlackjackTable.class);
    private final BlackjackTable otherTable = mock(BlackjackTable.class);
    private final BukkitTask task = mock(BukkitTask.class);

    private final List<Player> online = new ArrayList<>();
    private final Map<UUID, Player> byId = new HashMap<>();
    private MockedStatic<Bukkit> bukkit;
    private SeatedPlayerVisibility visibility;
    private Runnable tick;

    @BeforeEach
    void setUp() {
        when(config.isHideOtherPlayersEnabled()).thenReturn(true);
        when(config.getHideOtherPlayersRadius()).thenReturn(32.0);
        when(table.getCenterLocation()).thenReturn(new Location(world, 0, 64, 0));
        when(otherTable.getCenterLocation()).thenReturn(new Location(world, 10, 64, 0));

        BukkitScheduler scheduler = mock(BukkitScheduler.class);
        when(scheduler.runTaskTimer(any(Plugin.class), any(Runnable.class), anyLong(), anyLong())).thenReturn(task);

        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
        bukkit.when(Bukkit::getOnlinePlayers).thenAnswer(i -> new ArrayList<>(online));
        bukkit.when(() -> Bukkit.getPlayer(any(UUID.class))).thenAnswer(i -> byId.get(i.<UUID>getArgument(0)));

        visibility = new SeatedPlayerVisibility(plugin, tableManager, config);
        visibility.start();
        ArgumentCaptor<Runnable> captor = ArgumentCaptor.forClass(Runnable.class);
        verify(scheduler).runTaskTimer(eq(plugin), captor.capture(), eq(10L), eq(10L));
        tick = captor.getValue();
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    private Player player(World w, double x, BlackjackTable seatedAt) {
        Player p = mock(Player.class);
        UUID id = UUID.randomUUID();
        when(p.getUniqueId()).thenReturn(id);
        when(p.getWorld()).thenReturn(w);
        when(p.getLocation()).thenAnswer(i -> new Location(w, x, 64, 0));
        when(tableManager.getPlayerTable(p)).thenReturn(seatedAt);
        online.add(p);
        byId.put(id, p);
        return p;
    }

    private void goOffline(Player p) {
        online.remove(p);
        byId.remove(p.getUniqueId());
    }

    @Test
    void hidesNearbyPlayersNotAtTheSameTable() {
        Player viewer = player(world, 0, table);
        Player tablemate = player(world, 1, table);
        Player passerBy = player(world, 2, null);
        Player atOtherTable = player(world, 10, otherTable);
        Player farAway = player(world, 100, null);
        Player otherWorldPlayer = player(otherWorld, 0, null);

        tick.run();

        verify(viewer).hidePlayer(plugin, passerBy);
        verify(viewer).hidePlayer(plugin, atOtherTable);
        verify(viewer, never()).hidePlayer(plugin, tablemate);
        verify(viewer, never()).hidePlayer(plugin, farAway);
        verify(viewer, never()).hidePlayer(plugin, otherWorldPlayer);
        verify(viewer, never()).hidePlayer(plugin, viewer);
        // Players who are not seated never hide anyone.
        verify(passerBy, never()).hidePlayer(any(Plugin.class), any(Player.class));
    }

    @Test
    void radiusIsInclusiveAndConfigurable() {
        when(config.getHideOtherPlayersRadius()).thenReturn(5.0);
        Player viewer = player(world, 0, table);
        Player onEdge = player(world, 5, null);
        Player outside = player(world, 5.01, null);

        tick.run();

        verify(viewer).hidePlayer(plugin, onEdge);
        verify(viewer, never()).hidePlayer(plugin, outside);
    }

    @Test
    void hidesOnlyOnceWhileThePlayerStaysNearby() {
        Player viewer = player(world, 0, table);
        Player passerBy = player(world, 2, null);

        tick.run();
        tick.run();
        tick.run();

        verify(viewer, times(1)).hidePlayer(plugin, passerBy);
        verify(viewer, never()).showPlayer(any(Plugin.class), any(Player.class));
    }

    @Test
    void showsAPlayerWhoWalksAway() {
        Player viewer = player(world, 0, table);
        double[] x = {2};
        Player walker = player(world, 0, null);
        when(walker.getLocation()).thenAnswer(i -> new Location(world, x[0], 64, 0));

        tick.run();
        verify(viewer).hidePlayer(plugin, walker);

        x[0] = 50;
        tick.run();
        verify(viewer).showPlayer(plugin, walker);
    }

    @Test
    void showsEveryoneWhenTheViewerLeavesTheTable() {
        Player viewer = player(world, 0, table);
        Player passerBy = player(world, 2, null);
        tick.run();

        when(tableManager.getPlayerTable(viewer)).thenReturn(null);
        tick.run();

        verify(viewer).showPlayer(plugin, passerBy);
    }

    @Test
    void showsEveryoneWhenTheFeatureIsTurnedOff() {
        Player viewer = player(world, 0, table);
        Player passerBy = player(world, 2, null);
        tick.run();

        when(config.isHideOtherPlayersEnabled()).thenReturn(false);
        tick.run();

        verify(viewer).showPlayer(plugin, passerBy);
    }

    @Test
    void nothingIsHiddenWhileTheFeatureIsOff() {
        when(config.isHideOtherPlayersEnabled()).thenReturn(false);
        Player viewer = player(world, 0, table);
        player(world, 2, null);

        tick.run();

        verify(viewer, never()).hidePlayer(any(Plugin.class), any(Player.class));
    }

    @Test
    void anOfflinePlayerIsShownAfterReturningAway() {
        Player viewer = player(world, 0, table);
        double[] x = {2};
        Player leaver = player(world, 0, null);
        when(leaver.getLocation()).thenAnswer(i -> new Location(world, x[0], 64, 0));
        tick.run();
        verify(viewer).hidePlayer(plugin, leaver);

        goOffline(leaver);
        tick.run();
        verify(viewer, never()).showPlayer(any(Plugin.class), any(Player.class));

        // Back online, but far from the table now.
        x[0] = 50;
        online.add(leaver);
        byId.put(leaver.getUniqueId(), leaver);
        tick.run();
        verify(viewer).showPlayer(plugin, leaver);
    }

    @Test
    void stopCancelsTheTaskAndShowsEveryHiddenPlayer() {
        Player viewer = player(world, 0, table);
        Player a = player(world, 2, null);
        Player b = player(world, 3, null);
        tick.run();

        visibility.stop();

        verify(task).cancel();
        verify(viewer).showPlayer(plugin, a);
        verify(viewer).showPlayer(plugin, b);

        // Nothing left to show a second time.
        clearInvocations(viewer);
        visibility.stop();
        verify(viewer, never()).showPlayer(any(Plugin.class), any(Player.class));
    }

    @Test
    void forgottenViewerIsNotTouchedOnStop() {
        Player viewer = player(world, 0, table);
        player(world, 2, null);
        tick.run();

        visibility.forget(viewer);
        visibility.stop();

        verify(viewer, never()).showPlayer(any(Plugin.class), any(Player.class));
    }
}
