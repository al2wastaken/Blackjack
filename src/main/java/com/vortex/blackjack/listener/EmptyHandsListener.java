package com.vortex.blackjack.listener;

import com.vortex.blackjack.config.ConfigManager;
import com.vortex.blackjack.table.TableManager;
import com.vortex.blackjack.util.GenericUtils;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/**
 * When features.require-empty-hands is on, keeps a seated player's main and
 * off hand empty for as long as they sit at a table. Joining with an item in
 * either hand is refused in BlackjackTable#addPlayer, and the turn controls
 * ignore a player whose hands are not empty (TableInteractListener).
 */
public class EmptyHandsListener implements Listener {
    private static final int OFF_HAND_SLOT = 40;

    private final TableManager tableManager;
    private final ConfigManager configManager;

    public EmptyHandsListener(TableManager tableManager, ConfigManager configManager) {
        this.tableManager = tableManager;
        this.configManager = configManager;
    }

    private boolean applies(Player player) {
        return configManager.isRequireEmptyHandsEnabled() && tableManager.getPlayerTable(player) != null;
    }

    private void warn(Player player) {
        player.sendMessage(configManager.getMessage("empty-hands-required"));
    }

    /** The plugin's own menus cancel their clicks themselves. */
    private static boolean isBlackjackGui(InventoryView view) {
        Object holder = view.getTopInventory().getHolder();
        return holder instanceof com.vortex.blackjack.gui.BettingGUI
                || holder instanceof com.vortex.blackjack.gui.LeaveConfirmGUI
                || holder instanceof com.vortex.blackjack.gui.TableSettingsGUI;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onItemHeld(PlayerItemHeldEvent event) {
        Player player = event.getPlayer();
        if (!applies(player)) {
            return;
        }
        ItemStack next = player.getInventory().getItem(event.getNewSlot());
        if (!GenericUtils.isEmpty(next)) {
            event.setCancelled(true);
            warn(player);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        if (applies(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        // A picked-up item can land in the empty held slot.
        if (event.getEntity() instanceof Player player && applies(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !applies(player) || isBlackjackGui(event.getView())) {
            return;
        }
        PlayerInventory inventory = player.getInventory();
        int held = inventory.getHeldItemSlot();
        ClickType click = event.getClick();

        boolean touchesHand = inventory.equals(event.getClickedInventory())
                && (event.getSlot() == held || event.getSlot() == OFF_HAND_SLOT);
        boolean numberKeyIntoHand = click == ClickType.NUMBER_KEY && event.getHotbarButton() == held;
        // Shift-clicks and the off-hand key can move an item into a hand from anywhere.
        boolean movesIntoHand = click == ClickType.SWAP_OFFHAND || event.isShiftClick();

        if (touchesHand || numberKeyIntoHand || movesIntoHand) {
            event.setCancelled(true);
            warn(player);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !applies(player) || isBlackjackGui(event.getView())) {
            return;
        }
        PlayerInventory inventory = player.getInventory();
        int held = inventory.getHeldItemSlot();
        InventoryView view = event.getView();
        for (int rawSlot : event.getRawSlots()) {
            Inventory target = view.getInventory(rawSlot);
            int slot = view.convertSlot(rawSlot);
            if (inventory.equals(target) && (slot == held || slot == OFF_HAND_SLOT)) {
                event.setCancelled(true);
                warn(player);
                return;
            }
        }
    }
}
