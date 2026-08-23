package xyz.kulka.listener;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import xyz.kulka.KulkoSzafka;
import xyz.kulka.equipment.ActiveCosmetic;
import xyz.kulka.equipment.CosmeticKind;
import xyz.kulka.gui.AdminWardrobeHolder;

import java.util.Map;
import java.util.Optional;

public final class AdminWardrobeGuiListener implements Listener {

    private final KulkoSzafka plugin;

    public AdminWardrobeGuiListener(KulkoSzafka plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player admin)) {
            return;
        }
        if (!(event.getInventory().getHolder() instanceof AdminWardrobeHolder holder)) {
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
            unequipForAdmin(admin, holder, CosmeticKind.COSTUME);
            return;
        }
        if (event.getRawSlot() == 14) {
            unequipForAdmin(admin, holder, CosmeticKind.PET);
            return;
        }
        if (event.getRawSlot() == 40) {
            admin.closeInventory();
        }
    }

    private void unequipForAdmin(Player admin, AdminWardrobeHolder holder, CosmeticKind kind) {
        Player target = Bukkit.getPlayer(holder.targetId());
        if (target == null) {
            admin.closeInventory();
            this.plugin.getMessageService().send(admin, "adminSzafkaPlayerOffline", Map.of(
                    "player", holder.targetName()
            ));
            return;
        }

        Optional<ActiveCosmetic> active = this.plugin.getEquipmentService().unequip(target, kind);
        if (active.isEmpty()) {
            this.plugin.getMessageService().send(admin, "adminWardrobeNothingEquipped", Map.of(
                    "kind", kindName(kind),
                    "player", target.getName()
            ));
            return;
        }

        if (admin.getInventory().firstEmpty() == -1) {
            this.plugin.getEquipmentService().equip(target, kind, active.get().definition(), active.get().expiresAt());
            this.plugin.getMessageService().send(admin, "adminWardrobeNoInventorySpace", Map.of());
            return;
        }

        admin.getInventory().addItem(this.plugin.getCosmeticItemService().createActivated(
                kind,
                active.get().definition(),
                active.get().expiresAt()
        ));
        this.plugin.getCostumeVisualService().refreshPlayerNow(target);

        this.plugin.getMessageService().send(admin, "adminWardrobeUnequipped", Map.of(
                "kind", kindName(kind),
                "player", target.getName()
        ));
        this.plugin.getMessageService().send(target, "adminWardrobeTargetNotice", Map.of(
                "kind", kindName(kind)
        ));

        this.plugin.getAdminWardrobeGui().open(admin, target);
    }

    private String kindName(CosmeticKind kind) {
        return kind == CosmeticKind.COSTUME ? "kostium" : "peta";
    }
}
