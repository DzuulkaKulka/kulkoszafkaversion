package xyz.kulka.listener;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import xyz.kulka.KulkoSzafka;
import xyz.kulka.equipment.ActiveCosmetic;
import xyz.kulka.equipment.CosmeticKind;
import xyz.kulka.service.CosmeticItemService;

import java.util.Map;
import java.util.Optional;

public final class CosmeticUseListener implements Listener {

    private final KulkoSzafka plugin;

    public CosmeticUseListener(KulkoSzafka plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        ItemStack item = event.getItem();
        if (item == null) {
            return;
        }

        CosmeticItemService.CosmeticItemData itemData = this.plugin.getCosmeticItemService().read(item);
        if (itemData == null) {
            return;
        }

        event.setCancelled(true);
        Player player = event.getPlayer();
        long expiresAt = itemData.activated()
                ? itemData.expiresAt()
                : itemData.infinite() ? xyz.kulka.util.DurationParser.INFINITE_DURATION : System.currentTimeMillis() + itemData.durationMillis();

        if (!itemData.infinite() && expiresAt <= System.currentTimeMillis()) {
            this.plugin.getMessageService().send(player, "cosmeticItemExpired", Map.of());
            return;
        }

        Optional<ActiveCosmetic> oldActive = this.plugin.getEquipmentService().getActive(player, itemData.kind());
        if (oldActive.isPresent() && player.getInventory().firstEmpty() == -1) {
            this.plugin.getMessageService().send(player, "cosmeticNoSpaceForOldActive", Map.of(
                    "kind", itemData.kind() == CosmeticKind.COSTUME ? "kostium" : "pet"
            ));
            return;
        }

        oldActive.ifPresent(active -> {
            this.plugin.getEquipmentService().unequip(player, active.kind());
            player.getInventory().addItem(this.plugin.getCosmeticItemService().createActivated(
                    active.kind(),
                    active.definition(),
                    active.expiresAt()
            ));
        });

        this.plugin.getEquipmentService().equip(player, itemData.kind(), itemData.definition(), expiresAt);
        this.plugin.getCostumeVisualService().refreshPlayerNow(player);
        consumeOne(player);
        Bukkit.getScheduler().runTask(this.plugin, player::updateInventory);

        this.plugin.getMessageService().send(player, itemData.kind() == CosmeticKind.PET ? "wardrobePetEquipped" : "wardrobeCostumeEquipped", Map.of(
                "name", itemData.definition().item().name().replace('&', '§')
        ));
    }

    private void consumeOne(Player player) {
        ItemStack mainHand = player.getInventory().getItemInMainHand();
        if (mainHand.getType().isAir()) {
            return;
        }
        if (mainHand.getAmount() > 1) {
            mainHand.setAmount(mainHand.getAmount() - 1);
            player.getInventory().setItemInMainHand(mainHand);
            return;
        }
        player.getInventory().setItemInMainHand(null);
    }
}
