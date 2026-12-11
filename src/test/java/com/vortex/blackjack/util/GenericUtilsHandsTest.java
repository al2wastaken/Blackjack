package com.vortex.blackjack.util;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class GenericUtilsHandsTest {

    /**
     * An item whose type reports {@code air}. Material#isAir needs the server's
     * block registry, so the type is a mock rather than a real constant.
     */
    public static ItemStack item(boolean air, int amount) {
        Material type = mock(Material.class);
        when(type.isAir()).thenReturn(air);
        ItemStack item = mock(ItemStack.class);
        when(item.getType()).thenReturn(type);
        when(item.getAmount()).thenReturn(amount);
        return item;
    }

    private static Player playerHolding(ItemStack main, ItemStack off) {
        PlayerInventory inventory = mock(PlayerInventory.class);
        when(inventory.getItemInMainHand()).thenReturn(main);
        when(inventory.getItemInOffHand()).thenReturn(off);
        Player player = mock(Player.class);
        when(player.getInventory()).thenReturn(inventory);
        return player;
    }

    @Test
    void nullAirAndZeroAmountAreEmpty() {
        assertTrue(GenericUtils.isEmpty(null));
        assertTrue(GenericUtils.isEmpty(item(true, 1)));
        assertTrue(GenericUtils.isEmpty(item(false, 0)));
    }

    @Test
    void realItemIsNotEmpty() {
        assertFalse(GenericUtils.isEmpty(item(false, 1)));
    }

    @Test
    void handsAreEmptyOnlyWhenBothAre() {
        ItemStack air = item(true, 0);
        ItemStack stone = item(false, 1);
        assertTrue(GenericUtils.hasEmptyHands(playerHolding(air, null)));
        assertFalse(GenericUtils.hasEmptyHands(playerHolding(stone, air)));
        assertFalse(GenericUtils.hasEmptyHands(playerHolding(air, stone)));
        assertFalse(GenericUtils.hasEmptyHands(playerHolding(stone, stone)));
    }
}
