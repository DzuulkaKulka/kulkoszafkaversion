package xyz.kulka.listener;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import xyz.kulka.KulkoSzafka;
import xyz.kulka.equipment.ActiveCosmetic;
import xyz.kulka.equipment.CosmeticKind;
import xyz.kulka.gui.WardrobeExtendHolder;
import xyz.kulka.gui.WardrobeHolder;

import java.util.Map;
import java.util.Optional;

public final class WardrobeGuiListener implements Listener {

    private static final long DAY_MILLIS = 86_400_000L;

    private final KulkoSzafka plugin;

    public WardrobeGuiListener(KulkoSzafka plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getInventory().getHolder() instanceof WardrobeExtendHolder holder) {
            handleExtensionSelectionClick(player, holder, event);
            return;
        }

        if (!(event.getInventory().getHolder() instanceof WardrobeHolder)) {
            return;
        }

        event.setCancelled(true);
        if (event.getRawSlot() >= event.getInventory().getSize()) {
            return;
        }
        if (event.getCurrentItem() == null || event.getCurrentItem().getType() == Material.AIR) {
            return;
        }

        if (event.getRawSlot() == 10) {
            unequip(player, CosmeticKind.COSTUME);
            return;
        }
        if (event.getRawSlot() == 12) {
            handleExtendClick(player, CosmeticKind.COSTUME);
            return;
        }
        if (event.getRawSlot() == 14) {
            unequip(player, CosmeticKind.PET);
            return;
        }
        if (event.getRawSlot() == 16) {
            handleExtendClick(player, CosmeticKind.PET);
            return;
        }
        if (event.getRawSlot() == 40) {
            player.closeInventory();
        }
    }

    private void handleExtendClick(Player player, CosmeticKind kind) {
        Optional<ActiveCosmetic> active = this.plugin.getEquipmentService().getActive(player, kind);
        if (active.isEmpty()) {
            this.plugin.getMessageService().send(player, "wardrobeNothingEquipped", Map.of());
            return;
        }
        if (active.isPresent() && active.get().isInfinite()) {
            this.plugin.getMessageService().send(player, kind == CosmeticKind.COSTUME
                    ? "wardrobeCostumeInfiniteNoExtend"
                    : "wardrobePetInfiniteNoExtend", Map.of());
            return;
        }

        if (isSelectionGuiEnabled()) {
            this.plugin.getWardrobeGui().openExtensionSelection(player, kind);
            return;
        }

        ExtensionOption defaultOption = getDefaultExtensionOption(kind);
        Optional<ActiveCosmetic> extended = extend(player, kind, defaultOption.days(), defaultOption.price());
        if (extended.isPresent()) {
            this.plugin.getWardrobeGui().open(player);
        }
    }

    private void handleExtensionSelectionClick(Player player, WardrobeExtendHolder holder, InventoryClickEvent event) {
        event.setCancelled(true);
        if (event.getRawSlot() >= event.getInventory().getSize()) {
            return;
        }

        ExtensionOption option = getExtensionOptionBySlot(holder.kind(), event.getRawSlot());
        if (option == null) {
            return;
        }

        Optional<ActiveCosmetic> active = this.plugin.getEquipmentService().getActive(player, holder.kind());
        if (active.isEmpty()) {
            player.closeInventory();
            this.plugin.getMessageService().send(player, "wardrobeNothingEquipped", Map.of());
            return;
        }
        if (active.get().isInfinite()) {
            player.closeInventory();
            this.plugin.getMessageService().send(player, holder.kind() == CosmeticKind.COSTUME
                    ? "wardrobeCostumeInfiniteNoExtend"
                    : "wardrobePetInfiniteNoExtend", Map.of());
            return;
        }

        Optional<ActiveCosmetic> extended = extend(player, holder.kind(), option.days(), option.price());
        if (extended.isPresent()) {
            this.plugin.getWardrobeGui().open(player);
        }
    }

    private Optional<ActiveCosmetic> extend(Player player, CosmeticKind kind, int days, double price) {
        days = Math.max(1, days);
        price = Math.max(0.0D, price);

        if (!this.plugin.getEconomyService().isAvailable()) {
            this.plugin.getMessageService().send(player, "economyProviderUnavailable", Map.of());
            return Optional.empty();
        }

        double balance;
        try {
            balance = this.plugin.getEconomyService().getBalance(player);
        } catch (ReflectiveOperationException exception) {
            this.plugin.getMessageService().send(player, "economyProviderUnavailable", Map.of());
            return Optional.empty();
        }

        if (balance < price) {
            this.plugin.getMessageService().send(player, "wardrobeExtendNotEnoughMoney", Map.of(
                    "price", formatMoney(price),
                    "balance", formatMoney(balance),
                    "days", String.valueOf(days),
                    "kind", kind == CosmeticKind.COSTUME ? "kostium" : "pet"
            ));
            return Optional.empty();
        }

        if (!this.plugin.getEconomyService().withdraw(player, price)) {
            this.plugin.getMessageService().send(player, "economyProviderUnavailable", Map.of());
            return Optional.empty();
        }

        Optional<ActiveCosmetic> extended = this.plugin.getEquipmentService().extend(player, kind, days * DAY_MILLIS);
        if (extended.isEmpty()) {
            this.plugin.getEconomyService().deposit(player, price);
            this.plugin.getMessageService().send(player, "wardrobeNothingEquipped", Map.of());
            return Optional.empty();
        }

        this.plugin.getMessageService().send(player, "wardrobeExtended", Map.of(
                "price", formatMoney(price),
                "days", String.valueOf(days),
                "kind", kind == CosmeticKind.COSTUME ? "kostium" : "pet",
                "expiry_date", this.plugin.getCosmeticItemService().formatExpiry(extended.get().expiresAt())
        ));
        return extended;
    }

    private boolean isSelectionGuiEnabled() {
        YamlConfiguration configuration = this.plugin.getConfigManager().load("config.yml").configuration();
        return configuration.getBoolean("extensions.selectionGui.enabled", false);
    }

    private ExtensionOption getDefaultExtensionOption(CosmeticKind kind) {
        YamlConfiguration configuration = this.plugin.getConfigManager().load("config.yml").configuration();
        String path = kindPath(kind);
        int days = Math.max(1, configuration.getInt(path + ".days", 7));
        double price = configuration.getDouble(path + ".price", kind == CosmeticKind.COSTUME ? 250_000.0D : 150_000.0D);
        return new ExtensionOption(-1, days, price);
    }

    private ExtensionOption getExtensionOptionBySlot(CosmeticKind kind, int slot) {
        YamlConfiguration configuration = this.plugin.getConfigManager().load("config.yml").configuration();
        ConfigurationSection optionsSection = configuration.getConfigurationSection(kindPath(kind) + ".options");
        if (optionsSection == null) {
            return null;
        }

        for (String key : optionsSection.getKeys(false)) {
            ConfigurationSection optionSection = optionsSection.getConfigurationSection(key);
            if (optionSection == null || optionSection.getInt("slot", -1) != slot) {
                continue;
            }
            return new ExtensionOption(
                    slot,
                    Math.max(1, optionSection.getInt("days", 1)),
                    Math.max(0.0D, optionSection.getDouble("price", 0.0D))
            );
        }
        return null;
    }

    private String kindPath(CosmeticKind kind) {
        return kind == CosmeticKind.COSTUME ? "extensions.costumes" : "extensions.pets";
    }

    private String formatMoney(double amount) {
        if (amount == Math.rint(amount)) {
            return String.format(java.util.Locale.US, "%,.0f", amount);
        }
        return String.format(java.util.Locale.US, "%,.2f", amount);
    }

    private void unequip(Player player, CosmeticKind kind) {
        Optional<ActiveCosmetic> active = this.plugin.getEquipmentService().unequip(player, kind);
        if (active.isEmpty()) {
            this.plugin.getMessageService().send(player, "wardrobeNothingEquipped", Map.of());
            return;
        }
        if (player.getInventory().firstEmpty() == -1) {
            this.plugin.getEquipmentService().equip(player, kind, active.get().definition(), active.get().expiresAt());
            this.plugin.getMessageService().send(player, "wardrobeNoInventorySpace", Map.of());
            return;
        }

        player.getInventory().addItem(this.plugin.getCosmeticItemService().createActivated(
                kind,
                active.get().definition(),
                active.get().expiresAt()
        ));
        this.plugin.getCostumeVisualService().refreshPlayerNow(player);
        this.plugin.getMessageService().send(player, kind == CosmeticKind.COSTUME ? "wardrobeCostumeUnequipped" : "wardrobePetUnequipped", Map.of());
        this.plugin.getWardrobeGui().open(player);
    }

    private record ExtensionOption(int slot, int days, double price) {
    }
}
