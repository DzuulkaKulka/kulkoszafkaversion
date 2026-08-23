package xyz.kulka.service;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import xyz.kulka.KulkoSzafka;
import xyz.kulka.cosmetic.CosmeticDefinition;
import xyz.kulka.equipment.CosmeticKind;
import xyz.kulka.gui.AdminPanelHolder;
import xyz.kulka.util.DurationParser;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class AdminPanelService implements Listener {

    private final KulkoSzafka plugin;
    private final Map<UUID, PendingGive> pendingGives = new ConcurrentHashMap<>();

    public AdminPanelService(KulkoSzafka plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPanelClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!(event.getInventory().getHolder() instanceof AdminPanelHolder holder)) {
            return;
        }

        event.setCancelled(true);
        if (event.getRawSlot() >= event.getInventory().getSize()) {
            return;
        }

        ItemStack item = event.getCurrentItem();
        if (item == null || item.getType() == Material.AIR) {
            return;
        }

        if (holder.view() == AdminPanelHolder.View.ROOT) {
            handleRootClick(player, event.getRawSlot(), item.getType());
            return;
        }

        handleListClick(player, holder, event.getRawSlot(), item);
    }

    @EventHandler
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        PendingGive pendingGive = this.pendingGives.get(player.getUniqueId());
        if (pendingGive == null) {
            return;
        }

        event.setCancelled(true);
        String input = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
        if (input.equalsIgnoreCase("cancel")) {
            this.pendingGives.remove(player.getUniqueId());
            Bukkit.getScheduler().runTask(this.plugin, () ->
                    this.plugin.getMessageService().send(player, "adminSzafkaPanelCancelled", Map.of()));
            return;
        }

        final long duration;
        try {
            duration = DurationParser.parseToMillis(input);
        } catch (IllegalArgumentException exception) {
            Bukkit.getScheduler().runTask(this.plugin, () ->
                    this.plugin.getMessageService().send(player, "adminSzafkaInvalidDuration", Map.of(
                            "input", input
                    )));
            return;
        }

        this.pendingGives.remove(player.getUniqueId());
        Bukkit.getScheduler().runTask(this.plugin, () -> {
            player.getInventory().addItem(this.plugin.getCosmeticItemService().create(pendingGive.kind(), pendingGive.definition(), duration));
            this.plugin.getMessageService().send(player, "adminSzafkaPanelGiven", Map.of(
                    "cosmetic", pendingGive.definition().id(),
                    "kind", pendingGive.kind() == CosmeticKind.COSTUME ? "kostium" : "pet",
                    "duration", DurationParser.isInfinite(duration) ? "NA ZAWSZE" : input
            ));
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.pendingGives.remove(event.getPlayer().getUniqueId());
    }

    private void handleRootClick(Player player, int slot, Material type) {
        if (slot == 11 && type == Material.CHAINMAIL_CHESTPLATE) {
            this.plugin.getAdminPanelGui().openList(player, CosmeticKind.COSTUME);
            return;
        }
        if (slot == 15 && type == Material.PLAYER_HEAD) {
            this.plugin.getAdminPanelGui().openList(player, CosmeticKind.PET);
            return;
        }
        if (slot == 22 && type == Material.BARRIER) {
            player.closeInventory();
        }
    }

    private void handleListClick(Player player, AdminPanelHolder holder, int slot, ItemStack item) {
        if (slot == 45 && item.getType() == Material.ARROW) {
            this.plugin.getAdminPanelGui().open(player);
            return;
        }
        if (slot == 49 && item.getType() == Material.BARRIER) {
            player.closeInventory();
            return;
        }

        if (item.getItemMeta() == null) {
            return;
        }

        String cosmeticId = item.getItemMeta().getPersistentDataContainer().get(
                this.plugin.getCosmeticItemService().cosmeticIdKey(),
                PersistentDataType.STRING
        );
        if (cosmeticId == null || holder.kind() == null) {
            return;
        }

        CosmeticDefinition definition = this.plugin.getCosmeticRegistry().find(holder.kind(), cosmeticId);
        if (definition == null) {
            return;
        }

        this.pendingGives.put(player.getUniqueId(), new PendingGive(holder.kind(), definition));
        player.closeInventory();
        this.plugin.getMessageService().send(player, "adminSzafkaPanelDurationPrompt", Map.of(
                "cosmetic", definition.item().name().replace('&', '§'),
                "kind", holder.kind() == CosmeticKind.COSTUME ? "kostium" : "pet",
                "id", definition.id()
        ));
    }

    private record PendingGive(CosmeticKind kind, CosmeticDefinition definition) {
    }
}
