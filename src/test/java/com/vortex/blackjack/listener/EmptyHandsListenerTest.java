package com.vortex.blackjack.listener;

import com.vortex.blackjack.config.ConfigManager;
import com.vortex.blackjack.gui.BettingGUI;
import com.vortex.blackjack.table.BlackjackTable;
import com.vortex.blackjack.table.TableManager;
import com.vortex.blackjack.util.GenericUtilsHandsTest;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmptyHandsListenerTest {

    private static final int HELD_SLOT = 2;
    private static final int OFF_HAND_SLOT = 40;

    private final TableManager tableManager = mock(TableManager.class);
    private final ConfigManager config = mock(ConfigManager.class);
    private final Player player = mock(Player.class);
    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private final Inventory chest = mock(Inventory.class);
    private final InventoryView view = mock(InventoryView.class);
    private final EmptyHandsListener listener = new EmptyHandsListener(tableManager, config);

    @BeforeEach
    void setUp() {
        when(config.isRequireEmptyHandsEnabled()).thenReturn(true);
        when(config.getMessage("empty-hands-required")).thenReturn("hands!");
        when(tableManager.getPlayerTable(player)).thenReturn(mock(BlackjackTable.class));
        when(player.getInventory()).thenReturn(inventory);
        when(inventory.getHeldItemSlot()).thenReturn(HELD_SLOT);
        when(view.getTopInventory()).thenReturn(chest);
    }

    /** Stubs hotbar slot 5 to hold an item. */
    private void itemInSlot5() {
        ItemStack stone = GenericUtilsHandsTest.item(false, 1);
        when(inventory.getItem(5)).thenReturn(stone);
    }

    private void notSeated() {
        when(tableManager.getPlayerTable(player)).thenReturn(null);
    }

    private void featureOff() {
        when(config.isRequireEmptyHandsEnabled()).thenReturn(false);
    }

    // --- Switching hotbar slot ---

    @Test
    void cannotScrollOntoAnItem() {
        itemInSlot5();
        PlayerItemHeldEvent event = new PlayerItemHeldEvent(player, HELD_SLOT, 5);
        listener.onItemHeld(event);
        assertTrue(event.isCancelled());
        verify(player).sendMessage("hands!");
    }

    @Test
    void canScrollOntoAnEmptySlot() {
        when(inventory.getItem(5)).thenReturn(null);
        PlayerItemHeldEvent event = new PlayerItemHeldEvent(player, HELD_SLOT, 5);
        listener.onItemHeld(event);
        assertFalse(event.isCancelled());
        verify(player, never()).sendMessage(anyString());
    }

    @Test
    void ruleDoesNotApplyWhenNotSeated() {
        notSeated();
        itemInSlot5();
        PlayerItemHeldEvent event = new PlayerItemHeldEvent(player, HELD_SLOT, 5);
        listener.onItemHeld(event);
        assertFalse(event.isCancelled());
    }

    @Test
    void ruleDoesNotApplyWhenTheFeatureIsOff() {
        featureOff();
        itemInSlot5();
        PlayerItemHeldEvent event = new PlayerItemHeldEvent(player, HELD_SLOT, 5);
        listener.onItemHeld(event);
        assertFalse(event.isCancelled());
    }

    // --- Swapping hands and picking up ---

    @Test
    void cannotSwapHands() {
        PlayerSwapHandItemsEvent event = new PlayerSwapHandItemsEvent(player, null, null);
        listener.onSwapHands(event);
        assertTrue(event.isCancelled());
    }

    @Test
    void canSwapHandsWhenNotSeated() {
        notSeated();
        PlayerSwapHandItemsEvent event = new PlayerSwapHandItemsEvent(player, null, null);
        listener.onSwapHands(event);
        assertFalse(event.isCancelled());
    }

    @Test
    void cannotPickUpItems() {
        EntityPickupItemEvent event = new EntityPickupItemEvent(player, mock(Item.class), 0);
        listener.onPickup(event);
        assertTrue(event.isCancelled());
    }

    @Test
    void otherEntitiesStillPickUpItems() {
        EntityPickupItemEvent event = new EntityPickupItemEvent(mock(Zombie.class), mock(Item.class), 0);
        listener.onPickup(event);
        assertFalse(event.isCancelled());
    }

    // --- Inventory clicks ---

    private InventoryClickEvent click(Inventory clicked, int slot, ClickType type) {
        InventoryClickEvent event = mock(InventoryClickEvent.class);
        when(event.getWhoClicked()).thenReturn(player);
        when(event.getView()).thenReturn(view);
        when(event.getClickedInventory()).thenReturn(clicked);
        when(event.getSlot()).thenReturn(slot);
        when(event.getClick()).thenReturn(type);
        when(event.isShiftClick()).thenReturn(type.isShiftClick());
        when(event.getHotbarButton()).thenReturn(-1);
        return event;
    }

    @ParameterizedTest
    @CsvSource({"2, LEFT", "2, RIGHT", "40, LEFT", "40, DOUBLE_CLICK"})
    void cannotPutAnItemIntoAHandSlot(int slot, ClickType type) {
        InventoryClickEvent event = click(inventory, slot, type);
        listener.onInventoryClick(event);
        verify(event).setCancelled(true);
        verify(player).sendMessage("hands!");
    }

    @Test
    void otherInventorySlotsCanBeUsed() {
        InventoryClickEvent event = click(inventory, 9, ClickType.LEFT);
        listener.onInventoryClick(event);
        verify(event, never()).setCancelled(true);
    }

    @Test
    void sameSlotNumberInAnotherInventoryIsNotAHand() {
        InventoryClickEvent event = click(chest, HELD_SLOT, ClickType.LEFT);
        listener.onInventoryClick(event);
        verify(event, never()).setCancelled(true);
    }

    @Test
    void numberKeyIntoTheHeldSlotIsBlocked() {
        InventoryClickEvent event = click(inventory, 9, ClickType.NUMBER_KEY);
        when(event.getHotbarButton()).thenReturn(HELD_SLOT);
        listener.onInventoryClick(event);
        verify(event).setCancelled(true);
    }

    @Test
    void numberKeyIntoAnotherHotbarSlotIsAllowed() {
        InventoryClickEvent event = click(inventory, 9, ClickType.NUMBER_KEY);
        when(event.getHotbarButton()).thenReturn(HELD_SLOT + 1);
        listener.onInventoryClick(event);
        verify(event, never()).setCancelled(true);
    }

    @ParameterizedTest
    @CsvSource({"SHIFT_LEFT", "SHIFT_RIGHT", "SWAP_OFFHAND"})
    void clicksThatCanMoveIntoAHandAreBlockedAnywhere(ClickType type) {
        InventoryClickEvent event = click(chest, 7, type);
        listener.onInventoryClick(event);
        verify(event).setCancelled(true);
    }

    @Test
    void pluginMenusAreLeftToThemselves() {
        InventoryHolder gui = mock(BettingGUI.class);
        when(chest.getHolder()).thenReturn(gui);
        InventoryClickEvent event = click(inventory, HELD_SLOT, ClickType.LEFT);
        listener.onInventoryClick(event);
        verify(event, never()).setCancelled(true);
    }

    @Test
    void clicksAreFreeWhenNotSeated() {
        notSeated();
        InventoryClickEvent event = click(inventory, HELD_SLOT, ClickType.SHIFT_LEFT);
        listener.onInventoryClick(event);
        verify(event, never()).setCancelled(true);
    }

    // --- Dragging ---

    private InventoryDragEvent drag(Integer... rawSlots) {
        InventoryDragEvent event = mock(InventoryDragEvent.class);
        when(event.getWhoClicked()).thenReturn(player);
        when(event.getView()).thenReturn(view);
        when(event.getRawSlots()).thenReturn(Set.of(rawSlots));
        return event;
    }

    @Test
    void cannotDragOverTheHeldSlot() {
        // Raw 38 is hotbar slot 2 of the player inventory below a chest.
        when(view.getInventory(anyInt())).thenReturn(inventory);
        when(view.convertSlot(30)).thenReturn(21);
        when(view.convertSlot(38)).thenReturn(HELD_SLOT);
        InventoryDragEvent event = drag(30, 38);
        listener.onInventoryDrag(event);
        verify(event).setCancelled(true);
        verify(player).sendMessage("hands!");
    }

    @Test
    void canDragOverOtherSlots() {
        when(view.getInventory(anyInt())).thenReturn(inventory);
        when(view.convertSlot(30)).thenReturn(21);
        when(view.convertSlot(31)).thenReturn(22);
        InventoryDragEvent event = drag(30, 31);
        listener.onInventoryDrag(event);
        verify(event, never()).setCancelled(true);
    }

    @Test
    void draggingInsideAChestIsAllowed() {
        when(view.getInventory(anyInt())).thenReturn(chest);
        when(view.convertSlot(2)).thenReturn(HELD_SLOT);
        InventoryDragEvent event = drag(2);
        listener.onInventoryDrag(event);
        verify(event, never()).setCancelled(true);
    }
}
