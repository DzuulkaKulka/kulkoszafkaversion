package xyz.kulka.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

public final class WardrobeHolder implements InventoryHolder {

    @Override
    public @NotNull Inventory getInventory() {
        throw new UnsupportedOperationException("Holder tylko do identyfikacji GUI.");
    }
}
