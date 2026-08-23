package xyz.kulka.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public final class AdminWardrobeHolder implements InventoryHolder {

    private final UUID targetId;
    private final String targetName;

    public AdminWardrobeHolder(UUID targetId, String targetName) {
        this.targetId = targetId;
        this.targetName = targetName;
    }

    public UUID targetId() {
        return this.targetId;
    }

    public String targetName() {
        return this.targetName;
    }

    @Override
    public @NotNull Inventory getInventory() {
        throw new UnsupportedOperationException("Holder tylko do identyfikacji GUI.");
    }
}
