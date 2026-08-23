package xyz.kulka.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import xyz.kulka.KulkoSzafka;
import xyz.kulka.cosmetic.CosmeticDefinition;
import xyz.kulka.equipment.CosmeticKind;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class AdminPanelGui {

    private final KulkoSzafka plugin;

    public AdminPanelGui(KulkoSzafka plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        Inventory inventory = Bukkit.createInventory(new AdminPanelHolder(AdminPanelHolder.View.ROOT, null), 27, "§8Panel Szafki");
        inventory.setItem(11, namedItem(Material.CHAINMAIL_CHESTPLATE, "§cKostiumy", List.of(
                "§7Otwiera listę kostiumów.",
                "§7Kliknij, aby wybrać kostium do nadania."
        )));
        inventory.setItem(15, namedItem(Material.PLAYER_HEAD, "§bPety", List.of(
                "§7Otwiera listę petów.",
                "§7Kliknij, aby wybrać peta do nadania."
        )));
        inventory.setItem(22, namedItem(Material.BARRIER, "§cZamknij", List.of("§7Zamyka panel admina.")));
        player.openInventory(inventory);
    }

    public void openList(Player player, CosmeticKind kind) {
        List<CosmeticDefinition> definitions = (kind == CosmeticKind.COSTUME
                ? this.plugin.getCosmeticRegistry().getCostumes()
                : this.plugin.getCosmeticRegistry().getPets()).stream()
                .sorted(Comparator.comparing(CosmeticDefinition::id))
                .toList();

        Inventory inventory = Bukkit.createInventory(new AdminPanelHolder(AdminPanelHolder.View.LIST, kind), 54,
                kind == CosmeticKind.COSTUME ? "§8Panel Kostiumów" : "§8Panel Petów");

        int slot = 0;
        for (CosmeticDefinition definition : definitions) {
            if (slot >= 45) {
                break;
            }
            inventory.setItem(slot++, createCosmeticItem(kind, definition));
        }

        inventory.setItem(45, namedItem(Material.ARROW, "§ePowrót", List.of("§7Powrót do wyboru kategorii.")));
        inventory.setItem(49, namedItem(Material.BARRIER, "§cZamknij", List.of("§7Zamyka panel admina.")));
        player.openInventory(inventory);
    }

    private ItemStack createCosmeticItem(CosmeticKind kind, CosmeticDefinition definition) {
        ItemStack item = this.plugin.getCosmeticItemService().create(kind, definition, 7L * 24L * 60L * 60L * 1000L);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }

        List<String> lore = meta.hasLore() && meta.getLore() != null ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
        lore.add("");
        lore.add(kind == CosmeticKind.COSTUME
                ? "§eKliknij, aby wybrać ten kostium."
                : "§eKliknij, aby wybrać tego peta.");
        lore.add("§7Po kliknięciu wpiszesz czas na czacie.");
        lore.add("§7Dostępne: 7d, 12h, 30m, INFINITY.");
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack namedItem(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }
}
