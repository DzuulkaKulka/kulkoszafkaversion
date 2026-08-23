package xyz.kulka.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;
import xyz.kulka.equipment.CosmeticKind;

public final class AdminPanelHolder implements InventoryHolder {

    private final View view;
    private final CosmeticKind kind;

    public AdminPanelHolder(View view, CosmeticKind kind) {
        this.view = view;
        this.kind = kind;
    }

    public View view() {
        return this.view;
    }

    public CosmeticKind kind() {
        return this.kind;
    }

    @Override
    public @NotNull Inventory getInventory() {
        throw new UnsupportedOperationException("Holder tylko do identyfikacji GUI.");
    }

    public enum View {
        ROOT,
        LIST
    }
}
