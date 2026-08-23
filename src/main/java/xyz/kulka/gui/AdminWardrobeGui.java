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
import java.util.List;
import java.util.Optional;

public final class AdminWardrobeGui {

    private final KulkoSzafka plugin;
    private final ConfigManager configManager;

    public AdminWardrobeGui(KulkoSzafka plugin, ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
    }

    public void open(Player admin, Player target) {
        YamlConfiguration configuration = this.configManager.load("gui.yml").configuration();
        ConfigurationSection adminSection = configuration.getConfigurationSection("admin");
        String title = adminSection == null ? "&8Szafka gracza {player}" : adminSection.getString("title", "&8Szafka gracza {player}");
        Inventory inventory = Bukkit.createInventory(
                new AdminWardrobeHolder(target.getUniqueId(), target.getName()),
                45,
                colorize(title.replace("{player}", target.getName()))
        );

        ConfigurationSection itemsSection = adminSection == null ? null : adminSection.getConfigurationSection("items");
        if (itemsSection == null) {
            admin.openInventory(inventory);
            return;
        }

        Optional<ActiveCosmetic> activeCostume = this.plugin.getEquipmentService().getActive(target, CosmeticKind.COSTUME);
        Optional<ActiveCosmetic> activePet = this.plugin.getEquipmentService().getActive(target, CosmeticKind.PET);

        if (activeCostume.isPresent()) {
            inventory.setItem(slotOf(itemsSection, "active_costume"), this.plugin.getCosmeticItemService().createDisplayItem(
                    CosmeticKind.COSTUME,
                    activeCostume.get().definition(),
                    activeCostume.get().expiresAt()
            ));
            addTemplateItem(inventory, itemsSection, "unequip_costume");
        } else {
            addTemplateItem(inventory, itemsSection, "empty_costume");
        }

        if (activePet.isPresent()) {
            inventory.setItem(slotOf(itemsSection, "active_pet"), this.plugin.getCosmeticItemService().createDisplayItem(
                    CosmeticKind.PET,
                    activePet.get().definition(),
                    activePet.get().expiresAt()
            ));
            addTemplateItem(inventory, itemsSection, "unequip_pet");
        } else {
            addTemplateItem(inventory, itemsSection, "empty_pet");
        }

        addTemplateItem(inventory, itemsSection, "close");
        admin.openInventory(inventory);
    }

    private void addTemplateItem(Inventory inventory, ConfigurationSection itemsSection, String key) {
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
            meta.setDisplayName(colorize(section.getString("name", "")));
            List<String> lore = section.getStringList("lore");
            if (!lore.isEmpty()) {
                List<String> coloredLore = new ArrayList<>(lore.size());
                for (String line : lore) {
                    coloredLore.add(colorize(line));
                }
                meta.setLore(coloredLore);
            }
            itemStack.setItemMeta(meta);
        }

        inventory.setItem(section.getInt("slot", 0), itemStack);
    }

    private int slotOf(ConfigurationSection itemsSection, String key) {
        ConfigurationSection section = itemsSection.getConfigurationSection(key);
        return section == null ? 0 : section.getInt("slot", 0);
    }

    private String colorize(String text) {
        return text.replace('&', '§');
    }
}
