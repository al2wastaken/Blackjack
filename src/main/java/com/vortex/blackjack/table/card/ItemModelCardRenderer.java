package com.vortex.blackjack.table.card;

import com.vortex.blackjack.model.Card;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.List;
import java.util.function.Consumer;

/**
 * Draws cards as ItemDisplays using the playing_cards resource pack models.
 */
public final class ItemModelCardRenderer implements CardRenderer {

    @Override
    public List<Display> spawn(Location loc, Card card, boolean isDealer, int seatNumber, Consumer<Display> decorator) {
        String model = card != null ? "card/" + card.getCardIdentifier().toLowerCase() : "card/back";
        ItemStack item = new ItemStack(Material.CLOCK);
        ItemMeta meta = item.getItemMeta();
        meta.setItemModel(new NamespacedKey("playing_cards", model));
        item.setItemMeta(meta);

        ItemDisplay display = loc.getWorld().spawn(loc, ItemDisplay.class, d -> {
            d.setItemStack(item);
            d.setBillboard(Display.Billboard.FIXED);
            d.setTransformation(new Transformation(
                    new Vector3f(0.0f, 0.0f, 0.0f),
                    new AxisAngle4f((float) (Math.PI / 2), 1.0f, 0.0f, 0.0f), // Lay flat on the table
                    new Vector3f(0.35f, 0.35f, 0.35f),
                    new AxisAngle4f(CardRenderer.itemModelRotation(isDealer, seatNumber), 0.0f, 0.0f, 1.0f)
            ));
            decorator.accept(d);
        });
        return List.of(display);
    }
}
