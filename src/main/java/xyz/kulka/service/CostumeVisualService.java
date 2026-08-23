package xyz.kulka.service;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.player.Equipment;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityEquipment;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.inventory.meta.SkullMeta;
import xyz.kulka.KulkoSzafka;
import xyz.kulka.cosmetic.CosmeticVisualItem;
import xyz.kulka.cosmetic.CostumeArmor;
import xyz.kulka.equipment.ActiveCosmetic;
import xyz.kulka.equipment.CosmeticKind;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class CostumeVisualService implements Listener {

    private final KulkoSzafka plugin;
    private final Set<UUID> disguisedPlayers = new HashSet<>();

    public CostumeVisualService(KulkoSzafka plugin) {
        this.plugin = plugin;
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(this.plugin, this::tick, 5L, 5L);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> refreshForViewer(event.getPlayer()), 10L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.disguisedPlayers.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onGameModeChange(PlayerGameModeChangeEvent event) {
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> refreshPlayer(event.getPlayer()), 1L);
    }

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof Player player) {
            refreshPlayer(player);
        }
    }

    public void stop() {
        this.disguisedPlayers.clear();
    }

    public void refreshPlayerNow(Player player) {
        refreshPlayer(player);
    }

    private void tick() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            boolean shouldDisguise = shouldDisguise(player);
            if (shouldDisguise) {
                sendEquipment(player, player, buildSelfEquipment(player));
                sendFakeEquipment(player);
                this.disguisedPlayers.add(player.getUniqueId());
            } else if (this.disguisedPlayers.remove(player.getUniqueId())) {
                sendRealEquipment(player);
            }
        }
    }

    private void refreshPlayer(Player player) {
        if (shouldDisguise(player)) {
            sendEquipment(player, player, buildSelfEquipment(player));
            sendFakeEquipment(player);
            this.disguisedPlayers.add(player.getUniqueId());
        } else {
            sendRealEquipment(player);
            this.disguisedPlayers.remove(player.getUniqueId());
        }
    }

    private void refreshForViewer(Player viewer) {
        for (Player target : Bukkit.getOnlinePlayers()) {
            if (viewer.equals(target)) {
                sendEquipment(viewer, target, buildSelfEquipment(target));
            } else if (shouldDisguise(target)) {
                sendEquipment(viewer, target, buildFakeEquipment(target));
            } else {
                sendEquipment(viewer, target, buildRealEquipment(target));
            }
        }
    }

    private boolean shouldDisguise(Player player) {
        if (player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE) {
            return false;
        }
        return this.plugin.getEquipmentService().getActive(player, CosmeticKind.COSTUME).isPresent();
    }

    private void sendFakeEquipment(Player target) {
        List<Equipment> equipment = buildFakeEquipment(target);
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (!viewer.getWorld().equals(target.getWorld()) || viewer.equals(target)) {
                continue;
            }
            sendEquipment(viewer, target, equipment);
        }
    }

    private void sendRealEquipment(Player target) {
        List<Equipment> equipment = buildRealEquipment(target);
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (!viewer.getWorld().equals(target.getWorld())) {
                continue;
            }
            sendEquipment(viewer, target, equipment);
        }
    }

    private List<Equipment> buildFakeEquipment(Player target) {
        Optional<ActiveCosmetic> activeCostume = this.plugin.getEquipmentService().getActive(target, CosmeticKind.COSTUME);
        if (activeCostume.isEmpty()) {
            return buildRealEquipment(target);
        }

        CostumeArmor armor = activeCostume.get().definition().costumeArmor();
        List<Equipment> equipment = new ArrayList<>();
        equipment.add(new Equipment(EquipmentSlot.HELMET, SpigotConversionUtil.fromBukkitItemStack(createVisualItem(
                armor == null ? null : armor.helmet(),
                new CosmeticVisualItem(Material.PLAYER_HEAD, activeCostume.get().definition().skullTexture(), false, 0, null)
        ))));
        equipment.add(new Equipment(EquipmentSlot.CHEST_PLATE, SpigotConversionUtil.fromBukkitItemStack(createVisualItem(
                armor == null ? null : armor.chestplate(),
                new CosmeticVisualItem(Material.LEATHER_CHESTPLATE, null, false, 0, activeCostume.get().definition().item().color())
        ))));
        equipment.add(new Equipment(EquipmentSlot.LEGGINGS, SpigotConversionUtil.fromBukkitItemStack(createVisualItem(
                armor == null ? null : armor.leggings(),
                new CosmeticVisualItem(Material.LEATHER_LEGGINGS, null, false, 0, activeCostume.get().definition().item().color())
        ))));
        equipment.add(new Equipment(EquipmentSlot.BOOTS, SpigotConversionUtil.fromBukkitItemStack(createVisualItem(
                armor == null ? null : armor.boots(),
                new CosmeticVisualItem(Material.LEATHER_BOOTS, null, false, 0, activeCostume.get().definition().item().color())
        ))));
        return equipment;
    }

    private List<Equipment> buildRealEquipment(Player target) {
        PlayerInventory inventory = target.getInventory();
        List<Equipment> equipment = new ArrayList<>();
        equipment.add(new Equipment(EquipmentSlot.HELMET, SpigotConversionUtil.fromBukkitItemStack(normalize(inventory.getHelmet()))));
        equipment.add(new Equipment(EquipmentSlot.CHEST_PLATE, SpigotConversionUtil.fromBukkitItemStack(normalize(inventory.getChestplate()))));
        equipment.add(new Equipment(EquipmentSlot.LEGGINGS, SpigotConversionUtil.fromBukkitItemStack(normalize(inventory.getLeggings()))));
        equipment.add(new Equipment(EquipmentSlot.BOOTS, SpigotConversionUtil.fromBukkitItemStack(normalize(inventory.getBoots()))));
        return equipment;
    }

    private List<Equipment> buildSelfEquipment(Player target) {
        if (!shouldDisguise(target)) {
            return buildRealEquipment(target);
        }

        List<Equipment> equipment = buildFakeEquipment(target);
        ItemStack realChestplate = normalize(target.getInventory().getChestplate());
        if (realChestplate.getType() == Material.ELYTRA) {
            equipment.set(1, new Equipment(EquipmentSlot.CHEST_PLATE, SpigotConversionUtil.fromBukkitItemStack(realChestplate)));
        }
        return equipment;
    }

    private void sendEquipment(Player viewer, Player target, List<Equipment> equipment) {
        PacketEvents.getAPI().getPlayerManager().sendPacket(viewer,
                new WrapperPlayServerEntityEquipment(target.getEntityId(), equipment));
    }

    private ItemStack createHead(String texture) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        if (meta != null && texture != null && !texture.isBlank()) {
            PlayerProfile profile = Bukkit.createProfile(UUID.randomUUID());
            profile.setProperty(new ProfileProperty("textures", texture));
            meta.setPlayerProfile(profile);
            head.setItemMeta(meta);
        }
        return head;
    }

    private ItemStack createVisualItem(CosmeticVisualItem item, CosmeticVisualItem fallback) {
        CosmeticVisualItem source = item == null ? fallback : item;
        if (source.material() == Material.PLAYER_HEAD) {
            return applyMeta(createHead(source.textureValue()), source);
        }
        return applyMeta(new ItemStack(source.material() == null ? Material.AIR : source.material()), source);
    }

    private ItemStack applyMeta(ItemStack stack, CosmeticVisualItem item) {
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }

        if (meta instanceof LeatherArmorMeta leatherArmorMeta && item.color() != null) {
            leatherArmorMeta.setColor(item.color());
        }
        if (item.customModelData() > 0) {
            meta.setCustomModelData(item.customModelData());
        }
        if (item.glow()) {
            meta.setEnchantmentGlintOverride(true);
        }
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack normalize(ItemStack itemStack) {
        return itemStack == null ? new ItemStack(Material.AIR) : itemStack;
    }
}
