package xyz.kulka.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import xyz.kulka.KulkoSzafka;
import xyz.kulka.config.ConfigManager;
import xyz.kulka.equipment.ActiveCosmetic;
import xyz.kulka.equipment.CosmeticKind;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class WardrobeGui {

    private final KulkoSzafka plugin;
    private final ConfigManager configManager;

    public WardrobeGui(KulkoSzafka plugin, ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
    }

    public void open(Player player) {
        YamlConfiguration configuration = this.configManager.load("gui.yml").configuration();
        ConfigurationSection itemsSection = configuration.getConfigurationSection("items");
        Inventory inventory = Bukkit.createInventory(new WardrobeHolder(), 45, getTitle());
        if (itemsSection == null) {
            player.openInventory(inventory);
            return;
        }

        Optional<ActiveCosmetic> activeCostume = this.plugin.getEquipmentService().getActive(player, CosmeticKind.COSTUME);
        Optional<ActiveCosmetic> activePet = this.plugin.getEquipmentService().getActive(player, CosmeticKind.PET);

        if (activeCostume.isPresent()) {
            inventory.setItem(slotOf(itemsSection, "active_costume"), this.plugin.getCosmeticItemService().createDisplayItem(
                    CosmeticKind.COSTUME,
                    activeCostume.get().definition(),
                    activeCostume.get().expiresAt()
            ));
            addTemplateItem(inventory, itemsSection, "costume_expiry", activeCostume.get());
            if (!activeCostume.get().isInfinite()) {
                addTemplateItem(inventory, itemsSection, resolveExtendItemKey(itemsSection, "extend_costume"), activeCostume.get());
            }
            addTemplateItem(inventory, itemsSection, "unequip_costume", null);
        } else {
            addTemplateItem(inventory, itemsSection, "empty_costume", null);
            addTemplateItem(inventory, itemsSection, "without_costume", null);
        }

        if (activePet.isPresent()) {
            inventory.setItem(slotOf(itemsSection, "active_pet"), this.plugin.getCosmeticItemService().createDisplayItem(
                    CosmeticKind.PET,
                    activePet.get().definition(),
                    activePet.get().expiresAt()
            ));
            addTemplateItem(inventory, itemsSection, "pet_expiry", activePet.get());
            if (!activePet.get().isInfinite()) {
                addTemplateItem(inventory, itemsSection, resolveExtendItemKey(itemsSection, "extend_pet"), activePet.get());
            }
            addTemplateItem(inventory, itemsSection, "unequip_pet", null);
        } else {
            addTemplateItem(inventory, itemsSection, "empty_pet", null);
            addTemplateItem(inventory, itemsSection, "without_pet", null);
        }

        addTemplateItem(inventory, itemsSection, "close", null);
        player.openInventory(inventory);
    }

    public void openExtensionSelection(Player player, CosmeticKind kind) {
        YamlConfiguration configuration = this.configManager.load("config.yml").configuration();
        ConfigurationSection selectionSection = configuration.getConfigurationSection("extensions.selectionGui");
        int rows = Math.max(1, Math.min(6, selectionSection == null ? 3 : selectionSection.getInt("rows", 3)));
        String kindName = kind == CosmeticKind.COSTUME ? "kostium" : "pet";
        String title = selectionSection == null
                ? "&8Przedłuż " + kindName
                : selectionSection.getString("title", "&8Przedłuż {kind}");
        Inventory inventory = Bukkit.createInventory(new WardrobeExtendHolder(kind), rows * 9, colorize(title.replace("{kind}", kindName)));

        if (selectionSection != null && selectionSection.getBoolean("fill.enabled", true)) {
            fillInventory(inventory, selectionSection.getConfigurationSection("fill"));
        }

        ConfigurationSection optionsSection = configuration.getConfigurationSection(kindPath(kind) + ".options");
        if (optionsSection == null) {
            player.openInventory(inventory);
            return;
        }

        for (String key : optionsSection.getKeys(false)) {
            ConfigurationSection optionSection = optionsSection.getConfigurationSection(key);
            if (optionSection == null) {
                continue;
            }
            inventory.setItem(optionSection.getInt("slot", 0), createExtensionOptionItem(optionSection));
        }

        player.openInventory(inventory);
    }

    public String getTitle() {
        return colorize(this.configManager.load("gui.yml").configuration().getString("title", "&8Szafka"));
    }

    private String resolveExtendItemKey(ConfigurationSection itemsSection, String defaultKey) {
        if (!isExtensionSelectionEnabled()) {
            return defaultKey;
        }

        String selectionKey = defaultKey + "_selection";
        return itemsSection.getConfigurationSection(selectionKey) == null ? defaultKey : selectionKey;
    }

    private void addTemplateItem(Inventory inventory, ConfigurationSection itemsSection, String key, ActiveCosmetic activeCosmetic) {
        ConfigurationSection section = itemsSection.getConfigurationSection(key);
        if (section == null) {
            return;
        }

        Material material = Material.matchMaterial(section.getString("material", "BARRIER"));
        if (material == null) {
            material = Material.BARRIER;
        }

        ItemStack itemStack = new ItemStack(material);
        ItemMeta meta = itemStack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(colorize(replacePlaceholders(section.getString("name", ""), activeCosmetic)));
            List<String> lore = section.getStringList("lore");
            if (!lore.isEmpty()) {
                List<String> coloredLore = new ArrayList<>(lore.size());
                for (String line : lore) {
                    coloredLore.add(colorize(replacePlaceholders(line, activeCosmetic)));
                }
                meta.setLore(coloredLore);
            }
            itemStack.setItemMeta(meta);
        }

        inventory.setItem(section.getInt("slot", 0), itemStack);
    }

    private void fillInventory(Inventory inventory, ConfigurationSection fillSection) {
        Material material = Material.GRAY_STAINED_GLASS_PANE;
        String name = " ";
        if (fillSection != null) {
            Material configured = Material.matchMaterial(fillSection.getString("material", "GRAY_STAINED_GLASS_PANE"));
            if (configured != null) {
                material = configured;
            }
            name = fillSection.getString("name", " ");
        }

        ItemStack itemStack = new ItemStack(material);
        ItemMeta meta = itemStack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(colorize(name));
            itemStack.setItemMeta(meta);
        }
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, itemStack);
        }
    }

    private ItemStack createExtensionOptionItem(ConfigurationSection optionSection) {
        Material material = Material.matchMaterial(optionSection.getString("material", "CLOCK"));
        if (material == null) {
            material = Material.CLOCK;
        }

        int days = Math.max(1, optionSection.getInt("days", 1));
        double price = Math.max(0.0D, optionSection.getDouble("price", 0.0D));
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("days", String.valueOf(days));
        placeholders.put("price", formatMoney(price));

        ItemStack itemStack = new ItemStack(material);
        ItemMeta meta = itemStack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(colorize(replacePlaceholders(optionSection.getString("name", "&aPrzedłuż o {days}d"), placeholders)));
            List<String> lore = optionSection.getStringList("lore");
            if (!lore.isEmpty()) {
                List<String> coloredLore = new ArrayList<>(lore.size());
                for (String line : lore) {
                    coloredLore.add(colorize(replacePlaceholders(line, placeholders)));
                }
                meta.setLore(coloredLore);
            }
            itemStack.setItemMeta(meta);
        }
        return itemStack;
    }

    private int slotOf(ConfigurationSection itemsSection, String key) {
        ConfigurationSection section = itemsSection.getConfigurationSection(key);
        return section == null ? 0 : section.getInt("slot", 0);
    }

    private String replacePlaceholders(String text, ActiveCosmetic activeCosmetic) {
        if (activeCosmetic == null) {
            return text;
        }
        return text
                .replace("{expiry_date}", this.plugin.getCosmeticItemService().formatExpiry(activeCosmetic.expiresAt()))
                .replace("{costume}", activeCosmetic.definition().item().name().replace('&', '§'))
                .replace("{extend_days}", String.valueOf(getExtensionDays(activeCosmetic.kind())))
                .replace("{extend_price}", formatMoney(getExtensionPrice(activeCosmetic.kind())));
    }

    private int getExtensionDays(CosmeticKind kind) {
        return Math.max(1, this.configManager.load("config.yml").configuration().getInt(kindPath(kind) + ".days", 7));
    }

    private double getExtensionPrice(CosmeticKind kind) {
        return this.configManager.load("config.yml").configuration().getDouble(
                kindPath(kind) + ".price",
                kind == CosmeticKind.COSTUME ? 250_000.0D : 150_000.0D
        );
    }

    private boolean isExtensionSelectionEnabled() {
        return this.configManager.load("config.yml").configuration().getBoolean("extensions.selectionGui.enabled", false);
    }

    private String kindPath(CosmeticKind kind) {
        return kind == CosmeticKind.COSTUME ? "extensions.costumes" : "extensions.pets";
    }

    private String replacePlaceholders(String text, Map<String, String> placeholders) {
        String formatted = text;
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            formatted = formatted.replace("{" + entry.getKey() + "}", entry.getValue());
        }
        return formatted;
    }

    private String formatMoney(double amount) {
        if (amount == Math.rint(amount)) {
            return String.format(Locale.US, "%,.0f", amount);
        }
        return String.format(Locale.US, "%,.2f", amount);
    }

    private String colorize(String text) {
        return text.replace('&', '§');
    }
}
